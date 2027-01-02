package jadx.plugins.input.aab.parsers;

import org.junit.jupiter.api.Test;

import com.android.aapt.Resources;

import static org.assertj.core.api.Assertions.assertThat;

class CommonProtoParserTest {

	@Test
	void testShortColorWithAlpha() {
		checkArgb4(0x88ff0000, "#88ff0000");
		// leading zeros are part of alpha channel
		checkArgb4(0x00ff88cc, "#00ff88cc");
		checkArgb4(0x00000000, "#00000000");
	}

	private static void checkArgb4(int data, String expected) {
		Resources.Primitive prim = Resources.Primitive.newBuilder().setColorArgb4Value(data).build();
		Resources.Item item = Resources.Item.newBuilder().setPrim(prim).build();
		assertThat(new CommonProtoParser().parse(item)).isEqualTo(expected);
	}
}
