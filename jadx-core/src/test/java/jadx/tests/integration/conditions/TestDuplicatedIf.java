package jadx.tests.integration.conditions;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestDuplicatedIf extends IntegrationTest {

	public static class TestCls {
		private String report;

		public String test(String name, boolean log) {
			try {
				return load(name);
			} catch (IllegalStateException e) {
				if (name.isEmpty()) {
					try {
						return load("default");
					} catch (IllegalStateException ex) {
						// ignore
					}
				}
			} finally {
				if (log) {
					report(name);
				}
			}
			return null;
		}

		private String load(String name) {
			throw new IllegalStateException(name);
		}

		private void report(String name) {
			report = name;
		}

		public void check() {
			test("a", true);
			assertThat(report).isEqualTo("a");
			test("b", false);
			assertThat(report).isEqualTo("a");
		}
	}

	@TestWithProfiles({ TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		allowWarnInCode(); // 'if (log)' block is duplicated
		assertThat(getClassNode(TestCls.class))
				.code()
				.countString(2, "if (!log) {");
	}
}
