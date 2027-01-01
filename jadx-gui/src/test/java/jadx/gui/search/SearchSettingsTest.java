package jadx.gui.search;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SearchSettingsTest {

	@Test
	void testIgnoreCaseInUnicodeRegex() {
		SearchSettings settings = new SearchSettings("^café$");
		settings.setUseRegex(true);
		settings.setSearchPkgStr("");
		settings.setResFilterStr("");

		assertThat(settings.prepare(null)).isNull();
		assertThat(settings.isMatch("CAFÉ")).isFalse();

		settings.setIgnoreCase(true);
		assertThat(settings.prepare(null)).isNull();
		assertThat(settings.isMatch("CAFÉ")).isTrue();
		assertThat(settings.isMatch("CAFE")).isFalse();
	}
}
