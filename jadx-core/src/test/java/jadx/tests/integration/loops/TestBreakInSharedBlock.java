package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Block before 'break' is also used outside of the loop
 */
public class TestBreakInSharedBlock extends SmaliTest {

	// @formatter:off
	/*
		public int test(int[] arr, int type) {
			int[] res = new int[arr.length];
			int count = 0;
			for (int i = 0; i != arr.length; i++) {
				int num = arr[i];
				if (num > 10) {
					for (int j = 0; j != num; j++) {
						if (j == type) {
							res[count++] = num;
							break;
						}
					}
				} else if (num == type) {
					res[count++] = num;
				}
			}
			return count;
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		assertThat(getClassNodeFromSmali())
				.code()
				.containsOne("break;")
				.containsLines(6, "i3 = i2;", "break;");
	}
}
