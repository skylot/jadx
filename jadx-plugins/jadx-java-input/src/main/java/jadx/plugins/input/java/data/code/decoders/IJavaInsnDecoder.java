package jadx.plugins.input.java.data.code.decoders;

import jadx.plugins.input.java.data.code.CodeDecodeState;

public interface IJavaInsnDecoder {
	int CHANGE_INDEX_TYPE = 1;
	int CHANGE_OPCODE = 1 << 1;

	void decode(CodeDecodeState state);

	default void skip(CodeDecodeState state) {
	}

	/**
	 * Bit flags for instruction properties which can be changed by 'decode' method
	 */
	default int decodeSideEffects() {
		return 0;
	}
}
