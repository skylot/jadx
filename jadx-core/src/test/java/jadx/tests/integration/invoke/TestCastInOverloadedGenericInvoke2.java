package jadx.tests.integration.invoke;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Type variable used in args with not related types, in generic args and in array only
 */
public class TestCastInOverloadedGenericInvoke2 extends IntegrationTest {

	@SuppressWarnings({ "unused", "checkstyle:IllegalType" })
	public static class TestCls {
		public String notRelated(Object[] arr, Integer i, String str) {
			return join(arr, i, str);
		}

		public String subClass(ArrayList<Object> list, String str) {
			return addTo(list, str);
		}

		public List<String> arrayOnly(String[] arr) {
			return list(arr);
		}

		private static <T> String join(T[] arr, T a, T b) {
			return arr.length + "," + a + "," + b;
		}

		private static String join(int[] arr, int a, int b) {
			return "int";
		}

		private static <T> String addTo(Collection<T> collection, T value) {
			collection.add(value);
			return collection.toString();
		}

		private static <T> String addTo(T[] arr, T value) {
			return "array";
		}

		private static String addTo(Object obj, Object value) {
			return "object";
		}

		private static <T> List<T> list(T value) {
			return null;
		}

		@SafeVarargs
		private static <T> List<T> list(T... arr) {
			return Arrays.asList(arr);
		}

		public void check() {
			assertThat(notRelated(new Object[0], 1, "a")).isEqualTo("0,1,a");
			assertThat(subClass(new ArrayList<>(Arrays.asList(1)), "a")).isEqualTo("[1, a]");
			assertThat(arrayOnly(new String[] { "a", "b" })).containsExactly("a", "b");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return join(objArr, num, str);")
				.containsOne("return addTo((Collection<Object>) arrayList, (Object) str);")
				.containsOne("return list(strArr);");
	}
}
