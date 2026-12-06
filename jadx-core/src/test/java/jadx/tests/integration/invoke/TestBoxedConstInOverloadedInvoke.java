package jadx.tests.integration.invoke;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Issue #2017: boxed constant passed to overloaded method
 */
public class TestBoxedConstInOverloadedInvoke extends IntegrationTest {

	@SuppressWarnings("unused")
	public static class TestCls {
		interface I1<I> {
			I foo(I arg);
		}

		static class T1 implements I1<Short> {
			@Override
			public Short foo(Short arg) {
				return foo((short) 63);
			}
		}

		static class T2 implements I1<Byte> {
			@Override
			public Byte foo(Byte arg) {
				return foo((byte) 5);
			}
		}

		static class T3 {
			public String call(int i) {
				return "int";
			}

			public String call(Short s) {
				return "Short";
			}

			public String test() {
				return call((Short) (short) 3);
			}
		}

		static class T4 {
			public String call(int a, Integer b) {
				return "1";
			}

			public String call(Integer a, int b) {
				return "2";
			}

			public String test() {
				return call((Integer) 1, 2);
			}
		}

		static class T5 {
			public String call(Short a, Short b) {
				return "1";
			}

			public String call(Object a, Object b) {
				return "2";
			}

			public String test() {
				return call((short) 1, (short) 2);
			}
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return foo((short) 63);")
				.containsOne("return foo((byte) 5);")
				.containsOne("return call((Short) (short) 3);")
				.containsOne("return call((Integer) 1, 2);")
				.containsOne("return call((Short) (short) 1, (Short) (short) 2);");
	}
}
