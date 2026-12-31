package jadx.tests.integration.trycatch;

import java.util.function.Supplier;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code placed after 'try' block must not be executed inside of it: check order of calls and
 * exceptions thrown from different places.
 */
public class TestCodeAfterTry extends IntegrationTest {

	public static class TestCls {
		private String log = "";
		private String failAt = "";
		private int field;
		private int count;
		private final int[] array = new int[1];

		public int catchWithReturn() {
			try {
				call("body");
			} catch (IllegalStateException e) {
				call("catch");
				return 1;
			}
			call("after");
			return 2;
		}

		public void finallyAndCatch() {
			try {
				call("body");
			} catch (IllegalStateException e) {
				call("catch");
				return;
			} finally {
				call("finally");
			}
			call("after");
		}

		public int returnCall() {
			try {
				call("body");
			} finally {
				call("finally");
			}
			return call("after");
		}

		public int returnField() {
			field = 1;
			try {
				call("body");
			} finally {
				field = 5;
			}
			return field;
		}

		public int returnArrayElement() {
			array[0] = 1;
			try {
				call("body");
			} finally {
				array[0] = 6;
			}
			return array[0];
		}

		public int nestedTry() {
			try {
				call("outer");
				try {
					call("body");
				} catch (IllegalStateException e) {
					call("catch");
					return 1;
				}
				call("after");
			} catch (IllegalStateException e) {
				call("outerCatch");
				return 2;
			}
			return call("end");
		}

		public int tryInLoop() {
			int count = 0;
			for (int i = 0; i < 2; i++) {
				try {
					call("body");
				} catch (IllegalStateException e) {
					call("catch");
					continue;
				}
				call("after");
				count++;
			}
			return count;
		}

		public int returnInTry() {
			try {
				call("body");
				if (field == 7) {
					return 1;
				}
			} catch (IllegalStateException e) {
				return 2;
			} finally {
				call("finally");
			}
			return call("after");
		}

		public int useResult() {
			int value;
			try {
				value = call("body");
			} catch (IllegalStateException e) {
				return 1;
			} finally {
				call("finally");
			}
			return call("after") + value;
		}

		public void useResultInLoop() {
			for (int i = 0; i < 2; i++) {
				int value;
				try {
					value = call("body");
				} catch (IllegalStateException e) {
					continue;
				}
				use(value);
				call("after");
			}
		}

		private void use(int value) {
			call("use" + value);
		}

		public void returnInSynchronized() {
			for (int i = 0; i < 2; i++) {
				try {
					call("body");
				} catch (IllegalStateException e) {
					synchronized (array) {
						call("catch");
						return;
					}
				}
				call("after");
			}
		}

		public void loopInCatch() {
			try {
				call("body");
			} catch (IllegalStateException e) {
				count = 0;
				String name;
				while ((name = nextName()) != null) {
					try {
						call(name);
					} catch (IllegalStateException inner) {
						call("inner");
					}
				}
				throw e;
			}
			call("after");
		}

		private String nextName() {
			return count < 2 ? "loop" + count++ : null;
		}

		private int call(String name) {
			log += name + ' ';
			if (failAt.contains(name)) {
				throw new IllegalStateException();
			}
			return 10;
		}

		private String run(Supplier<Object> method, String failAtCall) {
			log = "";
			failAt = failAtCall;
			try {
				return String.valueOf(method.get());
			} catch (IllegalStateException e) {
				return "fail";
			}
		}

		private void verify(Supplier<Object> method, String failAtCall, String expectedLog, Object expectedResult) {
			String result = run(method, failAtCall);
			assertThat(log.trim()).isEqualTo(expectedLog);
			assertThat(result).isEqualTo(String.valueOf(expectedResult));
		}

		public void check() {
			verify(this::catchWithReturn, "", "body after", 2);
			verify(this::catchWithReturn, "body", "body catch", 1);
			verify(this::catchWithReturn, "after", "body after", "fail");

			Supplier<Object> finallyAndCatch = () -> {
				finallyAndCatch();
				return "ok";
			};
			verify(finallyAndCatch, "", "body finally after", "ok");
			verify(finallyAndCatch, "body", "body catch finally", "ok");
			verify(finallyAndCatch, "body catch", "body catch finally", "fail");
			verify(finallyAndCatch, "after", "body finally after", "fail");

			verify(this::returnCall, "", "body finally after", 10);
			verify(this::returnCall, "body", "body finally", "fail");
			verify(this::returnCall, "after", "body finally after", "fail");

			verify(this::returnField, "", "body", 5);
			verify(this::returnArrayElement, "", "body", 6);

			verify(this::nestedTry, "", "outer body after end", 10);
			verify(this::nestedTry, "body", "outer body catch", 1);
			verify(this::nestedTry, "after", "outer body after outerCatch", 2);
			verify(this::nestedTry, "end", "outer body after end", "fail");

			verify(this::tryInLoop, "", "body after body after", 2);
			verify(this::tryInLoop, "body", "body catch body catch", 0);
			verify(this::tryInLoop, "after", "body after", "fail");

			Supplier<Object> useResultInLoop = () -> {
				useResultInLoop();
				return "ok";
			};
			verify(useResultInLoop, "", "body use10 after body use10 after", "ok");
			verify(useResultInLoop, "body", "body body", "ok");
			verify(useResultInLoop, "use10", "body use10", "fail");

			Supplier<Object> returnInSynchronized = () -> {
				returnInSynchronized();
				return "ok";
			};
			verify(returnInSynchronized, "", "body after body after", "ok");
			verify(returnInSynchronized, "body", "body catch", "ok");
			verify(returnInSynchronized, "after", "body after", "fail");

			Supplier<Object> loopInCatch = () -> {
				loopInCatch();
				return "ok";
			};
			verify(loopInCatch, "", "body after", "ok");
			verify(loopInCatch, "body", "body loop0 loop1", "fail");
			verify(loopInCatch, "body loop1", "body loop0 loop1 inner", "fail");
			verify(loopInCatch, "after", "body after", "fail");

			field = 0;
			verify(this::returnInTry, "", "body finally after", 10);
			verify(this::returnInTry, "body", "body finally", 2);
			verify(this::returnInTry, "after", "body finally after", "fail");
			field = 7;
			verify(this::returnInTry, "", "body finally", 1);

			verify(this::useResult, "", "body finally after", 20);
			verify(this::useResult, "body", "body finally", 1);
			verify(this::useResult, "after", "body finally after", "fail");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class)).code();
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
