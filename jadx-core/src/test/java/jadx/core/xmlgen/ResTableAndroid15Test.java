package jadx.core.xmlgen;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import jadx.api.security.impl.JadxSecurity;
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
	void resourceStorageResolvesStagedAliasNames() {
		ResourceStorage storage = new ResourceStorage(new JadxSecurity(Collections.emptySet()));
		storage.add(new ResourceEntry(0x01040001, "android", "string", "ok", ""));
		storage.addStagedAlias(0x01ff0001, 0x01040001);

		assertThat(storage.getFinalizedResId(0x01ff0001)).isEqualTo(0x01040001);
		assertThat(storage.getFinalizedResId(0x01040001)).isEqualTo(0x01040001);
		assertThat(storage.getResourcesNames())
				.containsEntry(0x01040001, "string/ok")
				.containsEntry(0x01ff0001, "string/ok");
	}
}
