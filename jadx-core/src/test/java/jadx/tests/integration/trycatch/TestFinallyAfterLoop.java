package jadx.tests.integration.trycatch;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Loop is the first code in 'try' block: 'finally' body must be executed once after the loop
 */
public class TestFinallyAfterLoop extends IntegrationTest {

	public static class TestCls {
		private final StringBuilder log = new StringBuilder();

		public int doWhile(int count) {
			log.append("lock ");
			try {
				do {
					log.append(count).append(' ');
					count--;
				} while (count > 0);
			} finally {
				log.append("unlock ");
			}
			return log.length();
		}

		public int whileWithoutBody(int count) {
			log.append("lock ");
			try {
				while (next(count) != 0) {
					// all done in condition
				}
			} finally {
				log.append("unlock ");
			}
			return log.length();
		}

		private int next(int count) {
			log.append(count).append(' ');
			return log.length() < 10 ? count : 0;
		}

		public void check() {
			doWhile(3);
			assertThat(log.toString()).isEqualTo("lock 3 2 1 unlock ");
			log.setLength(0);
			whileWithoutBody(7);
			assertThat(log.toString()).isEqualTo("lock 7 7 7 unlock ");
		}
	}

	@Test
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
