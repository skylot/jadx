package jadx.tests.integration.trycatch;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Register contains a number before 'try' and an object inside of it
 */
@SuppressWarnings("CommentedOutCode")
public class TestTryVarInHandler5 extends SmaliTest {
	// @formatter:off
	/*
		public static void test(int num) {
			if (num == -1) {
				String str = null;
				try {
					str = open();
					read(str);
				} catch (IllegalStateException e) {
					log(e);
				} finally {
					if (str != null) {
						close(str);
					}
				}
			}
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		disableCompilation(); // variables for exceptions are not declared
		assertThat(getClassNodeFromSmali())
				.code()
				.doesNotContain("?? ")
				.doesNotContain("= -1;")
				.containsOnlyOnce("= open();");
	}
}
