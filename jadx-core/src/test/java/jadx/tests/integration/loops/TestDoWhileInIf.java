package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Exit from the loop goes to 'return' which is not needed after this loop: such code is unreachable
 */
public class TestDoWhileInIf extends IntegrationTest {

	public static class TestCls {
		private int calls = 0;

		public int test(int a, int b) {
			if (a > 0) {
				call(a);
				do {
					call(b);
				} while (calls < a || calls < b);
				return 0;
			}
			return 1;
		}

		private void call(int i) {
			calls++;
		}

		public void check() {
			assertThat(test(0, 0)).isEqualTo(1);
			assertThat(test(3, 4)).isEqualTo(0);
			assertThat(calls).isEqualTo(4);
		}
	}

	@Test
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return 0;")
				.containsOne("return 1;");
	}

	@Test
	public void testJavaInput() {
		useJavaInput();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return 0;")
				.containsOne("return 1;");
	}
}
