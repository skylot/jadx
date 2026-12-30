package jadx.core.dex.visitors.regions.maker;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.LoopInfo;
import jadx.core.dex.attributes.nodes.PhiListAttr;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.PhiInsn;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.IBranchRegion;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.trycatch.ExceptionHandler;
import jadx.core.dex.visitors.blocks.PostDominatorTree;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.ListUtils;
import jadx.core.utils.RegionUtils;
import jadx.core.utils.blocks.BlockSet;

/**
 * Code shared by the 'try' block and its handler can be placed in a region which will not be
 * executed
 * after the handler: inside of a condition in the 'try' block or in another handler.
 * In this case the handler region needs its own copy up to the next block placed after try/catch.
 */
final class SharedCodePlacement {
	private final MethodNode mth;

	SharedCodePlacement(MethodNode mth) {
		this.mth = mth;
	}

	/**
	 * Shared code can be added into the region of one handler while another one stops before it.
	 * Process such handlers last: placement of the code must be already known.
	 */
	List<ExceptionHandler> sortHandlers(Map<ExceptionHandler, Set<BlockNode>> handlersExits) {
		List<ExceptionHandler> handlers = new ArrayList<>(handlersExits.keySet());
		handlers.sort(Comparator.comparing(handler -> ListUtils.anyMatch(handlersExits.get(handler),
				exit -> isAddedByOtherHandler(exit, handlersExits))));
		return handlers;
	}

	private boolean isAddedByOtherHandler(BlockNode exit, Map<ExceptionHandler, Set<BlockNode>> handlersExits) {
		return !exit.isMthExitBlock()
				&& !RegionUtils.isRegionContainsBlock(mth.getRegion(), exit)
				&& ListUtils.anyMatch(handlersExits.entrySet(), entry -> {
					BlockNode handlerBlock = entry.getKey().getHandlerBlock();
					return handlerBlock != null && !entry.getValue().contains(exit)
							&& BlockUtils.isPathExists(handlerBlock, exit);
				});
	}

	/**
	 * @return the first block which will be executed after try/catch, or the same exit if code before
	 *         this block can't be copied
	 */
	BlockNode getPlacedExit(ExceptionHandler handler, BlockNode exit) {
		LoopInfo loop = mth.getLoopForBlock(handler.getHandlerBlock());
		BlockNode block = exit;
		while (block != null && mth.getLoopForBlock(block) == loop) {
			if (isPlacedAfterTry(handler, block)) {
				return canCopy(exit, block) ? block : exit;
			}
			computePostDominators();
			block = block.getIPostDom();
		}
		return exit;
	}

	/**
	 * Not computed for handlers which don't use the exception
	 */
	private void computePostDominators() {
		if (!mth.contains(AFlag.COMPUTE_POST_DOM)) {
			mth.add(AFlag.COMPUTE_POST_DOM);
			PostDominatorTree.compute(mth);
		}
	}

	/**
	 * Instructions are not cloned, so allow only simple code which will not be changed later
	 */
	private boolean canCopy(BlockNode start, BlockNode end) {
		BlockSet copyBlocks = new BlockSet(mth);
		Deque<BlockNode> queue = new ArrayDeque<>();
		queue.add(start);
		while (!queue.isEmpty()) {
			BlockNode block = queue.remove();
			if (block == end || copyBlocks.addChecked(block)) {
				continue;
			}
			if (isVoidReturn(block) || block.contains(AFlag.LOOP_START) || block.contains(AFlag.EXC_TOP_SPLITTER)
					|| BlockUtils.isExceptionHandlerPath(block)
					|| BlockUtils.checkLastInsnType(block, InsnType.SWITCH)
					|| (BlockUtils.checkLastInsnType(block, InsnType.IF) && !isSimpleIf(block))) {
				return false;
			}
			queue.addAll(block.getSuccessors());
		}
		return isWithoutMergedValues(copyBlocks, end)
				&& ListUtils.allMatch(copyBlocks.toList(), block -> block == start || isWithoutMergedValues(copyBlocks, block));
	}

	/**
	 * Copies use the same condition, so it will be wrong if one of them is merged or inverted later.
	 * This will not be done for a condition without 'else' and nested conditions.
	 */
	private boolean isSimpleIf(BlockNode ifBlock) {
		BlockNode next = ifBlock.getIPostDom();
		boolean withoutElse = false;
		BlockSet visited = new BlockSet(mth);
		for (BlockNode branch : ifBlock.getSuccessors()) {
			boolean empty = true;
			BlockNode block = branch;
			while (block != next) {
				if (block.getSuccessors().size() != 1 || visited.addChecked(block)) {
					return false;
				}
				empty &= block.getInstructions().isEmpty();
				block = block.getSuccessors().get(0);
			}
			withoutElse |= empty;
		}
		return withoutElse;
	}

	/**
	 * Can be removed at the end of the method
	 */
	private static boolean isVoidReturn(BlockNode block) {
		return block.isReturnBlock() && ListUtils.anyMatch(block.getInstructions(),
				insn -> insn.getType() == InsnType.RETURN && insn.getArgsCount() == 0);
	}

	/**
	 * Values merged after a condition can be converted to a ternary expression
	 */
	private static boolean isWithoutMergedValues(BlockSet copyBlocks, BlockNode block) {
		PhiListAttr phiList = block.get(AType.PHI_LIST);
		if (phiList == null) {
			return true;
		}
		for (PhiInsn phiInsn : phiList.getList()) {
			List<InsnArg> copyArgs = ListUtils.filter(phiInsn.getArgList(),
					arg -> copyBlocks.contains(phiInsn.getBlockByArg((RegisterArg) arg)));
			if (copyArgs.size() > 1) {
				return false;
			}
		}
		return true;
	}

	private boolean isPlacedAfterTry(ExceptionHandler handler, BlockNode exit) {
		Set<IContainer> exitRegions = collectRegions(exit);
		Set<IContainer> tryRegions = collectRegions(BlockUtils.getTopSplitterForHandler(handler.getHandlerBlock()));
		return exitRegions.isEmpty() || tryRegions.isEmpty()
				|| exitRegions.contains(handler.getHandlerRegion())
				|| ListUtils.anyMatch(tryRegions, region -> isStartInRegion((IRegion) region, exit));
	}

	/**
	 * Check if code from the block is placed directly in this region and not in one of its branches
	 */
	private static boolean isStartInRegion(IRegion region, BlockNode block) {
		return ListUtils.anyMatch(region.getSubBlocks(), container -> container == block
				|| (!(region instanceof IBranchRegion) && RegionUtils.getFirstBlockNode(container) == block));
	}

	/**
	 * Collect all regions around the block from inner to outer
	 */
	private Set<IContainer> collectRegions(@Nullable BlockNode block) {
		Set<IContainer> regions = new LinkedHashSet<>();
		BlockNode current = block;
		while (current != null) {
			ExceptionHandler handler = addRegionsUpToHandler(regions, current);
			// region of exception handler will be placed at the same level as its 'try' block
			current = handler == null ? null : BlockUtils.getTopSplitterForHandler(handler.getHandlerBlock());
		}
		return regions;
	}

	private @Nullable ExceptionHandler addRegionsUpToHandler(Set<IContainer> regions, BlockNode block) {
		if (addRegions(regions, mth.getRegion(), block)) {
			return null;
		}
		for (ExceptionHandler handler : mth.getExceptionHandlers()) {
			if (handler.getHandlerRegion() != null && addRegions(regions, handler.getHandlerRegion(), block)) {
				return handler;
			}
		}
		return null;
	}

	/**
	 * @return true if new regions were added
	 */
	private static boolean addRegions(Set<IContainer> regions, IRegion root, BlockNode block) {
		boolean added = false;
		IContainer region = RegionUtils.getBlockContainer(root, block);
		while (region instanceof IRegion && regions.add(region)) {
			added = true;
			region = ((IRegion) region).getParent();
		}
		return added;
	}
}
