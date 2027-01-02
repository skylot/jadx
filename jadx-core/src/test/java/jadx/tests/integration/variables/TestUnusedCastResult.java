package jadx.tests.integration.variables;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Instructions inlined into a cast must be executed even if the result of this cast is not used
 */
public class TestUnusedCastResult extends IntegrationTest {

	@SuppressWarnings({ "unused", "UnusedAssignment" })
	public static class TestCls {
		private String log = "";

		public void primitive(long a) {
			int i = (int) call(a);
		}

		public void widening(int a) {
			double d = call(a);
		}

		public void nested(long a) {
			byte b = (byte) (int) (call(a) + call(a + 1));
		}

		public void object(Object obj) {
			String str = (String) get(obj);
		}

		public void inTry(Object obj) {
			try {
				String str = (String) get(obj);
				log += "not thrown ";
			} catch (ClassCastException e) {
				log += "catch ";
			} finally {
				log += "finally ";
			}
		}

		public void inLoop(int count) {
			for (int i = 0; i < count; i++) {
				if (i != 1) {
					short s = (short) call(i);
				}
			}
		}

		public void divide(int a, int b) {
			byte res = (byte) (a / b);
		}

		public void variable(int a) {
			short unused = (short) a;
			log += "var ";
		}

		private long call(long a) {
			log += "call" + a + ' ';
			return a;
		}

		private Object get(Object obj) {
			log += "get" + obj + ' ';
			return obj;
		}

		private String takeLog() {
			String res = log;
			log = "";
			return res;
		}

		public void check() {
			primitive(1);
			assertThat(takeLog()).isEqualTo("call1 ");
			widening(2);
			assertThat(takeLog()).isEqualTo("call2 ");
			nested(3);
			assertThat(takeLog()).isEqualTo("call3 call4 ");
			object("a");
			assertThat(takeLog()).isEqualTo("geta ");
			inTry(5);
			assertThat(takeLog()).isEqualTo("get5 catch finally ");
			inLoop(3);
			assertThat(takeLog()).isEqualTo("call0 call2 ");
			variable(6);
			assertThat(takeLog()).isEqualTo("var ");
			try {
				divide(1, 0);
				log += "not thrown ";
			} catch (ArithmeticException e) {
				log += "catch ";
			}
			assertThat(takeLog()).isEqualTo("catch ");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		checkCode();
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		checkCode();
	}

	private void checkCode() {
		assertThat(getClassNode(TestCls.class))
				.code()
				// cast of a variable is still removed
				.doesNotContain("(short) a;")
				.doesNotContain("(short) i;");
	}
}
