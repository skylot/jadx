package jadx.core.dex.visitors.regions;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.CodeFeaturesAttr;
import jadx.core.dex.attributes.nodes.RegionRefAttr;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.nodes.IBlock;
import jadx.core.dex.nodes.IBranchRegion;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.regions.SwitchRegion;
import jadx.core.dex.visitors.AbstractVisitor;
import jadx.core.dex.visitors.JadxVisitor;
import jadx.core.dex.visitors.regions.maker.SwitchRegionMaker;
import jadx.core.utils.BlockInsnPair;
import jadx.core.utils.BlockParentContainer;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.ListUtils;
import jadx.core.utils.RegionUtils;
import jadx.core.utils.exceptions.JadxException;

import static jadx.core.dex.attributes.nodes.CodeFeaturesAttr.CodeFeature.SWITCH;

@JadxVisitor(
		name = "SwitchBreakVisitor",
		desc = "Optimize 'break' instruction: common code extract, remove unreachable",
		runAfter = LoopRegionVisitor.class // can add 'continue' at case end
)
public class SwitchBreakVisitor extends AbstractVisitor {

	@Override
	public void visit(MethodNode mth) throws JadxException {
		moveWrongBreaks(mth);
		if (CodeFeaturesAttr.contains(mth, SWITCH)) {
			runSwitchTraverse(mth, ExtractCommonBreak::new);
			runSwitchTraverse(mth, RemoveUnreachableBreak::new);
			IfRegionVisitor.processIfRequested(mth);
		}
	}

	private static void moveWrongBreaks(MethodNode mth) {
		if (CodeFeaturesAttr.contains(mth, SWITCH)) {
			runSwitchTraverse(mth, MoveWrongBreak::new);
		}
	}

	private static void runSwitchTraverse(MethodNode mth, Supplier<BaseSwitchRegionVisitor> builder) {
		DepthRegionTraversal.traverse(mth, new IterativeSwitchRegionVisitor(builder));
	}

	/**
	 * Remove 'break' if the code before it goes to the next code of this 'case'.
	 * If only a part of this code goes there, move 'break' to other branches.
	 * Inner regions are processed first: 'break' in these regions is used to check outer regions.
	 * The end of a 'case' without 'break' is not checked here.
	 */
	private static final class MoveWrongBreak extends BaseSwitchRegionVisitor {
		@Override
		public void processRegion(MethodNode mth, IRegion region) {
			if (region instanceof IBranchRegion) {
				// regions of exception handlers don't have a parent
				for (IContainer container : region.getSubBlocks()) {
					if (container instanceof IRegion) {
						((IRegion) container).setParent(region);
					}
				}
			}
		}

		@Override
		public void leaveRegion(MethodNode mth, IRegion region) {
			if (region instanceof IBranchRegion && !(region instanceof SwitchRegion)
					&& !region.getParent().contains(AFlag.FALL_THROUGH)) {
				List<IContainer> nextCode = new CodeAfterBranches(region, currentSwitch).getCode();
				if (!nextCode.isEmpty()) {
					for (IContainer branch : ((IBranchRegion) region).getBranches()) {
						processBranch(mth, (IBranchRegion) region, branch, nextCode.get(0));
					}
				}
			}
		}

		private void processBranch(MethodNode mth, IBranchRegion region, @Nullable IContainer branch, IContainer nextCode) {
			BlockInsnPair last = branch == null ? null : RegionUtils.getLastInsnWithBlock(branch);
			if (last == null || !isBreakBlock(last.getBlock())) {
				return;
			}
			IBlock breakBlock = last.getBlock();
			List<IRegion> regionsForBreak = new BranchBreakCheck(mth, currentSwitch, branch, nextCode)
					.searchRegionsForBreak(region, branch, breakBlock);
			if (regionsForBreak != null) {
				IContainer breakParent = RegionUtils.getBlockContainer(region, breakBlock);
				removeBreak(breakBlock, breakParent);
				cleanup((IRegion) breakParent);
				regionsForBreak.forEach(r -> r.getSubBlocks().add(SwitchRegionMaker.buildBreakContainer(currentSwitch)));
				// this 'break' might hide next code for other regions
				requestReRun();
			}
		}
	}

	/**
	 * Add common 'break' if 'break' or exit insn ('return', 'throw', 'continue') found in all branches.
	 * Remove exist common break if all branches contain exit insn.
	 */
	private static final class ExtractCommonBreak extends BaseSwitchRegionVisitor {
		@Override
		public void processRegion(MethodNode mth, IRegion region) {
			if (region instanceof IBranchRegion && !(region instanceof SwitchRegion)) {
				// if break in all branches extract to parent region
				processBranchRegion(mth, region);
			}
		}

		private void processBranchRegion(MethodNode mth, IRegion region) {
			IRegion parentRegion = region.getParent();
			if (parentRegion.contains(AFlag.FALL_THROUGH)) {
				// fallthrough case, can't extract break
				return;
			}
			if (!new CodeAfterBranches(region, currentSwitch).isCommonBreakAllowed()) {
				// some branches go to other code, it must be skipped only by branches with 'break'
				return;
			}
			boolean dontAddCommonBreak = false;
			IBlock lastParentBlock = RegionUtils.getLastBlock(parentRegion);
			if (BlockUtils.containsExitInsn(lastParentBlock)) {
				if (isBreakBlock(lastParentBlock)) {
					// parent block already contains 'break'
					dontAddCommonBreak = true;
				} else {
					// can't add 'break' after 'return', 'throw' or 'continue'
					return;
				}
			}
			List<IContainer> branches = ((IBranchRegion) region).getBranches();
			boolean removeCommonBreak = true; // all branches contain exit insns, common break is unreachable
			List<BlockParentContainer> forBreakRemove = new ArrayList<>();
			for (IContainer branch : branches) {
				if (branch == null) {
					removeCommonBreak = false;
					continue;
				}
				BlockInsnPair last = RegionUtils.getLastInsnWithBlock(branch);
				if (last == null) {
					return;
				}
				InsnNode lastInsn = last.getInsn();
				if (lastInsn.getType() == InsnType.BREAK) {
					IBlock block = last.getBlock();
					IContainer parent = RegionUtils.getBlockContainer(branch, block);
					forBreakRemove.add(new BlockParentContainer(parent, block));
					removeCommonBreak = false;
				} else if (!lastInsn.isExitEdgeInsn()) {
					removeCommonBreak = false;
				}
			}
			if (!forBreakRemove.isEmpty()) {
				// common 'break' confirmed
				for (BlockParentContainer breakData : forBreakRemove) {
					removeBreak(breakData.getBlock(), breakData.getParent());
				}
				if (!dontAddCommonBreak) {
					addBreakRegion.add(parentRegion);
					// new 'break' might become 'common' for upper branch region, request to run checks again
					requestReRun();
				}
				// removed 'break' may allow to use 'else-if' chain
				mth.add(AFlag.REQUEST_IF_REGION_OPTIMIZE);
			}
			if (removeCommonBreak && lastParentBlock != null) {
				removeBreak(lastParentBlock, parentRegion);
			}
		}
	}

	private static final class RemoveUnreachableBreak extends BaseSwitchRegionVisitor {
		@Override
		public void processRegion(MethodNode mth, IRegion region) {
			List<IContainer> subBlocks = region.getSubBlocks();
			IContainer lastContainer = ListUtils.last(subBlocks);
			if (lastContainer instanceof IBlock) {
				IBlock block = (IBlock) lastContainer;
				if (isBreakBlock(block) && isPrevInsnIsExit(block, subBlocks)) {
					removeBreak(block, region);
				}
			}
		}

		private boolean isPrevInsnIsExit(IBlock breakBlock, List<IContainer> subBlocks) {
			InsnNode prevInsn = null;
			if (breakBlock.getInstructions().size() > 1) {
				// check prev insn in same block
				List<InsnNode> insns = breakBlock.getInstructions();
				prevInsn = insns.get(insns.size() - 2);
			} else if (subBlocks.size() > 1) {
				IContainer prev = subBlocks.get(subBlocks.size() - 2);
				if (prev instanceof IBlock) {
					List<InsnNode> insns = ((IBlock) prev).getInstructions();
					prevInsn = ListUtils.last(insns);
				}
			}
			return prevInsn != null && prevInsn.isExitEdgeInsn();
		}
	}

	/**
	 * For every 'switch' region run new instance of provided 'switch' visitor.
	 * If rerun requested, run traverse for that visitor again.
	 */
	private static final class IterativeSwitchRegionVisitor extends AbstractRegionVisitor {
		private final Supplier<BaseSwitchRegionVisitor> builder;

		public IterativeSwitchRegionVisitor(Supplier<BaseSwitchRegionVisitor> builder) {
			this.builder = builder;
		}

		@Override
		public void leaveRegion(MethodNode mth, IRegion region) {
			if (region instanceof SwitchRegion) {
				SwitchRegion switchRegion = (SwitchRegion) region;
				BaseSwitchRegionVisitor switchVisitor = builder.get();
				switchVisitor.setCurrentSwitch(switchRegion);
				boolean runAgain;
				int k = 0;
				do {
					runAgain = false;
					DepthRegionTraversal.traverse(mth, switchRegion, switchVisitor);
					if (switchVisitor.isReRunRequested()) {
						switchVisitor.reset();
						runAgain = true;
					}
					if (k++ > 20) {
						// 20 nested 'if' are not expected
						mth.addWarnComment("Unexpected iteration count in SwitchBreakVisitor. Please report as an issue");
						break;
					}
				} while (runAgain);
			}
		}
	}

	private abstract static class BaseSwitchRegionVisitor extends AbstractRegionVisitor {
		protected final Set<IRegion> addBreakRegion = new HashSet<>();
		protected final Set<IContainer> cleanupSet = new HashSet<>();
		protected SwitchRegion currentSwitch;
		private boolean reRunRequested = false;

		public abstract void processRegion(MethodNode mth, IRegion region);

		@Override
		public boolean enterRegion(MethodNode mth, IRegion region) {
			processRegion(mth, region);
			return true;
		}

		@Override
		public void leaveRegion(MethodNode mth, IRegion region) {
			if (addBreakRegion.contains(region)) {
				addBreakRegion.remove(region);
				region.getSubBlocks().add(SwitchRegionMaker.buildBreakContainer(currentSwitch));
			}
			cleanup(region);
		}

		protected void cleanup(IRegion region) {
			if (cleanupSet.remove(region)) {
				region.getSubBlocks().removeIf(r -> r.contains(AFlag.REMOVE));
			}
		}

		/**
		 * Method called before visitor rerun
		 */
		public void reset() {
			reRunRequested = false;
			addBreakRegion.clear();
			cleanupSet.clear();
		}

		public void requestReRun() {
			reRunRequested = true;
		}

		public boolean isReRunRequested() {
			return reRunRequested;
		}

		public void setCurrentSwitch(SwitchRegion currentSwitch) {
			this.currentSwitch = currentSwitch;
		}

		protected boolean isBreakBlock(@Nullable IBlock block) {
			if (block != null) {
				InsnNode lastInsn = ListUtils.last(block.getInstructions());
				if (lastInsn != null && lastInsn.getType() == InsnType.BREAK) {
					RegionRefAttr regionRefAttr = lastInsn.get(AType.REGION_REF);
					return regionRefAttr != null && regionRefAttr.getRegion() == currentSwitch;
				}
			}
			return false;
		}

		protected void removeBreak(IBlock breakBlock, IContainer parentContainer) {
			List<InsnNode> instructions = breakBlock.getInstructions();
			InsnNode last = ListUtils.last(instructions);
			if (last != null && last.getType() == InsnType.BREAK) {
				ListUtils.removeLast(instructions);
				if (instructions.isEmpty()) {
					breakBlock.add(AFlag.REMOVE);
					cleanupSet.add(parentContainer);
				}
			}
		}
	}

	@Override
	public String getName() {
		return "SwitchBreakVisitor";
	}
}
