package jadx.tests.integration.jbc;

import org.junit.jupiter.api.Test;

import jadx.tests.api.RaungTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Exception saved in handler for outer handler: variable with exception doesn't exist in 'finally'
 */
public class TestFinallySavedException extends RaungTest {

	@Test
	public void test() {
		assertThat(getClassNodeFromRaung())
				.code()
				.containsOne("} finally {")
				.doesNotContain("th = th;")
				.containsOne("runnable.run();");
	}
}
