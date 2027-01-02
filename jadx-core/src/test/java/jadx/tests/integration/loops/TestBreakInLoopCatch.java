package jadx.tests.integration.loops;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'break' at the end of 'catch' block, code after the loop starts with other 'try'
 */
public class TestBreakInLoopCatch extends IntegrationTest {

	public static class TestCls {
		private final StringBuilder log = new StringBuilder();

		public String test(int n) {
			while (next(9)) {
				try {
					fail(n);
				} catch (IllegalStateException e) {
					next(3);
					break;
				}
				if (next(5)) {
					break;
				}
				next(6);
			}
			try {
				fail(n);
				next(11);
			} catch (IllegalStateException e) {
				next(12);
			}
			return log.toString();
		}

		private boolean next(int i) {
			log.append(i).append(' ');
			return i == 9 && log.length() < 20;
		}

		private void fail(int n) {
			if (log.length() > n) {
				throw new IllegalStateException();
			}
		}

		public void check() {
			assertThat(new TestCls().test(5)).isEqualTo("9 5 6 9 3 12 ");
			assertThat(new TestCls().test(0)).isEqualTo("9 3 12 ");
			assertThat(new TestCls().test(99)).isEqualTo("9 5 6 9 5 6 9 5 6 9 11 ");
		}
	}

	@TestWithProfiles({ TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(2, "break;");
	}
}
