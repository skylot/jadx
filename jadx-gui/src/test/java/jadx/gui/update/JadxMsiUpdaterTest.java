package jadx.gui.update;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpServer;

import kotlin.Unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JadxMsiUpdaterTest {

	@TempDir
	Path tempDir;

	@Test
	void testIsAutoUpdateSupportedOnlyForWindowsMsiBundle() {
		assertThat(JadxMsiUpdater.isAutoUpdateSupported(true, "msi")).isTrue();
		assertThat(JadxMsiUpdater.isAutoUpdateSupported(true, "MSI")).isTrue();
		assertThat(JadxMsiUpdater.isAutoUpdateSupported(true, "win-jre")).isFalse();
		assertThat(JadxMsiUpdater.isAutoUpdateSupported(true, "win-no-jre")).isFalse();
		assertThat(JadxMsiUpdater.isAutoUpdateSupported(true, "")).isFalse();
		assertThat(JadxMsiUpdater.isAutoUpdateSupported(true, null)).isFalse();
		assertThat(JadxMsiUpdater.isAutoUpdateSupported(false, "msi")).isFalse();
	}

	@Test
	void testFindWindowsMsiAsset() {
		ReleaseAsset zip = new ReleaseAsset("jadx-1.6.0.zip", "https://example.invalid/jadx.zip", 100L, null);
		ReleaseAsset msi = new ReleaseAsset("jadx-gui-1.6.0-win64.msi", "https://example.invalid/jadx.msi", 200L, null);
		Release release = new Release("v1.6.0", "https://example.invalid/release", "Notes", List.of(zip, msi));

		assertThat(release.findWindowsMsiAsset()).isSameAs(msi);
	}

	@Test
	void testParseExpectedSha256() {
		String validHex = "a".repeat(64);
		assertThat(JadxMsiUpdater.parseExpectedSha256("sha256:" + validHex.toUpperCase(Locale.ROOT))).isEqualTo(validHex);
		assertThat(JadxMsiUpdater.parseExpectedSha256("md5:" + validHex)).isNull();
		assertThat(JadxMsiUpdater.parseExpectedSha256("sha256:short")).isNull();
		assertThat(JadxMsiUpdater.parseExpectedSha256(null)).isNull();
	}

	@Test
	void testDownloadAndVerifySha256SuccessAndMismatch() throws Exception {
		byte[] payload = "fake-msi-installer-content-for-test".getBytes(StandardCharsets.UTF_8);
		String expectedSha = sha256Hex(payload);

		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/jadx.msi", exchange -> {
			exchange.sendResponseHeaders(200, payload.length);
			try (OutputStream os = exchange.getResponseBody()) {
				os.write(payload);
			}
		});
		server.start();
		try {
			String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/jadx.msi";

			// Valid SHA-256
			ReleaseAsset validAsset = new ReleaseAsset("jadx-gui-test.msi", url, payload.length, "sha256:" + expectedSha);
			AtomicLong lastRead = new AtomicLong();
			Path downloaded = JadxMsiUpdater.downloadAndVerify(validAsset, tempDir, (read, total) -> {
				lastRead.set(read);
				return Unit.INSTANCE;
			});
			assertThat(downloaded).isRegularFile();
			assertThat(Files.readAllBytes(downloaded)).isEqualTo(payload);
			assertThat(lastRead.get()).isEqualTo(payload.length);

			// Mismatched SHA-256 must throw and clean up .part file
			ReleaseAsset badAsset = new ReleaseAsset("jadx-gui-bad.msi", url, payload.length, "sha256:" + "0".repeat(64));
			assertThatThrownBy(() -> JadxMsiUpdater.downloadAndVerify(badAsset, tempDir, (r, t) -> Unit.INSTANCE))
					.isInstanceOf(IOException.class)
					.hasMessageContaining("SHA-256 checksum mismatch");
			assertThat(tempDir.resolve("jadx-gui-bad.msi")).doesNotExist();
			assertThat(tempDir.resolve("jadx-gui-bad.msi.part")).doesNotExist();
		} finally {
			server.stop(0);
		}
	}

	private static String sha256Hex(byte[] data) throws Exception {
		byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
		StringBuilder sb = new StringBuilder(digest.length * 2);
		for (byte b : digest) {
			sb.append(String.format("%02x", b));
		}
		return sb.toString();
	}
}
