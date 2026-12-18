package jadx.tests.integration.trycatch;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestTryCatchThrowInside extends IntegrationTest {

	public static class TestCls {
		public String test(int i) {
			StringBuilder sb = new StringBuilder();
			try {
				if (i == 1) {
					throw new IllegalStateException("bad");
				}
				sb.append("ok");
			} catch (IllegalStateException e) {
				sb.append(e.getMessage());
			}
			sb.append('.');
			return sb.toString();
		}

		public String testLoopContinue() {
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i < 3; i++) {
				try {
					if (i == 1) {
						throw new IllegalStateException("s" + i);
					}
					sb.append("ok").append(i);
				} catch (IllegalStateException e) {
					sb.append(e.getMessage());
					continue;
				}
				sb.append('.');
			}
			return sb.toString();
		}

		public String testLoopNoContinue() {
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i < 3; i++) {
				try {
					if (i == 1) {
						throw new IllegalStateException("s" + i);
					}
					sb.append("ok").append(i);
				} catch (IllegalStateException e) {
					sb.append(e.getMessage());
				}
				sb.append('.');
			}
			return sb.toString();
		}

		public String testTwoThrows(int i) {
			StringBuilder sb = new StringBuilder();
			try {
				if (i == 1) {
					throw new IllegalStateException("one");
				}
				if (i == 2) {
					throw new IllegalStateException("two");
				}
				sb.append("ok");
			} catch (IllegalStateException e) {
				sb.append(e.getMessage());
			}
			sb.append('.');
			return sb.toString();
		}

		public String testNestedTry(int i) {
			StringBuilder sb = new StringBuilder();
			try {
				try {
					if (i == 1) {
						throw new IllegalStateException("inner");
					}
					sb.append("ok");
				} catch (IllegalStateException e) {
					sb.append(e.getMessage());
				}
				sb.append('.');
			} catch (RuntimeException e) {
				sb.append("outer");
			}
			sb.append('!');
			return sb.toString();
		}

		public String testReturnInTry(int i) {
			StringBuilder sb = new StringBuilder();
			int x = 0;
			try {
				sb.append("start");
				if (i == 1) {
					return "early";
				}
				x = 1;
			} catch (IllegalStateException e) {
				sb.append(e.getMessage());
			}
			sb.append(x);
			return sb.toString();
		}

		public void check() {
			assertThat(test(0)).isEqualTo("ok.");
			assertThat(test(1)).isEqualTo("bad.");
			assertThat(testLoopContinue()).isEqualTo("ok0.s1ok2.");
			assertThat(testLoopNoContinue()).isEqualTo("ok0.s1.ok2.");
			assertThat(testTwoThrows(0)).isEqualTo("ok.");
			assertThat(testTwoThrows(1)).isEqualTo("one.");
			assertThat(testTwoThrows(2)).isEqualTo("two.");
			assertThat(testNestedTry(0)).isEqualTo("ok.!");
			assertThat(testNestedTry(1)).isEqualTo("inner.!");
			assertThat(testReturnInTry(0)).isEqualTo("start1");
			assertThat(testReturnInTry(1)).isEqualTo("early");
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("throw new IllegalStateException(\"bad\");")
				.countString(6, "sb.append(e.getMessage());");
	}
}
