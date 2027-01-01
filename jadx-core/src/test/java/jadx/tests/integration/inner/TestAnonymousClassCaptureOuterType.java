package jadx.tests.integration.inner;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * A captured variable with the type of the outer class is not the outer instance.
 */
public class TestAnonymousClassCaptureOuterType extends IntegrationTest {

	@SuppressWarnings({ "Convert2Lambda", "UnnecessaryLocalVariable" })
	public static class TestCls {
		private final int num;

		public TestCls() {
			this(1);
		}

		private TestCls(int num) {
			this.num = num;
		}

		private Object withOuter(final TestCls other) {
			return new Object() {
				@Override
				public String toString() {
					return other.num + " " + num;
				}
			};
		}

		private Object onlyOther(final TestCls other) {
			return new Object() {
				@Override
				public String toString() {
					return "v" + other.num;
				}
			};
		}

		private static Object inStatic(int value) {
			final TestCls local = new TestCls(value);
			return new Object() {
				@Override
				public String toString() {
					return "s" + local.num;
				}
			};
		}

		private Object alias() {
			final TestCls self = this;
			return new Object() {
				@Override
				public String toString() {
					return "a" + self.num;
				}
			};
		}

		public void check() {
			assertThat(withOuter(new TestCls(2)).toString()).isEqualTo("2 1");
			assertThat(onlyOther(new TestCls(3)).toString()).isEqualTo("v3");
			assertThat(inStatic(4).toString()).isEqualTo("s4");
			assertThat(alias().toString()).isEqualTo("a1");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA17 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("$TestCls.num + \" \" + TestAnonymousClassCaptureOuterType$TestCls.this.num;");
	}
}
