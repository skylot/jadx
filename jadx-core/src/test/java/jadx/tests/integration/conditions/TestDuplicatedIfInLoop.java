package jadx.tests.integration.conditions;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Single condition in the copied code: reorder of branches should not invert it in other copies.
 */
public class TestDuplicatedIfInLoop extends SmaliTest {

	// @formatter:off
	/*
		public static int test(int[] arr, int x) {
			for (int i : arr) {
				int p = i % 4;
				if (p == 1) {
					if (call(6)) {
						continue;
					}
					call(7);
					if (p != 1 && call(8)) {
						continue;
					}
					call(10);
				}
				if (p == 0 && call(9)) {
					int k = i % 5;
					if (k == 0) {
						return x + 7;
					}
					if (k == 1) {
						break;
					}
					x += 4;
				}
			}
			return x;
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		allowWarnInCode(); // code after 'if (p == 1)' is duplicated
		assertThat(getClassNodeFromSmali())
				.code()
				.containsLines(5, "if (i2 != 1) {", indent() + "i += 4;", "} else {", indent() + "break;", "}")
				.containsLines(6, "if (i2 != 1) {", indent() + "i += 4;", "} else {", indent() + "break;", "}");
	}
}
