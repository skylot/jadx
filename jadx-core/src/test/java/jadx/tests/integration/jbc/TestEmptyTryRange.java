package jadx.tests.integration.jbc;

import org.junit.jupiter.api.Test;

import jadx.tests.api.RaungTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Empty range in exception table must not change method code
 */
public class TestEmptyTryRange extends RaungTest {

	@Test
	public void test() {
		allowWarnInCode(); // unreachable handler removed
		assertThat(getClassNodeFromRaung())
				.code()
				.containsOne("str.trim()")
				.doesNotContain("catch");
	}
}
