package jadx.api.metadata.annotations;

import jadx.api.metadata.ICodeAnnotation;

/**
 * Distance from a goto operand to its label in the generated code.
 * A relative offset is preserved when code writers are combined.
 */
public final class CodeLabelRef implements ICodeAnnotation {
	private final int relativeOffset;

	public CodeLabelRef(int relativeOffset) {
		this.relativeOffset = relativeOffset;
	}

	public int getRelativeOffset() {
		return relativeOffset;
	}

	@Override
	public AnnType getAnnType() {
		return AnnType.CODE_LABEL_REF;
	}
}
