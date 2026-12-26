package jadx.tests.integration.loops;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;
import jadx.tests.api.utils.assertj.JadxAssertions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Loop with several back edges: code before 'continue' and at the loop end
 */
public class TestContinueInLoop3 extends IntegrationTest {

	public static class TestCls {
		private int checks;

		public int test(int start) {
			int num = start;
			while (true) {
				if (num > 6) {
					int r = num % 15;
					if (r % 3 == 0 || r % 5 == 0) {
						num += 2;
						continue;
					}
				}
				checks++;
				if (num < 4 || num % 7 == 0) {
					return num;
				}
				num += 2;
			}
		}

		public void check() {
			assertThat(test(9)).isEqualTo(49);
			assertThat(checks).isEqualTo(12);
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		JadxAssertions.assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("continue;");
	}
}
