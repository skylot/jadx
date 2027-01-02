package jadx.zip.parser;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.zip.IZipEntry;
import jadx.zip.ZipContent;
import jadx.zip.ZipReaderFlags;
import jadx.zip.ZipReaderOptions;
import jadx.zip.security.JadxZipSecurity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JadxZipParserTest {
	@TempDir
	Path tempDir;

	@Test
	void fixEntryFromCDPreservesLocalHeaderOffset() throws IOException {
		File zipFile = tempDir.resolve("streamed.zip").toFile();
		byte[] expectedContent = "hello from jadx-zip".getBytes(StandardCharsets.UTF_8);
		try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile))) {
			zos.putNextEntry(new ZipEntry("test.txt"));
			zos.write(expectedContent);
			zos.closeEntry();
		}

		ZipReaderOptions options = new ZipReaderOptions(new JadxZipSecurity(), EnumSet.of(ZipReaderFlags.DONT_USE_FALLBACK));
		try (ZipContent content = new JadxZipParser(zipFile, options).open()) {
			assertThat(content.getEntries()).hasSize(1);
			IZipEntry entry = content.getEntries().get(0);
			assertThat(entry).isInstanceOf(JadxZipEntry.class);
			assertThat(((JadxZipEntry) entry).getEntryStart()).isEqualTo(0);
			assertThat(entry.getBytes()).isEqualTo(expectedContent);
		}
	}

	@Test
	void detectsEncryptedEntryAfterFixEntryFromCD() throws IOException {
		File zipFile = writeMinimalDeflateZipWithZeroLfhSizes(
				tempDir.resolve("encrypted.zip"),
				"secret.txt",
				0x0009,
				20);

		ZipReaderOptions options = new ZipReaderOptions(new JadxZipSecurity(), EnumSet.of(ZipReaderFlags.DONT_USE_FALLBACK));
		try (ZipContent content = new JadxZipParser(zipFile, options).open()) {
			assertThat(content.getEntries()).hasSize(1);
			IZipEntry entry = content.getEntries().get(0);
			assertThat(((JadxZipEntry) entry).getEntryStart()).isEqualTo(0);
			assertThatThrownBy(entry::getBytes)
					.isInstanceOf(RuntimeException.class)
					.hasMessageContaining("Entry is encrypted");
		}
	}

	@Test
	void doesNotTreatUnencryptedEntryWithOddCdVersionAsEncrypted() throws IOException {
		File zipFile = writeMinimalDeflateZipWithZeroLfhSizes(
				tempDir.resolve("unencrypted-odd-version.zip"),
				"plain.txt",
				0x0008,
				45);

		ZipReaderOptions options = new ZipReaderOptions(new JadxZipSecurity(), EnumSet.of(ZipReaderFlags.DONT_USE_FALLBACK));
		try (ZipContent content = new JadxZipParser(zipFile, options).open()) {
			assertThat(content.getEntries()).hasSize(1);
			IZipEntry entry = content.getEntries().get(0);
			assertThat(((JadxZipEntry) entry).getEntryStart()).isEqualTo(0);
			assertThatThrownBy(entry::getBytes)
					.isInstanceOf(RuntimeException.class)
					.hasMessageContaining("Failed to decompress zip entry")
					.hasMessageNotContaining("Entry is encrypted");
		}
	}

	private static File writeMinimalDeflateZipWithZeroLfhSizes(
			Path target, String entryName, int lfhFlags, int cdVersionNeeded) throws IOException {
		byte[] nameBytes = entryName.getBytes(StandardCharsets.UTF_8);
		byte[] corruptDeflate = new byte[] { (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF };
		int lfhSize = 30 + nameBytes.length;
		int cdOffset = lfhSize + corruptDeflate.length;
		int cdSize = 46 + nameBytes.length;
		int eocdSize = 22;

		ByteBuffer buf = ByteBuffer.allocate(cdOffset + cdSize + eocdSize).order(ByteOrder.LITTLE_ENDIAN);

		// Local File Header (offset 0) with zeroed sizes to trigger fixEntryFromCD
		buf.putInt(0x04034b50);
		buf.putShort((short) 20);
		buf.putShort((short) lfhFlags);
		buf.putShort((short) 8);
		buf.putInt(0);
		buf.putInt(0);
		buf.putInt(0);
		buf.putInt(0);
		buf.putShort((short) nameBytes.length);
		buf.putShort((short) 0);
		buf.put(nameBytes);

		// Payload
		buf.put(corruptDeflate);

		// Central Directory Entry
		buf.putInt(0x02014b50);
		buf.putShort((short) 20);
		buf.putShort((short) cdVersionNeeded);
		buf.putShort((short) lfhFlags);
		buf.putShort((short) 8);
		buf.putInt(0);
		buf.putInt(0);
		buf.putInt(corruptDeflate.length);
		buf.putInt(16);
		buf.putShort((short) nameBytes.length);
		buf.putShort((short) 0);
		buf.putShort((short) 0);
		buf.putShort((short) 0);
		buf.putShort((short) 0);
		buf.putInt(0);
		buf.putInt(0);
		buf.put(nameBytes);

		// End of Central Directory
		buf.putInt(0x06054b50);
		buf.putShort((short) 0);
		buf.putShort((short) 0);
		buf.putShort((short) 1);
		buf.putShort((short) 1);
		buf.putInt(cdSize);
		buf.putInt(cdOffset);
		buf.putShort((short) 0);

		Files.write(target, buf.array());
		return target.toFile();
	}
}
