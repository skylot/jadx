package jadx.tests.integration.trycatch;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code after 'finally' placed in the same block with the duplicated 'finally' body: check execution
 * order.
 */
public class TestTryCatchFinally21 extends SmaliTest {

	public static class TestCls {
		private String log = "";
		private int state;
		private int count;

		public void sameCodeAfter() {
			try {
				body();
			} finally {
				fin();
				fin();
			}
			fin();
			after();
		}

		public void conditionInFinally() {
			try {
				body();
			} catch (NullPointerException e) {
				npe();
			} finally {
				if (state == 0) {
					fin1();
				}
				fin2();
			}
			if (state == 0) {
				fin1();
			}
			fin2();
			after();
		}

		public void tryInCondition() {
			if (state != 1) {
				try {
					body();
				} catch (NullPointerException e) {
					npe();
				} finally {
					fin();
				}
			} else {
				otherBranch();
				fin();
			}
			after();
		}

		public int valueFromFinally() {
			int value = state;
			try {
				body();
			} catch (NullPointerException e) {
				npe();
			} finally {
				fin();
				value = next(value);
			}
			after();
			return next(value);
		}

		public int returnCall() {
			try {
				body();
			} catch (NullPointerException e) {
				npe();
			} finally {
				fin();
			}
			after();
			return next(next(count));
		}

		public void returnInTry(int value) {
			otherBranch();
			try {
				if (value > 1) {
					body();
					return;
				}
				body();
				body();
			} catch (NullPointerException e) {
				npe();
			} finally {
				fin();
			}
			fin();
			after();
		}

		public void loopInTry() {
			try {
				try {
					for (int i = 0; i < 2; i++) {
						body();
					}
					after();
				} finally {
					after();
				}
			} catch (NullPointerException e) {
				// ignore
			} catch (IllegalStateException e) {
				return;
			} finally {
				fin();
				count++;
			}
			fin();
			count++;
			after();
			fin();
		}

		public int valueUsedAfterFinally(int value) {
			try {
				body();
			} catch (NullPointerException e) {
				// ignore
			} finally {
				fin();
				value = next(value);
			}
			after();
			otherBranch();
			return next(value);
		}

		public int returnNestedCall(int value) {
			try {
				body();
			} catch (NullPointerException e) {
				// ignore
			} finally {
				fin1();
				fin();
			}
			fin();
			value = next(value);
			return next(value);
		}

		public int callInFinallyCondition(int value) {
			try {
				body();
			} catch (NullPointerException e) {
				npe();
			} finally {
				if (next(value) == 2) {
					fin1();
				}
				count++;
			}
			after();
			return value;
		}

		private void body() {
			log += "body ";
			if (state == 2) {
				throw new NullPointerException();
			}
		}

		private void npe() {
			log += "npe ";
		}

		private void fin() {
			log += "fin ";
		}

		private void fin1() {
			log += "fin1 ";
		}

		private void fin2() {
			log += "fin2 ";
		}

		private void otherBranch() {
			log += "otherBranch ";
		}

		private void after() {
			log += "after ";
		}

		private int next(int value) {
			log += value + " ";
			return value + 1;
		}

		private void verify(Runnable run, String expected0, String expected1, String expected2) {
			String[] expected = { expected0, expected1, expected2 };
			for (int i = 0; i < 3; i++) {
				state = i;
				count = 5;
				log = "";
				run.run();
				assertThat(log).isEqualTo(expected[i]);
			}
		}

		public void check() {
			sameCodeAfter();
			assertThat(log).isEqualTo("body fin fin fin after ");

			log = "";
			returnInTry(1);
			assertThat(log).isEqualTo("otherBranch body body fin fin after ");
			log = "";
			returnInTry(2);
			assertThat(log).isEqualTo("otherBranch body fin ");
			log = "";
			loopInTry();
			assertThat(log).isEqualTo("body body after after fin fin after fin ");

			verify(() -> assertThat(callInFinallyCondition(1)).isEqualTo(1),
					"body 1 fin1 after ",
					"body 1 fin1 after ",
					"body npe 1 fin1 after ");
			verify(this::conditionInFinally,
					"body fin1 fin2 fin1 fin2 after ",
					"body fin2 fin2 after ",
					"body npe fin2 fin2 after ");
			verify(() -> assertThat(valueUsedAfterFinally(1)).isEqualTo(3),
					"body fin 1 after otherBranch 2 ",
					"body fin 1 after otherBranch 2 ",
					"body fin 1 after otherBranch 2 ");
			verify(() -> assertThat(returnNestedCall(1)).isEqualTo(3),
					"body fin1 fin fin 1 2 ",
					"body fin1 fin fin 1 2 ",
					"body fin1 fin fin 1 2 ");
			verify(this::tryInCondition,
					"body fin after ",
					"otherBranch fin after ",
					"body npe fin after ");
			verify(() -> assertThat(valueFromFinally()).isEqualTo(state + 2),
					"body fin 0 after 1 ",
					"body fin 1 after 2 ",
					"body npe fin 2 after 3 ");
			verify(() -> assertThat(returnCall()).isEqualTo(7),
					"body fin after 5 6 ",
					"body fin after 5 6 ",
					"body npe fin after 5 6 ");
		}
	}

	@TestWithProfiles({ TestProfile.D8_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		noDebugInfo();
		allowWarnInCode();
		assertThat(getClassNode(TestCls.class)).code();
	}

	public static class TestReturnInCondition {
		private String log = "";
		private int count = 5;

		public int test(int value) {
			try {
				if (value > 1) {
					return call(2) + value;
				}
			} catch (NullPointerException e) {
				call(3);
			} catch (IllegalStateException e) {
				call(4);
			} finally {
				call(8);
				call(9);
			}
			return value + count;
		}

		private int call(int value) {
			log += value + " ";
			return value;
		}

		public void check() {
			assertThat(test(1)).isEqualTo(6);
			assertThat(log).isEqualTo("8 9 ");
			log = "";
			assertThat(test(2)).isEqualTo(4);
			assertThat(log).isEqualTo("2 8 9 ");
		}
	}

	/**
	 * Duplicated 'finally' body is also used without entering the 'try' block
	 */
	@TestWithProfiles({ TestProfile.D8_J8, TestProfile.D8_J11 })
	public void testReturnInCondition() {
		noDebugInfo();
		allowWarnInCode();
		assertThat(getClassNode(TestReturnInCondition.class)).code();
	}

	/**
	 * Return value set after the duplicated 'finally' body can be moved before it
	 */
	@Test
	public void testConstAfterFinally() {
		assertThat(getClassNodeFromSmali())
				.code()
				.containsOne("} finally {")
				.countString(2, "close()"); // one call and method declaration
	}
}
