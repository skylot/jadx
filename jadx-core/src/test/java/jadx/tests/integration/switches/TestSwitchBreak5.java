package jadx.tests.integration.switches;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'return' or 'throw' in 'if' without 'else' at the end of 'try' is not an exit from 'try',
 * so 'break' after 'try/catch' is needed
 */
public class TestSwitchBreak5 extends IntegrationTest {

	public static class TestCls {
		private String str = "";

		public void returnInTry(int num, boolean exit) {
			switch (num) {
				case 1:
					try {
						str += "one ";
						if (exit) {
							str += "return ";
							return;
						}
					} catch (IllegalStateException e) {
						str += "catch ";
						return;
					}
					break;
				case 2:
					str += "two ";
					break;
				default:
					str += "default ";
			}
			str += "end ";
		}

		public String throwInTry(int len) {
			switch (len) {
				case 1:
					try {
						str += "one ";
						if (str.isEmpty()) {
							throw new IllegalArgumentException("empty");
						}
					} catch (NullPointerException e) {
						throw new IllegalArgumentException("null");
					}
					break;
				case 2:
					str += "two ";
					break;
				default:
					throw new IllegalArgumentException("unknown");
			}
			return str + "end ";
		}

		public void check() {
			returnInTry(1, false);
			assertThat(str).isEqualTo("one end ");
			str = "";
			returnInTry(1, true);
			assertThat(str).isEqualTo("one return ");
			str = "";
			returnInTry(2, false);
			assertThat(str).isEqualTo("two end ");
			str = "";
			assertThat(throwInTry(1)).isEqualTo("one end ");
			str = "";
			assertThat(throwInTry(2)).isEqualTo("two end ");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class)).code();
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
