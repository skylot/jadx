package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code from the loop end is placed after branches which go to the inner loop,
 * 'continue' after this code will skip that loop.
 */
public class TestContinueInLoop5 extends SmaliTest {

	@Test
	public void test() {
		assertThat(getClassNodeFromSmali())
				.code()
				.doesNotContain("continue");
	}
}
