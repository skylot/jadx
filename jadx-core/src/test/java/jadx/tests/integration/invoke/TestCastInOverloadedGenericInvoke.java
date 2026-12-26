package jadx.tests.integration.invoke;

import java.util.Arrays;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Type variable used in several args must accept all of them
 */
public class TestCastInOverloadedGenericInvoke extends IntegrationTest {

	@SuppressWarnings("unused")
	public static class TestCls {
		public Object[] arrayAndValue(Object[] arr, Integer value) {
			return add(arr, value);
		}

		public Object[] valueAndArray(Number[] arr, Integer value) {
			return add(value, arr);
		}

		private static <T> T[] add(T[] arr, T value) {
			T[] copy = Arrays.copyOf(arr, arr.length + 1);
			copy[arr.length] = value;
			return copy;
		}

		private static int[] add(int[] arr, int value) {
			return arr;
		}

		private static <T> T[] add(T value, T[] arr) {
			return add(arr, value);
		}

		private static int[] add(int value, int[] arr) {
			return arr;
		}

		public void check() {
			assertThat(arrayAndValue(new Object[] { "a" }, 1)).containsExactly("a", 1);
			assertThat(valueAndArray(new Number[] { 2L }, 1)).containsExactly(2L, 1);
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return add(objArr, num);")
				.containsOne("return add(num, numberArr);");
	}
}
