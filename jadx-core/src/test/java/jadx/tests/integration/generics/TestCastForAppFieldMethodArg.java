package jadx.tests.integration.generics;

import java.util.ArrayList;
import java.util.List;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestCastForAppFieldMethodArg extends IntegrationTest {

	@SuppressWarnings({ "rawtypes", "unchecked", "checkstyle:IllegalType" })
	public static class TestNestedTypeVar {
		static class Base<T, K> {
			void two(K k, T t) {
			}
		}

		static class Sub<K> extends Base<List<K>, K> {
		}

		final Sub<String> target = null;
		final ArrayList source = new ArrayList();
		final List<String> names = null;

		public void test() {
			((Base) target).two((CharSequence) source.get(0), names);
		}
	}

	@SuppressWarnings({ "rawtypes", "unchecked", "checkstyle:IllegalType" })
	public static class TestSameTypeVarTwice {
		static class Base<T, K> {
			void two(K k, T t) {
			}
		}

		static class Sub<K> extends Base<K, K> {
		}

		final Sub<String> target = null;
		final ArrayList source = new ArrayList();
		final String name = null;

		public void test() {
			((Base) target).two((CharSequence) source.get(0), name);
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void testNestedTypeVar() {
		noDebugInfo();
		assertThat(getClassNode(TestNestedTypeVar.class))
				.code()
				.doesNotContain("(List<K>)");
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void testSameTypeVarTwice() {
		noDebugInfo();
		assertThat(getClassNode(TestSameTypeVarTwice.class))
				.code()
				.doesNotContain("(K)");
	}
}
