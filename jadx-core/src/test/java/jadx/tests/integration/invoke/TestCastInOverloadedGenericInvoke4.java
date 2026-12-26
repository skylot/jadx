package jadx.tests.integration.invoke;

import java.lang.reflect.Type;
import java.util.Collection;
import java.util.List;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Generic method accepts args without casts, but compiler prefers another method
 */
public class TestCastInOverloadedGenericInvoke4 extends IntegrationTest {

	@SuppressWarnings("unused")
	public static class TestCls {
		public String append(StringBuilder sb, Object value) {
			return append((Appendable) sb, value);
		}

		public <A extends Appendable> String append(A out, Object value) {
			return "generic";
		}

		public String boxed(char c) {
			return box((Object) c);
		}

		private static <T> String box(T value) {
			return "generic";
		}

		private static String box(int value) {
			return "int";
		}

		public String ambiguous(List<String> list, String[] arr) {
			return pick(list, (Object[]) arr);
		}

		private static <T> String pick(List<? extends T> list, T[] arr) {
			return "list";
		}

		private static <T> String pick(Collection<? super T> collection, String[] arr) {
			return "collection";
		}

		public String varArg(Number value) {
			return array(new Number[] { value });
		}

		@SafeVarargs
		private static <T> String array(T... values) {
			return "array";
		}

		private static <T> String array(T value) {
			return "value";
		}

		public boolean clsLiteral(String str) {
			Object obj = parse(str, String.class);
			return obj != null && obj.hashCode() != 0;
		}

		private static <T> T parse(String str, Class<T> cls) {
			return cls.cast(str);
		}

		private static <T> T parse(String str, Type type) {
			return null;
		}

		public void check() {
			assertThat(append(new StringBuilder(), "a")).isEqualTo("generic");
			assertThat(boxed('a')).isEqualTo("generic");
			assertThat(ambiguous(null, null)).isEqualTo("list");
			assertThat(varArg(1)).isEqualTo("array");
			assertThat(clsLiteral("a")).isTrue();
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return append((Appendable) sb, obj);")
				.containsOne("return array(new Number[]{number});")
				.containsOne("parse(str, String.class);");
	}
}
