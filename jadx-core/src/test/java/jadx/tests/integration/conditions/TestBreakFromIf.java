package jadx.tests.integration.conditions;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Branch of the inner 'if' goes to the code after the outer 'if'.
 */
public class TestBreakFromIf extends SmaliTest {

	// @formatter:off
	/*
		public static int test(int i) {
			int count = 0;
			switch (i) {
				case 0:
					call(0);
					count++;
				case 1:
					call(1);
					count++;
					break;
			}
			call(2);
			return count;
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		assertThat(getClassNodeFromSmali())
				.code()
				.containsOne("label0: if (i != 0) {")
				.containsLines(3, "if (i == 1) {", indent() + "break label0;", "}")
				.containsLines(2, "} else {", indent() + "call(0);")
				.countString(2, "call(2);")
				.countString(2, "return i2;");
	}
}
