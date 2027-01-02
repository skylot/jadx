package jadx.tests.integration.types;

import jadx.tests.api.IntegrationTest;
import jadx.tests.api.extensions.profiles.TestProfile;
import jadx.tests.api.extensions.profiles.TestWithProfiles;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

/**
 * Type of the other operand can be too small for a literal value.
 */
public class TestLiteralTypeRange extends IntegrationTest {

	@SuppressWarnings("unused")
	public static class TestCls {
		public static final byte BYTE_MAX = -1;
		public static final short SHORT_MAX = -1;
		public static final short SHORT_FLAG = 0x4000;
		public static final char BIG_CHAR = (char) 0xfffe;
		public static final int INT_MASK = 0xfff0;
		public static final int INT_LOW_BITS = (int) 5000000000L;

		private byte b = -2;
		private short s = -3;
		private char c = 'a';

		public int byteMask() {
			return b & 255;
		}

		public int shortMask() {
			return s & 65535;
		}

		public int shortAdd() {
			return s + 65535;
		}

		public int shortHighBit() {
			return s & 32768;
		}

		public int charMul() {
			return c * -16;
		}

		public int intConst() {
			return s & INT_MASK;
		}

		public int shortConst() {
			return s & SHORT_FLAG;
		}

		public int digit() {
			return c - '0';
		}

		public long longShift(int i) {
			return 5000000000L >> i;
		}

		public char[] charArray() {
			return new char[] { 'a', BIG_CHAR, 'b', 'c' };
		}

		public void check() {
			assertThat(byteMask()).isEqualTo(254);
			assertThat(shortMask()).isEqualTo(65533);
			assertThat(shortAdd()).isEqualTo(65532);
			assertThat(shortHighBit()).isEqualTo(32768);
			assertThat(charMul()).isEqualTo(-1552);
			assertThat(intConst()).isEqualTo(65520);
			assertThat(shortConst()).isEqualTo(16384);
			assertThat(digit()).isEqualTo(49);
			assertThat(longShift(1)).isEqualTo(2500000000L);
			assertThat(charArray()).isEqualTo(new char[] { 'a', (char) 0xfffe, 'b', 'c' });
		}
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11, TestProfile.JAVA11 })
	public void test() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return this.b & 255;")
				.containsOne("return this.s & 65535;")
				.containsOne("return this.s + 65535;")
				.containsOne("return this.s & 32768;")
				.containsOne("return this.c * (-16);")
				.containsOne("return this.s & INT_MASK;")
				.containsOne("return 5000000000L >> i;");
	}

	@TestWithProfiles({ TestProfile.DX_J8, TestProfile.D8_J11 })
	public void testKeepNarrowType() {
		assertThat(getClassNode(TestCls.class))
				.code()
				.containsOne("return this.s & SHORT_FLAG;")
				.containsOne("return this.c - '0';")
				.containsOne("return new char[]{'a', BIG_CHAR, 'b', 'c'};");
	}
}
