package jadx.plugins.tools;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.plugins.JadxPluginInfo;
import jadx.plugins.tools.data.JadxInstalledPlugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// issue #2277
class JadxPluginsToolsDisableTest {

	@TempDir
	Path tempDir;

	private JadxPluginsTools newTools(List<JadxPluginInfo> knownPlugins) {
		return new JadxPluginsTools(
				tempDir.resolve("plugins.json"),
				tempDir.resolve("installed"),
				tempDir.resolve("dropins"),
				Collections::emptyList) {
			@Override
			public List<JadxPluginInfo> getAllPluginsInfo() {
				return knownPlugins;
			}
		};
	}

	@Test
	void disableAndEnableBundledPluginPersists() {
		List<JadxPluginInfo> known = List.of(
				new JadxPluginInfo("bundled-plugin", "Bundled", "desc", "home", "id"));
		JadxPluginsTools tools = newTools(known);
		assertThat(tools.getDisabledPluginIds()).isEmpty();

		assertThat(tools.changeDisabledStatus("bundled-plugin", true)).isTrue();
		assertThat(tools.changeDisabledStatus("bundled-plugin", true)).isFalse();
		assertThat(tools.getDisabledPluginIds()).containsExactly("bundled-plugin");

		JadxPluginsTools reloaded = newTools(known);
		assertThat(reloaded.getDisabledPluginIds()).containsExactly("bundled-plugin");

		assertThat(reloaded.changeDisabledStatus("bundled-plugin", false)).isTrue();
		assertThat(reloaded.changeDisabledStatus("bundled-plugin", false)).isFalse();
		assertThat(reloaded.getDisabledPluginIds()).isEmpty();
	}

	@Test
	void disableUnknownPluginThrows() {
		JadxPluginsTools tools = newTools(Collections.emptyList());
		assertThatThrownBy(() -> tools.changeDisabledStatus("does-not-exist", true))
				.isInstanceOf(RuntimeException.class)
				.hasMessageContaining("does-not-exist");
		assertThat(tools.getDisabledPluginIds()).isEmpty();
	}

	@Test
	void enablingInstalledPluginClearsStaleDisabledEntry() throws Exception {
		Path json = tempDir.resolve("plugins.json");
		Files.writeString(json,
				"{\"version\":1,\"updated\":0,\"installed\":[{\"pluginId\":\"foo\",\"disabled\":false}],\"toDelete\":[],\"disabled\":[\"foo\"]}");
		JadxPluginsTools tools = newTools(Collections.emptyList());
		assertThat(tools.getDisabledPluginIds()).containsExactly("foo");

		assertThat(tools.changeDisabledStatus("foo", false)).isTrue();
		assertThat(tools.getDisabledPluginIds()).isEmpty();
	}

	@Test
	void legacyJsonWithoutDisabledFieldDeserializesSafely() throws Exception {
		Path json = tempDir.resolve("plugins.json");
		Files.writeString(json,
				"{\"version\":1,\"updated\":0,\"installed\":[],\"toDelete\":[]}");
		JadxPluginsTools tools = newTools(Collections.emptyList());
		assertThat(tools.getDisabledPluginIds()).isEmpty();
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
