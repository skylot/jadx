package jadx.tests.integration.switches;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'break' in both branches of 'if' must be extracted same as in 'switch' over integers
 */
public class TestSwitchOverStringsBreak extends IntegrationTest {

	@SuppressWarnings("SwitchStatementWithTooFewBranches")
	public static class TestCls {
		private String log;

		public String test(String str, int k) {
			log = "";
			switch (str) {
				case "a":
					if (k == 0) {
						log += "1";
					} else {
						log += "2";
					}
					break;
				case "b":
					log += "3";
					break;
			}
			return log + "4";
		}

		public String testSkip(String str, int k) {
			log = "";
			switch (str) {
				case "a":
					if (k == 0) {
						log += "1";
						break;
					}
					log += "2";
					break;
				default:
					log += "3";
					break;
			}
			return log + "4";
		}

		public void check() {
			assertThat(test("a", 0)).isEqualTo("14");
			assertThat(test("a", 1)).isEqualTo("24");
			assertThat(test("b", 0)).isEqualTo("34");
			assertThat(test("c", 0)).isEqualTo("4");
			assertThat(testSkip("a", 0)).isEqualTo("14");
			assertThat(testSkip("a", 1)).isEqualTo("24");
			assertThat(testSkip("c", 0)).isEqualTo("34");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(2, "case \"a\":")
				.countString(4, "break;");
	}
}
