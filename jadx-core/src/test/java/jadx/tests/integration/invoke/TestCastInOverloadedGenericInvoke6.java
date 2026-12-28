package jadx.tests.integration.invoke;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Type arguments of a generic method call are not inferred from a cast,
 * so a cast to other type arguments should be removed or should use the raw type first
 */
public class TestCastInOverloadedGenericInvoke6 extends IntegrationTest {

	@SuppressWarnings({ "unused", "unchecked", "rawtypes" })
	public static class TestCls {
		public interface Base<T> {
			String get(Map<String, T> map);
		}

		public abstract static class Impl implements Base<Object> {
			public String get(String str) {
				return "string";
			}
		}

		public static class ImplMap extends Impl {
			@Override
			public String get(Map<String, Object> map) {
				return "map" + map;
			}
		}

		public String notNeeded(Impl impl) {
			return impl.get(Collections.singletonMap("k", "v"));
		}

		public String notNeededTernary(Impl impl, boolean first) {
			return impl.get(first ? Collections.singletonMap("k", "v") : Collections.<String, Object>emptyMap());
		}

		public String notNeededEmpty() {
			return integers(TestCls.<Integer>noNumbers());
		}

		public String notNeededPrimitive() {
			return integers(listOf(1));
		}

		public String notNeededSuper(Number value) {
			return superIntegers(Collections.<Number>singletonList(value));
		}

		public String needed() {
			return select((Collection<Object>) Arrays.<Object>asList("a", "b"));
		}

		public String neededTernary(boolean first) {
			return select((Collection<Object>) (first ? Collections.<Object>singletonList("a") : Collections.<Object>singletonList("b")));
		}

		public String returnedArg() {
			return select((Collection<Object>) same(Collections.<Object>singletonList("a")));
		}

		public String anyType() {
			return selectAny((Collection<?>) Collections.singletonList("a"));
		}

		public String unchecked() {
			return strings((List) Collections.singletonList(1));
		}

		private static <T> List<T> listOf(T value) {
			return Collections.singletonList(value);
		}

		private static <T extends Number> List<T> noNumbers() {
			return Collections.emptyList();
		}

		private static <T> T same(T value) {
			return value;
		}

		private static String select(Collection<Object> collection) {
			return "collection" + collection;
		}

		private static String select(List<Object> list) {
			return "list" + list;
		}

		private static String selectAny(Collection<?> collection) {
			return "collection" + collection;
		}

		private static String selectAny(List<?> list) {
			return "list" + list;
		}

		private static String strings(List<String> list) {
			return "list" + list;
		}

		private static String strings(Object... values) {
			return "array";
		}

		private static String integers(List<Integer> list) {
			return "list" + list;
		}

		private static String integers(Object... values) {
			return "array";
		}

		private static String superIntegers(List<? super Integer> list) {
			return "list" + list;
		}

		private static String superIntegers(Object... values) {
			return "array";
		}

		public void check() {
			assertThat(notNeeded(new ImplMap())).isEqualTo("map{k=v}");
			assertThat(notNeededTernary(new ImplMap(), true)).isEqualTo("map{k=v}");
			assertThat(notNeededTernary(new ImplMap(), false)).isEqualTo("map{}");
			assertThat(notNeededEmpty()).isEqualTo("list[]");
			assertThat(notNeededPrimitive()).isEqualTo("list[1]");
			assertThat(notNeededSuper(1)).isEqualTo("list[1]");
			assertThat(needed()).isEqualTo("collection[a, b]");
			assertThat(neededTernary(true)).isEqualTo("collection[a]");
			assertThat(neededTernary(false)).isEqualTo("collection[b]");
			assertThat(returnedArg()).isEqualTo("collection[a]");
			assertThat(anyType()).isEqualTo("collection[a]");
			assertThat(unchecked()).isEqualTo("list[1]");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return impl.get(Collections.singletonMap(\"k\", \"v\"));")
				.containsOne("return impl.get(z ? Collections.singletonMap(\"k\", \"v\") : Collections.emptyMap());")
				.containsOne("return integers(noNumbers());")
				.containsOne("return integers(listOf(1));")
				.containsOne("return superIntegers(Collections.singletonList(number));")
				.containsOne("return select((Collection<Object>) ((Collection) Arrays.asList(\"a\", \"b\")));")
				.containsOne("return selectAny((Collection<?>) Collections.singletonList(\"a\"));");
	}
}
