package jadx.tests.integration.loops;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code from switch case can be placed after 'catch', 'continue' inserted before will skip it
 */
public class TestContinueInCatch extends IntegrationTest {

	public static class TestCls {
		public int test(int[] codes) {
			int num = 0;
			int pos = 0;
			while (pos < codes.length) {
				int code = codes[pos++];
				switch (code % 4) {
					case 0:
						if (code > 10) {
							num++;
						} else {
							num += 12;
						}
						num += 7;
						break;
					case 1:
						num += code;
						// fall through
					case 2:
						num += 3;
						try {
							call(code);
							num += 7;
						} catch (IllegalStateException e) {
							num += 7;
							num += 9;
						}
						break;
				}
			}
			return num;
		}

		private void call(int code) {
			if (code > 10) {
				throw new IllegalStateException();
			}
		}

		public void check() {
			assertThat(test(new int[] { 4 })).isEqualTo(19);
			assertThat(test(new int[] { 12 })).isEqualTo(8);
			assertThat(test(new int[] { 1 })).isEqualTo(11);
			assertThat(test(new int[] { 2 })).isEqualTo(10);
			assertThat(test(new int[] { 14 })).isEqualTo(19);
			assertThat(test(new int[] { 3, 14, 4 })).isEqualTo(38);
		}
	}

	@TestWithProfiles({ TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
