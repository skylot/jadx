package jadx.tests.integration.generics;

import java.util.List;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Issue #1842: type variable used as a bound of another type variable
 */
public class TestTypeVarsBounds extends IntegrationTest {

	public static class TestCls {
		public interface I<A, B> {
			void put(A a);

			B get();
		}

		public static class Base {
		}

		public static class Impl<K extends Base, U extends K> implements I<K, U> {
			@Override
			public void put(K k) {
			}

			@Override
			public U get() {
				return null;
			}
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("class Impl<K extends Base, U extends K> implements I<K, U> {")
				.containsOne("public void put(K k) {")
				.containsOne("public U get() {");
	}

	public static class TestChain<A extends Number, B extends A, C extends B> {
		private C field;

		public C get() {
			return field;
		}

		public void set(C c) {
			this.field = c;
		}

		public <D extends C> D mth(D d) {
			return d;
		}

		public class Inner<E extends C> {
			public E inner(E e) {
				return e;
			}
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void testChain() {
		noDebugInfo();
		assertThat(getClassNode(TestChain.class))
				.code()
				.containsOne("private C field;")
				.containsOne("public C get() {")
				.containsOne("public void set(C c) {")
				.containsOne("public <D extends C> D mth(D d) {")
				.containsOne("public E inner(E e) {");
	}

	public static class TestAssign<K extends Number, U extends K> {
		private K field;

		public void set(U u) {
			this.field = u;
		}

		public void add(List<K> list, U u) {
			list.add(u);
		}

		public K select(boolean b, U u, K k) {
			K result = b ? u : k;
			System.out.println(result);
			return result;
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void testAssign() {
		noDebugInfo();
		assertThat(getClassNode(TestAssign.class))
				.code()
				.containsOne("public void set(U u) {")
				.containsOne("this.field = u;")
				.containsOne("public void add(List<K> list, U u) {")
				.containsOne("list.add(u);")
				.containsOne("public K select(boolean z, U u, K k) {");
	}
}
