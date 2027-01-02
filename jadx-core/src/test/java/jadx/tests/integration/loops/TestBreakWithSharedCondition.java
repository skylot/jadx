package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Condition for 'break' is duplicated: reorder of branches should not change other copies.
 */
public class TestBreakWithSharedCondition extends SmaliTest {

	// @formatter:off
	/*
		public static boolean test(int[] sizes, int[] values, int value) {
			int last = sizes.length - 1;
			if (last >= 0) {
				int i = 0;
				while (true) {
					int size = sizes[i];
					if (size != 0) {
						for (int k = 0; k < size; k++) {
							if (value < 0 && values[k] == value) {
								return true;
							}
						}
						if (size != 8) {
							return false;
						}
					}
					if (i == last) {
						break;
					}
					i++;
				}
			}
			return false;
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		allowWarnInCode(); // code after 'if (size != 0)' is duplicated
		assertThat(getClassNodeFromSmali())
				.code()
				.containsLines(5, "if (i2 != length) {", indent() + "i2++;", "} else {", indent() + "break;", "}")
				.containsLines(4, "} else if (i2 != length) {", indent() + "i2++;", "} else {", indent() + "break;", "}");
	}
}
