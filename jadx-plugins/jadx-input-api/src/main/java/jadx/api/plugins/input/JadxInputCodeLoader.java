package jadx.api.plugins.input;

import jadx.api.plugins.input.files.IInputFileTree;

/**
 * Code input loader that reads from a pre-parsed lazy input file tree
 * (with ZIP archives indexed once and shared across plugins).
 */
public interface JadxInputCodeLoader {
	ICodeLoader loadInputTree(IInputFileTree inputTree);
}
