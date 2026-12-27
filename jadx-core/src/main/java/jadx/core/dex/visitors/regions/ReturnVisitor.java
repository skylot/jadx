package jadx.core.dex.visitors.regions;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Set;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.IBlock;
import jadx.core.dex.nodes.IBranchRegion;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.regions.SwitchRegion;
import jadx.core.dex.regions.loops.LoopRegion;
import jadx.core.dex.visitors.AbstractVisitor;
import jadx.core.utils.exceptions.JadxException;
import jadx.core.utils.exceptions.JadxRuntimeException;

/**
 * Remove unnecessary return instructions for void methods
 */
public class ReturnVisitor extends AbstractVisitor {

	@Override
	public void visit(MethodNode mth) throws JadxException {
		if (mth.isVoidReturn()) {
			ReturnRemoverVisitor visitor = new ReturnRemoverVisitor();
			DepthRegionTraversal.traverse(mth, visitor);
			visitor.removeReturns();
		}
	}

	private static final class ReturnRemoverVisitor extends TracedRegionVisitor {
		private final Map<BlockNode, List<IRegion>> unneeded = new LinkedHashMap<>();
		private final Set<BlockNode> needed = new HashSet<>();

		@Override
		public boolean enterRegion(MethodNode mth, IRegion region) {
			super.enterRegion(mth, region);
			return !(region instanceof SwitchRegion);
		}

		@Override
		public void processBlockTraced(MethodNode mth, IBlock container, IRegion currentRegion) {
			if (container.getClass() != BlockNode.class) {
				return;
			}
			BlockNode block = (BlockNode) container;
			if (block.contains(AFlag.RETURN)) {
				List<InsnNode> insns = block.getInstructions();
				if (insns.size() == 1
						&& blockNotInLoop(mth, block)
						&& noTrailInstructions(block)) {
					unneeded.computeIfAbsent(block, b -> new ArrayList<>()).add(currentRegion);
				} else {
					needed.add(block);
				}
			}
		}

		/**
		 * Same block can be used in several regions: keep instruction if it is needed in one of them
		 */
		private void removeReturns() {
			unneeded.forEach((block, regions) -> {
				if (needed.contains(block)) {
					for (IRegion region : regions) {
						// list of branches can't be changed, not needed 'return' is ok there
						if (!(region instanceof IBranchRegion)) {
							region.getSubBlocks().remove(block);
						}
					}
				} else {
					block.getInstructions().remove(0);
					block.remove(AFlag.RETURN);
				}
			});
		}

		private boolean blockNotInLoop(MethodNode mth, BlockNode block) {
			if (mth.getLoopsCount() == 0) {
				return true;
			}
			if (mth.getLoopForBlock(block) != null) {
				return false;
			}
			for (IRegion region : getRegionStack()) {
				if (region.getClass() == LoopRegion.class) {
					return false;
				}
			}
			return true;
		}

		/**
		 * Check that there are no code after this block in regions structure
		 */
		private boolean noTrailInstructions(BlockNode block) {
			IContainer curContainer = block;
			for (IRegion region : getRegionStack()) {
				// ignore paths on other branches
				if (region instanceof IBranchRegion) {
					curContainer = region;
					continue;
				}
				List<IContainer> subBlocks = region.getSubBlocks();
				if (!subBlocks.isEmpty()) {
					ListIterator<IContainer> itSubBlock = subBlocks.listIterator(subBlocks.size());
					while (itSubBlock.hasPrevious()) {
						IContainer subBlock = itSubBlock.previous();
						if (subBlock == curContainer) {
							break;
						} else if (!isEmpty(subBlock)) {
							return false;
						}
					}
				}
				curContainer = region;
			}
			return true;
		}

		/**
		 * Check if container not contains instructions,
		 * don't count one 'return' instruction (it will be removed later).
		 */
		private static boolean isEmpty(IContainer container) {
			if (container instanceof IBlock) {
				IBlock block = (IBlock) container;
				return block.getInstructions().isEmpty() || block.contains(AFlag.RETURN);
			} else if (container instanceof IRegion) {
				IRegion region = (IRegion) container;
				for (IContainer block : region.getSubBlocks()) {
					if (!isEmpty(block)) {
						return false;
					}
				}
				return true;
			} else {
				throw new JadxRuntimeException("Unknown container type: " + container.getClass());
			}
		}
	}
}
