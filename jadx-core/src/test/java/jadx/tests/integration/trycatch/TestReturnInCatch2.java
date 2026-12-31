package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Code after 'switch' copied into 'catch' with its 'return', which is not needed at the method end
 */
public class TestReturnInCatch2 extends IntegrationTest {

	public static class TestCls {
		private String log = "";
		private String failAt = "";

		public void test(int num) {
			switch (num) {
				case 1:
					try {
						call("body");
					} catch (IllegalStateException e) {
						call("state");
						break;
					} catch (IllegalArgumentException e) {
						call("argument");
					}
					call("after");
					break;
				default:
					call("other");
					break;
			}
			call("end");
		}

		private void call(String name) {
			log += name + ' ';
			if (failAt.equals(name)) {
				throw new IllegalStateException(name);
			}
		}

		public void check() {
			test(1);
			assertThat(log).isEqualTo("body after end ");
			log = "";
			test(2);
			assertThat(log).isEqualTo("other end ");
			log = "";
			failAt = "body";
			test(1);
			assertThat(log).isEqualTo("body state end ");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class)).code();
	}
}
