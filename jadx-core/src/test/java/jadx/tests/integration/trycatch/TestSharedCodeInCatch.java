package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Compiler can use the same code for the end of 'try' and 'catch' blocks
 */
public class TestSharedCodeInCatch extends IntegrationTest {

	public static class TestCls {
		private String log = "";
		private int failAt;

		public void conditionInFinally(int num) {
			for (int i = 0; i < 2; i++) {
				try {
					call("a");
				} catch (IllegalStateException e) {
					// ignore
				} finally {
					if (num > 0) {
						call("b");
					}
					call("c");
				}
			}
		}

		public int nestedCondition(int num) {
			int value = num;
			try {
				if (num == 1) {
					call("one");
				} else {
					value = next(num);
					if (value > 5) {
						value = next(value);
					}
				}
			} catch (IllegalStateException e) {
				call("catch");
			}
			call("end");
			return value;
		}

		public void changedInTry(String name) {
			String text = null;
			try {
				text = read(name);
				call("check");
			} catch (IllegalStateException e) {
				call("catch");
			}
			call("end " + text);
		}

		public void changedInTryWithCondition(String name) {
			for (int i = 0; i < 2; i++) {
				String text = null;
				try {
					text = read(name);
					call("check");
				} catch (IllegalStateException e) {
					call("catch");
					if (text != null) {
						call("close");
					}
				}
				call("end");
			}
		}

		private String read(String name) {
			call("read");
			return "text " + name;
		}

		private int next(int num) {
			call("next");
			return num + 1;
		}

		private void call(String name) {
			log += name + ' ';
			if (failAt != 0) {
				failAt--;
				if (failAt == 0) {
					throw new IllegalStateException();
				}
			}
		}

		private void checkLog(String expected) {
			String str = log;
			log = "";
			assertThat(str).isEqualTo(expected);
		}

		public void check() {
			conditionInFinally(0);
			checkLog("a c a c ");
			conditionInFinally(1);
			checkLog("a b c a b c ");
			failAt = 1;
			conditionInFinally(0);
			checkLog("a c a c ");
			failAt = 1;
			conditionInFinally(1);
			checkLog("a b c a b c ");

			changedInTry("a");
			checkLog("read check end text a ");
			failAt = 1;
			changedInTry("a");
			checkLog("read catch end null ");
			failAt = 2;
			changedInTry("a");
			checkLog("read check catch end text a ");

			changedInTryWithCondition("a");
			checkLog("read check end read check end ");
			failAt = 1;
			changedInTryWithCondition("a");
			checkLog("read catch end read check end ");
			failAt = 2;
			changedInTryWithCondition("a");
			checkLog("read check catch close end read check end ");

			assertThat(nestedCondition(1)).isEqualTo(1);
			checkLog("one end ");
			assertThat(nestedCondition(5)).isEqualTo(7);
			checkLog("next next end ");
			failAt = 1;
			assertThat(nestedCondition(1)).isEqualTo(1);
			checkLog("one catch end ");
			failAt = 1;
			assertThat(nestedCondition(5)).isEqualTo(5);
			checkLog("next catch end ");
			failAt = 2;
			assertThat(nestedCondition(5)).isEqualTo(6);
			checkLog("next next catch end ");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		allowWarnInCode(); // shared code is duplicated
		getClassNode(TestCls.class);
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		allowWarnInCode();
		getClassNode(TestCls.class);
	}
}
