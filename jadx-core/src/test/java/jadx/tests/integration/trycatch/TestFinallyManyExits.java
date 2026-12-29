package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Compiler adds a copy of the 'finally' body to every way out of the 'try' block
 */
public class TestFinallyManyExits extends IntegrationTest {

	public static class TestCls {
		private static int calls = 0;
		private String log = "";

		public boolean joinedConditions(String str) {
			lock();
			try {
				if (str.length() == 3) {
					return true;
				}
				if (str.isEmpty() || str.startsWith("x")) {
					return true;
				}
				return false;
			} finally {
				unlock();
			}
		}

		public int returnsAndCatch(int num) {
			lock();
			try {
				if (num > 1) {
					run();
					return num;
				}
				next(num);
			} catch (IllegalStateException e) {
				handle();
				return -1;
			} finally {
				unlock();
			}
			end();
			return num;
		}

		public int returnInCatch(String str) {
			lock();
			try {
				run();
				next(str.length());
			} catch (IllegalStateException e) {
				if (str.isEmpty()) {
					return -1;
				}
				handle();
			} finally {
				unlock();
			}
			end();
			return str.length();
		}

		public void severalCalls() {
			try {
				run();
			} finally {
				addCall();
				unlock();
			}
		}

		private static void addCall() {
			calls++;
		}

		private int next(int num) {
			if (num == 0 || num == 4) {
				throw new IllegalStateException();
			}
			log += "next ";
			return num + 1;
		}

		private void lock() {
			log += "lock ";
		}

		private void unlock() {
			log += "unlock ";
		}

		private void run() {
			log += "run ";
		}

		private void handle() {
			log += "catch ";
		}

		private void end() {
			log += "end ";
		}

		private String getLog() {
			String str = log;
			log = "";
			return str;
		}

		public void check() {
			assertThat(joinedConditions("abc")).isTrue();
			assertThat(getLog()).isEqualTo("lock unlock ");
			assertThat(joinedConditions("")).isTrue();
			assertThat(getLog()).isEqualTo("lock unlock ");
			assertThat(joinedConditions("x")).isTrue();
			assertThat(getLog()).isEqualTo("lock unlock ");
			assertThat(joinedConditions("a")).isFalse();
			assertThat(getLog()).isEqualTo("lock unlock ");

			assertThat(returnsAndCatch(2)).isEqualTo(2);
			assertThat(getLog()).isEqualTo("lock run unlock ");
			assertThat(returnsAndCatch(1)).isEqualTo(1);
			assertThat(getLog()).isEqualTo("lock next unlock end ");
			assertThat(returnsAndCatch(0)).isEqualTo(-1);
			assertThat(getLog()).isEqualTo("lock catch unlock ");

			assertThat(returnInCatch("a")).isEqualTo(1);
			assertThat(getLog()).isEqualTo("lock run next unlock end ");
			assertThat(returnInCatch("abcd")).isEqualTo(4);
			assertThat(getLog()).isEqualTo("lock run catch unlock end ");
			assertThat(returnInCatch("")).isEqualTo(-1);
			assertThat(getLog()).isEqualTo("lock run unlock ");

			severalCalls();
			assertThat(getLog()).isEqualTo("run unlock ");
			assertThat(calls).isEqualTo(1);
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		allowWarnInCode(); // dx: return instruction shared with 'catch' reported as a loop
		getClassNode(TestCls.class);
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		allowWarnInCode();
		getClassNode(TestCls.class);
	}
}
