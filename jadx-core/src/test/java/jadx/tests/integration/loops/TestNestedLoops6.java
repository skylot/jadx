package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Issue #1625
 */
public class TestNestedLoops6 extends IntegrationTest {

	public static class TestCls {
		private int sum;

		public int[] test(int[] arr, int k) {
			for (int i = 0; i < arr.length; i++) {
				while (++k < 4) {
					sum += k;
				}
				arr[i] = k;
			}
			return arr;
		}

		public void check() {
			assertThat(test(new int[3], 0)).containsExactly(4, 5, 6);
			assertThat(sum).isEqualTo(6);
		}
	}

	@Test
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(1, "break;");
	}

	@Test
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(1, "break;");
	}
}
