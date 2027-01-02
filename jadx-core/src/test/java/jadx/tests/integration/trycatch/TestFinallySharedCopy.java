package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Copy of 'finally' body can be also used by a path which skips the 'try' block
 */
public class TestFinallySharedCopy extends IntegrationTest {

	public static class TestCls {
		private String log = "";

		public void test(boolean run) {
			call("lock");
			try {
				if (run) {
					call("run");
				}
			} finally {
				call("unlock");
			}
		}

		public void test2(int num) {
			call("lock");
			try {
				if (num > 1 && num < 5) {
					call("run");
				}
			} finally {
				if (log.length() > 7) {
					call("unlock");
				}
			}
		}

		private void call(String str) {
			log += str + ',';
		}

		private String getLog() {
			String str = log;
			log = "";
			return str;
		}

		public void check() {
			test(true);
			assertThat(getLog()).isEqualTo("lock,run,unlock,");
			test(false);
			assertThat(getLog()).isEqualTo("lock,unlock,");

			test2(2);
			assertThat(getLog()).isEqualTo("lock,run,unlock,");
			log = "abc,";
			test2(7);
			assertThat(getLog()).isEqualTo("abc,lock,unlock,");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		getClassNode(TestCls.class);
	}
}
