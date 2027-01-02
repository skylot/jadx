package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Exception handler can use any value assigned in 'try' block, not only the first and the last
 */
@SuppressWarnings("CommentedOutCode")
public class TestTryVarInHandler extends IntegrationTest {

	public static class TestCls {
		private int failAt;
		private String log;

		public String step(int num) {
			String step = "open";
			try {
				call(1);
				step = "read";
				call(2);
				step = "close";
				call(3);
			} catch (IllegalStateException e) {
				return "failed: " + step;
			}
			return "done";
		}

		public int branches(int num) {
			int res = 0;
			try {
				if (num > 5) {
					res = 1;
				} else {
					res = num;
				}
				call(1);
				res = 7;
				call(2);
				res = 9;
			} catch (IllegalStateException e) {
				return res;
			}
			return -1;
		}

		public void flag(boolean fail) {
			boolean renamed = false;
			try {
				try {
					call(1);
					renamed = true;
				} catch (IllegalStateException e) {
					throw new IllegalArgumentException("rename");
				}
				if (fail) {
					throw new IllegalArgumentException("delete");
				}
			} finally {
				if (renamed) {
					log += "undo";
				}
			}
		}

		public void state() {
			int state = 0;
			try {
				call(1);
				return;
			} catch (IllegalStateException e) {
				log += "catch,";
				state = 3;
				return;
			} finally {
				log += state;
			}
		}

		private String runState(int failAt) {
			this.failAt = failAt;
			this.log = "";
			state();
			return log;
		}

		private void call(int num) {
			if (num == failAt) {
				throw new IllegalStateException();
			}
		}

		private String runFlag(int failAt, boolean fail) {
			this.failAt = failAt;
			this.log = "";
			try {
				flag(fail);
			} catch (IllegalArgumentException e) {
				log += ',' + e.getMessage();
			}
			return log;
		}

		public void check() {
			String[] steps = { "done", "failed: open", "failed: read", "failed: close" };
			int[] small = { -1, 3, 7, -1 };
			int[] big = { -1, 1, 7, -1 };
			for (failAt = 0; failAt < 4; failAt++) {
				assertThat(step(0)).isEqualTo(steps[failAt]);
				assertThat(branches(3)).isEqualTo(small[failAt]);
				assertThat(branches(6)).isEqualTo(big[failAt]);
			}
			assertThat(runState(0)).isEqualTo("0");
			assertThat(runState(1)).isEqualTo("catch,3");
			assertThat(runFlag(0, false)).isEqualTo("undo");
			assertThat(runFlag(0, true)).isEqualTo("undo,delete");
			assertThat(runFlag(1, true)).isEqualTo(",rename");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class)).code();
	}

	@TestWithProfiles({ TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
