package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestEndlessLoopAfterTry extends IntegrationTest {

	public static class TestCls {
		private String log;
		private int count;

		public void test() {
			try {
				call("try");
			} catch (IllegalStateException e) {
				call("catch");
			}
			call("init");
			while (true) {
				call("loop");
				if (count > 5) {
					call("end");
					return;
				}
				call("next");
			}
		}

		private void call(String str) {
			log += str + ',';
			count++;
			if (count == 1) {
				throw new IllegalStateException();
			}
		}

		public void check() {
			log = "";
			count = 0;
			test();
			assertThat(log).isEqualTo("try,catch,init,loop,next,loop,end,");
			log = "";
			count = 1;
			test();
			assertThat(log).isEqualTo("try,init,loop,next,loop,end,");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class)).code();
	}
}
