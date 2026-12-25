package jadx.core.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class DotGraphUtilsTest {

	@Test
	public void testEscapeBackslash() {
		assertEquals("\\\\", DotGraphUtils.escape("\\"));
	}

	@Test
	public void testEscapeDoubleQuote() {
		assertEquals("\\\"", DotGraphUtils.escape("\""));
	}

	@Test
	public void testEscapeBackslashBeforeQuote() {
		assertEquals("\\\\\\\"", DotGraphUtils.escape("\\\""));
	}

	@Test
	public void testEscapeSpecialChars() {
		assertEquals("\\<tag\\>", DotGraphUtils.escape("<tag>"));
		assertEquals("\\{block\\}", DotGraphUtils.escape("{block}"));
		assertEquals("a\\|b", DotGraphUtils.escape("a|b"));
	}

	@Test
	public void testPlainTextUnchanged() {
		assertEquals("hello", DotGraphUtils.escape("hello"));
	}
}
