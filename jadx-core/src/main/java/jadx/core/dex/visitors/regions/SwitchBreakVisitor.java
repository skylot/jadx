package jadx.core.dex.visitors.regions;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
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
import jadx.core.dex.regions.Region;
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
		if (CodeFeaturesAttr.contains(mth, SWITCH)) {
			runSwitchTraverse(mth, ExtractCommonBreak::new);
			runSwitchTraverse(mth, RemoveUnreachableBreak::new);
			IfRegionVisitor.processIfRequested(mth);
		}
	}

	private static void runSwitchTraverse(MethodNode mth, Supplier<BaseSwitchRegionVisitor> builder) {
		DepthRegionTraversal.traverse(mth, new IterativeSwitchRegionVisitor(builder));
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
				if (isBreakBlock(block) && isPrevInsnIsExit(mth, block, subBlocks)) {
					removeBreak(block, region);
				}
			}
		}

		private boolean isPrevInsnIsExit(MethodNode mth, IBlock breakBlock, List<IContainer> subBlocks) {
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
				} else {
					return isAlwaysExit(mth, prev);
				}
			}
			return prevInsn != null && prevInsn.isExitEdgeInsn();
		}

		/**
		 * Check that code after this container is unreachable
		 */
		private static boolean isAlwaysExit(MethodNode mth, @Nullable IContainer container) {
			if (container instanceof IBlock) {
				return BlockUtils.containsExitInsn((IBlock) container);
			}
			if (container instanceof SwitchRegion) {
				List<SwitchRegion.CaseInfo> cases = ((SwitchRegion) container).getCases();
				return cases.stream().anyMatch(c -> c.getKeys().contains(SwitchRegion.DEFAULT_CASE_KEY))
						&& cases.stream()
								.allMatch(c -> c.getContainer().contains(AFlag.FALL_THROUGH) || isAlwaysExit(mth, c.getContainer()))
						&& !isContainsBreak(mth, (SwitchRegion) container);
			}
			if (container instanceof IBranchRegion) {
				return ((IBranchRegion) container).getBranches().stream().allMatch(b -> isAlwaysExit(mth, b));
			}
			return container instanceof Region && isAlwaysExit(mth, ListUtils.last(((Region) container).getSubBlocks()));
		}

		private static boolean isContainsBreak(MethodNode mth, SwitchRegion switchRegion) {
			AtomicBoolean found = new AtomicBoolean();
			RegionUtils.visitBlocks(mth, switchRegion, block -> {
				InsnNode insn = ListUtils.last(block.getInstructions());
				if (insn != null && insn.getType() == InsnType.BREAK && !insn.contains(AType.LOOP_LABEL)) {
					RegionRefAttr regionRefAttr = insn.get(AType.REGION_REF);
					if (regionRefAttr == null || regionRefAttr.getRegion() == switchRegion) {
						found.set(true);
					}
				}
			});
			return found.get();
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
			if (cleanupSet.contains(region)) {
				cleanupSet.remove(region);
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
