package jadx.core.xmlgen.entry;

import java.util.Map;

import org.junit.jupiter.api.Test;

import jadx.core.utils.android.AndroidResourcesMap;
import jadx.core.xmlgen.BinaryXMLStrings;
import jadx.core.xmlgen.ParserConstants;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

class ValuesParserTest extends ParserConstants {

	@Test
	void testResMapLoad() {
		Map<Integer, String> androidResMap = AndroidResourcesMap.getMap();
		assertThat(androidResMap).isNotNull().isNotEmpty();
	}

	/**
	 * Shared libraries use package id 0 and dynamic types for own resources
	 */
	@Test
	void testDynamicAttribute() {
		ValuesParser parser = new ValuesParser(new BinaryXMLStrings(), Map.of(0x00010000, "attr/myColor"));
		assertThat(parser.decodeValue(TYPE_DYNAMIC_ATTRIBUTE, 0x00010000)).isEqualTo("?attr/myColor");
		assertThat(parser.decodeValue(TYPE_DYNAMIC_ATTRIBUTE, 0x01010435)).isEqualTo("?android:attr/colorAccent");
	}

	@Test
	void testDynamicAttributeSameAsAttribute() {
		ValuesParser parser = new ValuesParser(new BinaryXMLStrings(), Map.of(0x7f010000, "attr/myColor"));
		for (int id : new int[] { 0x7f010000, 0x01010435, 0x7f019999 }) {
			assertThat(parser.decodeValue(TYPE_DYNAMIC_ATTRIBUTE, id))
					.isEqualTo(parser.decodeValue(TYPE_ATTRIBUTE, id));
		}
	}
}
