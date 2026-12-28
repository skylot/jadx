package jadx.tests.integration.invoke;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Cast to other type arguments is allowed for a variable only if these types are not known
 */
public class TestCastInOverloadedGenericInvoke7 extends IntegrationTest {

	@SuppressWarnings({ "unused", "unchecked", "rawtypes" })
	public static class TestCls {
		public String otherType(List<String> list) {
			return select((Collection) list) + list.get(0).length();
		}

		public String otherTypeNarrow(Iterable<String> list) {
			return select((Collection) list) + list.iterator().next().length();
		}

		public <T> String typeVar(List<T> list) {
			return select((Collection<Object>) list);
		}

		public String wildcard(List<? extends Serializable> list) {
			return selectStr((Collection<String>) list);
		}

		public String otherWildcard(List<? extends Integer> list) {
			return selectStr((Collection) list);
		}

		public String toWildcard(List<String> list) {
			return selectChars((Collection<? extends CharSequence>) list) + list.get(0).length();
		}

		public String wildcards(List<? extends CharSequence> list) {
			return selectWildcard((Collection<? extends String>) list);
		}

		public String toSuperWildcard(List<Number> list) {
			return selectSuper((Collection<? super Integer>) list) + list.get(0).intValue();
		}

		public String toOtherSuperWildcard(List<String> list) {
			return selectSuper((Collection) list) + list.get(0).length();
		}

		private static String select(Collection<Object> collection) {
			return "collection";
		}

		private static String select(Iterable<Object> iterable) {
			return "iterable";
		}

		private static String select(List<Object> list) {
			return "list";
		}

		private static String selectStr(Collection<String> collection) {
			return "collection";
		}

		private static String selectStr(Object obj) {
			return "object";
		}

		private static String selectChars(Collection<? extends CharSequence> collection) {
			return "collection";
		}

		private static String selectChars(Object obj) {
			return "object";
		}

		private static String selectWildcard(Collection<? extends String> collection) {
			return "collection";
		}

		private static String selectWildcard(Object obj) {
			return "object";
		}

		private static String selectSuper(Collection<? super Integer> collection) {
			return "collection";
		}

		private static String selectSuper(Object obj) {
			return "object";
		}

		public void check() {
			List<String> list = new ArrayList<>(Collections.singletonList("abc"));
			assertThat(otherType(list)).isEqualTo("collection3");
			assertThat(otherTypeNarrow(list)).isEqualTo("collection3");
			assertThat(typeVar(list)).isEqualTo("collection");
			assertThat(wildcard(list)).isEqualTo("collection");
			assertThat(otherWildcard(null)).isEqualTo("collection");
			assertThat(toWildcard(list)).isEqualTo("collection3");
			assertThat(wildcards(list)).isEqualTo("collection");
			assertThat(toSuperWildcard(Collections.singletonList(1))).isEqualTo("collection1");
			assertThat(toOtherSuperWildcard(list)).isEqualTo("collection3");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("select((Collection<Object>) ((Collection) list))")
				.containsOne("select((Collection<Object>) ((Collection) iterable))")
				.containsOne("select((Collection<Object>) list)")
				.containsOne("selectStr((Collection<String>) list)")
				.containsOne("selectStr((Collection<String>) ((Collection) list))")
				.containsOne("selectChars((Collection<? extends CharSequence>) list)")
				.containsOne("selectWildcard((Collection<? extends String>) list)")
				.containsOne("selectSuper((Collection<? super Integer>) list)")
				.containsOne("selectSuper((Collection<? super Integer>) ((Collection) list))");
	}
}
