package jadx.tests.integration.variables;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestUselessPhiMergedVar extends SmaliTest {

	@Test
	public void test() {
		forceDecompiledCheck();
		assertThat(getClassNodeFromSmali())
				.code()
				.containsOne("return (i * 100) + i2;") // swapInLoop
				.containsOne("return i * 7;"); // notChanged
	}
}
