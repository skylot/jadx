package jadx.tests.integration.loops;

import org.junit.jupiter.api.Test;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * 'try' placed right after loop must not be moved into it
 */
public class TestTryAfterLoop extends IntegrationTest {

	public static class TestCls {
		private int count;
		private int failAt;
		private String log;

		public void test(int limit) {
			while (true) {
				call("a");
				if (count > limit) {
					break;
				}
				call("b");
			}
			try {
				call("c");
			} catch (IllegalStateException e) {
				log += "e";
			}
			log += "d";
		}

		public void testInBranch(int limit) {
			if (limit >= 0) {
				while (true) {
					call("a");
					if (count > limit) {
						break;
					}
					call("b");
				}
			}
			try {
				call("c");
			} catch (IllegalStateException e) {
				log += "e";
			}
			log += "d";
		}

		private void call(String str) {
			count++;
			log += str;
			if (count == failAt) {
				throw new IllegalStateException();
			}
		}

		private void init(int failAt) {
			this.count = 0;
			this.failAt = failAt;
			this.log = "";
		}

		private String run(int limit, int failAt) {
			init(failAt);
			test(limit);
			return log;
		}

		private String runInBranch(int limit, int failAt) {
			init(failAt);
			testInBranch(limit);
			return log;
		}

		public void check() {
			assertThat(run(0, 0)).isEqualTo("acd");
			assertThat(run(2, 0)).isEqualTo("abacd");
			assertThat(run(2, 4)).isEqualTo("abaced");
			assertThat(runInBranch(-1, 0)).isEqualTo("cd");
			assertThat(runInBranch(2, 0)).isEqualTo("abacd");
			assertThat(runInBranch(2, 4)).isEqualTo("abaced");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(2, "break;")
				.countString(2, "try {");
	}

	@Test
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
