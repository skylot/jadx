package jadx.gui;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.JadxArgs;
import jadx.cli.config.JadxConfigAdapter;
import jadx.gui.settings.JadxProject;
import jadx.gui.settings.JadxSettings;
import jadx.gui.settings.JadxSettingsData;
import jadx.gui.settings.JadxVolatileSettingsData;
import jadx.gui.utils.NLS;

import static org.assertj.core.api.Assertions.assertThat;

class JadxWrapperMappingsPathTest {

	@BeforeAll
	static void init() {
		NLS.setLocale(NLS.defaultLocale());
	}

	@Test
	void testCliMappingsPathAppliedOnceAndAllowsSubsequentChanges(@TempDir Path tempDir) {
		JadxSettings settings = createSettings(tempDir);
		JadxProject project = new JadxProject(null);

		Path existingProjectMappings = tempDir.resolve("project.tiny");
		Path cliMappings = tempDir.resolve("cli.tiny");
		Path reopenedMappings = tempDir.resolve("other.tiny");

		project.setMappingsPath(existingProjectMappings);
		settings.setUserRenamesMappingsPath(cliMappings);

		// First load: CLI --mappings-path takes priority and updates project
		JadxWrapper.applyCliArgsToProject(project, settings);
		JadxArgs firstArgs = settings.toJadxArgs();
		project.fillJadxArgs(firstArgs);

		assertThat(project.getMappingsPath()).isEqualTo(cliMappings);
		assertThat(settings.getUserRenamesMappingsPath()).isNull();
		assertThat(firstArgs.getUserRenamesMappingsPath()).isEqualTo(cliMappings);

		// Subsequent load after user opens another mappings file: project path is used
		project.setMappingsPath(reopenedMappings);
		JadxWrapper.applyCliArgsToProject(project, settings);
		JadxArgs secondArgs = settings.toJadxArgs();
		project.fillJadxArgs(secondArgs);

		assertThat(secondArgs.getUserRenamesMappingsPath()).isEqualTo(reopenedMappings);

		// Subsequent load after user closes mappings: null is preserved
		project.setMappingsPath(null);
		JadxWrapper.applyCliArgsToProject(project, settings);
		JadxArgs thirdArgs = settings.toJadxArgs();
		project.fillJadxArgs(thirdArgs);

		assertThat(thirdArgs.getUserRenamesMappingsPath()).isNull();
	}

	@Test
	void testCliMappingsPathNotPersistedToSettingsConfig(@TempDir Path tempDir) throws Exception {
		Path baseConfig = tempDir.resolve("gui.json");
		Path volatileConfig = tempDir.resolve("gui-volatile.json");
		JadxSettings settings = createSettings(baseConfig, volatileConfig);

		Path cliMappings = tempDir.resolve("cli.tiny");
		settings.setUserRenamesMappingsPath(cliMappings);
		settings.sync();

		assertThat(baseConfig).isRegularFile();
		assertThat(Files.readString(baseConfig)).doesNotContain("userRenamesMappingsPath");
	}

	private static JadxSettings createSettings(Path tempDir) {
		return createSettings(tempDir.resolve("gui.json"), tempDir.resolve("gui-volatile.json"));
	}

	private static JadxSettings createSettings(Path baseConfig, Path volatileConfig) {
		JadxConfigAdapter<JadxSettingsData> baseAdapter = JadxSettings.buildConfigAdapter();
		baseAdapter.useConfigRef(baseConfig.toString());
		JadxConfigAdapter<JadxVolatileSettingsData> volatileAdapter = JadxSettings.buildVolatileConfigAdapter();
		volatileAdapter.useConfigRef(volatileConfig.toString());
		JadxSettings settings = new JadxSettings(baseAdapter, volatileAdapter);
		settings.loadSettingsData(new JadxSettingsData());
		return settings;
	}
}
