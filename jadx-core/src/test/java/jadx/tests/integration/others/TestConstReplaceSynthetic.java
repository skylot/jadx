package jadx.tests.integration.others;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * D8 removes assert statements but keeps the synthetic '$assertionsDisabled' field.
 * The field must not replace 'false' literals.
 */
public class TestConstReplaceSynthetic extends IntegrationTest {

	@SuppressWarnings("ConstantValue")
	public static class TestCls {
		// D8 stores the value of '$assertionsDisabled' only if a constant with a non-default value follows
		// it
		static final String NAME = "name";

		private static String text(boolean value) {
			return String.valueOf(value);
		}

		public String test(int x) {
			assert x > 0;
			return text(false);
		}

		public void check() {
			assertThat(test(1)).isEqualTo("false");
		}
	}

	@TestWithProfiles({ TestProfile.D8_J8, TestProfile.D8_J11 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return text(false);");
	}
}
