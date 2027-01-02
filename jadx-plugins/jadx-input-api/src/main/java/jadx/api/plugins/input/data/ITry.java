package jadx.api.plugins.input.data;

public interface ITry {
	ICatch getCatch();

	int getStartOffset();

	/**
	 * Offset of the last covered code unit (inclusive)
	 */
	int getEndOffset();
}
