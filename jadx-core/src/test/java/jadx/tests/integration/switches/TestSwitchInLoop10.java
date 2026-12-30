package jadx.tests.integration.switches;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Issue #2479
 */
public class TestSwitchInLoop10 extends IntegrationTest {

	@SuppressWarnings({ "UnnecessaryContinue", "ConstantValue" })
	public static class TestCls {
		private String str;
		private int pos;

		public void test(boolean strictMode) {
			while (true) {
				int ch = read();
				switch (ch) {
					case 9:
					case 10:
					case 13:
					case 32:
						pos++;
						if (!strictMode) {
							continue;
						} else {
							strictMode = false;
							continue;
						}
					default:
						if (strictMode) {
							throw new RuntimeException("Whitespace is expected.");
						} else {
							return;
						}
				}
			}
		}

		private int read() {
			return pos < str.length() ? str.charAt(pos) : -1;
		}

		private int run(String s, boolean strictMode) {
			str = s;
			pos = 0;
			test(strictMode);
			return pos;
		}

		public void check() {
			assertThat(run("  x", false)).isEqualTo(2);
			assertThat(run("\t\nx", true)).isEqualTo(2);
			assertThat(run("", false)).isEqualTo(0);
			assertThatThrownBy(() -> run("x", true)).isInstanceOf(RuntimeException.class);
		}
	}

	@Test
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("switch (ch) {")
				.containsOne("default:")
				.containsOne("throw new RuntimeException(\"Whitespace is expected.\");");
	}

	@Test
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("switch (")
				.containsOne("default:");
	}
}
