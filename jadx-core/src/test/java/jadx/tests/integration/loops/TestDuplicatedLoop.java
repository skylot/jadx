package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * All copies of the loop should have the same type
 */
public class TestDuplicatedLoop extends IntegrationTest {

	public static class TestCls {
		public int test(int a, int[] arr) {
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
			for (int i = 0; i < 4; i++) {
				r += i * a;
			}
			for (int v : arr) {
				r += v;
			}
			return r;
		}

		public void check() {
			int[] arr = { 100, 200 };
			assertThat(test(1, arr)).isEqualTo(2);
			assertThat(test(0, arr)).isEqualTo(4);
			assertThat(test(6, arr)).isEqualTo(347);
			assertThat(test(-6, arr)).isEqualTo(286);
		}
	}

	@Test
	public void test() {
		allowWarnInCode(); // code duplicated
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(2, "i = 0; i < 4; i++) {");
	}
}
