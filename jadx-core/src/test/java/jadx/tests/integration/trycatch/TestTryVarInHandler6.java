package jadx.tests.integration.trycatch;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Register of a variable used in 'finally' is reused in loop inside 'try'
 */
@SuppressWarnings("CommentedOutCode")
public class TestTryVarInHandler6 extends SmaliTest {
	// @formatter:off
	/*
		public static void test() {
			BufferedReader reader = null;
			try {
				reader = open();
				String line = reader.readLine();
				while (line != null) {
					String[] split = line.split("x");
					if (split.length <= 2) {
						add(Float.parseFloat(split[1]));
					} else {
						add(new float[split.length]);
					}
					line = reader.readLine();
				}
			} catch (IOException e) {
				log(e);
			} finally {
				if (reader != null) {
					try {
						reader.close();
					} catch (IOException e) {
						log(e);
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
				.doesNotContain("while (true) {")
				.containsOnlyOnce(" != null;");
	}
}
