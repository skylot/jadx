package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Issue 1612
 */
public class TestEndlessLoop3 extends IntegrationTest {

	@SuppressWarnings({ "unused", "InfiniteLoopStatement" })
	public static class TestCls {
		private short s;
		private int i;

		public void test() {
			try {
				s += i;
			} catch (ArrayIndexOutOfBoundsException e) {
				while (true) {
					// empty
				}
			}
		}
	}

	@Test
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("} catch (ArrayIndexOutOfBoundsException e) {")
				.containsOne("while (true) {");
	}
}
