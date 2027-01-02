package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'finally' block must not be used as a code after 'if' with 'return'
 */
public class TestFinallyAfterIf extends IntegrationTest {

	public static class TestCls {
		private int field = 3;
		private int mode;
		private String log = "";

		public int test(int x) {
			try {
				open();
				if (mode == 1) {
					return x;
				}
				x = next(x);
				return field;
			} catch (NullPointerException e) {
				return next(x);
			} finally {
				close(field);
			}
		}

		private void open() {
			if (mode == 2) {
				throw new NullPointerException();
			}
		}

		private int next(int x) {
			log += "next" + x + ' ';
			return x + 1;
		}

		private void close(int value) {
			log += "close" + value + ' ';
		}

		public void check() {
			assertThat(test(10)).isEqualTo(3);
			assertThat(log).isEqualTo("next10 close3 ");
			mode = 1;
			log = "";
			assertThat(test(10)).isEqualTo(10);
			assertThat(log).isEqualTo("close3 ");
			mode = 2;
			log = "";
			assertThat(test(10)).isEqualTo(11);
			assertThat(log).isEqualTo("next10 close3 ");
		}
	}

	@TestWithProfiles({ TestProfile.JAVA8, TestProfile.JAVA21, TestProfile.D8_J11 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("} finally {")
				.containsOne("close(this.field);");
	}

	@TestWithProfiles({ TestProfile.JAVA8, TestProfile.JAVA21, TestProfile.D8_J11 })
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("} finally {")
				.containsOne("close(this.field);");
	}
}
