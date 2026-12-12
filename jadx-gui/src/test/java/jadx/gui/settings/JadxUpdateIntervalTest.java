package jadx.gui.settings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.cli.config.JadxConfigAdapter;
import jadx.gui.utils.NLS;

import static org.assertj.core.api.Assertions.assertThat;

class JadxUpdateIntervalTest {

	@BeforeAll
	static void initNls() {
		NLS.setLocale(NLS.defaultLocale());
	}

	@Test
	void testIsCheckDue() {
		long now = 1_700_000_000_000L;

		assertThat(JadxUpdateInterval.DISABLED.isCheckDue(0L, now)).isFalse();
		assertThat(JadxUpdateInterval.DISABLED.isCheckDue(now - TimeUnit.DAYS.toMillis(365), now)).isFalse();

		assertThat(JadxUpdateInterval.DAY.isCheckDue(0L, now)).isTrue();
		assertThat(JadxUpdateInterval.DAY.isCheckDue(now - TimeUnit.HOURS.toMillis(23), now)).isFalse();
		assertThat(JadxUpdateInterval.DAY.isCheckDue(now - TimeUnit.DAYS.toMillis(1), now)).isTrue();

		assertThat(JadxUpdateInterval.WEEK.isCheckDue(now - TimeUnit.DAYS.toMillis(6), now)).isFalse();
		assertThat(JadxUpdateInterval.WEEK.isCheckDue(now - TimeUnit.DAYS.toMillis(7), now)).isTrue();

		assertThat(JadxUpdateInterval.MONTH.isCheckDue(now - TimeUnit.DAYS.toMillis(29), now)).isFalse();
		assertThat(JadxUpdateInterval.MONTH.isCheckDue(now - TimeUnit.DAYS.toMillis(30), now)).isTrue();
	}

	@Test
	void testLegacyCheckForUpdatesFalseMigratesToDisabled(@TempDir Path tempDir) throws Exception {
		Path baseConfig = tempDir.resolve("gui.json");
		Path volatileConfig = tempDir.resolve("gui-volatile.json");
		Files.writeString(baseConfig, "{\n"
				+ "  \"settingsVersion\": 23,\n"
				+ "  \"checkForUpdates\": false\n"
				+ "}\n");

		JadxConfigAdapter<JadxSettingsData> baseAdapter = JadxSettings.buildConfigAdapter();
		baseAdapter.useConfigRef(baseConfig.toString());
		JadxConfigAdapter<JadxVolatileSettingsData> volatileAdapter = JadxSettings.buildVolatileConfigAdapter();
		volatileAdapter.useConfigRef(volatileConfig.toString());

		JadxSettings settings = new JadxSettings(baseAdapter, volatileAdapter);
		JadxSettingsData loadedData = baseAdapter.load();
		assertThat(loadedData).isNotNull();
		settings.loadSettingsData(loadedData);

		assertThat(settings.getJadxUpdateInterval()).isEqualTo(JadxUpdateInterval.DISABLED);
		assertThat(settings.isCheckForUpdates()).isFalse();

		String savedBase = Files.readString(baseConfig);
		assertThat(savedBase).contains("\"jadxUpdateInterval\": \"DISABLED\"");
		assertThat(savedBase).doesNotContain("\"checkForUpdates\"");
	}

	@Test
	void testLastUpdateCheckTimeStoredInVolatileSettings(@TempDir Path tempDir) throws Exception {
		Path baseConfig = tempDir.resolve("gui.json");
		Path volatileConfig = tempDir.resolve("gui-volatile.json");

		JadxConfigAdapter<JadxSettingsData> baseAdapter = JadxSettings.buildConfigAdapter();
		baseAdapter.useConfigRef(baseConfig.toString());
		JadxConfigAdapter<JadxVolatileSettingsData> volatileAdapter = JadxSettings.buildVolatileConfigAdapter();
		volatileAdapter.useConfigRef(volatileConfig.toString());

		JadxSettings settings = new JadxSettings(baseAdapter, volatileAdapter);
		settings.loadSettingsData(new JadxSettingsData());

		long checkTime = 1_700_000_123_456L;
		long pluginCheckTime = 1_700_000_654_321L;
		settings.setLastUpdateCheckTime(checkTime);
		settings.setLastPluginUpdateCheckTime(pluginCheckTime);
		settings.syncAll();

		assertThat(Files.readString(baseConfig))
				.doesNotContain("lastUpdateCheckTime")
				.doesNotContain("lastPluginUpdateCheckTime");
		assertThat(Files.readString(volatileConfig))
				.contains("1700000123456")
				.contains("1700000654321");

		JadxSettings reloaded = new JadxSettings(baseAdapter, volatileAdapter);
		reloaded.loadSettingsData(baseAdapter.load());
		assertThat(reloaded.getLastUpdateCheckTime()).isEqualTo(checkTime);
		assertThat(reloaded.getLastPluginUpdateCheckTime()).isEqualTo(pluginCheckTime);
		assertThat(reloaded.getPluginUpdateInterval()).isEqualTo(JadxUpdateInterval.WEEK);
	}
}
