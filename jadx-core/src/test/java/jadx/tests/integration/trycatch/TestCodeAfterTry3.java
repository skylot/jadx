package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code after 'try' in a 'switch' case with 'break' or 'continue' in 'catch'
 */
public class TestCodeAfterTry3 extends IntegrationTest {

	public static class TestCls {
		private String log = "";
		private String failAt = "";

		public void breakInCatch(int num) {
			switch (num) {
				case 1:
					try {
						call("body");
					} catch (IllegalStateException e) {
						call("catch");
						break;
					}
					call("after");
					break;
				default:
					call("other");
					break;
			}
			call("end");
		}

		public void breakInCatchInLoop(int num) {
			for (int i = 0; i < 2; i++) {
				switch (num) {
					case 1:
						try {
							call("body");
						} catch (IllegalStateException e) {
							break;
						}
						call("after");
						break;
					default:
						call("other");
						break;
				}
				call("next");
			}
		}

		public void continueInCatch(int num) {
			for (int i = 0; i < 2; i++) {
				switch (num) {
					case 1:
						try {
							call("body");
						} catch (IllegalStateException e) {
							call("catch");
							continue;
						}
						call("after");
						break;
					default:
						call("other");
						break;
				}
				call("next");
			}
		}

		private void call(String name) {
			log += name + ' ';
			if (failAt.equals(name)) {
				throw new IllegalStateException(name);
			}
		}

		private String run(Runnable method, String failure) {
			log = "";
			failAt = failure;
			try {
				method.run();
			} catch (IllegalStateException e) {
				log += "thrown";
			}
			return log;
		}

		public void check() {
			assertThat(run(() -> breakInCatch(1), "")).isEqualTo("body after end ");
			assertThat(run(() -> breakInCatch(1), "body")).isEqualTo("body catch end ");
			assertThat(run(() -> breakInCatch(1), "after")).isEqualTo("body after thrown");
			assertThat(run(() -> breakInCatch(2), "")).isEqualTo("other end ");

			assertThat(run(() -> breakInCatchInLoop(1), "")).isEqualTo("body after next body after next ");
			assertThat(run(() -> breakInCatchInLoop(1), "body")).isEqualTo("body next body next ");
			assertThat(run(() -> breakInCatchInLoop(1), "after")).isEqualTo("body after thrown");

			assertThat(run(() -> continueInCatch(1), "")).isEqualTo("body after next body after next ");
			assertThat(run(() -> continueInCatch(1), "body")).isEqualTo("body catch body catch ");
			assertThat(run(() -> continueInCatch(1), "after")).isEqualTo("body after thrown");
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
