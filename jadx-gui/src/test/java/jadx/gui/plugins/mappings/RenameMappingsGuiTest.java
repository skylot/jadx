package jadx.gui.plugins.mappings;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.fabricmc.mappingio.format.MappingFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RenameMappingsGuiTest {

	@TempDir
	Path tempDir;

	@Test
	void resolveMappingFormatByEnumAndDisplayName() {
		Path dummy = tempDir.resolve("mappings.txt");
		assertThat(RenameMappingsGui.resolveMappingFormat("PROGUARD_FILE", dummy, false))
				.isEqualTo(MappingFormat.PROGUARD_FILE);
		assertThat(RenameMappingsGui.resolveMappingFormat("ProGuard file", dummy, false))
				.isEqualTo(MappingFormat.PROGUARD_FILE);
		assertThat(RenameMappingsGui.resolveMappingFormat(" tiny_2_file ", dummy, false))
				.isEqualTo(MappingFormat.TINY_2_FILE);
	}

	@Test
	void resolveMappingFormatAutoDetectsWhenNullAndAllowed() throws Exception {
		Path proguardFile = tempDir.resolve("mapping.txt");
		Files.writeString(proguardFile, "a.b.C -> pkg.MyClass:\n    int a -> fieldName\n");

		assertThat(RenameMappingsGui.resolveMappingFormat(null, proguardFile, true))
				.isEqualTo(MappingFormat.PROGUARD_FILE);
	}

	@Test
	void resolveMappingFormatRejectsBlankOrUnknown() {
		Path dummy = tempDir.resolve("mappings.txt");
		assertThatThrownBy(() -> RenameMappingsGui.resolveMappingFormat(null, dummy, false))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("must not be null or blank");
		assertThatThrownBy(() -> RenameMappingsGui.resolveMappingFormat("   ", dummy, false))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("must not be null or blank");
		assertThatThrownBy(() -> RenameMappingsGui.resolveMappingFormat("not-a-format", dummy, true))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Unknown mapping format");
	}
}
