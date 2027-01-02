package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'finally' block must not be used as a code after 'switch' with 'return'
 */
public class TestFinallyAfterSwitch extends IntegrationTest {

	public static class TestCls {
		private static String log = "";

		public int test(int x) {
			while (hasNext()) {
				try {
					call("start");
					switch (x) {
						case 0:
							call("zero");
							break;
						case 1:
							return 7;
						default:
							call("default");
					}
				} finally {
					close();
				}
			}
			return 2;
		}

		private boolean hasNext() {
			return log.length() < 30;
		}

		private static void close() {
			log += "close ";
		}

		private void call(String name) {
			log += name + ' ';
			if (log.contains("default")) {
				throw new IllegalStateException();
			}
		}

		public void check() {
			log = "";
			assertThat(test(0)).isEqualTo(2);
			assertThat(log).isEqualTo("start zero close start zero close ");
			log = "";
			assertThat(test(1)).isEqualTo(7);
			assertThat(log).isEqualTo("start close ");
			log = "";
			try {
				test(2);
				throw new AssertionError("exception expected");
			} catch (IllegalStateException e) {
				assertThat(log).isEqualTo("start default close ");
			}
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class)).code();
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
