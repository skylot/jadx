package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Copy of 'finally' body ends with 'if', and every branch of it has its own copy of 'return'
 */
public class TestReturnAfterFinally extends IntegrationTest {

	public static class TestCls {
		private String log = "";

		public int test(String str, Object lock) {
			try {
				if (str != null) {
					return parse(str);
				}
			} finally {
				if (lock != null) {
					call("unlock");
				}
			}
			return -1;
		}

		public int testElseIf(int mode) {
			try {
				call("run");
			} finally {
				if (mode == 1) {
					call("first");
				} else if (mode == 2) {
					call("second");
				}
			}
			return -1;
		}

		/**
		 * D8 uses condition from 'finally' also for 'return'
		 */
		public String testSameCondition(String str, Object lock) {
			int num;
			try {
				num = parse(str);
			} finally {
				if (lock != null) {
					call("unlock");
				}
			}
			return lock != null ? "locked" + num : "free";
		}

		/**
		 * One 'return' block can be placed in both branches of 'if'
		 */
		public void testVoid(String str, Object first, Object second) {
			try {
				call("run");
				if (str == null) {
					return;
				}
				call("process");
			} finally {
				if (first != null) {
					if (second != null) {
						call("both");
					}
				} else if (second != null) {
					call("second");
				}
			}
		}

		private int parse(String str) {
			call("parse");
			return Integer.parseInt(str);
		}

		private void call(String str) {
			log += str + ',';
		}

		private String getLog() {
			String str = log;
			log = "";
			return str;
		}

		public void check() {
			assertThat(test("7", this)).isEqualTo(7);
			assertThat(getLog()).isEqualTo("parse,unlock,");
			assertThat(test("8", null)).isEqualTo(8);
			assertThat(getLog()).isEqualTo("parse,");
			assertThat(test(null, this)).isEqualTo(-1);
			assertThat(getLog()).isEqualTo("unlock,");
			assertThatThrownBy(() -> test("a", this)).isInstanceOf(NumberFormatException.class);
			assertThat(getLog()).isEqualTo("parse,unlock,");

			assertThat(testElseIf(1)).isEqualTo(-1);
			assertThat(testElseIf(2)).isEqualTo(-1);
			assertThat(testElseIf(3)).isEqualTo(-1);
			assertThat(getLog()).isEqualTo("run,first,run,second,run,");

			assertThat(testSameCondition("7", this)).isEqualTo("locked7");
			assertThat(testSameCondition("8", null)).isEqualTo("free");
			assertThat(getLog()).isEqualTo("parse,unlock,parse,");

			testVoid(null, null, null);
			assertThat(getLog()).isEqualTo("run,");
			testVoid("a", this, this);
			assertThat(getLog()).isEqualTo("run,process,both,");
			testVoid(null, null, this);
			assertThat(getLog()).isEqualTo("run,second,");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		getClassNode(TestCls.class);
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		getClassNode(TestCls.class);
	}
}
