package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code after 'finally' must be executed after 'finally' body.
 */
public class TestTryCatchFinally20 extends IntegrationTest {

	public static class TestCls {
		private String log = "";
		private int state = 1;

		public void simple() {
			call("lock ");
			try {
				state++;
			} finally {
				call("unlock ");
			}
			call("after ");
		}

		public void withReturn() {
			call("lock ");
			try {
				if (state == 0) {
					return;
				}
				state = 0;
			} finally {
				call("unlock ");
			}
			call("after ");
		}

		private void call(String str) {
			log += str;
		}

		public void check() {
			simple();
			assertThat(log).isEqualTo("lock unlock after ");

			log = "";
			withReturn();
			assertThat(log).isEqualTo("lock unlock after ");

			log = "";
			withReturn();
			assertThat(log).isEqualTo("lock unlock ");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
