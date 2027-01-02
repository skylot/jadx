package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Loop with several entries (Kotlin coroutine) and a condition merged from two 'if' instructions:
 * such loop can't be restored, but copying of its body should end
 */
public class TestMultiEntryLoop3 extends SmaliTest {

	@Test
	public void test() {
		allowWarnInCode();
		assertThat(getClassNodeFromSmali())
				.code()
				.contains("find()")
				.contains("Lost jump to block");
	}
}
