package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * The finally body must get the same values as its copies
 */
public class TestFinallyValues extends IntegrationTest {

	public static class TestCls {
		private String log = "";
		private boolean fail;
		private boolean valid;
		private int field;

		public void changedInFinally(int num) {
			int sum = 2;
			int second = 8;
			try {
				call("a");
			} finally {
				sum += num;
				call("sum" + sum + second);
			}
		}

		public void changedAtTheEnd() {
			boolean success = false;
			try {
				call("a");
				success = true;
			} finally {
				valid = success;
			}
		}

		public int changedBeforeReturn(int num) {
			int id = num;
			try {
				call("a");
				id = next(id);
				return id * num;
			} finally {
				call("id" + id * num);
			}
		}

		public int changedInCatch(int num) {
			int state = 1;
			int result = num;
			try {
				call("a");
				result = next(result);
				return result + num;
			} catch (IllegalStateException e) {
				state = 4;
			} finally {
				call("state" + state + (result + num));
			}
			return result;
		}

		public void conditionInFinally(int num) {
			boolean success = false;
			for (int i = 0; i < 2; i++) {
				try {
					call("a");
					success = true;
				} finally {
					call(success ? "ok" : "fail" + num);
				}
			}
		}

		public void constInCondition(int num) {
			int state = num;
			try {
				call("a");
				state = 7;
			} finally {
				if (state > 5) {
					log += "big ";
				}
				log += "end ";
			}
		}

		public void fieldChangedInTry(int num) {
			field = num;
			int value = field;
			try {
				call("a");
				field = 9;
				value = field;
			} finally {
				call("value" + value);
			}
		}

		public void severalCalls(int num) {
			int pos = 2;
			try {
				call("a");
				pos = num + 6;
				if (num == 5) {
					log += "b ";
				} else {
					log += "c ";
				}
			} finally {
				callNum(pos);
				callNum(num);
			}
		}

		private void callNum(int num) {
			call("num" + num);
		}

		private int next(int num) {
			return num + 1;
		}

		private void call(String name) {
			log += name + ' ';
			if (fail) {
				fail = false;
				throw new IllegalStateException();
			}
		}

		private void checkLog(String expected) {
			String str = log;
			log = "";
			assertThat(str).isEqualTo(expected);
		}

		private void runWithException(int method) {
			fail = true;
			try {
				switch (method) {
					case 1:
						changedInFinally(5);
						break;
					case 2:
						changedAtTheEnd();
						break;
					case 3:
						conditionInFinally(1);
						break;
					default:
						constInCondition(1);
						break;
				}
				log += "not thrown";
			} catch (IllegalStateException e) {
				log += "thrown";
			}
		}

		public void check() {
			changedInFinally(5);
			checkLog("a sum78 ");
			runWithException(1);
			checkLog("a sum78 thrown");

			changedAtTheEnd();
			checkLog("a ");
			assertThat(valid).isTrue();
			runWithException(2);
			checkLog("a thrown");
			assertThat(valid).isFalse();

			assertThat(changedBeforeReturn(5)).isEqualTo(30);
			checkLog("a id30 ");

			assertThat(changedInCatch(5)).isEqualTo(11);
			checkLog("a state111 ");
			fail = true;
			assertThat(changedInCatch(5)).isEqualTo(5);
			checkLog("a state410 ");

			conditionInFinally(1);
			checkLog("a ok a ok ");
			runWithException(3);
			checkLog("a fail1 thrown");

			constInCondition(1);
			checkLog("a big end ");
			runWithException(4);
			checkLog("a end thrown");

			fieldChangedInTry(1);
			checkLog("a value9 ");

			severalCalls(5);
			checkLog("a b num11 num5 ");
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

	public static class TestKeepFinally {
		private int count;

		public void sameVar(int num) {
			int state = num;
			try {
				use(1);
				state = count;
			} finally {
				use(state);
			}
		}

		public void sameConst() {
			int state = 1;
			try {
				use(2);
			} catch (IllegalStateException e) {
				use(3);
			} finally {
				use(state);
			}
		}

		public int assignedInCondition(int num) {
			if (num == 0) {
				return 0;
			}
			int next = next(num);
			if (next == 3) {
				return 0;
			}
			try {
				use(4);
				return next;
			} finally {
				use(next);
			}
		}

		private int next(int num) {
			return num + 1;
		}

		private void use(int num) {
			count += num;
		}

		public void check() {
			sameVar(5);
			assertThat(count).isEqualTo(2);
			sameConst();
			assertThat(count).isEqualTo(5);
			assertThat(assignedInCondition(2)).isEqualTo(0);
			assertThat(assignedInCondition(5)).isEqualTo(6);
			assertThat(count).isEqualTo(15);
		}
	}

	@TestWithProfiles({ TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testKeepFinally() {
		assertThat(getClassNode(TestKeepFinally.class))
				.code()
				.countString(3, "} finally {");
	}

	public static class TestSameValueInCatch {
		private String log = "";
		private boolean fail;

		public void sameValueInCatch(int num) {
			int pos = num + 1;
			try {
				use(num);
				pos = num + 6;
				if (num == 5) {
					log += "b ";
				} else {
					log += "c ";
				}
			} catch (IllegalStateException e) {
				pos = num + 1;
			} finally {
				use(pos);
			}
		}

		private void use(int num) {
			log += num + " ";
			if (fail) {
				fail = false;
				throw new IllegalStateException();
			}
		}

		public void check() {
			sameValueInCatch(5);
			assertThat(log).isEqualTo("5 b 11 ");
			log = "";
			fail = true;
			sameValueInCatch(5);
			assertThat(log).isEqualTo("5 6 ");
		}
	}

	@TestWithProfiles({ TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testSameValueInCatch() {
		getClassNode(TestSameValueInCatch.class);
	}
}
