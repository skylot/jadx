package jadx.core.xmlgen;

import org.junit.jupiter.api.Test;

import static jadx.core.xmlgen.XmlGenUtils.decodeComplex;
import static jadx.core.xmlgen.XmlGenUtils.floatToString;
import static org.assertj.core.api.Assertions.assertThat;

class XmlGenUtilsTest {

	@Test
	void testFloatToString() {
		assertThat(floatToString(0f)).isEqualTo("0");
		assertThat(floatToString(-0f)).isEqualTo("0");
		assertThat(floatToString(1f)).isEqualTo("1");
		assertThat(floatToString(100f)).isEqualTo("100");
		assertThat(floatToString(0.1f)).isEqualTo("0.1");
		assertThat(floatToString(-12.5f)).isEqualTo("-12.5");
	}

	@Test
	void testBigFloatToString() {
		assertThat(floatToString(1234.5f)).isEqualTo("1234.5");
		assertThat(floatToString(-1234567.5f)).isEqualTo("-1234567.5");
		assertThat(floatToString(1e10f)).isEqualTo("10000000000");
		assertThat(floatToString(-1e10f)).isEqualTo("-10000000000");
	}

	@Test
	void testSmallFloatToString() {
		assertThat(floatToString(0.00001f)).isEqualTo("0.00001");
		assertThat(floatToString(0.123456f)).isEqualTo("0.123456");
	}

	@Test
	void testFloatToStringKeepsValue() {
		float[] values = { 1 / 3f, 16777216f, Float.MIN_VALUE, Float.MIN_NORMAL, Float.MAX_VALUE, -Float.MAX_VALUE };
		for (float value : values) {
			assertThat(Float.parseFloat(floatToString(value))).isEqualTo(value);
		}
	}

	@Test
	void testNotFiniteFloatToString() {
		assertThat(floatToString(Float.NaN)).isEqualTo("NaN");
		assertThat(floatToString(Float.POSITIVE_INFINITY)).isEqualTo("Infinity");
		assertThat(floatToString(Float.NEGATIVE_INFINITY)).isEqualTo("-Infinity");
	}

	@Test
	void testDecodeComplex() {
		assertThat(decodeComplex(0x1001, false)).isEqualTo("16dp");
		assertThat(decodeComplex(0xfffff001, false)).isEqualTo("-16dp");
		assertThat(decodeComplex(0x0c4ccd21, false)).isEqualTo("24.6dp");
		assertThat(decodeComplex(0x02694011, false)).isEqualTo("1234.5dp");
		assertThat(decodeComplex(0xfd96c011, false)).isEqualTo("-1234.5dp");
		assertThat(decodeComplex(0x40000030, true)).isEqualTo("50%");
		assertThat(decodeComplex(0x06300020, true)).isEqualTo("1237.5%");
	}
}
