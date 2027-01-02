package jadx.tests.integration.loops;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;
import jadx.tests.api.utils.assertj.JadxAssertions;

import static org.assertj.core.api.Assertions.assertThat;

public class TestContinueWithLabel extends IntegrationTest {

	public static class TestCls {
		private static final int[] KEYS = { 1, 2, 3, 1, 5, 6 };

		public static boolean test(int[] key) {
			nextKey: for (int i = 0; i < 2; i++) {
				for (int j = 0; j < 3; j++) {
					if (key[j] != KEYS[i * 3 + j]) {
						continue nextKey;
					}
				}
				return true;
			}
			return false;
		}

		public void check() {
			assertThat(test(new int[] { 1, 2, 3 })).isTrue();
			assertThat(test(new int[] { 1, 5, 6 })).isTrue();
			assertThat(test(new int[] { 1, 2, 6 })).isFalse();
			assertThat(test(new int[] { 7, 8, 9 })).isFalse();
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		JadxAssertions.assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("loop0: for (")
				.containsOne("continue loop0;");
	}
}
