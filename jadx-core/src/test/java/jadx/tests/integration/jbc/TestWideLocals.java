package jadx.tests.integration.jbc;

import org.junit.jupiter.api.Test;

import jadx.tests.api.RaungTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Local variables with index above 255 are accessed with 'wide' instructions
 */
public class TestWideLocals extends RaungTest {

	@Test
	public void test() {
		assertThat(getClassNodeFromRaung())
				.code()
				.doesNotContain("??")
				.doesNotContain("== true")
				.containsOne("double d = 1.0d;")
				.containsOne("d += j2;")
				.containsOne("return d + j2;")
				.containsOne("if (f > 1.0f) {")
				.containsOne("strTrim.trim()");
	}
}
