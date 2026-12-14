package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestLoopIncrementOrder extends IntegrationTest {

	public static class TestCls {

		public int test(int n, int k) {
			int result = 0;
			int i = 0;
			while (i < n) {
				int a = i + 2;
				int b = k + 3;
				i++;
				result = a + b;
			}
			return result;
		}

		public void check() {
			assertThat(test(0, 10)).isZero();
			assertThat(test(1, 10)).isEqualTo(15);
			assertThat(test(3, 10)).isEqualTo(17);
		}
	}

	@Test
	public void test() {
		noDebugInfo();
		getClassNode(TestCls.class);
	}
}
