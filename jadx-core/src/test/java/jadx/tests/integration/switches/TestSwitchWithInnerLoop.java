package jadx.tests.integration.switches;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'break' in 'if' branch goes out of the inner loop, not out of the 'switch'
 */
public class TestSwitchWithInnerLoop extends IntegrationTest {

	public static class TestCls {
		private String str = "";

		public int test(int a) {
			int k = a;
			switch (a) {
				case 1:
					if (str.isEmpty()) {
						do {
							k++;
						} while (k == 2 || k == 3);
					}
					str += k;
					break;

				case 5:
					k = 50;
					break;

				case 7:
					k = 70;
					break;
			}
			return k;
		}

		public void check() {
			assertThat(test(1)).isEqualTo(4);
			assertThat(test(5)).isEqualTo(50);
			assertThat(test(6)).isEqualTo(6);
		}
	}

	@Test
	public void test() {
		getClassNode(TestCls.class);
	}

	@Test
	public void testJavaInput() {
		useJavaInput();
		allowWarnInCode(); // switch cases order
		getClassNode(TestCls.class);
	}
}
