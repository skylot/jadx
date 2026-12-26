package jadx.tests.integration.invoke;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Type variables of class are resolved using instance type, type variables of other methods are not
 * related to args
 */
public class TestCastInOverloadedGenericInvoke3 extends IntegrationTest {

	@SuppressWarnings("unused")
	public static class TestCls {
		public static class Base<T> {
			public String add(T value) {
				return "value";
			}

			public String add(T[] arr) {
				return "array";
			}
		}

		public static class Impl extends Base<String> {
		}

		public String subClass(Impl impl, String[] arr) {
			return impl.add(arr);
		}

		public String otherMethod(Long[] arr, Integer value) {
			return call((Object) arr, value);
		}

		private static <T> String call(T[] arr, T... values) {
			return "array";
		}

		private static <T> String call(Object obj, T... values) {
			return "object";
		}

		public void check() {
			assertThat(subClass(new Impl(), new String[0])).isEqualTo("array");
			assertThat(otherMethod(new Long[0], 1)).isEqualTo("object");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return impl.add(strArr);")
				.containsOne("return call((Object) lArr, ");
	}
}
