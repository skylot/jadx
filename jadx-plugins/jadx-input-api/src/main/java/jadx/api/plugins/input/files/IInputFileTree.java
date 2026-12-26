package jadx.api.plugins.input.files;

import java.util.List;
import java.util.function.Consumer;

/**
 * Tree representation of all input files with ZIP archives indexed once and loaded lazily.
 * Plugins can inspect and patch this tree so downstream plugins reuse the parsed structure.
 */
public interface IInputFileTree {
	List<IInputNode> getRoots();

	void addRoot(IInputNode root);

	boolean replaceRoot(IInputNode oldRoot, IInputNode newRoot);

	void visitFiles(Consumer<IInputFile> visitor);
}
