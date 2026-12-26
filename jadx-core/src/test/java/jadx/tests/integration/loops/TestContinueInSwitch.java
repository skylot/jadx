package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * All branches in switch cases end with 'continue':
 * 'break' after them is unreachable and should be removed to pass compilation.
 */
public class TestContinueInSwitch extends SmaliTest {

	@Test
	public void test() {
		assertThat(getClassNodeFromSmali())
				.code()
				.contains("continue;");
	}
}
