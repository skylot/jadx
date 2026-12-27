package jadx.tests.integration.trycatch;

import org.junit.jupiter.api.Test;

import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Same 'return' instruction used in 'try' and in 'catch'
 */
public class TestReturnInCatch extends SmaliTest {
	// @formatter:off
	/*
		public static int test(String[] arr) {
			int sum = 0;
			for (String str : arr) {
				int value;
				try {
					value = Integer.parseInt(str);
				} catch (NumberFormatException e) {
					return sum;
				}
				if (value < 0 || value > 255) {
					return sum;
				}
				sum += value;
			}
			return -sum;
		}

		public static void testVoid(String[] arr) {
			int sum = 0;
			for (String str : arr) {
				try {
					sum += Integer.parseInt(str);
				} catch (NumberFormatException e) {
					break;
				}
			}
			use(sum);
		}

		public static boolean testTernary(String str, int size) {
			try {
				int value = Integer.parseInt(str);
				return value >= 0 && value <= size;
			} catch (NumberFormatException e) {
				return false;
			}
		}

		public static void use(int value) {
		}
	*/
	// @formatter:on

	@Test
	public void test() {
		assertThat(getClassNodeFromSmali())
				.code()
				.containsLines(3,
						"} catch (NumberFormatException unused) {",
						indent() + "return i;",
						"}")
				.countString(2, "return i;")
				.containsLines(3,
						"} catch (NumberFormatException unused) {",
						indent() + "use(i);",
						indent() + "return;",
						"}")
				.containsOne("return;")
				.countString(2, "use(i);")
				.containsLines(2,
						"} catch (NumberFormatException unused) {",
						indent() + "return false;",
						"}");
	}
}
