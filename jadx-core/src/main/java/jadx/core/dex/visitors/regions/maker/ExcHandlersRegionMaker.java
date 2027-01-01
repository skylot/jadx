package jadx.core.dex.visitors.regions.maker;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.LoopInfo;
import jadx.core.dex.attributes.nodes.LoopLabelAttr;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.IBlock;
import jadx.core.dex.nodes.IBranchRegion;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.InsnContainer;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.regions.Region;
import jadx.core.dex.regions.SwitchRegion;
import jadx.core.dex.regions.loops.LoopRegion;
import jadx.core.dex.trycatch.ExcHandlerAttr;
import jadx.core.dex.trycatch.ExceptionHandler;
import jadx.core.dex.trycatch.TryCatchBlockAttr;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.RegionUtils;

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
		Region handlerRegion = regionMaker.makeRegion(start);
		handler.setHandlerRegion(handlerRegion);
		if (!handler.isFinally()) {
			insertLoopBreak(handler, handlerRegion);
		}

		ExcHandlerAttr excHandlerAttr = start.get(AType.EXC_HANDLER);
		if (excHandlerAttr == null) {
			mth.addWarn("Missing exception handler attribute for start block: " + start);
		} else {
			handler.getHandlerRegion().addAttr(excHandlerAttr);
		}
	}

	/**
	 * Exits through exception handlers are not included in loop exit edges.
	 * If handler is not a part of the loop around 'try' block, then normal end of this handler
	 * should leave the loop, so add 'break'.
	 */
	private void insertLoopBreak(ExceptionHandler handler, Region handlerRegion) {
		BlockNode start = handler.getHandlerBlock();
		LoopInfo loop = getInnermostLoop(BlockUtils.getTopSplitterForHandler(start));
		if (loop == null || isInLoop(start, loop)) {
			return;
		}
		IRegion region = getTryBlockRegion(handler.getTryBlock());
		boolean addLabel = false;
		while (region != null) {
			if (region instanceof SwitchRegion) {
				addLabel = true;
			} else if (region instanceof LoopRegion) {
				LoopInfo regionLoop = ((LoopRegion) region).getInfo();
				if (isInLoop(start, regionLoop)) {
					return;
				}
				if (isExitToBlockAfter(start, region)) {
					InsnNode breakInsn = new InsnNode(InsnType.BREAK, 0);
					breakInsn.addAttr(AType.LOOP, regionLoop);
					if (addLabel) {
						LoopLabelAttr labelAttr = new LoopLabelAttr(regionLoop);
						breakInsn.addAttr(labelAttr);
						regionLoop.getStart().addAttr(labelAttr);
					}
					handlerRegion.add(new InsnContainer(breakInsn));
					return;
				}
				addLabel = true;
			}
			region = region.getParent();
		}
	}

	/**
	 * Loop blocks can miss blocks reachable only through exception handlers, so also check path
	 */
	private static boolean isInLoop(BlockNode block, LoopInfo loop) {
		return loop.getLoopBlocks().contains(block)
				|| BlockUtils.isPathExists(block, loop.getEnd());
	}

	private @Nullable LoopInfo getInnermostLoop(BlockNode block) {
		LoopInfo innermost = null;
		for (LoopInfo loop : mth.getAllLoopsForBlock(block)) {
			if (innermost == null || loop.hasParent(innermost)) {
				innermost = loop;
			}
		}
		return innermost;
	}

	private @Nullable IRegion getTryBlockRegion(TryCatchBlockAttr tryBlock) {
		for (BlockNode block : tryBlock.getBlocks()) {
			IContainer container = RegionUtils.getBlockContainer(mth.getRegion(), block);
			if (container instanceof IRegion) {
				return (IRegion) container;
			}
		}
		return null;
	}

	/**
	 * Check if normal execution from 'start' block stops at the code placed right after 'region'
	 */
	private boolean isExitToBlockAfter(BlockNode start, IRegion region) {
		BlockNode nextBlock = getBlockAfter(region);
		if (nextBlock == null) {
			return false;
		}
		BlockNode codeBlock = BlockUtils.followEmptyPath(nextBlock);
		for (BlockNode exit : regionMaker.getStack().getExits()) {
			if (BlockUtils.isPathExists(start, exit) && BlockUtils.followEmptyPath(exit) == codeBlock) {
				return true;
			}
		}
		return false;
	}

	private @Nullable BlockNode getBlockAfter(IRegion region) {
		IRegion current = region;
		IRegion parent = current.getParent();
		while (parent != null) {
			if (parent instanceof LoopRegion) {
				return ((LoopRegion) parent).getInfo().getEnd();
			}
			if (!(parent instanceof IBranchRegion)) {
				IContainer next = RegionUtils.getNextContainer(mth, current);
				if (next != null) {
					return RegionUtils.getFirstBlockNode(next);
				}
			}
			current = parent;
			parent = current.getParent();
		}
		return null;
	}
}
