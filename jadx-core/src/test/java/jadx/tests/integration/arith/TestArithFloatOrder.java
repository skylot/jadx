package jadx.tests.integration.arith;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Float and double '+' and '*' are not associative: 'a + (b + c)' != 'a + b + c'
 */
public class TestArithFloatOrder extends IntegrationTest {

	public static class TestCls {
		public double testAdd(double a, double b, double c) {
			return a + (b + c);
		}

		public float testMul(float a, float b, float c) {
			return a * (b * c);
		}

		public double testMixed(double a, long b, long c) {
			return a * (b * c);
		}

		public double testLeft(double a, double b, double c) {
			return (a + b) + c;
		}

		public long testLong(long a, long b, long c) {
			return a + (b + c);
		}

		public void check() {
			assertThat(testAdd(1.0, 1.0E20, -1.0E20)).isEqualTo(1.0);
			assertThat(testMul(1.0E30f, 1.0E30f, 1.0E-30f)).isEqualTo(1.0E30f);
			assertThat(testMixed(2.0, Long.MAX_VALUE, 2)).isEqualTo(-4.0);
			assertThat(testLeft(1.0, 1.0E20, -1.0E20)).isEqualTo(0.0);
			assertThat(testLong(1, Long.MAX_VALUE, 1)).isEqualTo(Long.MIN_VALUE + 1);
		}
	}

	@TestWithProfiles({ TestProfile.D8_J11, TestProfile.JAVA8 })
	public void test() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return d + (d2 + d3);")
				.containsOne("return f * (f2 * f3);")
				.containsOne("return d * (j * j2);")
				.containsOne("return d + d2 + d3;")
				.containsOne("return j + j2 + j3;");
	}
}
