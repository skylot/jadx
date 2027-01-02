package jadx.api.gui.editor;

import java.util.Objects;

import org.jetbrains.annotations.Nullable;

import jadx.api.metadata.ICodeNodeRef;

/**
 * Read-only snapshot of the active code editor's selection and caret state.
 * For code views, offsets match the underlying class code metadata positions.
 */
public final class EditorState {
	private final @Nullable ICodeNodeRef node;
	private final String viewName;
	private final String selectedText;
	private final int caretOffset;
	private final int selectionStart;
	private final int selectionEnd;

	public EditorState(@Nullable ICodeNodeRef node, String viewName, String selectedText,
			int caretOffset, int selectionStart, int selectionEnd) {
		this.node = node;
		this.viewName = Objects.requireNonNull(viewName, "viewName");
		this.selectedText = selectedText == null ? "" : selectedText;
		this.caretOffset = caretOffset;
		this.selectionStart = selectionStart;
		this.selectionEnd = selectionEnd;
	}

	public @Nullable ICodeNodeRef getNode() {
		return node;
	}

	public String getViewName() {
		return viewName;
	}

	/**
	 * Selected text, or empty string if nothing is selected.
	 */
	public String getSelectedText() {
		return selectedText;
	}

	public int getCaretOffset() {
		return caretOffset;
	}

	public int getSelectionStart() {
		return selectionStart;
	}

	public int getSelectionEnd() {
		return selectionEnd;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof EditorState)) {
			return false;
		}
		EditorState that = (EditorState) o;
		return caretOffset == that.caretOffset
				&& selectionStart == that.selectionStart
				&& selectionEnd == that.selectionEnd
				&& Objects.equals(node, that.node)
				&& viewName.equals(that.viewName)
				&& selectedText.equals(that.selectedText);
	}

	@Override
	public int hashCode() {
		return Objects.hash(node, viewName, selectedText, caretOffset, selectionStart, selectionEnd);
	}

	@Override
	public String toString() {
		return "EditorState{"
				+ "node=" + node
				+ ", viewName='" + viewName + '\''
				+ ", selectedTextLength=" + selectedText.length()
				+ ", caretOffset=" + caretOffset
				+ ", selectionStart=" + selectionStart
				+ ", selectionEnd=" + selectionEnd
				+ '}';
	}
}
