package jadx.tests.integration.trycatch;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Field loaded once in the copy of the 'finally' body, but twice in the exception handler
 */
public class TestTryCatchFinally23 extends SmaliTest {
	// @formatter:off
	/*
		public void test() {
			try {
				body();
			} finally {
				if (this.field != null) {
					this.field.run();
					this.field = null;
				}
			}
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		assertThat(getClassNodeFromSmali())
				.code()
				.containsOne("} finally {")
				.containsOne(".run();");
	}
}
