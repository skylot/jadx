package jadx.tests.integration.switches;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'break' after 'continue' is unreachable
 */
public class TestSwitchContinue2 extends IntegrationTest {

	public static class TestCls {
		private String log = "";

		public void test(int x) {
			for (int i = 0; i < 2; i++) {
				switch (x) {
					case 1:
						log += "one ";
						continue;
					case 2:
						log += "two ";
						break;
					default:
						log += "default ";
						if (x > 5) {
							log += "big ";
						}
				}
				log += "end ";
			}
		}

		public String testInTry(int x, String num) {
			for (int i = 0; i < 2; i++) {
				switch (x) {
					case 1:
						try {
							log += Integer.parseInt(num) + " ";
							continue;
						} catch (NumberFormatException e) {
							return "error";
						}
					case 2:
						log += "two ";
						break;
					default:
						log += "default ";
						break;
				}
				log += "end ";
			}
			return log;
		}

		public void check() {
			test(1);
			assertThat(log).isEqualTo("one one ");
			log = "";
			test(2);
			assertThat(log).isEqualTo("two end two end ");
			log = "";
			test(6);
			assertThat(log).isEqualTo("default big end default big end ");

			log = "";
			assertThat(testInTry(1, "7")).isEqualTo("7 7 ");
			assertThat(testInTry(1, "a")).isEqualTo("error");
			log = "";
			assertThat(testInTry(2, "")).isEqualTo("two end two end ");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class)).code().countString(2, "continue;");
	}
}
