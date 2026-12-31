package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Exception handler is not used if nothing in 'try' block can throw an exception
 */
public class TestTryWithoutThrow extends IntegrationTest {

	public static class TestCls {
		private String log = "";

		public int test(int num) {
			call("lock");
			int res = 1;
			try {
				if (num > 1) {
					res = num;
				}
			} catch (NullPointerException e) {
				call("catch");
			} finally {
				call("unlock");
			}
			return res;
		}

		public int test2(int num) {
			int res = 1;
			try {
				if (num > 1) {
					res = 7;
				}
			} finally {
				try {
					call("close");
				} catch (IllegalStateException e) {
					call("ignore");
				}
			}
			return res;
		}

		private void call(String str) {
			log += str + ',';
			if (str.equals("close")) {
				throw new IllegalStateException();
			}
		}

		public void check() {
			assertThat(test(1)).isEqualTo(1);
			assertThat(test(3)).isEqualTo(3);
			assertThat(test2(1)).isEqualTo(1);
			assertThat(test2(3)).isEqualTo(7);
			assertThat(log).isEqualTo("lock,unlock,lock,unlock,close,ignore,close,ignore,");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.doesNotContain("\"catch\"");
	}
}
