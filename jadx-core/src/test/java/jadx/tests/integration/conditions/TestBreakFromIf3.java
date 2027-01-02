package jadx.tests.integration.conditions;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code after 'if' with a label should stay after it, even if all branches end with 'return' or
 * 'break'.
 */
public class TestBreakFromIf3 extends SmaliTest {

	// @formatter:off
	/*
		public static int test(int i, int a) {
			int num = a;
			switch (i) {
				case 0:
					call(6);
					break;
				case 1:
					if (a > 0) {
						num = call(4);
					}
					break;
				default:
					return 0;
			}
			call(num);
			return 0;
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		assertThat(getClassNodeFromSmali())
				.code()
				.containsLines(2, "if (i == 0) {", indent() + "call(6);", "} else {")
				.containsLines(3, "label0: if (i != 1) {", indent() + "return 0;")
				.containsOne("break label0;");
	}
}
