package jadx.tests.integration.switches;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Loop after 'switch' duplicated for every 'case', 'break' must be added once for each copy
 */
public class TestLoopInSwitch2 extends IntegrationTest {

	public static class TestCls {
		public int test(int a, int b) {
			int sum = 0;
			while (b < 4) {
				switch (a + b) {
					case 0:
						sum += 100;
						break;
					case 1:
						sum += 10;
						if (++b < 3) {
							continue;
						}
						break;
				}
				do {
					sum += a;
				} while (++b <= 4 && ++a <= 6);
			}
			return sum;
		}

		public void check() {
			assertThat(test(0, 0)).isEqualTo(110);
			assertThat(test(1, 0)).isEqualTo(20);
			assertThat(test(5, 0)).isEqualTo(26);
		}
	}

	@Test
	public void test() {
		allowWarnInCode(); // code duplicated
		assertThat(getClassNode(TestCls.class)).code();
	}

	@Test
	public void testNoDebug() {
		noDebugInfo();
		allowWarnInCode(); // code duplicated
		assertThat(getClassNode(TestCls.class)).code();
	}
}
