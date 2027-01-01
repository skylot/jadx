package jadx.tests.integration.switches;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'break' out of a loop from a 'try' block in a 'case'
 */
public class TestSwitchBreakOuterLoop extends IntegrationTest {

	@SuppressWarnings("checkstyle:MissingSwitchDefault")
	public static class TestCls {
		private String log = "";

		public int test(int num) {
			int i = 0;
			loop: while (i++ < 3) {
				switch (num) {
					case 0:
						add("a");
						break;
					default:
						try {
							check(num);
							add("b");
							break loop;
						} catch (IllegalStateException e) {
							add("c");
						}
						break;
				}
				add("d");
			}
			add("e");
			return i;
		}

		private static void check(int num) {
			if (num == 2) {
				throw new IllegalStateException();
			}
		}

		private void add(String str) {
			log += str;
		}

		public void check() {
			assertThat(test(0)).isEqualTo(4);
			assertThat(log).isEqualTo("adadade");
			log = "";
			assertThat(test(1)).isEqualTo(1);
			assertThat(log).isEqualTo("be");
			log = "";
			assertThat(test(2)).isEqualTo(4);
			assertThat(log).isEqualTo("cdcdcde");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void test() {
		getClassNode(TestCls.class);
	}
}
