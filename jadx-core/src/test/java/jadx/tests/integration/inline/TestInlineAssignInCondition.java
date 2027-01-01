package jadx.tests.integration.inline;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestInlineAssignInCondition extends IntegrationTest {

	public static class TestCls {
		private boolean empty;
		private int moved;

		private int mask() {
			return 7;
		}

		private int key() {
			return 2;
		}

		private int remove(int key, int mask) {
			return key & mask;
		}

		private boolean test() {
			if (empty) {
				return false;
			}
			int mask = mask();
			int index = remove(key(), mask);
			if (index == -1) {
				return false;
			}
			moved = index * 10 + mask;
			return true;
		}

		public void check() {
			assertThat(test()).isTrue();
			assertThat(moved).isEqualTo(27);
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J8, TestProfile.JAVA8 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("(iMask = mask())");
	}
}
