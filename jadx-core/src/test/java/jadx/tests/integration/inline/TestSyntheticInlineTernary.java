package jadx.tests.integration.inline;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Constants from one caller should not leak into the condition inlined in other callers.
 */
public class TestSyntheticInlineTernary extends SmaliTest {

	@Test
	public void test() {
		assertThat(getClassNodeFromSmaliFiles())
				.code()
				.containsOne("return state.copy((2 & 1) != 0 ? state.a : obj, (2 & 2) != 0 ? state.b : null);")
				.containsOne("return state.copy((1 & 1) != 0 ? state.a : null, (1 & 2) != 0 ? state.b : obj);");
	}
}
