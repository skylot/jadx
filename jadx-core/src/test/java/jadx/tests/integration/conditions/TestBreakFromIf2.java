package jadx.tests.integration.conditions;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Jump over the code at the end of 'if' branch.
 */
public class TestBreakFromIf2 extends SmaliTest {

	// @formatter:off
	/*
		public static int test(int i, boolean z) {
			if (z) {
				call(1);
			} else {
				label: if (i > 0) {
					call(i);
					switch (i) {
						case 1:
							call(6);
							break;
						case 2:
							call(7);
							break;
						default:
							call(5);
							break label;
					}
					call(8);
				}
			}
			call(9);
			return 1;
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		assertThat(getClassNodeFromSmali())
				.code()
				.containsLines(2, "} else {", indent() + "label0: if (i > 0) {")
				.containsLines(5, "call(5);", "break label0;");
	}
}
