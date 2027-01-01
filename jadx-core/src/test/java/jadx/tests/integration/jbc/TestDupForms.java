package jadx.tests.integration.jbc;

import org.junit.jupiter.api.Test;

import jadx.tests.api.RaungTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * All forms of instructions which copy values on the stack, 'javac' doesn't use most of them
 */
public class TestDupForms extends RaungTest {

	@Test
	public void test() {
		forceDecompiledCheck();
		assertThat(getClassNodeFromRaung()).code();
	}
}
