package jadx.tests.integration.invoke;

import java.util.Collection;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Array creation for vararg should be kept if method selection or array type depends on it.
 * Type variables set in declaration of a not generic class should not be changed by args.
 */
public class TestCastInOverloadedGenericInvoke5 extends IntegrationTest {

	@SuppressWarnings({ "unused", "unchecked", "rawtypes" })
	public static class TestCls {
		public static class Base<T> {
			public String arrayType(T... values) {
				return values.getClass().getSimpleName();
			}

			public String arrayType(int[] values) {
				return "int";
			}

			public String select(T... values) {
				return "generic";
			}

			public String select(String[] values) {
				return "strings";
			}

			public String addAll(Collection<? super T> out, T[][] values) {
				return "collection";
			}

			public String addAll(Object out, Object values) {
				return "object";
			}
		}

		public static class Impl extends Base<CharSequence> {
		}

		public String boxing(int value) {
			return call(null, new Integer[] { value });
		}

		private static <T> String call(T first, T... other) {
			return "array";
		}

		private static String call(int first, int second) {
			return "int";
		}

		public String rawType() {
			return new Base<Integer>().arrayType(new Integer[] { 1, 2 });
		}

		public String rawSelect(String str) {
			return new Base<String>().select(str);
		}

		public String subClass(Impl impl, Collection<Object> out, String[][] values) {
			return impl.addAll(out, values);
		}

		public void check() {
			assertThat(boxing(1)).isEqualTo("array");
			assertThat(rawType()).isEqualTo("Integer[]");
			assertThat(rawSelect("a")).isEqualTo("generic");
			assertThat(subClass(new Impl(), null, null)).isEqualTo("collection");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("new Integer[]{Integer.valueOf(i)});")
				.containsOne("arrayType(new Integer[]{1, 2});")
				.containsOne("select((Object[]) new String[]{str});");
	}
}
