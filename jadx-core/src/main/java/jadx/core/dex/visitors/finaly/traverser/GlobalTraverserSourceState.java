package jadx.core.dex.visitors.finaly.traverser;

import java.util.Set;

import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.utils.ListUtils;

/**
 * A state used by the traverser controller for storing information regarding an entire path to
 * take during traversal. This should be static amongst all states following the same path.
 */
public final class GlobalTraverserSourceState {

	private final Set<BlockNode> containedBlocks;

	public GlobalTraverserSourceState(Set<BlockNode> containedBlocks) {
		this.containedBlocks = containedBlocks;
	}

	public boolean isBlockContained(BlockNode block) {
		return containedBlocks.contains(block);
	}

	public Set<BlockNode> getContainedBlocks() {
		return containedBlocks;
	}

	/**
	 * Check that all other blocks don't contain instructions, except the 'throw' at the end of a
	 * handler
	 */
	public boolean isOnlyBlockWithCode(BlockNode block) {
		return containedBlocks.stream().allMatch(b -> b == block
				|| !ListUtils.anyMatch(b.getInstructions(), insn -> insn.getType() != InsnType.THROW));
	}
}
