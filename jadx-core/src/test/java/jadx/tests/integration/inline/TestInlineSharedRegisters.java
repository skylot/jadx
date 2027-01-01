package jadx.tests.integration.inline;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Constant registers shared between array elements, as in code produced by D8 from Kotlin.
 * Each inner array is created after the previous element, so it must stay in its expression.
 */
public class TestInlineSharedRegisters extends SmaliTest {
	// @formatter:off
	/*
		public static Item[] list() {
			return new Item[]{
					new Item("a", new Object[]{SAME, new Check(0)}),
					new Item("b", new Object[]{SAME, new Check(1)})
			};
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		assertThat(getClassNodeFromSmaliFiles("TestInlineSharedRegisters"))
				.code()
				.containsOne("return new Item[]{new Item(\"a\", new Object[]{SAME, new Check(0)}),"
						+ " new Item(\"b\", new Object[]{SAME, new Check(1)})};");
	}
}
