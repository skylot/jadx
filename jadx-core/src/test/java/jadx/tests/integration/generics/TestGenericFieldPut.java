package jadx.tests.integration.generics;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Issue #1855: field type variable shadowed by the same name type variable in outer class
 */
public class TestGenericFieldPut extends IntegrationTest {

	public static class TestCls {
		public static class Box<I> {
			public I value;
		}

		public static class Holder<I> {
			public static final Box<Float> BOX = new Box<>();

			public final void put() {
				BOX.value = (float) -92.333;
			}

			public final void putArg(Box<String> box, String str) {
				box.value = str;
			}
		}
	}

	@Test
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.doesNotContain("(I)")
				.containsOne("BOX.value = Float.valueOf(-92.333f);")
				.containsOne("box.value = str;");
	}

	@Test
	public void testJava() {
		useJavaInput();
		assertThat(getClassNode(TestCls.class))
				.code()
				.doesNotContain("(I)")
				.containsOne("BOX.value = Float.valueOf(-92.333f);")
				.containsOne("box.value = str;");
	}
}
