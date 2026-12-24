package jadx.tests.integration.enums;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestEnumsWithInstanceInit extends IntegrationTest {

	public static class TestCls {
		public enum State {
			ON {
				private final StringBuilder sb = new StringBuilder("s");

				{
					sb.append("-init");
				}

				@Override
				String value() {
					return sb.toString();
				}
			},
			OFF;

			String value() {
				return name();
			}
		}

		public void check() {
			assertThat(State.ON.value()).isEqualTo("s-init");
		}
	}

	@TestWithProfiles({ TestProfile.D8_J8, TestProfile.JAVA17 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("sb.append(\"-init\");");
	}
}
