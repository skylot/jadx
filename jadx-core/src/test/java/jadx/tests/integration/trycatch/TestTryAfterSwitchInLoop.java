package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code between 'switch' and 'try' must stay before 'try'
 */
public class TestTryAfterSwitchInLoop extends IntegrationTest {

	public static class TestCls {
		private String str = "";

		public String test(int count) {
			int i = 0;
			while (i < count) {
				i++;
				switch (i) {
					case 1:
						str += "a";
						break;
					case 2:
						str += "b";
						// fallthrough
					case 3:
						str += "c";
						try {
							call(i);
						} catch (IllegalStateException e) {
							str += "e";
						}
						break;
				}
			}
			return str;
		}

		private void call(int i) {
			str += "d";
			if (i == 3) {
				throw new IllegalStateException();
			}
		}

		public void check() {
			assertThat(test(4)).isEqualTo("abcdcde");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class)).code();
	}
}
