package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Without debug info same register is used for variables with different types
 */
public class TestTryVarInHandler2 extends IntegrationTest {

	public static class TestCls {
		private int failAt;
		private String log;

		public void test(String str) {
			Object value = str;
			try {
				call(1);
				String trim = str.trim();
				value = trim;
				call(2);
				log += trim.length();
				Integer num = trim.length();
				value = num;
				call(3);
				log += num.intValue();
			} catch (IllegalStateException e) {
				log += value;
			}
		}

		private void call(int num) {
			if (num == failAt) {
				throw new IllegalStateException();
			}
		}

		private String runTest(int failAt) {
			this.failAt = failAt;
			this.log = "";
			test("ab ");
			return log;
		}

		public void check() {
			assertThat(runTest(0)).isEqualTo("22");
			assertThat(runTest(1)).isEqualTo("ab ");
			assertThat(runTest(2)).isEqualTo("ab");
			assertThat(runTest(3)).isEqualTo("22");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
