package jadx.gui.utils;

import java.awt.Color;

import javax.swing.UIManager;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UiUtilsTest {

	@Test
	void testFadeHtmlUsesThemeColor() {
		Object prev = UIManager.get("Label.disabledForeground");
		try {
			UIManager.put("Label.disabledForeground", new Color(0x12, 0x34, 0xAB));
			assertThat(UiUtils.fadeHtml("int"))
					.isEqualTo("<span style='color:#1234ab;'>int</span>");

			UIManager.put("Label.disabledForeground", new Color(0xAA, 0xBB, 0xCC));
			assertThat(UiUtils.fadeHtml("String"))
					.isEqualTo("<span style='color:#aabbcc;'>String</span>");
		} finally {
			UIManager.put("Label.disabledForeground", prev);
		}
	}
}
