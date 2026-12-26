package jadx.tests.integration.variables;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestCopyNotReassigned extends IntegrationTest {

	@SuppressWarnings("UnnecessaryLocalVariable")
	public static class TestCls {
		public void test(int[] arr) {
			for (int i = 0; i < arr.length; i++) {
				int value = arr[i];
				int copy = value;
				use(copy);
				use(copy + 1);
				if (i > 5) {
					value = arr[0];
				}
				use(value);
			}
		}

		private void use(int i) {
		}
	}

	/**
	 * All assigns of 'value' are executed before 'copy' assign or after the last usage of 'copy'
	 */
	@Test
	public void test() {
		noDebugInfo();
		useJavaInput();
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(2, "use(i2);")
				.containsOne("use(i2 + 1);")
				.containsOne("i2 = iArr[0];")
				.doesNotContain("i3");
	}
}
