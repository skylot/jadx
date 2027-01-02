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
 * Generic types in casts should be correct type arguments and should match casts of other args
 */
public class TestCastInOverloadedGenericInvoke8 extends IntegrationTest {

	@SuppressWarnings({ "unused", "unchecked", "rawtypes" })
	public static class TestCls {
		public String sameTypeVar() {
			return add(new ArrayList<>(Collections.<Number>singletonList(1)), (Number) 2);
		}

		public String primitiveType() {
			return addNull((List<? super Integer>) null, 2);
		}

		public String rawInstance(List<Object> list) {
			return new Raw<String>().select(list, (Object) 2);
		}

		public static class Raw<T> {
			public <V> String select(List<Object> list, V value) {
				return "object";
			}

			public String select(List<String> list, int value) {
				return "int";
			}
		}

		private static <T> String add(List<T> list, T value) {
			list.add(value);
			return "list" + list;
		}

		private static <T> String add(Collection<T> collection, Integer value) {
			return "collection";
		}

		private static <T> String addNull(List<? super T> list, T value) {
			return "list";
		}

		private static String addNull(Serializable obj, int value) {
			return "serializable";
		}

		public void check() {
			assertThat(sameTypeVar()).isEqualTo("list[1, 2]");
			assertThat(primitiveType()).isEqualTo("list");
			assertThat(rawInstance(null)).isEqualTo("object");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return add((List<Object>) new ArrayList(Collections.singletonList(1)), (Object) 2);")
				.containsOne("return addNull((List<? super Integer>) null, 2);");
	}
}
