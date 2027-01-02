package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Not covered condition or several catches between 'try' and copies of the 'finally' code
 */
public class TestFinallyAllExits extends IntegrationTest {

	public static class TestCls {
		private String log = "";
		private boolean first;
		private boolean second;
		private int field;
		private RuntimeException exc;

		public int severalConditions(int x) {
			try {
				if (check(first) || check(second)) {
					return 1;
				}
				return x;
			} finally {
				if (check(first)) {
					call("close");
				} else {
					call("other");
				}
			}
		}

		public int fieldInFinally() {
			boolean done = false;
			try {
				call("body");
				done = true;
			} catch (RuntimeException e) {
				call("catch");
				field++;
			} finally {
				call("close");
				field++;
			}
			return 1;
		}

		public int severalCatches() {
			int result = 1;
			try {
				call("body");
			} catch (NullPointerException e) {
				call("npe");
				return value(2);
			} catch (IllegalStateException e) {
				call("ise");
				return 3;
			} catch (ArithmeticException e) {
				// ignore
			} catch (RuntimeException e) {
				result = value(4);
			} finally {
				call("close");
			}
			return result;
		}

		public boolean conditionResult() {
			try {
				return exc == null || check(second);
			} finally {
				call("close");
			}
		}

		private int value(int value) {
			log += "value ";
			return value;
		}

		private boolean check(boolean value) {
			log += "check ";
			return value;
		}

		private void call(String name) {
			log += name + ' ';
			if (exc != null && name.equals("body")) {
				throw exc;
			}
		}

		private void verifyConditions(boolean firstValue, boolean secondValue, String expectedLog, int expected) {
			log = "";
			first = firstValue;
			second = secondValue;
			assertThat(severalConditions(5)).isEqualTo(expected);
			assertThat(log.trim()).isEqualTo(expectedLog);
		}

		private void verifyCatches(RuntimeException e, String expectedLog, int expected) {
			log = "";
			exc = e;
			assertThat(severalCatches()).isEqualTo(expected);
			assertThat(log.trim()).isEqualTo(expectedLog);
		}

		public void check() {
			verifyConditions(true, false, "check check close", 1);
			verifyConditions(false, true, "check check check other", 1);
			verifyConditions(false, false, "check check check other", 5);

			log = "";
			assertThat(fieldInFinally()).isEqualTo(1);
			assertThat(field).isEqualTo(1);
			exc = new NullPointerException();
			assertThat(fieldInFinally()).isEqualTo(1);
			assertThat(field).isEqualTo(3);
			assertThat(log.trim()).isEqualTo("body close body catch close");

			log = "";
			second = false;
			assertThat(conditionResult()).isFalse();
			exc = null;
			assertThat(conditionResult()).isTrue();
			assertThat(log.trim()).isEqualTo("check close close");

			verifyCatches(null, "body close", 1);
			verifyCatches(new NullPointerException(), "body npe value close", 2);
			verifyCatches(new IllegalStateException(), "body ise close", 3);
			verifyCatches(new ArithmeticException(), "body close", 1);
			verifyCatches(new IllegalArgumentException(), "body value close", 4);
		}
	}

	@TestWithProfiles({ TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(3, "} finally {");
	}
}
