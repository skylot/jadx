package jadx.api.plugins.input;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import jadx.api.plugins.input.files.IInputFileTree;
import jadx.api.plugins.input.files.IInputNode;

public interface JadxCodeInput {
	ICodeLoader loadFiles(List<Path> input);

	/**
	 * Load code from a pre-parsed lazy input file tree (with ZIP archives already indexed).
	 * Delegates to {@link #loadFiles(List)} by default using each root's {@code sourcePath},
	 * so archive-entry patches only apply to plugins that override this method.
	 */
	default ICodeLoader loadInputTree(IInputFileTree inputTree) {
		List<Path> paths = new ArrayList<>();
		for (IInputNode root : inputTree.getRoots()) {
			if (root.getSourcePath() != null) {
				paths.add(root.getSourcePath());
			}
		}
		return loadFiles(paths);
	}
}
