package jadx.tests.integration.switches;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code after 'try/catch' placed in a 'case' must be executed also if there was no exception
 */
public class TestSwitchBreakInTry extends IntegrationTest {

	public static class TestCls {
		private String log = "";
		private boolean fail;

		public boolean returnBeforeFinally(int num) {
			try {
				switch (num) {
					case 1:
						return false;
					case 2:
						run("two");
						break;
					default:
						run("other");
						break;
				}
			} finally {
				try {
					close();
				} catch (IllegalStateException e) {
					// ignore
				}
			}
			run("end");
			return true;
		}

		public int returnInLoop(int num) {
			int count = 0;
			for (int i = 0; i < 3; i++) {
				switch (num) {
					case 1:
						try {
							close();
						} catch (IllegalStateException e) {
							log += "catch ";
						}
						return count;
					case 2:
						run("two");
						break;
					default:
						try {
							close();
						} catch (IllegalStateException e) {
							log += "catch ";
						}
						continue;
				}
				count++;
			}
			return count;
		}

		public void throwAfterTry(int num) {
			for (int i = 0; i < 2; i++) {
				switch (num) {
					case 1:
						try {
							close();
						} catch (IllegalStateException e) {
							log += "catch ";
						}
						throw new IllegalArgumentException();
					case 2:
						run("two");
						break;
					default:
						run("other");
						break;
				}
				run("next");
			}
		}

		private void run(String name) {
			log += name + ' ';
		}

		private void close() {
			log += "close ";
			if (fail) {
				throw new IllegalStateException();
			}
		}

		private void checkLog(String expected) {
			String str = log;
			log = "";
			assertThat(str).isEqualTo(expected);
		}

		public void check() {
			assertThat(returnBeforeFinally(1)).isFalse();
			checkLog("close ");
			assertThat(returnBeforeFinally(2)).isTrue();
			checkLog("two close end ");
			assertThat(returnBeforeFinally(3)).isTrue();
			checkLog("other close end ");
			assertThat(returnInLoop(1)).isEqualTo(0);
			checkLog("close ");
			assertThat(returnInLoop(2)).isEqualTo(3);
			checkLog("two two two ");
			assertThat(returnInLoop(3)).isEqualTo(0);
			checkLog("close close close ");
			try {
				throwAfterTry(1);
				run("not thrown");
			} catch (IllegalArgumentException e) {
				run("thrown");
			}
			checkLog("close thrown ");
			throwAfterTry(2);
			checkLog("two next two next ");

			fail = true;
			assertThat(returnBeforeFinally(1)).isFalse();
			checkLog("close ");
			assertThat(returnInLoop(1)).isEqualTo(0);
			checkLog("close catch ");
			assertThat(returnInLoop(3)).isEqualTo(0);
			checkLog("close catch close catch close catch ");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		getClassNode(TestCls.class);
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		getClassNode(TestCls.class);
	}
}
