package jadx.tests.integration.switches;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 'break' from a loop inside 'case' must stay in that loop
 */
public class TestLoopInSwitch extends IntegrationTest {

	public static class TestCls {
		public int test(int a, int k) {
			int sum = 0;
			while (a < 3) {
				a++;
				switch (a) {
					case 1:
						sum += 10;
						while (++k < 4) {
							sum += k;
						}
						break;
					case 2:
						sum += 20;
						break;
					default:
						sum += 30;
						break;
				}
			}
			return sum;
		}

		public void check() {
			assertThat(test(0, 0)).isEqualTo(66);
			assertThat(test(1, 0)).isEqualTo(50);
		}
	}

	@Test
	public void test() {
		assertThat(getClassNode(TestCls.class)).code();
	}

	@Test
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
