package jadx.tests.integration.trycatch;

import java.util.ArrayList;
import java.util.List;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Condition in 'finally' has a different constant value in every copy,
 * and the variable used after it is assigned in 'try'
 */
public class TestFinallyConditionByResult extends IntegrationTest {

	public static class TestCls {
		private final List<String> calls = new ArrayList<>();

		public void test(boolean fail) {
			String res = null;
			boolean success = false;
			try {
				res = open(fail);
				success = true;
			} finally {
				if (success) {
					calls.add("ok");
				} else {
					calls.add("close " + res);
				}
			}
		}

		private static String open(boolean fail) {
			if (fail) {
				throw new IllegalStateException();
			}
			return "res";
		}

		public void check() {
			test(false);
			assertThat(calls).containsExactly("ok");
			calls.clear();
			try {
				test(true);
			} catch (IllegalStateException e) {
				calls.add("exception");
			}
			assertThat(calls).containsExactly("close null", "exception");
		}
	}

	@TestWithProfiles({ TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.contains("calls.add(\"ok\");");
	}
}
