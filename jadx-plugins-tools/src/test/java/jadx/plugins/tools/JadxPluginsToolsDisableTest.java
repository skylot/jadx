package jadx.plugins.tools;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.plugins.tools.data.JadxInstalledPlugins;

import static org.assertj.core.api.Assertions.assertThat;

// issue #2277
class JadxPluginsToolsDisableTest {

	@TempDir
	Path tempDir;

	private JadxPluginsTools newTools() {
		return new JadxPluginsTools(
				tempDir.resolve("plugins.json"),
				tempDir.resolve("installed"),
				tempDir.resolve("dropins"),
				Collections::emptyList);
	}

	@Test
	void disableAndEnableBundledPluginPersists() {
		JadxPluginsTools tools = newTools();
		assertThat(tools.getDisabledPluginIds()).isEmpty();

		assertThat(tools.changeDisabledStatus("bundled-plugin", true)).isTrue();
		assertThat(tools.changeDisabledStatus("bundled-plugin", true)).isFalse();
		assertThat(tools.getDisabledPluginIds()).containsExactly("bundled-plugin");

		JadxPluginsTools reloaded = newTools();
		assertThat(reloaded.getDisabledPluginIds()).containsExactly("bundled-plugin");

		assertThat(reloaded.changeDisabledStatus("bundled-plugin", false)).isTrue();
		assertThat(reloaded.changeDisabledStatus("bundled-plugin", false)).isFalse();
		assertThat(reloaded.getDisabledPluginIds()).isEmpty();
	}

	@Test
	void nullDisabledSetIsHandledSafely() {
		JadxInstalledPlugins data = new JadxInstalledPlugins();
		data.setDisabled(null);
		assertThat(data.getDisabled()).isNotNull().isEmpty();
		data.setDisabled(Set.of("p1"));
		assertThat(data.getDisabled()).containsExactly("p1");
	}
}
