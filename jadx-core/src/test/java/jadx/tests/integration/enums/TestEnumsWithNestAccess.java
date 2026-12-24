package jadx.tests.integration.enums;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Since Java 11 the constructor of an enum constant class is private,
 * D8 replaces this nest access with synthetic constructors.
 */
public class TestEnumsWithNestAccess extends SmaliTest {
	// @formatter:off
	/*
		public enum TestEnumsWithNestAccess {
			PLUS("+") {
				{
					System.out.println("init");
				}

				@Override
				int apply(int a) {
					return a + 1;
				}
			},
			NONE("0");

			private final String sign;

			TestEnumsWithNestAccess(String sign) {
				this.sign = sign;
			}

			int apply(int a) {
				return a;
			}
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		assertThat(getClassNodeFromSmaliFiles("TestEnumsWithNestAccess"))
				.code()
				.containsOne("PLUS(\"+\") {")
				.containsOne("System.out.println(\"init\");")
				.containsOne("NONE(\"0\");")
				.doesNotContain("static final enum");
	}
}
