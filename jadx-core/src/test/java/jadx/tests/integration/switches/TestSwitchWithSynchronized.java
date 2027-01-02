package jadx.tests.integration.switches;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestSwitchWithSynchronized extends IntegrationTest {

	public static class TestCls {
		private String log = "";

		public void test(int num, int value) {
			switch (num) {
				case 1:
					call("one");
					synchronized (this) {
						call("a" + value);
					}
					break;
				case 2:
					if (value > 5) {
						synchronized (this) {
							call("b" + value);
						}
						break;
					}
					call("two");
					break;
				case 3:
					synchronized (this) {
						if (value > 5) {
							return;
						}
						call("c" + value);
					}
					break;
				default:
					call("other");
					break;
			}
			call("end");
		}

		public int testExit(int num, int value) {
			switch (num) {
				case 1:
					call("one");
					synchronized (this) {
						if (value == 0 || log.isEmpty()) {
							return -1;
						}
						call("a" + value);
					}
					break;
				case 2:
					call("two");
					break;
				default:
					call("other");
					break;
			}
			call("end");
			return log.length();
		}

		private void call(String name) {
			log += name + ' ';
		}

		private void run(int num, int value, String expected) {
			log = "";
			test(num, value);
			assertThat(log).isEqualTo(expected);
		}

		public void check() {
			run(1, 0, "one a0 end ");
			run(2, 0, "two end ");
			run(2, 7, "b7 end ");
			run(3, 0, "c0 end ");
			run(3, 7, "");
			run(4, 0, "other end ");

			log = "";
			assertThat(testExit(1, 0)).isEqualTo(-1);
			assertThat(log).isEqualTo("one ");
			assertThat(testExit(1, 1)).isEqualTo("one one a1 end ".length());
			assertThat(testExit(2, 1)).isEqualTo("one one a1 end two end ".length());
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(4, "synchronized (this) {");
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(4, "synchronized (this) {");
	}
}
