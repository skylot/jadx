package jadx.tests.integration.inline;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestInlineFinalFieldAfterCall extends IntegrationTest {

	public static class TestCls {
		private static final Object DEFAULT = "d".trim();

		private final String value;

		public TestCls() {
			value = "";
		}

		public TestCls(Object a, Object b) {
			Object first = a != null ? a : DEFAULT;
			Object second = b != null ? b : DEFAULT;
			value = wrap(first).concat(wrap(second));
		}

		private static String wrap(Object obj) {
			return "<" + obj + ">";
		}

		public void check() {
			assertThat(new TestCls("a", null).value).isEqualTo("<a><d>");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J8, TestProfile.JAVA8 })
	public void test() {
		noDebugInfo();
		// reading a final field after a call is not observable, so the ternaries can be inlined
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("concat(wrap(obj2 ");
	}
}
