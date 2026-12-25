package jadx.api.plugins.gui;

import java.util.Objects;

import org.jetbrains.annotations.Nullable;

import jadx.api.metadata.ICodeNodeRef;

/**
 * Single rename or reset entry for {@link JadxGuiContext#applyNodeRenames(java.util.List)}.
 */
public final class BatchRenameRequest {
	private final ICodeNodeRef node;
	private final @Nullable String newName;
	private final boolean reset;

	private BatchRenameRequest(ICodeNodeRef node, @Nullable String newName, boolean reset) {
		this.node = Objects.requireNonNull(node, "node must not be null");
		this.newName = newName;
		this.reset = reset;
	}

	/**
	 * Rename the given node to {@code newName}. An empty name resets the alias.
	 */
	public static BatchRenameRequest rename(ICodeNodeRef node, String newName) {
		Objects.requireNonNull(newName, "newName must not be null");
		return new BatchRenameRequest(node, newName, newName.isEmpty());
	}

	/**
	 * Reset any user rename on the given node.
	 */
	public static BatchRenameRequest reset(ICodeNodeRef node) {
		return new BatchRenameRequest(node, null, true);
	}

	public ICodeNodeRef getNode() {
		return node;
	}

	public @Nullable String getNewName() {
		return newName;
	}

	public boolean isReset() {
		return reset;
	}
}
