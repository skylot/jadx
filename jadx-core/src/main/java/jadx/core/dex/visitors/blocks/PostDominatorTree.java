package jadx.core.dex.visitors.blocks;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.EmptyBitSet;
import jadx.core.utils.ListUtils;

public class PostDominatorTree {

	public static void compute(MethodNode mth) {
		if (!mth.contains(AFlag.COMPUTE_POST_DOM)) {
			return;
		}
		try {
			int mthBlocksCount = mth.getBasicBlocks().size();
			List<BlockNode> sorted = new ArrayList<>(mthBlocksCount);
			BlockUtils.visitReverseDFS(mth, sorted::add);
			// temporary set block positions to match reverse sorted order
			// save old positions for later remapping
			int blocksCount = sorted.size();
			int[] posMapping = new int[mthBlocksCount];
			for (int i = 0; i < blocksCount; i++) {
				posMapping[i] = sorted.get(i).getPos();
			}
			BlockNode.updateBlockPositions(sorted);

			BlockNode[] postDoms = DominatorTree.build(sorted, getSuccessorsFunc(sorted, mthBlocksCount));
			BlockNode firstBlock = sorted.get(0);
			firstBlock.setPostDoms(EmptyBitSet.EMPTY);
			firstBlock.setIPostDom(null);
			for (int i = 1; i < blocksCount; i++) {
				BlockNode block = sorted.get(i);
				BlockNode iPostDom = postDoms[i];
				block.setIPostDom(iPostDom);
				BitSet postDomBS = DominatorTree.collectDoms(postDoms, iPostDom);
				block.setPostDoms(postDomBS);
			}
			for (int i = 1; i < blocksCount; i++) {
				BlockNode block = sorted.get(i);
				BitSet bs = new BitSet(blocksCount);
				block.getPostDoms().stream().forEach(n -> bs.set(posMapping[n]));
				bs.clear(posMapping[i]);
				block.setPostDoms(bs);
			}
			// check for missing blocks in 'sorted' list
			// can be caused by infinite loops
			int blocksDelta = mthBlocksCount - blocksCount;
			if (blocksDelta != 0) {
				int insnsCount = 0;
				for (BlockNode block : mth.getBasicBlocks()) {
					if (block.getPostDoms() == null) {
						block.setPostDoms(EmptyBitSet.EMPTY);
						block.setIPostDom(null);
						insnsCount += block.getInstructions().size();
					}
				}
				mth.addInfoComment("Infinite loop detected, blocks: " + blocksDelta + ", insns: " + insnsCount);
			}
		} catch (StackOverflowError | Exception e) {
			// show error as a warning because this info not always used
			mth.addWarnComment("Failed to build post-dominance tree", e);
		} finally {
			// revert block positions change
			mth.updateBlockPositions();
		}
	}

	/**
	 * Blocks from infinite loops can't reach method exit and will be missing in 'sorted' list.
	 * Such blocks don't have correct position, so exclude them from successors.
	 * Successors are calculated once for every block, because this function is called very often.
	 */
	private static Function<BlockNode, List<BlockNode>> getSuccessorsFunc(List<BlockNode> sorted, int mthBlocksCount) {
		if (sorted.size() == mthBlocksCount) {
			return BlockNode::getSuccessors;
		}
		Set<BlockNode> reachable = new HashSet<>(sorted);
		List<List<BlockNode>> successors = new ArrayList<>(sorted.size());
		for (BlockNode block : sorted) {
			successors.add(ListUtils.filter(block.getSuccessors(), reachable::contains));
		}
		return block -> successors.get(block.getPos());
	}
}
