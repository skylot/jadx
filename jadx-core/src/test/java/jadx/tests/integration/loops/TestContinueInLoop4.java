package jadx.tests.integration.loops;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Same code in the inner loop (before 'break') and in the outer loop
 */
public class TestContinueInLoop4 extends IntegrationTest {

	public static class TestCls {
		public String test(int[][] rows, int value) {
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i != rows.length; i++) {
				int[] row = rows[i];
				if (row.length > 1) {
					for (int j = 0; j != row.length; j++) {
						if (row[j] == value) {
							sb.append(i);
							break;
						}
					}
				} else if (row[0] == value) {
					sb.append(i);
				}
			}
			return sb.toString();
		}

		public void check() {
			assertThat(test(new int[][] { { 1, 7, 7 }, { 7 }, { 2 }, { 7, 7 }, { 3, 4 } }, 7)).isEqualTo("013");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
