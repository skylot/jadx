package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Variable used in 'finally' block is merged with method argument
 */
public class TestTryVarInHandler3 extends IntegrationTest {

	public static class TestCls {
		private boolean fail;
		private String log = "";

		public void test(int num) {
			if (num < 5) {
				num = next(num);
			}
			try {
				call();
			} finally {
				next(num);
			}
		}

		private int next(int num) {
			log += num + " ";
			return num + 1;
		}

		private void call() {
			if (fail) {
				throw new IllegalStateException();
			}
		}

		public void check() {
			test(1);
			assertThat(log).isEqualTo("1 2 ");
			log = "";
			fail = true;
			try {
				test(7);
			} catch (IllegalStateException e) {
				log += "e";
			}
			assertThat(log).isEqualTo("7 e");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOnlyOnce("} finally {");
	}

	/**
	 * Call before 'try' should not be moved into 'finally' block
	 */
	public static class TestCls2 {
		private static String log = "";

		public static class Res {
			public String open() {
				log += "open ";
				return "res";
			}

			public void close(String str) {
				log += "close " + str;
			}
		}

		private final Res res = new Res();

		public int test() {
			String str = res.open();
			try {
				return read();
			} finally {
				res.close(str);
			}
		}

		private int read() {
			log += "read ";
			return log.length();
		}

		public void check() {
			log = "";
			assertThat(test()).isEqualTo(10);
			assertThat(log).isEqualTo("open read close res");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void testCallBeforeTry() {
		noDebugInfo();
		assertThat(getClassNode(TestCls2.class))
				.code()
				.containsOnlyOnce("} finally {");
	}
}
