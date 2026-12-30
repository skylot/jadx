package jadx.tests.integration.generics;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Invalid class signature with type variables extending each other
 */
public class TestTypeVarsCyclicBounds extends SmaliTest {

	@Test
	public void test() {
		disableCompilation();
		assertThat(getClassNodeFromSmali())
				.code()
				.containsOne("public class TestTypeVarsCyclicBounds<A extends B, B extends A> {")
				.containsOne("public B test(A a) {");
	}
}
