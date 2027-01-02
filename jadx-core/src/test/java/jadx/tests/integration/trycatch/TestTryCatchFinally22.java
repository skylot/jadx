package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code after 'finally' ends with the same calls as the 'finally' body
 */
public class TestTryCatchFinally22 extends IntegrationTest {

	public static class TestCls {
		private String log = "";
		private RuntimeException exc;
		private String excCall;

		public int lastCallSame() {
			try {
				call("body");
			} catch (NullPointerException e) {
				call("catch");
			} finally {
				call("fin1");
				call("fin2");
				call("fin3");
			}
			call("after");
			call("fin3");
			return 0;
		}

		public void allCallsSame() {
			try {
				call("body");
			} catch (NullPointerException e) {
				call("catch");
			} finally {
				call("fin1");
				call("fin2");
			}
			call("after");
			call("fin1");
			call("fin2");
		}

		public int returnInCatch() {
			try {
				call("body");
			} catch (NullPointerException e) {
				return 1;
			} catch (IllegalStateException e) {
				// ignore
			} finally {
				call("fin");
			}
			call("after");
			call("fin");
			return 0;
		}

		private void call(String str) {
			log += str + ' ';
			if (str.equals(excCall)) {
				excCall = null;
				throw exc;
			}
		}

		private String run(Runnable method, String throwInCall, RuntimeException throwExc) {
			log = "";
			excCall = throwInCall;
			exc = throwExc;
			try {
				method.run();
			} catch (RuntimeException e) {
				assertThat(e).isSameAs(throwExc);
				log += "thrown";
			}
			return log;
		}

		public void check() {
			RuntimeException npe = new NullPointerException();
			RuntimeException other = new IllegalArgumentException();

			assertThat(run(this::lastCallSame, "", null)).isEqualTo("body fin1 fin2 fin3 after fin3 ");
			assertThat(run(this::lastCallSame, "body", npe)).isEqualTo("body catch fin1 fin2 fin3 after fin3 ");
			assertThat(run(this::lastCallSame, "body", other)).isEqualTo("body fin1 fin2 fin3 thrown");

			assertThat(run(this::allCallsSame, "", null)).isEqualTo("body fin1 fin2 after fin1 fin2 ");
			assertThat(run(this::allCallsSame, "body", npe)).isEqualTo("body catch fin1 fin2 after fin1 fin2 ");
			assertThat(run(this::allCallsSame, "body", other)).isEqualTo("body fin1 fin2 thrown");

			assertThat(run(this::returnInCatch, "", null)).isEqualTo("body fin after fin ");
			assertThat(run(this::returnInCatch, "body", npe)).isEqualTo("body fin ");
			assertThat(run(this::returnInCatch, "body", new IllegalStateException())).isEqualTo("body fin after fin ");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA11 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
