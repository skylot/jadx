package jadx.core.dex.visitors.regions;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.LoopInfo;
import jadx.core.dex.attributes.nodes.LoopLabelAttr;
import jadx.core.dex.attributes.nodes.RegionLabelAttr;
import jadx.core.dex.attributes.nodes.RegionRefAttr;
import jadx.core.dex.instructions.IfNode;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.SwitchInsn;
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
import jadx.core.dex.regions.TryCatchRegion;
import jadx.core.dex.regions.conditions.IfCondition;
import jadx.core.dex.regions.conditions.IfRegion;
import jadx.core.dex.regions.loops.LoopRegion;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.RegionUtils;
import jadx.core.utils.Utils;

/**
 * Restore jumps lost at the end of 'if' branches and loop bodies.
 * <br>
 * Region maker stops a branch before any block which is an exit from one of the outer regions. But
 * generated code goes only to the code placed right after the closest region, so jumps to other
 * exits should be added explicitly.
 * <br>
 * For the end of every branch (or loop body) compare 2 places:
 * <ul>
 * <li>'target': where control flow graph goes</li>
 * <li>'next': what generated code will execute</li>
 * </ul>
 * Both are represented by the first block with code or by a loop region for the next iteration of
 * that loop.
 */
final class LostJumpRestore {

	static void process(MethodNode mth) {
		LostJumpRestore restore = new LostJumpRestore(mth);
		restore.visit(mth.getRegion(), null);
		if (restore.changed) {
			restore.removeUnreachable(mth.getRegion());
		}
		restore.keepSharedConditions();
	}

	/**
	 * Mark 'next' place as unknown: don't insert any jumps
	 */
	private static final IContainer UNKNOWN = new InsnContainer(Collections.emptyList());

	private final MethodNode mth;
	/**
	 * Enclosing regions, innermost first
	 */
	private final Deque<IRegion> enclosing = new ArrayDeque<>();
	private final Map<IRegion, IContainer> nextAfter = new HashMap<>();
	/**
	 * Regions with 'break' to the code after them
	 */
	private final Set<IRegion> breakRegions = new HashSet<>();
	private final Map<BlockNode, List<IfRegion>> conditions = new HashMap<>();
	private int labelsCount = 0;
	private boolean changed = false;

	private LostJumpRestore(MethodNode mth) {
		this.mth = mth;
	}

	private void visit(@Nullable IContainer container, @Nullable IContainer next) {
		if (container instanceof Region) {
			List<IContainer> subBlocks = ((Region) container).getSubBlocks();
			IContainer subNext = next;
			for (int i = subBlocks.size() - 1; i >= 0; i--) {
				if (i != 0) {
					fixSwitchBreak(subBlocks, i, getTargetAfter(subBlocks.get(i - 1)), next);
				}
				IContainer subBlock = subBlocks.get(i);
				visit(subBlock, subNext);
				subNext = getFirstExecuted(subBlock, subNext);
			}
		} else if (container instanceof IRegion) {
			IRegion region = (IRegion) container;
			enclosing.push(region);
			nextAfter.put(region, next);
			if (region instanceof IfRegion) {
				visitIf((IfRegion) region, next);
			} else if (region instanceof LoopRegion) {
				LoopRegion loop = (LoopRegion) region;
				if (!loop.isConditionAtEnd()) {
					addJumpAtEnd(loop.getBody(), loop);
				}
				visit(loop.getBody(), loop);
			} else if (region instanceof SwitchRegion) {
				visitCases((SwitchRegion) region, next);
			} else {
				for (IContainer subBlock : region.getSubBlocks()) {
					visit(subBlock, next);
				}
			}
			enclosing.pop();
		}
	}

	/**
	 * 'break' was added to every end of a 'case', but control flow can go to other code:
	 * it can leave an outer loop or this 'break' can leave only an inner loop.
	 */
	private void fixSwitchBreak(List<IContainer> subBlocks, int pos, @Nullable IContainer cfgTarget, @Nullable IContainer nextAfterAll) {
		InsnNode insn = getSwitchBreak(subBlocks.get(pos));
		if (insn == null) {
			return;
		}
		IRegion switchRegion = insn.get(AType.REGION_REF).getRegion();
		if (!enclosing.contains(switchRegion)) {
			return;
		}
		IContainer next = nextAfter.get(getJumpRegion(insn));
		IContainer target = cfgTarget != null ? cfgTarget : nextAfter.get(switchRegion);
		if (isSame(target, next)) {
			return;
		}
		InsnNode jump = null;
		if (target != null) {
			if (isSame(target, getNextAfter(subBlocks, pos, nextAfterAll))) {
				subBlocks.set(pos, new InsnContainer(Collections.emptyList()));
				changed = true;
				return;
			}
			if (next == null && isVoidReturn(getExitInsn(target))) {
				return;
			}
			jump = makeJumpInsn(target);
		}
		if (jump == null && isSame(target, nextAfter.get(switchRegion))) {
			jump = makeBreakWithLabel(switchRegion);
		}
		if (jump != null) {
			subBlocks.set(pos, new InsnContainer(jump));
			changed = true;
		}
	}

	private @Nullable IContainer getNextAfter(List<IContainer> subBlocks, int pos, @Nullable IContainer nextAfterAll) {
		IContainer next = nextAfterAll;
		for (int i = subBlocks.size() - 1; i > pos; i--) {
			next = getFirstExecuted(subBlocks.get(i), next);
		}
		return next;
	}

	private static @Nullable InsnNode getSwitchBreak(IContainer container) {
		if (container instanceof InsnContainer) {
			InsnNode insn = BlockUtils.getLastInsn((InsnContainer) container);
			if (insn != null && insn.getType() == InsnType.BREAK && insn.contains(AType.REGION_REF)) {
				return insn;
			}
		}
		return null;
	}

	private void visitCases(SwitchRegion switchRegion, @Nullable IContainer next) {
		List<IContainer> cases = switchRegion.getCaseContainers();
		IContainer nextCase = next;
		for (int i = cases.size() - 1; i >= 0; i--) {
			IContainer caseNext = nextCase;
			List<IContainer> caseBlocks = ((IRegion) cases.get(i)).getSubBlocks();
			if (!caseBlocks.isEmpty()) {
				fixSwitchBreak(caseBlocks, 0, getCaseTarget(switchRegion, switchRegion.getCases().get(i)), caseNext);
			}
			visit(cases.get(i), caseNext);
			nextCase = getFirstExecuted(cases.get(i), caseNext);
		}
	}

	private @Nullable IContainer getCaseTarget(SwitchRegion switchRegion, SwitchRegion.CaseInfo caseInfo) {
		SwitchInsn insn = (SwitchInsn) BlockUtils.getLastInsnWithType(switchRegion.getHeader(), InsnType.SWITCH);
		if (insn == null) {
			return null;
		}
		Set<BlockNode> targets = new HashSet<>();
		for (Object key : caseInfo.getKeys()) {
			if (key == SwitchRegion.DEFAULT_CASE_KEY) {
				targets.add(insn.getDefTargetBlock());
			}
		}
		for (int i = 0; i < insn.getTargetBlocks().length; i++) {
			if (caseInfo.getKeys().contains(insn.getKey(i))) {
				targets.add(insn.getTargetBlocks()[i]);
			}
		}
		return getSingleTarget(targets);
	}

	private void visitIf(IfRegion ifRegion, @Nullable IContainer next) {
		Set<BlockNode> thenTargets = new HashSet<>();
		Set<BlockNode> elseTargets = new HashSet<>();
		collectTargets(ifRegion.getCondition(), thenTargets, elseTargets);
		IContainer thenTarget = getSingleTarget(thenTargets);
		IContainer elseTarget = getSingleTarget(elseTargets);
		ifRegion.getConditionBlocks().forEach(block -> conditions.computeIfAbsent(block, b -> new ArrayList<>()).add(ifRegion));
		// condition can be inverted if the same block was added to several regions
		boolean correct = isBranchCorrect(ifRegion.getThenRegion(), thenTarget) && isBranchCorrect(ifRegion.getElseRegion(), elseTarget);
		ifRegion.setThenRegion(processBranch(ifRegion, ifRegion.getThenRegion(), correct ? thenTarget : null, next));
		ifRegion.setElseRegion(processBranch(ifRegion, ifRegion.getElseRegion(), correct ? elseTarget : null, next));
	}

	/**
	 * The same 'if' instruction can be used in several regions. If one of them inverts it to reorder
	 * branches, the others become incorrect.
	 */
	private void keepSharedConditions() {
		for (List<IfRegion> regions : conditions.values()) {
			if (regions.size() > 1) {
				if (!regions.get(0).contains(AFlag.DONT_INVERT)) {
					invertEmptyThen(regions);
				}
				regions.forEach(region -> region.add(AFlag.DONT_INVERT));
			}
		}
	}

	/**
	 * Move code from 'else' to empty 'then' branch in all regions at once
	 */
	private void invertEmptyThen(List<IfRegion> regions) {
		IfCondition condition = regions.get(0).getCondition();
		boolean sameCondition = regions.stream().allMatch(region -> Objects.equals(region.getCondition(), condition)
				&& region.getConditionBlocks().stream().allMatch(block -> conditions.get(block).equals(regions)));
		if (condition == null || !sameCondition
				|| regions.stream().anyMatch(region -> isEmpty(region.getElseRegion()))
				|| regions.stream().noneMatch(region -> isEmpty(region.getThenRegion()))) {
			return;
		}
		// this also inverts shared instructions, so it should be done only once
		IfCondition inverted = IfCondition.invert(condition);
		for (IfRegion region : regions) {
			region.updateCondition(inverted, region.getConditionBlocks());
			IContainer thenRegion = region.getThenRegion();
			region.setThenRegion(region.getElseRegion());
			region.setElseRegion(thenRegion);
		}
	}

	private boolean isBranchCorrect(@Nullable IContainer branch, @Nullable IContainer target) {
		return isEmpty(branch) || isSame(getFirstExecuted(branch, null), target)
				|| branch instanceof Region && getSwitchBreak(((Region) branch).getSubBlocks().get(0)) != null;
	}

	private IContainer processBranch(IfRegion ifRegion, IContainer branch, @Nullable IContainer target, @Nullable IContainer next) {
		if (isEmpty(branch)) {
			IContainer jump = makeJump(target, next);
			if (jump == null) {
				return branch;
			}
			Region jumpRegion = new Region(ifRegion);
			jumpRegion.add(jump);
			return jumpRegion;
		}
		if (branch instanceof Region) {
			fixSwitchBreak(((Region) branch).getSubBlocks(), 0, target, next);
		}
		addJumpAtEnd(branch, next);
		visit(branch, next);
		return branch;
	}

	private void addJumpAtEnd(IContainer container, @Nullable IContainer next) {
		if (!(container instanceof Region)) {
			return;
		}
		List<IContainer> subBlocks = ((Region) container).getSubBlocks();
		for (int i = subBlocks.size() - 1; i >= 0; i--) {
			IContainer last = subBlocks.get(i);
			if (isEmpty(last)) {
				continue;
			}
			addJumpAtEnd(last, next);
			IContainer jump = makeJump(getTargetAfter(last), next);
			if (jump != null) {
				subBlocks.add(jump);
			}
			return;
		}
	}

	/**
	 * Target for the end of the block or loop, null if unknown (other regions process their branches)
	 */
	private @Nullable IContainer getTargetAfter(IContainer container) {
		if (container instanceof BlockNode && !BlockUtils.containsExitInsn((BlockNode) container)) {
			return getTarget(getSingleSuccessor((BlockNode) container));
		}
		if (container instanceof LoopRegion) {
			Set<BlockNode> exits = new HashSet<>();
			((LoopRegion) container).getInfo().getExitEdges().forEach(edge -> exits.add(edge.getTarget()));
			IContainer target = getSingleTarget(exits);
			// skip exits to the code placed inside the loop
			if (getExitInsn(target) != null
					|| !(target instanceof BlockNode && RegionUtils.isRegionContainsBlock(container, (BlockNode) target))) {
				return target;
			}
		}
		return null;
	}

	private static void collectTargets(@Nullable IfCondition condition, Set<BlockNode> thenTargets, Set<BlockNode> elseTargets) {
		if (condition == null) {
			return;
		}
		Set<BlockNode> inner = new HashSet<>();
		List<IfCondition> args = condition.getArgs();
		IfCondition last = Utils.last(args);
		switch (condition.getMode()) {
			case COMPARE:
				IfNode insn = condition.getCompare().getInsn();
				thenTargets.add(insn.getThenBlock());
				elseTargets.add(insn.getElseBlock());
				break;
			case NOT:
				collectTargets(condition.first(), elseTargets, thenTargets);
				break;
			case TERNARY:
				collectTargets(condition.second(), thenTargets, elseTargets);
				collectTargets(condition.third(), thenTargets, elseTargets);
				break;
			case AND:
				args.forEach(arg -> collectTargets(arg, arg == last ? thenTargets : inner, elseTargets));
				break;
			case OR:
				args.forEach(arg -> collectTargets(arg, thenTargets, arg == last ? elseTargets : inner));
				break;
		}
	}

	private @Nullable IContainer getSingleTarget(Set<BlockNode> blocks) {
		IContainer single = null;
		for (BlockNode block : blocks) {
			IContainer target = getTarget(block);
			if (target == null || single != null && !isSame(single, target)) {
				return null;
			}
			single = target;
		}
		return single;
	}

	private static boolean isSame(@Nullable IContainer first, @Nullable IContainer second) {
		if (first == second) {
			return true;
		}
		return first instanceof BlockNode && second instanceof BlockNode
				&& BlockUtils.isEqualReturnBlocks((BlockNode) first, (BlockNode) second);
	}

	private @Nullable IContainer makeJump(@Nullable IContainer target, @Nullable IContainer next) {
		if (target == null || next == UNKNOWN || isSame(target, next)) {
			return null;
		}
		if (next == null && isVoidReturn(getExitInsn(target))) {
			return null;
		}
		InsnNode jump = makeJumpInsn(target);
		if (jump == null) {
			if (target instanceof BlockNode && enclosing.peek() instanceof IfRegion) {
				mth.addWarnComment("Lost jump to block: " + target);
			}
			return null;
		}
		changed = true;
		return new InsnContainer(jump);
	}

	private static boolean isVoidReturn(@Nullable InsnNode insn) {
		return insn != null && insn.getType() == InsnType.RETURN && insn.getArgsCount() == 0;
	}

	private @Nullable InsnNode makeJumpInsn(IContainer target) {
		for (IRegion region : enclosing) {
			if (isBreakable(region)) {
				if (isSame(target, nextAfter.get(region))) {
					return makeBreak(region);
				}
				break;
			}
		}
		if (target instanceof LoopRegion) {
			// 'continue' needed
			return null;
		}
		InsnNode exitInsn = makeExitInsn(target);
		if (exitInsn != null) {
			return exitInsn;
		}
		for (IRegion region : enclosing) {
			if (nextAfter.get(region) == target && (isBreakable(region) || region instanceof IfRegion)) {
				return makeBreakWithLabel(region);
			}
		}
		return null;
	}

	private @Nullable InsnNode makeExitInsn(@Nullable IContainer target) {
		InsnNode exitInsn = getExitInsn(target);
		if (exitInsn == null) {
			return null;
		}
		InsnNode copy = exitInsn.copy();
		copy.rebindArgs();
		copy.add(AFlag.HIDDEN); // not in blocks tree
		return copy;
	}

	private static boolean isBreakable(IRegion region) {
		return region instanceof LoopRegion || region instanceof SwitchRegion;
	}

	private @Nullable InsnNode getExitInsn(@Nullable IContainer target) {
		if (!(target instanceof BlockNode) || ((BlockNode) target).getInstructions().size() != 1) {
			return null;
		}
		InsnNode insn = ((BlockNode) target).getInstructions().get(0);
		if (insn.getType() == InsnType.RETURN) {
			if (mth.getMethodInfo().isClassInit()) {
				return null;
			}
		} else if (insn.getType() != InsnType.THROW || enclosing.stream().anyMatch(TryCatchRegion.class::isInstance)) {
			return null;
		}
		return insn.getArgsCount() == 0 || !insn.getArg(0).isInsnWrap() ? insn : null;
	}

	private static InsnNode makeBreak(IRegion region) {
		InsnNode breakInsn = new InsnNode(InsnType.BREAK, 0);
		if (region instanceof LoopRegion) {
			breakInsn.addAttr(AType.LOOP, ((LoopRegion) region).getInfo());
		} else {
			breakInsn.addAttr(new RegionRefAttr(region));
		}
		return breakInsn;
	}

	private InsnNode makeBreakWithLabel(IRegion region) {
		if (region instanceof LoopRegion) {
			LoopInfo loop = ((LoopRegion) region).getInfo();
			LoopLabelAttr labelAttr = new LoopLabelAttr(loop);
			loop.getStart().addAttr(labelAttr);
			InsnNode breakInsn = makeBreak(region);
			breakInsn.addAttr(labelAttr);
			return breakInsn;
		}
		RegionLabelAttr labelAttr = region.get(AType.REGION_LABEL);
		if (labelAttr == null) {
			labelAttr = new RegionLabelAttr(region, labelsCount++);
			region.addAttr(labelAttr);
		}
		InsnNode breakInsn = new InsnNode(InsnType.BREAK, 0);
		breakInsn.addAttr(labelAttr);
		return breakInsn;
	}

	/**
	 * Follow control flow graph up to the first block with code or next iteration of enclosing loop
	 */
	private @Nullable IContainer getTarget(@Nullable BlockNode start) {
		Set<BlockNode> visited = new HashSet<>();
		BlockNode block = start;
		while (block != null && visited.add(block)) {
			for (IRegion region : enclosing) {
				if (region instanceof LoopRegion && block == getContinueBlock((LoopRegion) region)) {
					return region;
				}
			}
			if (hasCode(block)) {
				return block;
			}
			block = getSingleSuccessor(block);
		}
		return null;
	}

	private static @Nullable BlockNode getSingleSuccessor(BlockNode block) {
		BlockNode single = null;
		for (BlockNode successor : block.getSuccessors()) {
			if (!BlockUtils.isExceptionHandlerPath(successor)) {
				if (single != null) {
					return null;
				}
				single = successor;
			}
		}
		return single;
	}

	private static @Nullable BlockNode getContinueBlock(LoopRegion loop) {
		return loop.isConditionAtEnd() ? loop.getHeader() : loop.getInfo().getStart();
	}

	private @Nullable IContainer getFirstExecuted(IContainer container, @Nullable IContainer next) {
		if (container instanceof IBlock) {
			InsnNode insn = getFirstCodeInsn((IBlock) container);
			if (insn == null) {
				return next;
			}
			return isJump(insn) ? getJumpTarget(insn) : container;
		}
		if (container instanceof LoopRegion) {
			LoopRegion loop = (LoopRegion) container;
			if (loop.isEndless() || loop.isConditionAtEnd()) {
				return getFirstExecuted(loop.getBody(), loop);
			}
			return getConditionBlock(loop.getCondition(), loop.getConditionBlocks());
		}
		if (container instanceof IfRegion) {
			IfRegion ifRegion = (IfRegion) container;
			return getConditionBlock(ifRegion.getCondition(), ifRegion.getConditionBlocks());
		}
		if (container instanceof SwitchRegion) {
			return ((SwitchRegion) container).getHeader();
		}
		if (container instanceof TryCatchRegion) {
			return getFirstExecuted(((TryCatchRegion) container).getTryRegion(), next);
		}
		for (IContainer subBlock : ((IRegion) container).getSubBlocks()) {
			if (!isEmpty(subBlock)) {
				return getFirstExecuted(subBlock, next);
			}
		}
		return next;
	}

	private static IContainer getConditionBlock(@Nullable IfCondition condition, List<BlockNode> conditionBlocks) {
		if (condition != null) {
			InsnNode firstInsn = condition.getFirstInsn();
			for (BlockNode block : conditionBlocks) {
				if (BlockUtils.getLastInsn(block) == firstInsn) {
					return block;
				}
			}
		}
		return UNKNOWN;
	}

	private @Nullable IContainer getJumpTarget(InsnNode jump) {
		IRegion region = getJumpRegion(jump);
		if (region == null) {
			return UNKNOWN;
		}
		return jump.getType() == InsnType.CONTINUE ? region : nextAfter.get(region);
	}

	/**
	 * Search enclosing region which 'break' or 'continue' refers to
	 */
	private @Nullable IRegion getJumpRegion(InsnNode jump) {
		RegionLabelAttr regionLabel = jump.get(AType.REGION_LABEL);
		if (regionLabel != null) {
			return regionLabel.getRegion();
		}
		LoopLabelAttr loopLabel = jump.get(AType.LOOP_LABEL);
		boolean onlyLoop = loopLabel != null || jump.getType() == InsnType.CONTINUE;
		for (IRegion region : enclosing) {
			if (region instanceof LoopRegion) {
				if (loopLabel == null || loopLabel.getLoop() == ((LoopRegion) region).getInfo()) {
					return region;
				}
			} else if (region instanceof SwitchRegion && !onlyLoop) {
				return region;
			}
		}
		return null;
	}

	private static boolean isEmpty(@Nullable IContainer container) {
		if (container == null) {
			return true;
		}
		if (container instanceof IBlock) {
			return getFirstCodeInsn((IBlock) container) == null;
		}
		return container instanceof Region && ((Region) container).getSubBlocks().stream().allMatch(LostJumpRestore::isEmpty);
	}

	private static boolean hasCode(IBlock block) {
		InsnNode insn = getFirstCodeInsn(block);
		return insn != null && !isJump(insn);
	}

	private static @Nullable InsnNode getFirstCodeInsn(IBlock block) {
		for (InsnNode insn : block.getInstructions()) {
			if (!insn.contains(AFlag.DONT_GENERATE)) {
				return insn;
			}
		}
		return null;
	}

	private static boolean isJump(InsnNode insn) {
		return insn.getType() == InsnType.BREAK || insn.getType() == InsnType.CONTINUE;
	}

	/**
	 * Added jumps can make code after them unreachable (not allowed in java).
	 * Remove such code if it is a copy of the code placed in other region.
	 *
	 * @return true if code after container can be executed
	 */
	private boolean removeUnreachable(@Nullable IContainer container) {
		if (container == null) {
			return true;
		}
		if (container instanceof IBlock) {
			InsnNode insn = BlockUtils.getLastInsn((IBlock) container);
			if (insn != null && isJump(insn)) {
				if (insn.getType() == InsnType.BREAK) {
					breakRegions.add(getJumpRegion(insn));
				}
				return false;
			}
			return !BlockUtils.containsExitInsn((IBlock) container);
		}
		if (container instanceof Region) {
			List<IContainer> subBlocks = ((Region) container).getSubBlocks();
			for (int i = 0; i < subBlocks.size(); i++) {
				if (!removeUnreachable(subBlocks.get(i))) {
					removeCopies(subBlocks.subList(i + 1, subBlocks.size()));
					return false;
				}
			}
			return true;
		}
		IRegion region = (IRegion) container;
		enclosing.push(region);
		boolean canComplete = removeUnreachableInBranches(region);
		enclosing.pop();
		return canComplete || breakRegions.contains(region);
	}

	private boolean removeUnreachableInBranches(IRegion region) {
		if (region instanceof LoopRegion) {
			removeUnreachable(((LoopRegion) region).getBody());
			return !((LoopRegion) region).isEndless();
		}
		if (region instanceof SwitchRegion) {
			List<SwitchRegion.CaseInfo> cases = ((SwitchRegion) region).getCases();
			boolean lastCompletes = true;
			for (SwitchRegion.CaseInfo caseInfo : cases) {
				lastCompletes = removeUnreachable(caseInfo.getContainer());
			}
			return lastCompletes || cases.stream().noneMatch(SwitchRegion.CaseInfo::isDefaultCase);
		}
		List<IContainer> branches = region instanceof IBranchRegion ? ((IBranchRegion) region).getBranches() : region.getSubBlocks();
		boolean canComplete = false;
		for (IContainer branch : branches) {
			canComplete |= removeUnreachable(branch);
		}
		return canComplete;
	}

	private void removeCopies(List<IContainer> containers) {
		List<IContainer> removed = new ArrayList<>(containers);
		containers.clear();
		Set<IBlock> blocks = new HashSet<>();
		removed.forEach(container -> RegionUtils.getAllRegionBlocks(container, blocks));
		for (IBlock block : blocks) {
			if (block instanceof BlockNode && hasCode(block) && !RegionUtils.isRegionContainsBlock(mth.getRegion(), (BlockNode) block)) {
				containers.addAll(removed);
				return;
			}
		}
	}
}
