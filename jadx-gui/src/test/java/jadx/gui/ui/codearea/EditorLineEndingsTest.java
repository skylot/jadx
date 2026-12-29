package jadx.gui.ui.codearea;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.Token;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EditorLineEndingsTest {

	@Test
	void javaCode() {
		checkWindowsLineEndings(SyntaxConstants.SYNTAX_STYLE_JAVA);
	}

	@Test
	void smali() {
		checkWindowsLineEndings(AbstractCodeArea.SYNTAX_STYLE_SMALI);
	}

	@Test
	void bytecode() {
		checkWindowsLineEndings(SyntaxConstants.SYNTAX_STYLE_ASSEMBLER_6502);
	}

	@Test
	void resources() {
		checkWindowsLineEndings(SyntaxConstants.SYNTAX_STYLE_XML);
		checkWindowsLineEndings(SyntaxConstants.SYNTAX_STYLE_JSON);
		checkWindowsLineEndings(SyntaxConstants.SYNTAX_STYLE_HTML);
		checkWindowsLineEndings(SyntaxConstants.SYNTAX_STYLE_JAVASCRIPT);
		checkWindowsLineEndings(SyntaxConstants.SYNTAX_STYLE_CSS);
		checkWindowsLineEndings(SyntaxConstants.SYNTAX_STYLE_YAML);
		checkWindowsLineEndings(SyntaxConstants.SYNTAX_STYLE_PROPERTIES_FILE);
	}

	private static void checkWindowsLineEndings(String syntaxStyle) {
		RSyntaxTextArea area = new RSyntaxTextArea();
		area.setSyntaxEditingStyle(syntaxStyle);
		area.setText("first\r\n\r\nlast\r\n");
		assertThat(area.getLineCount()).isEqualTo(4);
		for (int line = 0; line < area.getLineCount(); line++) {
			Token token = area.getTokenListForLine(line);
			assertThat(token).as("style %s, line %d", syntaxStyle, line).isNotNull();
		}
		assertThat(area.getTokenListForLine(0).getLexeme()).startsWith("first");
	}
}
