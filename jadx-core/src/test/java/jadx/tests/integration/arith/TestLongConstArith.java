package jadx.tests.integration.arith;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestLongConstArith extends IntegrationTest {

	public static class TestCls {
		private final long field = 1L << getShift();

		public int getShift() {
			return 40;
		}

		public long shl(int i) {
			return 1L << i;
		}

		public long shr(int i) {
			return 5000000000L >> i;
		}

		public long ushr(int i) {
			return Long.MIN_VALUE >>> i;
		}

		public boolean isBitSet(boolean force, long flags, int i) {
			return force || (flags & (1L << i)) != 0;
		}

		public long shiftConst() {
			long l = 1;
			l <<= 40;
			return l;
		}

		public long mulConst() {
			long l = 2000000000;
			return l * 3;
		}

		public int shlInt(int i) {
			return 1 << i;
		}

		public void check() {
			assertThat(field).isEqualTo(1099511627776L);
			assertThat(shl(40)).isEqualTo(1099511627776L);
			assertThat(shr(1)).isEqualTo(2500000000L);
			assertThat(ushr(3)).isEqualTo(1152921504606846976L);
			assertThat(isBitSet(false, 1099511627776L, 40)).isTrue();
			assertThat(isBitSet(false, 1099511627776L, 8)).isFalse();
			assertThat(shiftConst()).isEqualTo(1099511627776L);
			assertThat(mulConst()).isEqualTo(6000000000L);
			assertThat(shlInt(40)).isEqualTo(256);
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("field = 1L << getShift();")
				.containsOne("return 1L << i;")
				.containsOne("return 5000000000L >> i;")
				.containsOne("return Long.MIN_VALUE >>> i;")
				.containsOne("(1L << i)")
				.containsOne("return 1 << i;");
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void testNoDebug() {
		noDebugInfo();
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return 1L << i;")
				.containsOne("return 1 << i;");
	}
}
