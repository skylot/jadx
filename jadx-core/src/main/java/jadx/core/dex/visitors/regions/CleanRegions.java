package jadx.core.dex.visitors.regions;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.IBlock;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.regions.Region;
import jadx.core.dex.regions.conditions.IfRegion;
import jadx.core.dex.regions.loops.LoopRegion;
import jadx.core.dex.visitors.AbstractVisitor;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.ListUtils;
import jadx.core.utils.RegionUtils;

public class CleanRegions extends AbstractVisitor {
	private static final IRegionVisitor REMOVE_REGION_VISITOR = new RemoveRegionVisitor();

	@Override
	public void visit(MethodNode mth) {
		process(mth);
	}

	public static void process(MethodNode mth) {
		if (mth.isNoCode() || mth.getBasicBlocks().isEmpty()) {
			return;
		}
		DepthRegionTraversal.traverse(mth, REMOVE_REGION_VISITOR);
	}

	private static class RemoveRegionVisitor extends AbstractRegionVisitor {
		@Override
		public boolean enterRegion(MethodNode mth, IRegion region) {
			if (region instanceof Region) {
				region.getSubBlocks().removeIf(RemoveRegionVisitor::canRemoveRegion);
			}
			return true;
		}

		@Override
		public void leaveRegion(MethodNode mth, IRegion region) {
			if (region instanceof Region) {
				for (IContainer container : new ArrayList<>(region.getSubBlocks())) {
					if (container instanceof IfRegion && isConditionNotGenerated((IfRegion) container)) {
						removeIf(mth, (Region) region, (IfRegion) container);
					}
				}
			}
		}

		/**
		 * Condition from the removed copy of 'finally' code selects only between copies of the same code:
		 * keep one of them, it can be a branch or the code after 'if'.
		 */
		private static void removeIf(MethodNode mth, Region region, IfRegion ifRegion) {
			RegionUtils.addToAll(mth, ifRegion, AFlag.ADDED_TO_REGION);
			List<IContainer> exitBranches = ListUtils.filter(ifRegion.getBranches(), RegionUtils::hasExitBlock);
			if (exitBranches.size() == 2 || (exitBranches.size() == 1 && !hasCodeAfter(region, ifRegion))) {
				region.replaceSubBlock(ifRegion, selectExitBranch(exitBranches));
			} else {
				region.getSubBlocks().remove(ifRegion);
			}
		}

		/**
		 * Prefer 'return' placed directly after the condition: other blocks can be used in several regions
		 */
		private static IContainer selectExitBranch(List<IContainer> exitBranches) {
			for (IContainer branch : exitBranches) {
				IBlock exitBlock = RegionUtils.getLastBlock(branch);
				if (exitBlock instanceof BlockNode
						&& ListUtils.allMatch(((BlockNode) exitBlock).getPredecessors(),
								b -> BlockUtils.checkLastInsnType(b, InsnType.IF))) {
					return branch;
				}
			}
			return exitBranches.get(0);
		}

		private static boolean hasCodeAfter(@Nullable IRegion region, IContainer container) {
			if (region == null || region instanceof LoopRegion) {
				return false;
			}
			if (region instanceof Region) {
				List<IContainer> blocks = region.getSubBlocks();
				List<IContainer> nextBlocks = blocks.subList(blocks.indexOf(container) + 1, blocks.size());
				if (ListUtils.anyMatch(nextBlocks, next -> !canRemoveRegion(next))) {
					return true;
				}
			}
			return hasCodeAfter(region.getParent(), region);
		}

		private static boolean isConditionNotGenerated(IfRegion ifRegion) {
			return ListUtils.allMatch(ifRegion.getConditionBlocks(), block -> {
				InsnNode ifInsn = BlockUtils.getLastInsn(block);
				return ifInsn != null && ifInsn.contains(AFlag.DONT_GENERATE);
			});
		}

		private static boolean canRemoveRegion(IContainer container) {
			if (container.contains(AFlag.DONT_GENERATE)) {
				return true;
			}
			if (container instanceof BlockNode) {
				BlockNode block = (BlockNode) container;
				return block.getInstructions().isEmpty();
			}
			if (container instanceof LoopRegion) {
				LoopRegion loopRegion = (LoopRegion) container;
				if (loopRegion.isEndless()) {
					// keep empty endless loops
					return false;
				}
			}
			if (container instanceof IRegion) {
				List<IContainer> subBlocks = ((IRegion) container).getSubBlocks();
				for (IContainer subBlock : subBlocks) {
					if (!canRemoveRegion(subBlock)) {
						return false;
					}
				}
				return true;
			}
			return false;
		}
	}
}
