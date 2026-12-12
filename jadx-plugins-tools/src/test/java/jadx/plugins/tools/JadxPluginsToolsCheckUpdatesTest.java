package jadx.plugins.tools;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.core.utils.GsonUtils;
import jadx.plugins.tools.data.JadxInstalledPlugins;
import jadx.plugins.tools.data.JadxPluginMetadata;
import jadx.plugins.tools.data.JadxPluginUpdate;
import jadx.plugins.tools.resolvers.IJadxPluginResolver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JadxPluginsToolsCheckUpdatesTest {

	@TempDir
	Path tempDir;

	@Test
	void checkUpdatesReturnsAvailableUpdatesWithoutModifyingInstalledPlugins() throws Exception {
		JadxPluginMetadata outdated = pluginMetadata("plugin-a", "Plugin A", "1.0.0", "mock:plugin-a");
		JadxPluginMetadata upToDate = pluginMetadata("plugin-b", "Plugin B", "2.0.0", "mock:plugin-b");
		JadxPluginMetadata localOnly = pluginMetadata("plugin-c", "Plugin C", "1.0.0", "local:plugin-c");
		JadxPluginMetadata failing = pluginMetadata("plugin-d", "Plugin D", "1.0.0", "fail:plugin-d");

		Path pluginsJson = writeInstalledPlugins(List.of(outdated, upToDate, localOnly, failing));
		String beforeJson = Files.readString(pluginsJson);

		IJadxPluginResolver mockResolver = new StubResolver("mock", true, Map.of(
				"mock:plugin-a", resolvedMetadata("1.1.0", "mock:plugin-a"),
				"mock:plugin-b", resolvedMetadata("2.0.0", "mock:plugin-b")));
		IJadxPluginResolver localResolver = new StubResolver("local", false, Map.of());
		IJadxPluginResolver failingResolver = new StubResolver("fail", true, Map.of()) {
			@Override
			public Optional<JadxPluginMetadata> resolve(String locationId) {
				throw new RuntimeException("simulated network error");
			}
		};

		JadxPluginsTools tools = new JadxPluginsTools(
				pluginsJson, tempDir.resolve("installed"), tempDir.resolve("dropins"), List::of) {
			@Override
			protected IJadxPluginResolver getResolver(String locationId) {
				if (locationId.startsWith("mock:")) {
					return mockResolver;
				}
				if (locationId.startsWith("local:")) {
					return localResolver;
				}
				return failingResolver;
			}
		};

		List<JadxPluginUpdate> updates = tools.checkUpdates();
		assertThat(updates).hasSize(1);
		JadxPluginUpdate update = updates.get(0);
		assertThat(update.getPluginId()).isEqualTo("plugin-a");
		assertThat(update.getOldVersion()).isEqualTo("1.0.0");
		assertThat(update.getNewVersion()).isEqualTo("1.1.0");
		assertThat(update.getNew().getName()).isEqualTo("Plugin A");

		// plugins.json must remain untouched (check only, no install)
		assertThat(Files.readString(pluginsJson)).isEqualTo(beforeJson);
	}

	@Test
	void checkUpdateByPluginId() throws Exception {
		JadxPluginMetadata outdated = pluginMetadata("plugin-a", "Plugin A", "1.0.0", "mock:plugin-a");
		JadxPluginMetadata upToDate = pluginMetadata("plugin-b", "Plugin B", "2.0.0", "mock:plugin-b");
		Path pluginsJson = writeInstalledPlugins(List.of(outdated, upToDate));

		IJadxPluginResolver mockResolver = new StubResolver("mock", true, Map.of(
				"mock:plugin-a", resolvedMetadata("1.2.0", "mock:plugin-a"),
				"mock:plugin-b", resolvedMetadata("2.0.0", "mock:plugin-b")));

		JadxPluginsTools tools = new JadxPluginsTools(
				pluginsJson, tempDir.resolve("installed"), tempDir.resolve("dropins"), List::of) {
			@Override
			protected IJadxPluginResolver getResolver(String locationId) {
				return mockResolver;
			}
		};

		Optional<JadxPluginUpdate> updateA = tools.checkUpdate("plugin-a");
		assertThat(updateA).isPresent();
		assertThat(updateA.get().getOldVersion()).isEqualTo("1.0.0");
		assertThat(updateA.get().getNewVersion()).isEqualTo("1.2.0");

		assertThat(tools.checkUpdate("plugin-b")).isEmpty();

		assertThatThrownBy(() -> tools.checkUpdate("missing-plugin"))
				.isInstanceOf(RuntimeException.class)
				.hasMessageContaining("Plugin not found: missing-plugin");
	}

	private Path writeInstalledPlugins(List<JadxPluginMetadata> installed) throws Exception {
		JadxInstalledPlugins data = new JadxInstalledPlugins();
		data.setInstalled(installed);
		Path pluginsJson = tempDir.resolve("plugins.json");
		Files.writeString(pluginsJson, GsonUtils.buildGson().toJson(data));
		return pluginsJson;
	}

	private static JadxPluginMetadata pluginMetadata(String id, String name, String version, String locationId) {
		JadxPluginMetadata metadata = new JadxPluginMetadata();
		metadata.setPluginId(id);
		metadata.setName(name);
		metadata.setVersion(version);
		metadata.setLocationId(locationId);
		return metadata;
	}

	private static JadxPluginMetadata resolvedMetadata(String version, String locationId) {
		JadxPluginMetadata metadata = new JadxPluginMetadata();
		metadata.setVersion(version);
		metadata.setLocationId(locationId);
		metadata.setPath("https://example.invalid/plugin-" + version + ".jar");
		return metadata;
	}

	private static class StubResolver implements IJadxPluginResolver {
		private final String id;
		private final boolean updateSupported;
		private final Map<String, JadxPluginMetadata> responses;

		StubResolver(String id, boolean updateSupported, Map<String, JadxPluginMetadata> responses) {
			this.id = id;
			this.updateSupported = updateSupported;
			this.responses = responses;
		}

		@Override
		public String id() {
			return id;
		}

		@Override
		public boolean isUpdateSupported() {
			return updateSupported;
		}

		@Override
		public Optional<JadxPluginMetadata> resolve(String locationId) {
			return Optional.ofNullable(responses.get(locationId));
		}

		@Override
		public List<JadxPluginMetadata> resolveVersions(String locationId, int page, int perPage) {
			return List.of();
		}

		@Override
		public boolean hasVersion(String locationId) {
			return false;
		}
	}
}
