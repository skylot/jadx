package jadx.gui.utils;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import javax.swing.UIManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatIntelliJLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.intellijthemes.FlatAllIJThemes;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;

import io.github.andrewauclair.moderndocking.ext.ui.DockingUI;

import jadx.commons.app.JadxSystemInfo;
import jadx.gui.settings.JadxSettings;

public class LafManager {
	private static final Logger LOG = LoggerFactory.getLogger(LafManager.class);

	public static final String INITIAL_THEME_NAME = JadxSystemInfo.IS_MAC ? FlatMacLightLaf.NAME : FlatLightLaf.NAME;
	public static final String INITIAL_DARK_THEME_NAME = JadxSystemInfo.IS_MAC ? FlatMacDarkLaf.NAME : FlatDarkLaf.NAME;

	private static final Map<String, String> THEMES_MAP = initThemesMap();

	public static void init(JadxSettings settings) {
		String preferredThemeClass = getThemeClass(settings);

		// choose default theme based on system light/dark mode if unset or missing
		if (preferredThemeClass == null) {
			String defaultTheme = getDefaultThemeName();
			settings.setLafTheme(defaultTheme);
			preferredThemeClass = THEMES_MAP.get(defaultTheme);
		}

		if (setupLaf(preferredThemeClass)) {
			return;
		}
		String defaultTheme = getDefaultThemeName();
		setupLaf(THEMES_MAP.get(defaultTheme));
		settings.setLafTheme(defaultTheme);
		settings.sync();
	}

	public static String getDefaultThemeName() {
		return getDefaultThemeName(isSystemDarkMode());
	}

	static String getDefaultThemeName(boolean dark) {
		return dark ? INITIAL_DARK_THEME_NAME : INITIAL_THEME_NAME;
	}

	private static boolean isSystemDarkMode() {
		try {
			if (JadxSystemInfo.IS_MAC) {
				String out = runDetectCommand("defaults", "read", "-g", "AppleInterfaceStyle");
				return out != null && out.toLowerCase(Locale.ROOT).contains("dark");
			}
			if (JadxSystemInfo.IS_WINDOWS) {
				String out = runDetectCommand(
						"reg", "query",
						"HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
						"/v", "AppsUseLightTheme");
				return parseWindowsDarkMode(out);
			}
			if (JadxSystemInfo.IS_LINUX) {
				String out = runDetectCommand("gsettings", "get", "org.gnome.desktop.interface", "color-scheme");
				if (out != null && !out.isBlank()) {
					return out.toLowerCase(Locale.ROOT).contains("dark");
				}
				String gtkTheme = runDetectCommand("gsettings", "get", "org.gnome.desktop.interface", "gtk-theme");
				return gtkTheme != null && gtkTheme.toLowerCase(Locale.ROOT).contains("dark");
			}
		} catch (Exception e) {
			LOG.debug("Failed to detect system theme mode", e);
		}
		return false;
	}

	static boolean parseWindowsDarkMode(String regOutput) {
		if (regOutput == null) {
			return false;
		}
		return regOutput.toLowerCase(Locale.ROOT).contains("0x0");
	}

	private static String runDetectCommand(String... command) {
		Process process = null;
		try {
			process = new ProcessBuilder(command).redirectErrorStream(true).start();
			if (!process.waitFor(1, TimeUnit.SECONDS)) {
				return null;
			}
			if (process.exitValue() != 0) {
				return null;
			}
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
				StringBuilder sb = new StringBuilder();
				String line;
				while ((line = reader.readLine()) != null) {
					sb.append(line).append('\n');
				}
				return sb.toString().trim();
			}
		} catch (Exception e) {
			LOG.debug("Theme detection command failed: {}", String.join(" ", command), e);
			return null;
		} finally {
			if (process != null) {
				process.destroyForcibly();
			}
		}
	}

	public static boolean updateLaf(JadxSettings settings) {
		return setupLaf(getThemeClass(settings));
	}

	public static String[] getThemes() {
		return THEMES_MAP.keySet().toArray(new String[0]);
	}

	private static String getThemeClass(JadxSettings settings) {
		return THEMES_MAP.get(settings.getLafTheme());
	}

	private static boolean setupLaf(String themeClass) {

		if (themeClass != null && !themeClass.isEmpty()) {
			return applyLaf(themeClass);
		}
		return false;
	}

	private static Map<String, String> initThemesMap() {
		Map<String, String> map = new LinkedHashMap<>();

		// default flatlaf themes
		map.put(FlatLightLaf.NAME, FlatLightLaf.class.getName());
		map.put(FlatDarkLaf.NAME, FlatDarkLaf.class.getName());
		map.put(FlatMacLightLaf.NAME, FlatMacLightLaf.class.getName());
		map.put(FlatMacDarkLaf.NAME, FlatMacDarkLaf.class.getName());
		map.put(FlatIntelliJLaf.NAME, FlatIntelliJLaf.class.getName());
		map.put(FlatDarculaLaf.NAME, FlatDarculaLaf.class.getName());

		// themes from flatlaf-intellij-themes
		for (FlatAllIJThemes.FlatIJLookAndFeelInfo themeInfo : FlatAllIJThemes.INFOS) {
			map.put(themeInfo.getName(), themeInfo.getClassName());
		}
		return map;
	}

	private static boolean applyLaf(String theme) {
		try {
			UIManager.setLookAndFeel(theme);
			DockingUI.initialize();
			return true;
		} catch (Exception e) {
			LOG.error("Failed to set laf to {}", theme, e);
			return false;
		}
	}
}
