package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * A value from a copy of the 'finally' body is also used by code outside of this copy
 */
public class TestFinallySharedValue extends IntegrationTest {

	public static class TestCls {
		private static int state;
		private String log = "";
		private int field;
		private boolean fail;

		public int returnField(int num) {
			try {
				run();
				if (num > 5) {
					return num;
				}
				use(num);
				return field;
			} finally {
				if (field == 1) {
					close();
				}
			}
		}

		public int returnInCatch(int num) {
			try {
				run();
				return field;
			} catch (IllegalStateException e) {
				return num;
			} finally {
				use(field);
			}
		}

		public int returnBeforeReset(int num) {
			try {
				run();
				return state;
			} catch (IllegalStateException e) {
				return num;
			} finally {
				if (state != 0) {
					state = 0;
				}
			}
		}

		public int returnSum(int num) {
			field = 0;
			try {
				run();
				return num + 1;
			} catch (IllegalStateException e) {
				field++;
				return num + 1;
			} finally {
				use(num + 1);
			}
		}

		public int assignCallResult() {
			int result;
			try {
				run();
			} finally {
				result = next();
				use(result);
			}
			return result;
		}

		private void run() {
			log += "run ";
			if (fail) {
				throw new IllegalStateException();
			}
		}

		private int next() {
			log += "next ";
			return ++state;
		}

		private void use(int num) {
			log += "use" + num + ' ';
		}

		private void close() {
			log += "close ";
		}

		private String getLog() {
			String str = log;
			log = "";
			return str;
		}

		public void check() {
			field = 1;
			assertThat(returnField(3)).isEqualTo(1);
			assertThat(getLog()).isEqualTo("run use3 close ");
			assertThat(returnField(7)).isEqualTo(7);
			assertThat(getLog()).isEqualTo("run close ");
			field = 2;
			assertThat(returnField(3)).isEqualTo(2);
			assertThat(getLog()).isEqualTo("run use3 ");

			assertThat(returnInCatch(3)).isEqualTo(2);
			assertThat(getLog()).isEqualTo("run use2 ");
			fail = true;
			assertThat(returnInCatch(3)).isEqualTo(3);
			assertThat(getLog()).isEqualTo("run use2 ");

			state = 4;
			assertThat(returnBeforeReset(3)).isEqualTo(3);
			assertThat(state).isEqualTo(0);
			fail = false;
			state = 4;
			assertThat(returnBeforeReset(3)).isEqualTo(4);
			assertThat(state).isEqualTo(0);
			getLog();

			assertThat(returnSum(3)).isEqualTo(4);
			assertThat(getLog()).isEqualTo("run use4 ");

			assertThat(assignCallResult()).isEqualTo(1);
			assertThat(getLog()).isEqualTo("run next use1 ");
		}
	}

	public static class TestCls2 {
		private String log = "";

		public int test(int num, boolean change) {
			int result = num;
			try {
				log += "run ";
			} finally {
				if (change) {
					result = 2;
				}
				use(result);
			}
			return result;
		}

		private void use(int num) {
			log += "use" + num + ' ';
		}

		public void check() {
			assertThat(test(5, false)).isEqualTo(5);
			assertThat(test(5, true)).isEqualTo(2);
			assertThat(log).isEqualTo("run use5 run use2 ");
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

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testAssignByCondition() {
		getClassNode(TestCls2.class);
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testAssignByConditionNoDebug() {
		noDebugInfo();
		getClassNode(TestCls2.class);
	}
}
