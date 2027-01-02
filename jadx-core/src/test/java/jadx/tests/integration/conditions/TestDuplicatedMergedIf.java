package jadx.tests.integration.conditions;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Condition merged from several 'if' instructions should be same in all copies of the code
 */
public class TestDuplicatedMergedIf extends IntegrationTest {

	public static class TestCls {
		public int test(int a, boolean b, boolean c) {
			int r;
			shared: {
				if (a > 0) {
					r = 1;
					if (a > 5) {
						r += 10;
						break shared;
					}
				} else {
					r = 2;
					if (a < -5) {
						r += 20;
						break shared;
					}
				}
				return r * 2;
			}
			if (b && c) {
				r += 100;
			}
			return r + 5;
		}

		public void check() {
			assertThat(test(1, true, true)).isEqualTo(2);
			assertThat(test(0, true, true)).isEqualTo(4);
			assertThat(test(6, true, true)).isEqualTo(116);
			assertThat(test(6, true, false)).isEqualTo(16);
			assertThat(test(-6, true, true)).isEqualTo(127);
			assertThat(test(-6, true, false)).isEqualTo(27);
			assertThat(test(-6, false, true)).isEqualTo(27);
		}
	}

	@Test
	public void test() {
		allowWarnInCode(); // code duplicated
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(2, "if (b && c) {");
	}
}
