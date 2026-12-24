package jadx.tests.integration.enums;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestEnumsWithClassBody extends IntegrationTest {

	public static class TestCls {
		public enum Op {
			ADD("+") {
				@Override
				int apply(int a, int b) {
					return a + b;
				}
			},
			SUB("-") {
				@Override
				int apply(int a, int b) {
					return a - b;
				}
			};

			private final String sign;

			Op(String sign) {
				this.sign = sign;
			}

			abstract int apply(int a, int b);
		}

		public enum State {
			ON {
				@Override
				String value() {
					return "on";
				}
			},
			OFF;

			String value() {
				return name();
			}
		}

		public void check() {
			assertThat(Op.ADD.apply(7, 3)).isEqualTo(10);
			assertThat(Op.SUB.apply(7, 3)).isEqualTo(4);
			assertThat(Op.SUB.sign).isEqualTo("-");
			assertThat(State.ON.value()).isEqualTo("on");
			assertThat(State.OFF.value()).isEqualTo("OFF");
		}
	}

	@TestWithProfiles({ TestProfile.D8_J8, TestProfile.JAVA17 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("ADD(\"+\") {")
				.containsOne("SUB(\"-\") {")
				.containsOne("ON {")
				.doesNotContain("static final enum")
				// no empty instance initializer blocks
				.doesNotContain(indent(3) + "{");
	}
}
