package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Loop made by Kotlin for 'indices.reversed()': exit from the loop and outer 'if' go to the same
 * 'return'
 */
public class TestLostBreakInLoop extends IntegrationTest {

	public static class TestCls {
		public int test(int[] arr, int value) {
			int pos = arr.length - 1;
			if (pos >= 0) {
				while (true) {
					int next = pos - 1;
					if (arr[pos] == value) {
						return pos;
					}
					if (next < 0) {
						break;
					}
					pos = next;
				}
			}
			return -1;
		}

		public void check() {
			int[] arr = { 1, 2, 1, 3 };
			assertThat(test(arr, 1)).isEqualTo(2);
			assertThat(test(arr, 5)).isEqualTo(-1);
			assertThat(test(new int[0], 1)).isEqualTo(-1);
		}
	}

	@Test
	public void test() {
		getClassNode(TestCls.class);
	}

	@Test
	public void testNoDebug() {
		noDebugInfo();
		getClassNode(TestCls.class);
	}
}
