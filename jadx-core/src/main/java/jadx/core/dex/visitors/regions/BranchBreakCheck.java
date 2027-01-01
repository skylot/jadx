package jadx.core.dex.visitors.regions;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.IBlock;
import jadx.core.dex.nodes.IBranchRegion;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.regions.Region;
import jadx.core.dex.regions.SwitchRegion;
import jadx.core.dex.regions.TryCatchRegion;
import jadx.core.dex.regions.conditions.IfRegion;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.ListUtils;
import jadx.core.utils.RegionUtils;

/**
 * Check 'break' at the end of a branch with the control flow graph. Code before this 'break' can go
 * to the next code of the same 'case' (then 'break' is wrong) or out of the 'switch'.
 */
final class BranchBreakCheck {
	private enum Target {
		NEXT_CODE, OUT_OF_SWITCH
	}

	private static final Set<Target> ONLY_NEXT_CODE = EnumSet.of(Target.NEXT_CODE);

	private final MethodNode mth;
	private final Set<BlockNode> branchBlocks;
	private final Set<BlockNode> nextCodeBlocks;
	private final Set<BlockNode> outerBlocks = new HashSet<>();

	/**
	 * @param nextCode code which is executed directly after the branch without 'break'
	 */
	BranchBreakCheck(MethodNode mth, SwitchRegion switchRegion, IContainer branch, IContainer nextCode) {
		this.mth = mth;
		this.branchBlocks = collectBlocks(branch);
		this.nextCodeBlocks = collectBlocks(nextCode);
		// next code can be already copied into the branch
		nextCodeBlocks.removeAll(branchBlocks);
		collectOuterBlocks(switchRegion);
	}

	private Set<BlockNode> collectBlocks(IContainer container) {
		Set<BlockNode> blocks = new HashSet<>();
		RegionUtils.visitBlockNodes(mth, container, blocks::add);
		return blocks;
	}

	private void collectOuterBlocks(SwitchRegion switchRegion) {
		DepthRegionTraversal.traverse(mth, new AbstractRegionVisitor() {
			@Override
			public boolean enterRegion(MethodNode mth, IRegion region) {
				return region != switchRegion;
			}

			@Override
			public void processBlock(MethodNode mth, IBlock block) {
				if (block instanceof BlockNode) {
					outerBlocks.add((BlockNode) block);
				}
			}
		});
	}

	/**
	 * Search regions which need 'break' at the end instead of the checked one.
	 *
	 * @param branchRegion parent of the checked branch
	 * @return null if 'break' is correct, empty list if it is wrong or can't be moved
	 */
	@Nullable
	List<IRegion> searchRegionsForBreak(IBranchRegion branchRegion, IContainer branch, IBlock breakBlock) {
		if (breakBlock instanceof BlockNode) {
			return searchRegions(breakBlock);
		}
		return searchRegionsForBreak(branchRegion, branch, breakBlock, null);
	}

	@Nullable
	private List<IRegion> searchRegionsForBreak(IBranchRegion branchRegion, IContainer container, IBlock breakBlock,
			@Nullable IContainer beforeBreak) {
		if (container == breakBlock) {
			return beforeBreak == null ? checkEmptyBranch(branchRegion) : searchRegions(beforeBreak);
		}
		if (container instanceof IBranchRegion) {
			IBranchRegion innerRegion = (IBranchRegion) container;
			IContainer innerBranch = ListUtils.filterOnlyOne(innerRegion.getBranches(), Objects::nonNull);
			return searchRegionsForBreak(innerRegion, innerBranch, breakBlock, null);
		}
		List<IContainer> subBlocks = getVisibleSubBlocks((IRegion) container);
		int last = subBlocks.size() - 1;
		return searchRegionsForBreak(branchRegion, subBlocks.get(last), breakBlock,
				last == 0 ? beforeBreak : subBlocks.get(last - 1));
	}

	@Nullable
	private List<IRegion> checkEmptyBranch(IBranchRegion branchRegion) {
		branchBlocks.addAll(collectBlocks(branchRegion));
		Set<Target> targets = searchTargets(getConditionBlocks(branchRegion));
		return targets.equals(ONLY_NEXT_CODE) ? Collections.emptyList() : null;
	}

	@Nullable
	private List<IRegion> searchRegions(IContainer beforeBreak) {
		if (!searchTargets(collectEndBlocks(beforeBreak)).contains(Target.NEXT_CODE)) {
			return null;
		}
		List<IRegion> regions = new ArrayList<>();
		if (!addRegions(beforeBreak, null, regions)) {
			return Collections.emptyList();
		}
		regions.forEach(BranchBreakCheck::attachElseRegion);
		return regions;
	}

	private static void attachElseRegion(IRegion region) {
		IRegion parent = region.getParent();
		if (parent instanceof IfRegion && ((IfRegion) parent).getThenRegion() != region) {
			((IfRegion) parent).setElseRegion(region);
		}
	}

	/**
	 * @return false if 'break' is needed in a place without region
	 */
	private boolean addRegions(IContainer container, @Nullable Region region, List<IRegion> regions) {
		Set<Target> targets = searchTargets(collectEndBlocks(container));
		if (!targets.contains(Target.OUT_OF_SWITCH)) {
			return true;
		}
		if (region != null && !targets.contains(Target.NEXT_CODE)) {
			regions.add(region);
			return true;
		}
		if (container instanceof Region) {
			return addRegions(ListUtils.last(getVisibleSubBlocks((Region) container)), (Region) container, regions);
		}
		return isIfOrTry(container)
				&& ListUtils.allMatch(((IBranchRegion) container).getBranches(),
						branch -> branch == null
								? addElseRegion(container, regions)
								: addBranch(branch, regions));
	}

	private boolean addBranch(IContainer branch, List<IRegion> regions) {
		return RegionUtils.hasExitEdge(branch)
				|| addRegions(branch, branch instanceof Region ? (Region) branch : null, regions);
	}

	private boolean addElseRegion(IContainer branchRegion, List<IRegion> regions) {
		Set<Target> targets = searchTargets(getConditionBlocks(branchRegion));
		if (!targets.contains(Target.OUT_OF_SWITCH)) {
			return true;
		}
		IfRegion ifRegion = (IfRegion) branchRegion;
		if (targets.contains(Target.NEXT_CODE) || ifRegion.getElseRegion() != null) {
			return false;
		}
		return regions.add(new Region(ifRegion));
	}

	private static boolean isIfOrTry(IContainer container) {
		return container instanceof IBranchRegion && !(container instanceof SwitchRegion);
	}

	/**
	 * Skip hidden code, like counter increment at the 'for' loop end
	 */
	private static List<IContainer> getVisibleSubBlocks(IRegion region) {
		return ListUtils.filter(region.getSubBlocks(), RegionUtils::notEmpty);
	}

	private static List<BlockNode> getConditionBlocks(IContainer container) {
		return container instanceof IfRegion ? ((IfRegion) container).getConditionBlocks() : Collections.emptyList();
	}

	private Collection<BlockNode> collectEndBlocks(IContainer container) {
		if (isIfOrTry(container)) {
			List<BlockNode> blocks = new ArrayList<>(getConditionBlocks(container));
			for (IContainer branch : ((IBranchRegion) container).getBranches()) {
				if (branch != null && !RegionUtils.hasExitEdge(branch)) {
					blocks.addAll(collectEndBlocks(branch));
				}
			}
			return blocks;
		}
		if (container instanceof Region && RegionUtils.notEmpty(container)) {
			return collectEndBlocks(ListUtils.last(getVisibleSubBlocks((Region) container)));
		}
		Collection<BlockNode> blocks = collectBlocks(container);
		if (blocks.isEmpty() && container instanceof Region && ((Region) container).getParent() instanceof TryCatchRegion) {
			return getHandlerBlocks((TryCatchRegion) ((Region) container).getParent(), container);
		}
		return blocks;
	}

	private static List<BlockNode> getHandlerBlocks(TryCatchRegion tryCatchRegion, IContainer catchRegion) {
		List<BlockNode> blocks = new ArrayList<>();
		tryCatchRegion.getCatchRegions().forEach((handler, region) -> {
			if (region == catchRegion) {
				blocks.add(handler.getHandlerBlock());
			}
		});
		return blocks;
	}

	/**
	 * Other blocks are skipped: these are empty or not used in regions after the 'switch', so can't be
	 * a target of 'break'
	 */
	private Set<Target> searchTargets(Collection<BlockNode> endBlocks) {
		Set<Target> targets = EnumSet.noneOf(Target.class);
		Set<BlockNode> visited = new HashSet<>(branchBlocks);
		Deque<BlockNode> queue = new ArrayDeque<>();
		endBlocks.forEach(block -> queue.addAll(block.getCleanSuccessors()));
		while (!queue.isEmpty()) {
			BlockNode block = queue.remove();
			if (nextCodeBlocks.contains(block)) {
				targets.add(Target.NEXT_CODE);
			} else if (visited.add(block)) {
				if (outerBlocks.contains(block) || isLoopOrMethodEnd(block)) {
					targets.add(Target.OUT_OF_SWITCH);
				} else if (!BlockUtils.containsExitInsn(block)) {
					queue.addAll(block.getCleanSuccessors());
				}
			}
		}
		return targets;
	}

	/**
	 * Jump to the loop start or 'return', also if it is removed or used only in another 'case'.
	 * 'throw' is not checked: this is a side exit, like in 'assert'.
	 */
	private boolean isLoopOrMethodEnd(BlockNode block) {
		return block.contains(AFlag.LOOP_END)
				|| BlockUtils.isExitBlock(mth, block) && !BlockUtils.checkLastInsnType(block, InsnType.THROW);
	}
}
