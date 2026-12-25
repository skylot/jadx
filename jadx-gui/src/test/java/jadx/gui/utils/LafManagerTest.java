package jadx.gui.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LafManagerTest {

	@Test
	void defaultThemeMatchesMode() {
		assertThat(LafManager.getDefaultThemeName(false)).isEqualTo(LafManager.INITIAL_THEME_NAME);
		assertThat(LafManager.getDefaultThemeName(true)).isEqualTo(LafManager.INITIAL_DARK_THEME_NAME);
	}

	@Test
	void parseWindowsDarkModeFromRegistryOutput() {
		String darkOutput = "HKEY_CURRENT_USER\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize\n"
				+ "    AppsUseLightTheme    REG_DWORD    0x0";
		String lightOutput = "HKEY_CURRENT_USER\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize\n"
				+ "    AppsUseLightTheme    REG_DWORD    0x1";
		assertThat(LafManager.parseWindowsDarkMode(null)).isFalse();
		assertThat(LafManager.parseWindowsDarkMode(darkOutput)).isTrue();
		assertThat(LafManager.parseWindowsDarkMode(lightOutput)).isFalse();
	}
}
