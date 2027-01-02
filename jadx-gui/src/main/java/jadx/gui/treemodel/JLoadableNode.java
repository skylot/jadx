package jadx.gui.treemodel;

import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import jadx.api.gui.task.IBackgroundTask;
import jadx.api.gui.tree.ILoadableTreeNode;

public abstract class JLoadableNode extends JNode implements ILoadableTreeNode {
	private static final long serialVersionUID = 5543590584166374958L;

	public abstract @Nullable IBackgroundTask getLoadTask();

	@Override
	public @Nullable JNode searchNode(Predicate<JNode> filter) {
		loadNode();
		return super.searchNode(filter);
	}

	@Override
	public @Nullable JNode searchDepthNode(Predicate<JNode> filter) {
		loadNode();
		return super.searchDepthNode(filter);
	}

	@Override
	public @Nullable JNode removeNode(Predicate<JNode> filter) {
		loadNode();
		return super.removeNode(filter);
	}
}
