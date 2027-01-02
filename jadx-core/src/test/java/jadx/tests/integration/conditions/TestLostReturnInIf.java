package jadx.tests.integration.conditions;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code of 'equals' made by Kotlin for ranges: 'return true' placed before 'return false'
 */
public class TestLostReturnInIf extends SmaliTest {

	// @formatter:off
	/*
		public boolean equals(Object obj) {
			return obj instanceof TestLostReturnInIf
					&& (isEmpty() && ((TestLostReturnInIf) obj).isEmpty()
						|| first == ((TestLostReturnInIf) obj).first && last == ((TestLostReturnInIf) obj).last);
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		assertThat(getClassNodeFromSmali())
				.code()
				.countString(2, "return false;")
				.containsOne("return true;")
				.doesNotContain("{" + System.lineSeparator() + indent(3) + "}");
	}
}
