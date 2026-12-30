package jadx.tests.integration.loops;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'continue' in 'else if' branch must skip code placed after 'if'
 */
public class TestContinueInLoop2 extends IntegrationTest {

	public static class TestCls {
		public int testEndless(Iterator<Integer> it) {
			int sum = 0;
			while (true) {
				int x = it.next();
				if (x == 0) {
					if (sum > 5) {
						return sum;
					}
					sum++;
				} else if (x < 0) {
					continue;
				}
				sum += x + 2;
			}
		}

		public int testForEach(List<String> list) {
			int sum = 0;
			for (String str : list) {
				if (str.isEmpty()) {
					sum++;
				} else if (str.length() > 3) {
					continue;
				}
				sum += 10;
			}
			return sum;
		}

		public int testArrayForEach(int[] arr) {
			int sum = 0;
			for (int x : arr) {
				if (x == 0) {
					sum++;
				} else if (x < 0) {
					continue;
				}
				sum += x + 2;
			}
			return sum;
		}

		public void check() {
			assertThat(testEndless(new ArrayList<>(Arrays.asList(0, -5, 6, 0)).iterator())).isEqualTo(11);
			assertThat(testForEach(Arrays.asList("", "abcd", "x"))).isEqualTo(21);
			assertThat(testArrayForEach(new int[] { 0, -5, 6, 0 })).isEqualTo(14);
		}
	}

	@Test
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(3, "continue;");
	}

	@Test
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(3, "continue;");
	}

	@Test
	public void testJava() {
		useJavaInput();
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(3, "continue;");
	}

	/**
	 * 'continue' can't be added if it will skip increment which not moved into 'for' header
	 */
	public static class TestSharedIncrementCls {
		public int test(int[] arr) {
			int sum = 0;
			int i = 0;
			while (i < arr.length) {
				int x = arr[i];
				if (x == 0) {
					sum++;
				} else if (x < 0) {
					i++;
					continue;
				}
				sum += x + 2;
				i++;
			}
			return sum + i;
		}
	}

	@Test
	public void testSharedIncrement() {
		assertThat(getClassNode(TestSharedIncrementCls.class))
				.code()
				.doesNotContain("continue;");
	}
}
