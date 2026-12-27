package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Exit from the inner loop goes to the next iteration of the outer loop
 */
public class TestBreakInNestedLoop extends IntegrationTest {

	@SuppressWarnings("checkstyle:FinalClass")
	public static class TestCls {
		private String str = "";

		public String test(int limit) {
			int i = 0;
			while (i < limit) {
				do {
					i++;
					str += i;
				} while (i == 2 || i == 5);
			}
			return str;
		}

		public String test2(int limit) {
			for (int i = 0; i < limit; i++) {
				int k = i;
				do {
					k++;
					str += k;
				} while (k == 2 || k == 5);
			}
			return str;
		}

		public void check() {
			assertThat(test(7)).isEqualTo("1234567");
			str = "";
			assertThat(test2(3)).isEqualTo("1233");
		}
	}

	@Test
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(2, "break;");
	}

	@Test
	public void testNoDebug() {
		noDebugInfo();
		getClassNode(TestCls.class);
	}
}
