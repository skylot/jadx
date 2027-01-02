package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * First instruction after 'try' is not covered by exception handler
 */
public class TestTryRangeEnd extends IntegrationTest {

	public static class TestCls {
		private int count = 1;

		public void test(int divider) {
			boolean success = false;
			try {
				count /= divider;
				success = true;
			} finally {
				if (!success) {
					count = -1;
				}
			}
		}

		public void check() {
			test(1);
			assertThat(count).isEqualTo(1);
			try {
				test(0);
			} catch (ArithmeticException e) {
				// expected
			}
			assertThat(count).isEqualTo(-1);
		}
	}

	@TestWithProfiles({ TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("success = true;");
	}
}
