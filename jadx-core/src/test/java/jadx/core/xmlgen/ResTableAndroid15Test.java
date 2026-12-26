package jadx.core.xmlgen;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import org.junit.jupiter.api.Test;

import jadx.api.JadxArgs;
import jadx.api.security.impl.JadxSecurity;
import jadx.core.dex.nodes.RootNode;
import jadx.core.xmlgen.entry.EntryConfig;
import jadx.core.xmlgen.entry.ResourceEntry;

import static org.assertj.core.api.Assertions.assertThat;

// issue #2270
class ResTableAndroid15Test {

	@Test
	void entryConfigFormatsLocaleNumberingSystem() {
		EntryConfig config = new EntryConfig(
				(short) 0, (short) 0,
				new char[] { 'e', 'n' },
				new char[] { 'U', 'S' },
				(byte) 0, (byte) 0, 0,
				(byte) 0, (byte) 0, (byte) 0, (byte) 0,
				(short) 0, (short) 0, (short) 0,
				(byte) 0, (byte) 0,
				(short) 0, (short) 0, (short) 0,
				null, null,
				(byte) 0, (byte) 0,
				new char[] { 'l', 'a', 't', 'n' },
				false, 64);

		assertThat(config.getQualifiers()).isEqualTo("-b+en+US+u+nu+latn");
	}

	@Test
	void entryConfigIgnoresEmptyNumberingSystem() {
		EntryConfig config = new EntryConfig(
				(short) 0, (short) 0,
				new char[] { 'e', 'n' },
				new char[] { 'U', 'S' },
				(byte) 0, (byte) 0, 0,
				(byte) 0, (byte) 0, (byte) 0, (byte) 0,
				(short) 0, (short) 0, (short) 0,
				(byte) 0, (byte) 0,
				(short) 0, (short) 0, (short) 0,
				null, null,
				(byte) 0, (byte) 0,
				new char[] { '\0', '\0', '\0', '\0', '\0', '\0', '\0', '\0' },
				false, 64);

		assertThat(config.getQualifiers()).isEqualTo("-en-rUS");
	}

	@Test
	void entryConfigSkipsNumberingSystemWithoutLanguageOrRegion() {
		EntryConfig config = new EntryConfig(
				(short) 0, (short) 0,
				new char[] { '\0', '\0' },
				new char[] { '\0', '\0' },
				(byte) 0, (byte) 0, 0,
				(byte) 0, (byte) 0, (byte) 0, (byte) 0,
				(short) 0, (short) 0, (short) 0,
				(byte) 0, (byte) 0,
				(short) 0, (short) 0, (short) 0,
				null, null,
				(byte) 0, (byte) 0,
				new char[] { 'l', 'a', 't', 'n' },
				false, 64);

		assertThat(config.getQualifiers()).isEmpty();
	}

	@Test
	void resourceStorageResolvesStagedAliasNames() {
		ResourceStorage storage = new ResourceStorage(new JadxSecurity(Collections.emptySet()));
		storage.add(new ResourceEntry(0x01040001, "android", "string", "ok", ""));
		storage.addStagedAlias(0x01ff0001, 0x01fe0001);
		storage.addStagedAlias(0x01fe0001, 0x01040001);

		assertThat(storage.getFinalizedResId(0x01ff0001)).isEqualTo(0x01040001);
		assertThat(storage.getFinalizedResId(0x01040001)).isEqualTo(0x01040001);
		assertThat(storage.getResourcesNames())
				.containsEntry(0x01040001, "string/ok")
				.containsEntry(0x01fe0001, "string/ok")
				.containsEntry(0x01ff0001, "string/ok");
	}

	@Test
	void binaryParserDecodesAndroid15ConfigOverlayPolicyAndStagedAlias() throws Exception {
		byte[] arsc = buildMinimalAndroid15Arsc(false, "arab");
		ResTableBinaryParser parser = new ResTableBinaryParser(new RootNode(new JadxArgs()));
		parser.decode(new ByteArrayInputStream(arsc));

		ResourceStorage storage = parser.getResStorage();
		assertThat(storage.getFinalizedResId(0x01ff0001)).isEqualTo(0x01010000);
		assertThat(storage.getResourcesNames())
				.containsEntry(0x01010000, "string/ok")
				.containsEntry(0x01ff0001, "string/ok");
		assertThat(storage.getResources()).hasSize(1);
		ResourceEntry entry = storage.getResources().iterator().next();
		assertThat(entry.getConfig()).isEqualTo("-b+en+US+u+nu+arab");
	}

	@Test
	void binaryParserRespectsLocaleScriptWasComputedAndFullNumberingSystem() throws Exception {
		byte[] arsc = buildMinimalAndroid15Arsc(true, "hanidec1");
		ResTableBinaryParser parser = new ResTableBinaryParser(new RootNode(new JadxArgs()));
		parser.decode(new ByteArrayInputStream(arsc));

		ResourceEntry entry = parser.getResStorage().getResources().iterator().next();
		assertThat(entry.getConfig()).isEqualTo("-b+en+US+u+nu+hanidec1");
	}

	private static byte[] buildMinimalAndroid15Arsc(boolean localeScriptWasComputed, String numberingSystem) {
		byte[] globalPool = buildStringPool("hello");
		byte[] typePool = buildStringPool("string");
		byte[] keyPool = buildStringPool("ok");
		byte[] typeChunk = buildTypeChunkWithNumberingSystem(localeScriptWasComputed, numberingSystem);
		byte[] overlayPolicyChunk = buildOverlayPolicyChunk(0x02, 0x01010000);
		byte[] stagedAliasChunk = buildStagedAliasChunk(0x01ff0001, 0x01010000);

		int pkgHeaderSize = 288;
		int pkgSize = pkgHeaderSize + typePool.length + keyPool.length + typeChunk.length
				+ overlayPolicyChunk.length + stagedAliasChunk.length;
		ByteBuffer pkg = ByteBuffer.allocate(pkgSize).order(ByteOrder.LITTLE_ENDIAN);
		pkg.putShort((short) ParserConstants.RES_TABLE_PACKAGE_TYPE);
		pkg.putShort((short) pkgHeaderSize);
		pkg.putInt(pkgSize);
		pkg.putInt(1); // package id
		putFixedUtf16(pkg, "android", 128);
		pkg.putInt(pkgHeaderSize); // typeStrings offset
		pkg.putInt(1); // lastPublicType
		pkg.putInt(pkgHeaderSize + typePool.length); // keyStrings offset
		pkg.putInt(1); // lastPublicKey
		pkg.putInt(0); // typeIdOffset
		pkg.put(typePool);
		pkg.put(keyPool);
		pkg.put(typeChunk);
		pkg.put(overlayPolicyChunk);
		pkg.put(stagedAliasChunk);

		int tableHeaderSize = 12;
		int totalSize = tableHeaderSize + globalPool.length + pkgSize;
		ByteBuffer table = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN);
		table.putShort((short) ParserConstants.RES_TABLE_TYPE);
		table.putShort((short) tableHeaderSize);
		table.putInt(totalSize);
		table.putInt(1); // packageCount
		table.put(globalPool);
		table.put(pkg.array());
		return table.array();
	}

	private static byte[] buildStringPool(String str) {
		byte[] utf8 = str.getBytes(StandardCharsets.UTF_8);
		int strEntryLen = 2 + utf8.length + 1;
		int paddedLen = (strEntryLen + 3) & ~3;
		int headerSize = 28;
		int stringsStart = headerSize + 4;
		int chunkSize = stringsStart + paddedLen;
		ByteBuffer buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN);
		buf.putShort((short) ParserConstants.RES_STRING_POOL_TYPE);
		buf.putShort((short) headerSize);
		buf.putInt(chunkSize);
		buf.putInt(1); // stringCount
		buf.putInt(0); // styleCount
		buf.putInt(ParserConstants.UTF8_FLAG);
		buf.putInt(stringsStart);
		buf.putInt(0); // stylesStart
		buf.putInt(0); // offset[0]
		buf.put((byte) str.length());
		buf.put((byte) utf8.length);
		buf.put(utf8);
		buf.put((byte) 0);
		return buf.array();
	}

	private static byte[] buildTypeChunkWithNumberingSystem(boolean localeScriptWasComputed, String numberingSystem) {
		int configSize = 64; // Android 14/15 ResTable_config: 52 bytes + localeScriptWasComputed (1) + localeNumberingSystem[8]
								// + padding (3)
		int headerSize = 20 + configSize; // ResTable_type header (20) + ResTable_config (64)
		int entrySize = 16; // ResTable_entry (8) + Res_value (8)
		int entriesStart = headerSize + 4; // 1 entry offset
		int chunkSize = entriesStart + entrySize;
		ByteBuffer buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN);
		buf.putShort((short) ParserConstants.RES_TABLE_TYPE_TYPE);
		buf.putShort((short) headerSize);
		buf.putInt(chunkSize);
		buf.put((byte) 1); // type id
		buf.put((byte) 0); // flags
		buf.putShort((short) 0); // reserved
		buf.putInt(1); // entryCount
		buf.putInt(entriesStart);
		// ResTable_config (64 bytes)
		buf.putInt(configSize);
		buf.putShort((short) 0); // mcc
		buf.putShort((short) 0); // mnc
		buf.put((byte) 'e').put((byte) 'n'); // language
		buf.put((byte) 'U').put((byte) 'S'); // country
		if (localeScriptWasComputed) {
			buf.position(20 + 36); // offset 36 in config = localeScript[4]
			buf.put("Latn".getBytes(StandardCharsets.US_ASCII));
		}
		buf.position(20 + 52); // offset 52 in config = localeScriptWasComputed (bool)
		buf.put((byte) (localeScriptWasComputed ? 1 : 0));
		// offset 53 in config = localeNumberingSystem[8]
		buf.put(numberingSystem.getBytes(StandardCharsets.US_ASCII));
		buf.position(headerSize);
		buf.putInt(0); // entry offset[0]
		// ResTable_entry + Res_value
		buf.putShort((short) 8); // size
		buf.putShort((short) 0); // flags
		buf.putInt(0); // key string index ("ok")
		buf.putShort((short) 8); // Res_value.size
		buf.put((byte) 0); // res0
		buf.put((byte) ParserConstants.TYPE_STRING);
		buf.putInt(0); // global string index ("hello")
		return buf.array();
	}

	private static byte[] buildOverlayPolicyChunk(int policyFlags, int refId) {
		int headerSize = 16;
		int chunkSize = headerSize + 4;
		ByteBuffer buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN);
		buf.putShort((short) ParserConstants.RES_TABLE_TYPE_OVERLAY_POLICY);
		buf.putShort((short) headerSize);
		buf.putInt(chunkSize);
		buf.putInt(policyFlags);
		buf.putInt(1); // entryCount
		buf.putInt(refId);
		return buf.array();
	}

	private static byte[] buildStagedAliasChunk(int stagedId, int finalizedId) {
		int headerSize = 12;
		int chunkSize = headerSize + 8;
		ByteBuffer buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN);
		buf.putShort((short) ParserConstants.RES_TABLE_TYPE_STAGED_ALIAS);
		buf.putShort((short) headerSize);
		buf.putInt(chunkSize);
		buf.putInt(1); // count
		buf.putInt(stagedId);
		buf.putInt(finalizedId);
		return buf.array();
	}

	private static void putFixedUtf16(ByteBuffer buf, String str, int charCount) {
		int start = buf.position();
		for (int i = 0; i < str.length() && i < charCount; i++) {
			buf.putShort((short) str.charAt(i));
		}
		buf.position(start + charCount * 2);
	}
}
