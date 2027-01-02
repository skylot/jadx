package jadx.tests.integration.switches;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'if' with an empty branch before other code of this case: the branch must not get a 'break'
 */
public class TestSwitchBreak7 extends IntegrationTest {

	public static class TestCls {
		private String log = "";

		public void codeAfterCopiedCondition(int start, int k) {
			int num = start;
			int count = 0;
			while (true) {
				switch (num) {
					case 0:
						call("zero");
						if (k > 3) {
							num = 2;
							break;
						}
						// fall through
					case 1:
						call("one");
						if (k != 1 && k != 2) {
							throw new IllegalArgumentException();
						}
						call("after");
						while (count < k) {
							call("loop");
							count++;
							if (count == 7) {
								return;
							}
						}
						num = 2;
						break;
					default:
						call("other");
						return;
				}
			}
		}

		private void call(String name) {
			log += name + ' ';
		}

		private String run(int start, int k) {
			log = "";
			codeAfterCopiedCondition(start, k);
			return log;
		}

		public void check() {
			assertThat(run(1, 1)).isEqualTo("one after loop other ");
			assertThat(run(0, 2)).isEqualTo("zero one after loop loop other ");
			assertThat(run(0, 4)).isEqualTo("zero other ");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		allowWarnInCode();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
