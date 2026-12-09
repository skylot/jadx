package jadx.tests.integration.others;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestCodeDuplication extends IntegrationTest {
	public static class TestCls {
		private volatile boolean flag;

		public String test() {
			final String result = "Hello";
			if (flag) {
				doSomething();
				if (!result.isEmpty()) {
					return result;
				}
			}

			if (flag) {
				doSomething();
			}
			return result;
		}

		private void doSomething() {
		}

		public void check() {
			assertThat(test()).isEqualTo("Hello");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.JAVA8 })
	public void testJavaInput() {
		assertThat(getClassNode(TestCls.class)).code()
				.contains(indent(3) + "doSomething();")
				.contains(indent(2) + "if (this.flag) {");
	}
}
