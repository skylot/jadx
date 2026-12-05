package jadx.core.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DotGraphUtilsTest {

	@Test
	void escapeKeepsBackslash() {
		assertThat(DotGraphUtils.escape("a\\b")).isEqualTo("a\\\\b");
	}

	@Test
	void escapeKeepsEscapedQuote() {
		assertThat(DotGraphUtils.escape("\"\\\"\"")).isEqualTo("\\\"\\\\\\\"\\\"");
	}

	@Test
	void escapeRecordChars() {
		assertThat(DotGraphUtils.escape("{a|b}")).isEqualTo("\\{a\\|b\\}");
	}
}
