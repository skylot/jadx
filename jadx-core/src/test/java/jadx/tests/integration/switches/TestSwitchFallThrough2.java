package jadx.tests.integration.switches;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Case without 'break' ends with nested block
 */
public class TestSwitchFallThrough2 extends IntegrationTest {

	@SuppressWarnings("fallthrough")
	public static class TestCls {
		private String log = "";
		private boolean stop;

		public void afterIf(int num, int value) {
			switch (num) {
				case 1:
					call("one");
					if (value > 3) {
						call("big");
					}
				case 2:
					call("two");
					break;
				default:
					call("other");
					break;
			}
			call("end");
		}

		/**
		 * Inner 'switch' is the last in outer case: 'break' in it is needed
		 */
		public void innerSwitch(int num, int value) {
			switch (num) {
				case 1:
					switch (value) {
						case 1:
							call("a");
							if (stop) {
								call("stop");
								break;
							}
						case 2:
							call("b");
							break;
						default:
							call("c");
							break;
					}
				case 2:
					call("two");
					break;
				default:
					call("other");
					break;
			}
			call("end");
		}

		private void call(String name) {
			log += name + ' ';
		}

		private void checkLog(String expected) {
			String str = log;
			log = "";
			assertThat(str).isEqualTo(expected);
		}

		public void check() {
			afterIf(1, 5);
			checkLog("one big two end ");
			afterIf(1, 1);
			checkLog("one two end ");
			afterIf(2, 5);
			checkLog("two end ");
			afterIf(3, 5);
			checkLog("other end ");

			innerSwitch(1, 1);
			checkLog("a b two end ");
			innerSwitch(1, 3);
			checkLog("c two end ");
			innerSwitch(2, 1);
			checkLog("two end ");
			stop = true;
			innerSwitch(1, 1);
			checkLog("a stop two end ");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		getClassNode(TestCls.class);
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		getClassNode(TestCls.class);
	}
}
