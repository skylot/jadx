package jadx.gui.update

import jadx.commons.app.JadxSystemInfo
import jadx.core.utils.JadxBuildInfo
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

object JadxMsiUpdater {
	private const val SHA256_PREFIX = "sha256:"
	private const val MSI_BUNDLE_TYPE = "msi"
	private const val CONNECT_TIMEOUT_MS = 15_000
	private const val READ_TIMEOUT_MS = 30_000

	@JvmStatic
	fun isAutoUpdateSupported(): Boolean = isAutoUpdateSupported(JadxSystemInfo.IS_WINDOWS, JadxBuildInfo.getJadxBundleType())

	@JvmStatic
	fun isAutoUpdateSupported(isWindows: Boolean, bundleType: String?): Boolean = isWindows && MSI_BUNDLE_TYPE.equals(bundleType, ignoreCase = true)

	@JvmStatic
	fun parseExpectedSha256(digest: String?): String? {
		if (digest == null) {
			return null
		}
		val trimmed = digest.trim()
		if (!trimmed.startsWith(SHA256_PREFIX, ignoreCase = true)) {
			return null
		}
		val hex = trimmed.substring(SHA256_PREFIX.length).trim().lowercase()
		return if (hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' }) hex else null
	}

	@JvmStatic
	@Throws(IOException::class)
	fun downloadAndVerify(
		asset: ReleaseAsset,
		targetDir: Path,
		onProgress: (bytesRead: Long, totalBytes: Long) -> Unit,
	): Path {
		Files.createDirectories(targetDir)
		val safeName = Path.of(asset.name).fileName.toString()
		val targetFile = targetDir.resolve(safeName)
		val partFile = targetDir.resolve("$safeName.part")

		val con = URI(asset.downloadUrl).toURL().openConnection() as? HttpURLConnection
			?: throw IOException("Unsupported download URL: ${asset.downloadUrl}")
		con.connectTimeout = CONNECT_TIMEOUT_MS
		con.readTimeout = READ_TIMEOUT_MS
		con.instanceFollowRedirects = true
		val status = con.responseCode
		if (status != HttpURLConnection.HTTP_OK) {
			throw IOException("Download failed with HTTP status $status")
		}

		val totalBytes = if (con.contentLengthLong > 0) con.contentLengthLong else asset.size
		val md = MessageDigest.getInstance("SHA-256")
		try {
			con.inputStream.use { input ->
				Files.newOutputStream(partFile).use { output ->
					val buf = ByteArray(16 * 1024)
					var totalRead = 0L
					while (true) {
						val read = input.read(buf)
						if (read == -1) {
							break
						}
						output.write(buf, 0, read)
						md.update(buf, 0, read)
						totalRead += read
						onProgress(totalRead, totalBytes)
					}
				}
			}
			val expectedHash = parseExpectedSha256(asset.digest)
			if (expectedHash != null) {
				val actualHash = md.digest().joinToString("") { "%02x".format(it) }
				if (actualHash != expectedHash) {
					throw IOException("SHA-256 checksum mismatch: expected $expectedHash, got $actualHash")
				}
			}
			Files.move(partFile, targetFile, StandardCopyOption.REPLACE_EXISTING)
			return targetFile
		} catch (e: Exception) {
			Files.deleteIfExists(partFile)
			throw e
		} finally {
			con.disconnect()
		}
	}

	// delay the installer launch so the JVM can exit and release file locks
	// before the upgrade starts
	private const val INSTALLER_LAUNCH_DELAY_SECONDS = 5

	@JvmStatic
	@Throws(IOException::class)
	fun launchInstaller(msiPath: Path): Process = ProcessBuilder(
		"cmd", "/c", "timeout", "/t", INSTALLER_LAUNCH_DELAY_SECONDS.toString(), "/nobreak", ">nul", "&",
		"msiexec", "/i", msiPath.toAbsolutePath().toString(),
	).start()
}
