package jadx.core.dex.visitors.regions.maker;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.IBlock;
import jadx.core.dex.nodes.IBranchRegion;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.regions.Region;
import jadx.core.dex.regions.loops.LoopRegion;
import jadx.core.dex.trycatch.ExcHandlerAttr;
import jadx.core.dex.trycatch.ExceptionHandler;
import jadx.core.dex.trycatch.TryCatchBlockAttr;
import jadx.core.dex.visitors.regions.ProcessTryCatchRegions;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.RegionUtils;
import jadx.core.utils.blocks.BlockSet;

public class ExcHandlersRegionMaker {
	private final MethodNode mth;
	private final RegionMaker regionMaker;

	public ExcHandlersRegionMaker(MethodNode mth, RegionMaker regionMaker) {
		this.mth = mth;
		this.regionMaker = regionMaker;
	}

	public void process() {
		if (mth.isNoExceptionHandlers()) {
			return;
		}
		IRegion excOutBlock = collectHandlerRegions();
		if (excOutBlock != null) {
			mth.getRegion().add(excOutBlock);
		}
	}

	private @Nullable IRegion collectHandlerRegions() {
		List<TryCatchBlockAttr> tcs = mth.getAll(AType.TRY_BLOCKS_LIST);
		for (TryCatchBlockAttr tc : tcs) {
			List<BlockNode> blocks = new ArrayList<>(tc.getHandlersCount());
			Set<BlockNode> splitters = new HashSet<>();
			for (ExceptionHandler handler : tc.getHandlers()) {
				BlockNode handlerBlock = handler.getHandlerBlock();
				if (handlerBlock != null) {
					blocks.add(handlerBlock);
					splitters.add(BlockUtils.getTopSplitterForHandler(handlerBlock));
				} else {
					mth.addDebugComment("No exception handler block: " + handler);
				}
			}
			Set<BlockNode> exits = new HashSet<>();
			for (BlockNode splitter : splitters) {
				for (BlockNode handler : blocks) {
					if (handler.contains(AFlag.REMOVE)) {
						continue;
					}
					List<BlockNode> s = splitter.getSuccessors();
					if (s.isEmpty()) {
						mth.addDebugComment("No successors for splitter: " + splitter);
						continue;
					}
					BlockNode ss = s.get(0);
					BlockNode cross = BlockUtils.getPathCross(mth, ss, handler);
					if (cross != null && cross != ss && cross != handler) {
						exits.add(cross);
					}
				}
			}
			for (ExceptionHandler handler : tc.getHandlers()) {
				processExcHandler(handler, exits);
			}
		}
		return processHandlersOutBlocks(tcs);
	}

	/**
	 * Search handlers successor blocks aren't included in any region.
	 */
	private @Nullable IRegion processHandlersOutBlocks(List<TryCatchBlockAttr> tcs) {
		Set<IBlock> allRegionBlocks = new HashSet<>();
		RegionUtils.getAllRegionBlocks(mth.getRegion(), allRegionBlocks);

		Set<IBlock> successorBlocks = new HashSet<>();
		for (TryCatchBlockAttr tc : tcs) {
			for (ExceptionHandler handler : tc.getHandlers()) {
				IContainer region = handler.getHandlerRegion();
				if (region != null) {
					IBlock lastBlock = RegionUtils.getLastBlock(region);
					if (lastBlock instanceof BlockNode) {
						successorBlocks.addAll(((BlockNode) lastBlock).getSuccessors());
					}
					RegionUtils.getAllRegionBlocks(region, allRegionBlocks);
				}
			}
		}
		successorBlocks.removeAll(allRegionBlocks);
		if (successorBlocks.isEmpty()) {
			return null;
		}
		RegionStack stack = regionMaker.getStack();
		Region excOutRegion = new Region(mth.getRegion());
		for (IBlock block : successorBlocks) {
			if (block instanceof BlockNode) {
				stack.clear();
				stack.push(excOutRegion);
				excOutRegion.add(regionMaker.makeRegion((BlockNode) block));
			}
		}
		return excOutRegion;
	}

	private void processExcHandler(ExceptionHandler handler, Set<BlockNode> exits) {
		BlockNode start = handler.getHandlerBlock();
		if (start == null) {
			return;
		}
		RegionStack stack = regionMaker.getStack().clear();
		BlockNode dom;
		if (handler.isFinally()) {
			dom = BlockUtils.getTopSplitterForHandler(start);
		} else {
			dom = start;
			stack.addExits(exits);
		}
		if (dom.contains(AFlag.REMOVE)) {
			return;
		}
		List<BlockNode> handlerExits = new ArrayList<>();

		BlockNode handlerOutBlock = BlockUtils.getTryAndHandlerCrossBlock(mth, handler);
		if (handlerOutBlock != null) {
			// ensure frontier's other predecessors comes from try end
			handlerExits.add(handlerOutBlock);
		} else {
			// fallback to simple frontier
			BitSet domFrontier = dom.getDomFrontier();
			handlerExits.addAll(BlockUtils.bitSetToBlocks(mth, domFrontier));
		}

		boolean inLoop = mth.getLoopForBlock(start) != null;
		for (BlockNode exit : handlerExits) {
			if ((!inLoop || BlockUtils.isPathExists(start, exit))
					&& RegionUtils.isRegionContainsBlock(mth.getRegion(), exit)) {
				stack.addExit(exit);
			}
		}
		removeSkippedExits(handler.getTryBlock(), stack);
		handler.setHandlerRegion(regionMaker.makeRegion(start));

		ExcHandlerAttr excHandlerAttr = start.get(AType.EXC_HANDLER);
		if (excHandlerAttr == null) {
			mth.addWarn("Missing exception handler attribute for start block: " + start);
		} else {
			handler.getHandlerRegion().addAttr(excHandlerAttr);
		}
	}

	/**
	 * Handler region can end before 'return' or 'throw' only if this code will be executed right after
	 * try/catch.
	 * If it was placed somewhere else (inside 'try' or after a loop), remove such exit.
	 * A copy of this code will be added into handler region.
	 */
	private void removeSkippedExits(TryCatchBlockAttr tryBlock, RegionStack stack) {
		BlockNode next = getNextBlockAfterTry(tryBlock);
		if (next == null) {
			return;
		}
		List<BlockNode> exits = new ArrayList<>();
		stack.getExits().forEach(exits::add);
		for (BlockNode exit : exits) {
			List<BlockNode> endPath = getPathToMethodEnd(exit);
			if (endPath.isEmpty()) {
				continue;
			}
			stack.removeExit(exit);
			for (BlockNode block : endPath) {
				if (isSameCode(block, next)) {
					stack.addExit(block);
					break;
				}
			}
		}
	}

	private static boolean isSameCode(BlockNode block, BlockNode next) {
		if (block == next) {
			return true;
		}
		// 'return' not needed at the end of void method
		return next.isMthExitBlock()
				&& block.isReturnBlock()
				&& block.getInstructions().size() == 1
				&& block.getInstructions().get(0).getArgsCount() == 0;
	}

	/**
	 * Collect all blocks from the start block to the method exit.
	 *
	 * @return empty list if there is more than one path
	 */
	private List<BlockNode> getPathToMethodEnd(BlockNode start) {
		List<BlockNode> path = new ArrayList<>();
		BlockSet visited = new BlockSet(mth);
		BlockNode block = start;
		while (true) {
			path.add(block);
			if (block.isMthExitBlock()) {
				return path;
			}
			List<BlockNode> successors = block.getSuccessors();
			if (successors.size() != 1 || visited.addChecked(block)) {
				return Collections.emptyList();
			}
			block = successors.get(0);
		}
	}

	/**
	 * Search the block which will be executed after try/catch according to regions order.
	 *
	 * @return loop start for the next iteration, method exit block if there is no code after try/catch,
	 *         null if regions not processed yet
	 */
	private @Nullable BlockNode getNextBlockAfterTry(TryCatchBlockAttr tryBlock) {
		BlockNode topSplitter = tryBlock.getTopSplitter();
		IContainer current = topSplitter;
		IRegion region = searchBlockRegion(topSplitter);
		if (region == null) {
			return null;
		}
		while (region != null) {
			if (region instanceof LoopRegion) {
				return ((LoopRegion) region).getInfo().getStart();
			}
			if (!(region instanceof IBranchRegion)) {
				List<IContainer> subBlocks = region.getSubBlocks();
				for (IContainer container : subBlocks.subList(subBlocks.indexOf(current) + 1, subBlocks.size())) {
					if (current == topSplitter && !ProcessTryCatchRegions.isHandlerPath(tryBlock, container)) {
						// will be placed inside 'try'
						continue;
					}
					BlockNode next = RegionUtils.getFirstBlockNode(container);
					if (next != null) {
						return BlockUtils.followEmptyPath(next);
					}
				}
			}
			current = region;
			region = region.getParent();
		}
		for (ExceptionHandler handler : mth.getExceptionHandlers()) {
			if (handler.getHandlerRegion() == current) {
				return getNextBlockAfterTry(handler.getTryBlock());
			}
		}
		return mth.getExitBlock();
	}

	private @Nullable IRegion searchBlockRegion(BlockNode block) {
		IContainer region = RegionUtils.getBlockContainer(mth.getRegion(), block);
		if (region != null) {
			return (IRegion) region;
		}
		for (ExceptionHandler handler : mth.getExceptionHandlers()) {
			IContainer handlerRegion = handler.getHandlerRegion();
			if (handlerRegion != null) {
				region = RegionUtils.getBlockContainer(handlerRegion, block);
				if (region != null) {
					return (IRegion) region;
				}
			}
		}
		return null;
	}
}
