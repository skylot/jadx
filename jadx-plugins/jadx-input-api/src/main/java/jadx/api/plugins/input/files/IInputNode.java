package jadx.api.plugins.input.files;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import org.jetbrains.annotations.Nullable;

/**
 * Node in a lazy input file tree shared across {@code JadxInputCodeLoader} plugins.
 */
public interface IInputNode {
	String getName();

	String getFullPath();

	boolean isDirectory();

	long getSize();

	/**
	 * Underlying filesystem path when this node represents a top-level input file or directory,
	 * or {@code null} for virtual/archive entries.
	 */
	@Nullable
	Path getSourcePath();

	default List<IInputNode> getChildren() {
		return Collections.emptyList();
	}
}
