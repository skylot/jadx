package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Nothing should be left from the removed copy of 'synchronized' in 'finally'
 */
public class TestCodeAfterTry2 extends IntegrationTest {

	public static class TestCls {
		private final Object lock = new Object();
		private String log = "";
		private String failAt = "";

		public void test() {
			try {
				call("body");
			} catch (Throwable e) {
				call("catch");
			} finally {
				synchronized (lock) {
					call("finally");
				}
			}
		}

		private void call(String name) {
			log += name + ' ';
			if (failAt.contains(name)) {
				throw new IllegalStateException();
			}
		}

		private void verify(String failAtCall, String expectedLog) {
			log = "";
			failAt = failAtCall;
			try {
				test();
			} catch (IllegalStateException e) {
				log += "fail";
			}
			assertThat(log.trim()).isEqualTo(expectedLog);
		}

		public void check() {
			verify("", "body finally");
			verify("body", "body catch finally");
			verify("body catch", "body catch finally fail");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		getClassNode(TestCls.class);
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		getClassNode(TestCls.class);
	}
}
