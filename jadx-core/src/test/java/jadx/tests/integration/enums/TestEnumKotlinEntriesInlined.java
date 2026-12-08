package jadx.tests.integration.enums;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Test for R8-inlined Kotlin 1.9+ enum $values() / enumEntries() pattern (#2606).
 */
public class TestEnumKotlinEntriesInlined extends SmaliTest {

	@Test
	public void test() {
		disableCompilation();
		assertThat(getClassNodeFromSmali())
				.code()
				.containsLines(1, "REPLACE,", "KEEP,", "APPEND,", "APPEND_OR_REPLACE;")
				.containsOne("fgnu.a(values());")
				.doesNotContain("Failed to restore enum");
	}
}
