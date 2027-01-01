package jadx.tests.integration.jbc;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Value of 'long' and 'double' assignments: compiled to 'dup2' in java bytecode
 */
public class TestDup2Wide extends IntegrationTest {

	@SuppressWarnings({ "checkstyle:InnerAssignment", "UnusedAssignment" })
	public static class TestCls {
		private static long counter;
		private String log = "";

		public long returnAssign(long a, int b) {
			long res = 0;
			try {
				return res = sum(a, b);
			} finally {
				log += "close ";
			}
		}

		public boolean assignInCondition(double a, int b, int c) {
			double res;
			if ((res = mul(a, b, c)) > 5) {
				log += "big" + res + ' ';
				return true;
			}
			return false;
		}

		public long assignInArg(long a, int b, int c) {
			long tmp;
			long res = sum(sum(a, b), (int) (tmp = sum(a, c)));
			return res * 100 + tmp;
		}

		public long postIncrement(long a, int b) {
			long num = sum(a, b);
			return sum(num++, b) * 100 + num;
		}

		public static long nextId(long a, int b) {
			check(a, b, b);
			return counter++;
		}

		private static void check(long a, int b, int c) {
			if (a < b + c) {
				throw new IllegalArgumentException();
			}
		}

		private long sum(long a, int b) {
			return a + b;
		}

		private double mul(double a, int b, int c) {
			return a * b * c;
		}

		public void check() {
			assertThat(returnAssign(40, 2)).isEqualTo(42);
			assertThat(log).isEqualTo("close ");
			log = "";
			assertThat(assignInCondition(1.5, 2, 3)).isTrue();
			assertThat(log).isEqualTo("big9.0 ");
			assertThat(assignInCondition(1.5, 2, 1)).isFalse();
			assertThat(assignInArg(1, 2, 3)).isEqualTo(704);
			assertThat(postIncrement(5, 2)).isEqualTo(908);
			counter = 7;
			assertThat(nextId(20, 2)).isEqualTo(7);
			assertThat(counter).isEqualTo(8);
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void test() {
		assertThat(getClassNode(TestCls.class)).code();
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA8, TestProfile.JAVA21 })
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class)).code();
	}
}
