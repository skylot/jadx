package jadx.tests.integration.others;

import org.junit.jupiter.api.Test;

import jadx.tests.api.RaungTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestStringBuilderDuplicatedBlock extends RaungTest {

	@Test
	public void test() {
		allowWarnInCode();
		assertThat(getClassNodeFromRaung())
				.code()
				.countString(2, "+ \".mp4\"")
				.doesNotContain("Instruction removed from duplicated block");
	}
}
