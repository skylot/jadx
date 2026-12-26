package jadx.tests.integration.variables;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestSwapVariables extends IntegrationTest {

	public static class TestCls {
		public static String swap(char start, char end) {
			if (start > end) {
				char tmp = start;
				start = end;
				end = tmp;
			}
			return start + "-" + end;
		}

		public static int rotate(int a, int b, int c) {
			if (a > c) {
				int tmp = a;
				a = b;
				b = c;
				c = tmp;
			}
			return a * 10000 + b * 100 + c;
		}

		public static int useAfterMerge(int a, int b) {
			int copy = a;
			if (a < b) {
				a = b * 2;
			}
			return copy * 100 + a;
		}

		public static int useInLoop(int a, int count) {
			int copy = a;
			int sum = 0;
			for (int i = 0; i < count; i++) {
				sum = sum * 10 + copy;
				a += i;
			}
			return sum * 100 + a;
		}

		public void check() {
			assertThat(swap('a', 'z')).isEqualTo("a-z");
			assertThat(swap('z', 'a')).isEqualTo("a-z");
			assertThat(rotate(1, 2, 3)).isEqualTo(10203);
			assertThat(rotate(3, 2, 1)).isEqualTo(20103);
			assertThat(useAfterMerge(1, 2)).isEqualTo(104);
			assertThat(useAfterMerge(2, 1)).isEqualTo(202);
			assertThat(useInLoop(3, 3)).isEqualTo(33306);
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("char tmp = start;")
				.containsOne("int tmp = a;")
				.countString(2, "int copy = a;");
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8 })
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code();
	}
}
