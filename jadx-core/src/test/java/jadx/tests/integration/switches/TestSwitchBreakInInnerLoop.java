package jadx.tests.integration.switches;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'break' added at the end of 'case' code can't leave the 'switch' from an inner loop
 */
public class TestSwitchBreakInInnerLoop extends IntegrationTest {

	@SuppressWarnings("checkstyle:MissingSwitchDefault")
	public static class TestCls {
		private String log = "";

		public void testReturn(int num) {
			switch (num) {
				case 1:
					for (int i = 0; i < 5; i++) {
						if (i == num) {
							return;
						}
						add(i);
					}
					add(7);
					break;
				case 2:
					add(5);
					break;
			}
		}

		public void testLabel(int num) {
			sw: switch (num) {
				case 1:
					for (int i = 0; i < 5; i++) {
						if (i == num) {
							break sw;
						}
						add(i);
					}
					add(7);
					break;
				case 2:
					add(5);
					break;
			}
			add(8);
			add(9);
		}

		private void add(int num) {
			log += num;
		}

		public void check() {
			testReturn(1);
			testReturn(2);
			testReturn(3);
			assertThat(log).isEqualTo("05");
			log = "";
			testLabel(1);
			testLabel(2);
			testLabel(3);
			assertThat(log).isEqualTo("08958989");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne(": switch (")
				.containsOne("break label");
	}

	@SuppressWarnings("checkstyle:MissingSwitchDefault")
	public static class TestStringCls {
		private String log = "";

		public void test(String str) {
			sw: switch (str) {
				case "a":
					for (int i = 0; i < 5; i++) {
						if (i == str.length()) {
							break sw;
						}
						add(i);
					}
					add(7);
					break;
				case "b":
					add(5);
					break;
			}
			add(8);
			add(9);
		}

		private void add(int num) {
			log += num;
		}

		public void check() {
			test("a");
			test("b");
			test("c");
			assertThat(log).isEqualTo("08958989");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void testString() {
		assertThat(getClassNode(TestStringCls.class))
				.code()
				.containsOne(": switch (str) {")
				.containsOne("break label");
	}

	@SuppressWarnings({ "checkstyle:MissingSwitchDefault", "SwitchStatementWithTooFewBranches" })
	public static class TestHashCls {
		private String log = "";

		public void test(String str) {
			sw: switch (str.hashCode()) {
				case 97:
					if (str.equals("a")) {
						for (int i = 0; i < 5; i++) {
							if (i == str.length()) {
								break sw;
							}
							add(i);
						}
						add(7);
					}
					break;
				case 98:
					if (str.equals("b")) {
						add(5);
					}
					break;
			}
			add(8);
		}

		private void add(int num) {
			log += num;
		}

		public void check() {
			test("a");
			test("b");
			test("c");
			assertThat(log).isEqualTo("08588");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void testHash() {
		allowWarnInCode();
		assertThat(getClassNode(TestHashCls.class))
				.code()
				.containsOne("break label");
	}
}
