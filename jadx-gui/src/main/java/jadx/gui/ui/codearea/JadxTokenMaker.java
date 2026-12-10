package jadx.gui.ui.codearea;

import javax.swing.text.Segment;

import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rsyntaxtextarea.TokenImpl;
import org.fife.ui.rsyntaxtextarea.TokenMap;
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.fife.ui.rsyntaxtextarea.modes.JavaTokenMaker;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.JavaClass;
import jadx.api.JavaMethod;
import jadx.api.JavaNode;

public final class JadxTokenMaker extends JavaTokenMaker {
	private static final Logger LOG = LoggerFactory.getLogger(JadxTokenMaker.class);

	private final CodeArea codeArea;

	public JadxTokenMaker(CodeArea codeArea) {
		this.codeArea = codeArea;
	}

	@Override
	public Token getTokenList(Segment text, int initialTokenType, int startOffset) {
		if (codeArea.isDisposed()) {
			return new TokenImpl();
		}
		try {
			Token tokens = super.getTokenList(text, initialTokenType, startOffset);
			if (tokens != null && tokens.getType() != TokenTypes.NULL) {
				processTokens(tokens);
			}
			return tokens;
		} catch (Throwable e) { // JavaTokenMaker throws 'java.lang.Error' if failed to parse input string
			LOG.error("Process tokens failed for text: {}", text, e);
			return new TokenImpl();
		}
	}

	private void processTokens(Token tokens) {
		Token prev = null;
		Token current = tokens;
		while (current != null && current.getType() != TokenTypes.NULL) {
			switch (current.getType()) {
				case TokenTypes.RESERVED_WORD:
				case TokenTypes.RESERVED_WORD_2:
				case TokenTypes.DATA_TYPE:
					fixContextualKeyword(current);
					break;

				default:
					break;
			}
			if (prev != null) {
				switch (current.getType()) {
					case TokenTypes.FUNCTION:
						fixIdentifierWithTheSameNameAsJavaLangClass(current);
						break;

					case TokenTypes.IDENTIFIER:
						current = mergeLongClassNames(prev, current, false);
						break;

					case TokenTypes.ANNOTATION:
						current = mergeLongClassNames(prev, current, true);
						break;

					default:
						break;
				}
			}
			prev = current;
			current = current.getNextToken();
		}
	}

	private static final TokenMap CONTEXTUAL_KEYWORDS = buildContextualKeywordsMap();

	private static TokenMap buildContextualKeywordsMap() {
		TokenMap map = new TokenMap();
		String[] keywords = {
				"exports", "module", "non-sealed", "open", "opens", "permits", "provides", "record",
				"requires", "sealed", "to", "transitive", "uses", "var", "with", "yield"
		};
		for (String keyword : keywords) {
			map.put(keyword, TokenTypes.IDENTIFIER);
		}
		return map;
	}

	static void fixContextualKeyword(Token token) {
		char[] text = token.getTextArray();
		int len = token.length();
		if (text == null || len <= 0) {
			return;
		}
		int offset = token.getTextOffset();
		if (CONTEXTUAL_KEYWORDS.get(text, offset, offset + len - 1) != -1) {
			token.setType(TokenTypes.IDENTIFIER);
		}
	}

	private void fixIdentifierWithTheSameNameAsJavaLangClass(Token token) {
		JavaNode identifier = codeArea.getJavaNodeAtOffset(token.getTextOffset());
		if (identifier == null) {
			return;
		}
		String lexeme = token.getLexeme();
		if (lexeme.equals(identifier.getName())) {
			token.setType(TokenTypes.IDENTIFIER);
			return;
		}
		if (identifier instanceof JavaMethod) {
			JavaClass javaCls = identifier.getDeclaringClass();
			if (lexeme.equals(javaCls.getName())) {
				token.setType(TokenTypes.IDENTIFIER);
			}
		}
	}

	@NotNull
	private Token mergeLongClassNames(Token prev, Token current, boolean annotation) {
		int offset = current.getTextOffset();
		if (annotation) {
			offset++;
		}
		JavaClass javaCls = codeArea.getJavaClassIfAtPos(offset);
		if (javaCls != null) {
			String name = javaCls.getName();
			String lexeme = current.getLexeme();
			if (annotation && lexeme.length() > 1) {
				lexeme = lexeme.substring(1);
			}
			if (!lexeme.equals(name) && isClassNameStart(javaCls, lexeme)) {
				// try to replace long class name with one token
				Token replace = concatTokensUntil(current, name);
				if (replace != null && prev instanceof TokenImpl) {
					TokenImpl impl = ((TokenImpl) prev);
					impl.setNextToken(replace);
					current = replace;
				}
			}
		}
		return current;
	}

	private boolean isClassNameStart(JavaNode javaNode, String lexeme) {
		if (javaNode.getFullName().startsWith(lexeme)) {
			// full class name
			return true;
		}
		if (javaNode.getTopParentClass().getName().startsWith(lexeme)) {
			// inner class references from parent class
			return true;
		}
		return false;
	}

	@Nullable
	private Token concatTokensUntil(Token start, String endText) {
		StringBuilder sb = new StringBuilder();
		Token current = start;
		while (current != null && current.getType() != TokenTypes.NULL) {
			String text = current.getLexeme();
			if (text != null) {
				sb.append(text);
				if (text.equals(endText)) {
					char[] line = sb.toString().toCharArray();
					TokenImpl token = new TokenImpl(line, 0, line.length - 1, start.getOffset(),
							start.getType(), start.getLanguageIndex());
					token.setNextToken(current.getNextToken());
					return token;
				}
			}
			current = current.getNextToken();
		}
		return null;
	}
}
