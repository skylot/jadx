package jadx.tests.integration.trycatch;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Register of 'this' is used in 'finally' block and reused for result after it
 */
@SuppressWarnings("CommentedOutCode")
public class TestTryVarInHandler4 extends SmaliTest {
	// @formatter:off
	/*
		public int test(int num) {
			call(num);
			try {
				call(1);
				call(2);
			} catch (IllegalStateException e) {
				call(3);
				return 0;
			} finally {
				call(num);
				count++;
			}
			return total;
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		assertThat(getClassNodeFromSmali())
				.code()
				.doesNotContain("this = ")
				.doesNotContain("= this;")
				.contains("this.count++;");
	}
}
