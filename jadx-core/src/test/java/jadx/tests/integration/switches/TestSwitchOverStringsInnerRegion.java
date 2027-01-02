package jadx.tests.integration.switches;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code of a 'case' starts with an inner region ('if' or loop): all code of this 'case' must be kept
 */
public class TestSwitchOverStringsInnerRegion extends IntegrationTest {

	@SuppressWarnings({ "SwitchStatementWithTooFewBranches", "ConstantConditions" })
	public static class TestCls {
		private String log;

		public String testIf(String str, int k) {
			log = "";
			switch (str.hashCode()) {
				case 97:
					if (str.equals("a")) {
						if (k > 0) {
							log += "1";
						}
						log += "2";
					}
					break;
				case 98:
					if (str.equals("b")) {
						if (k > 0) {
							log += "3";
						} else {
							log += "4";
						}
					}
					break;
				case 99:
					if (str.equals("c")) {
						log += "5";
					}
					break;
			}
			return log + "6";
		}

		public String testLoop(String str, int k) {
			log = "";
			switch (str.hashCode()) {
				case 97:
					if (str.equals("a")) {
						while (k > 0) {
							log += k--;
						}
						log += "a";
					}
					break;
				case 98:
					if (str.equals("b")) {
						while (true) {
							log += k++;
							if (log.length() > 3) {
								return log;
							}
							log += "b";
						}
					}
					break;
				case 99:
					if (str.equals("c")) {
						log += "5";
					}
					break;
			}
			return log + "6";
		}

		/**
		 * Same hash code is used in two switches, 'default' code is also executed if string compare fails
		 */
		public int testNested(String str) {
			int num;
			int hash = str.hashCode();
			switch (hash) {
				case 97:
					if (str.equals("a")) {
						num = 1;
					} else {
						num = -1;
					}
					break;
				case 98:
					if (str.equals("b")) {
						num = 2;
					} else {
						num = -1;
					}
					break;
				default:
					switch (hash) {
						case 99:
							if (str.equals("c")) {
								num = 3;
							} else {
								num = -1;
							}
							break;
						case 100:
							if (str.equals("d")) {
								num = 4;
							} else {
								num = -1;
							}
							break;
						default:
							num = -1;
							break;
					}
					break;
			}
			return num * 10;
		}

		public void check() {
			assertThat(testIf("a", 1)).isEqualTo("126");
			assertThat(testIf("a", 0)).isEqualTo("26");
			assertThat(testIf("b", 1)).isEqualTo("36");
			assertThat(testIf("b", 0)).isEqualTo("46");
			assertThat(testIf("c", 0)).isEqualTo("56");
			assertThat(testIf("d", 0)).isEqualTo("6");
			assertThat(testLoop("a", 2)).isEqualTo("21a6");
			assertThat(testLoop("a", 0)).isEqualTo("a6");
			assertThat(testLoop("b", 1)).isEqualTo("1b2b3");
			assertThat(testLoop("c", 1)).isEqualTo("56");
			assertThat(testNested("a")).isEqualTo(10);
			assertThat(testNested("b")).isEqualTo(20);
			assertThat(testNested("c")).isEqualTo(30);
			assertThat(testNested("d")).isEqualTo(40);
			assertThat(testNested("e")).isEqualTo(-10);
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(3, "case \"a\":");
	}
}
