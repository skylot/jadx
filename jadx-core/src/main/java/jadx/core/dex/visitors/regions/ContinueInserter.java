package jadx.core.dex.visitors.regions;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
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
import jadx.core.dex.regions.SynchronizedRegion;
import jadx.core.dex.regions.conditions.IfRegion;
import jadx.core.dex.regions.loops.LoopRegion;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.RegionUtils;
import jadx.core.utils.Utils;

/**
 * Insert 'continue' where regions nesting alone will run other code instead of the next loop
 * iteration.
 * <br>
 * For every block compare 2 places:
 * <ul>
 * <li>'target': where control flow graph goes after this block</li>
 * <li>'next': what generated code will execute after this block</li>
 * </ul>
 * Both are represented by the first block with code or by a loop region for the next iteration of
 * that loop.
 */
final class ContinueInserter {

	static void process(MethodNode mth) {
		if (mth.getLoopsCount() != 0) {
			new ContinueInserter().visit(mth.getRegion(), null);
		}
	}

	/**
	 * Mark 'next' place as unknown: don't insert anything before it
	 */
	private static final IContainer UNKNOWN = new InsnContainer(Collections.emptyList());

	/**
	 * Enclosing regions which can be a target for 'break' (loops and switches), innermost first
	 */
	private final Deque<IRegion> breakRegions = new ArrayDeque<>();
	/**
	 * Enclosing loops, innermost first
	 */
	private final Deque<LoopRegion> loops = new ArrayDeque<>();
	private final Map<IRegion, IContainer> nextAfterBreak = new HashMap<>();
	/**
	 * Set by {@link #collectExits} if some code is placed after branches which go to other code
	 */
	private boolean misplacedCode;

	private ContinueInserter() {
	}

	private void visit(IContainer container, @Nullable IContainer next) {
		if (container instanceof Region) {
			visitSequence((Region) container, next);
		} else if (container instanceof LoopRegion) {
			LoopRegion loop = (LoopRegion) container;
			loops.push(loop);
			enterBreakRegion(loop, next);
			visit(loop.getBody(), loop);
			breakRegions.pop();
			loops.pop();
		} else if (container instanceof SwitchRegion) {
			SwitchRegion switchRegion = (SwitchRegion) container;
			enterBreakRegion(switchRegion, next);
			visitCases(switchRegion.getCaseContainers(), next);
			breakRegions.pop();
		} else if (container instanceof IfRegion) {
			visitIf((IfRegion) container, next);
		} else if (container instanceof IRegion) {
			for (IContainer subBlock : ((IRegion) container).getSubBlocks()) {
				visit(subBlock, next);
			}
		}
	}

	private void enterBreakRegion(IRegion region, @Nullable IContainer next) {
		breakRegions.push(region);
		nextAfterBreak.put(region, next);
	}

	private void visitCases(List<IContainer> cases, @Nullable IContainer next) {
		IContainer nextCase = next;
		for (int i = cases.size() - 1; i >= 0; i--) {
			IContainer caseContainer = cases.get(i);
			IContainer caseNext = caseContainer.contains(AFlag.FALL_THROUGH) ? nextCase : next;
			nextCase = getFirstExecuted(caseContainer, caseNext);
			visit(caseContainer, caseNext);
		}
	}

	private void visitSequence(Region region, @Nullable IContainer next) {
		List<IContainer> subBlocks = region.getSubBlocks();
		IContainer subNext = next;
		for (int i = subBlocks.size() - 1; i >= 0; i--) {
			IContainer subBlock = subBlocks.get(i);
			if (subBlock instanceof BlockNode) {
				subNext = visitBlock(region, i, (BlockNode) subBlock, subNext);
				if (subNext == subBlock && !isReachable((BlockNode) subBlock, subBlocks.subList(0, i))) {
					subNext = UNKNOWN;
				}
			} else {
				visit(subBlock, subNext);
				subNext = getFirstExecuted(subBlock, subNext);
			}
		}
	}

	/**
	 * Regions order can be incorrect: check if any code before goes to this block
	 */
	private boolean isReachable(BlockNode block, List<IContainer> before) {
		return before.isEmpty() || collectExits(before).stream().anyMatch(exit -> isLeadTo(exit, block));
	}

	/**
	 * Check block and insert 'continue' after it if needed
	 *
	 * @return first executed code starting from this block
	 */
	private @Nullable IContainer visitBlock(Region region, int pos, BlockNode block, @Nullable IContainer next) {
		IContainer first = getFirstExecuted(block, next);
		InsnNode jump = getJump(BlockUtils.getLastInsn(block));
		if (jump != null && hasCode(block)) {
			return first;
		}
		List<IContainer> subBlocks = region.getSubBlocks();
		List<IContainer> following = subBlocks.subList(pos + 1, subBlocks.size());
		BlockNode successor = getSingleSuccessor(block);
		LoopRegion loop = getLostLoop(successor, jump == null ? next : getJumpTarget(jump));
		if (loop == null || !following.stream().allMatch(ContinueInserter::isEmptyOrJump)) {
			return first;
		}
		IContainer target = getTarget(successor);
		misplacedCode = false;
		List<BlockNode> exits = collectExits(subBlocks.subList(0, pos));
		if (misplacedCode) {
			return first;
		}
		if (pos != 0 && exits.stream().noneMatch(exit -> isLeadTo(exit, block))) {
			return first;
		}
		if (!exits.stream().allMatch(exit -> isLeadTo(exit, block))) {
			if (jump != null || target != loop) {
				return first;
			}
			// only part of the code before goes to this block: move block and 'continue' to these places
			subBlocks.remove(pos);
			return next;
		}
		following.clear();
		if (jump != null) {
			// don't change block instructions: same block can be used in other regions
			subBlocks.remove(pos);
			block.add(AFlag.ADDED_TO_REGION);
		}
		addLoopJump(region, successor, loop);
		return hasCode(block) ? block : target;
	}

	private void visitIf(IfRegion ifRegion, @Nullable IContainer next) {
		for (IContainer branch : Arrays.asList(ifRegion.getThenRegion(), ifRegion.getElseRegion())) {
			if (isWithoutBlocks(branch) && RegionUtils.isEmpty(branch)) {
				BlockNode successor = Utils.getOne(getEmptyBranchExits(ifRegion, ifRegion.getConditionBlocks()));
				LoopRegion loop = getLostLoop(successor, next);
				if (loop != null) {
					Region jumpRegion = new Region(ifRegion);
					addLoopJump(jumpRegion, successor, loop);
					if (branch == ifRegion.getThenRegion()) {
						ifRegion.setThenRegion(jumpRegion);
					} else {
						ifRegion.setElseRegion(jumpRegion);
					}
				}
			} else {
				visit(branch, next);
			}
		}
	}

	/**
	 * Search loop for which control flow goes to the next iteration, but other code will be executed
	 */
	private @Nullable LoopRegion getLostLoop(@Nullable BlockNode successor, @Nullable IContainer next) {
		IContainer target = getTarget(successor);
		if (target == next || next == UNKNOWN) {
			return null;
		}
		if (target instanceof BlockNode) {
			// check if this is a code at loop end shared between several branches
			target = getTarget(getSingleSuccessor((BlockNode) target));
		}
		return target instanceof LoopRegion ? (LoopRegion) target : null;
	}

	private void addLoopJump(Region region, BlockNode successor, LoopRegion loop) {
		IContainer target = getTarget(successor);
		if (target != loop) {
			// duplicate code at loop end
			region.add(target);
		}
		InsnNode continueInsn = new InsnNode(InsnType.CONTINUE, 0);
		if (loop != loops.peek()) {
			LoopLabelAttr labelAttr = new LoopLabelAttr(loop.getInfo());
			continueInsn.addAttr(labelAttr);
			loop.getInfo().getStart().addAttr(labelAttr);
		}
		region.add(new InsnContainer(continueInsn));
	}

	/**
	 * Follow control flow graph up to the first block with code or next iteration of enclosing loop
	 */
	private @Nullable IContainer getTarget(@Nullable BlockNode start) {
		for (BlockNode block : collectEmptyPath(start)) {
			for (LoopRegion loop : loops) {
				if (block == getContinueBlock(loop)) {
					return loop;
				}
			}
			if (hasCode(block)) {
				return block;
			}
		}
		return null;
	}

	/**
	 * Collect blocks from 'start' up to the first block with code (inclusive)
	 */
	private static Set<BlockNode> collectEmptyPath(@Nullable BlockNode start) {
		Set<BlockNode> path = new LinkedHashSet<>();
		BlockNode block = start;
		while (block != null && path.add(block) && !hasCode(block)) {
			block = getSingleSuccessor(block);
		}
		return path;
	}

	private static boolean isLeadTo(BlockNode from, BlockNode to) {
		return collectEmptyPath(from).contains(to);
	}

	/**
	 * Collect successors for all paths which reach the end of containers sequence
	 */
	private List<BlockNode> collectExits(List<IContainer> sequence) {
		if (sequence.isEmpty()) {
			return Collections.emptyList();
		}
		int lastPos = sequence.size() - 1;
		IContainer last = sequence.get(lastPos);
		if (last instanceof BlockNode) {
			return collectBlockExits((BlockNode) last, sequence.subList(0, lastPos));
		}
		if (last instanceof InsnContainer) {
			return isSwitchBreak(last) ? collectExits(sequence.subList(0, lastPos)) : Collections.emptyList();
		}
		if (last instanceof LoopRegion) {
			LoopRegion loop = (LoopRegion) last;
			return collectSuccessors(loop.getInfo().getExitNodes(),
					b -> !loop.getInfo().getLoopBlocks().contains(b) && !RegionUtils.isRegionContainsBlock(loop, b));
		}
		if (last instanceof IBranchRegion) {
			List<BlockNode> exits = new ArrayList<>();
			for (IContainer branch : ((IBranchRegion) last).getBranches()) {
				if (!isWithoutBlocks(branch)) {
					exits.addAll(collectExits(Collections.singletonList(branch)));
				} else if (last instanceof IfRegion && RegionUtils.isEmpty(branch)) {
					exits.addAll(getEmptyBranchExits((IfRegion) last, ((IfRegion) last).getConditionBlocks()));
				}
			}
			if (last instanceof SwitchRegion) {
				exits.addAll(getEmptyBranchExits((SwitchRegion) last, Collections.singletonList(((SwitchRegion) last).getHeader())));
			}
			return exits;
		}
		if (last instanceof SynchronizedRegion) {
			return collectExits(Collections.singletonList(((SynchronizedRegion) last).getRegion()));
		}
		return collectExits(((IRegion) last).getSubBlocks());
	}

	private List<BlockNode> collectBlockExits(BlockNode block, List<IContainer> before) {
		if (BlockUtils.containsExitInsn(block)) {
			return Collections.emptyList();
		}
		if (before.isEmpty()) {
			return getSuccessors(block);
		}
		List<BlockNode> exits = collectExits(before);
		if (hasCode(block)) {
			misplacedCode |= !exits.stream().allMatch(exit -> isLeadTo(exit, block) || getLostLoop(exit, null) != null);
			return getSuccessors(block);
		}
		return exits.stream()
				.flatMap(exit -> isLeadTo(exit, block) ? getSuccessors(block).stream() : Stream.of(exit))
				.distinct()
				.collect(Collectors.toList());
	}

	private static boolean isWithoutBlocks(@Nullable IContainer container) {
		return container == null || RegionUtils.getFirstBlockNode(container) == null;
	}

	/**
	 * Successors of branch condition ('if' or 'switch') which not placed in any branch
	 */
	private static List<BlockNode> getEmptyBranchExits(IBranchRegion region, List<BlockNode> conditionBlocks) {
		Set<BlockNode> placed = new HashSet<>(conditionBlocks);
		for (IContainer branch : region.getBranches()) {
			if (!isWithoutBlocks(branch)) {
				placed.add(RegionUtils.getFirstBlockNode(branch));
			}
		}
		return collectSuccessors(conditionBlocks, b -> !placed.contains(b));
	}

	private static List<BlockNode> collectSuccessors(Collection<BlockNode> blocks, Predicate<BlockNode> filter) {
		return blocks.stream()
				.flatMap(b -> getSuccessors(b).stream())
				.filter(filter)
				.distinct()
				.collect(Collectors.toList());
	}

	private static List<BlockNode> getSuccessors(BlockNode block) {
		return block.getSuccessors().stream()
				.filter(successor -> !BlockUtils.isExceptionHandlerPath(successor))
				.collect(Collectors.toList());
	}

	private static @Nullable BlockNode getSingleSuccessor(BlockNode block) {
		return Utils.getOne(getSuccessors(block));
	}

	private static @Nullable BlockNode getContinueBlock(LoopRegion loop) {
		return loop.isConditionAtEnd() ? loop.getHeader() : loop.getInfo().getStart();
	}

	private @Nullable IContainer getFirstExecuted(IContainer container, @Nullable IContainer next) {
		if (container instanceof IBlock) {
			InsnNode firstInsn = getFirstCodeInsn((IBlock) container);
			if (firstInsn == null) {
				return next;
			}
			InsnNode jump = getJump(firstInsn);
			return jump == null ? container : getJumpTarget(jump);
		}
		for (IContainer subBlock : ((IRegion) container).getSubBlocks()) {
			IContainer first = getFirstExecuted(subBlock, null);
			if (first != null) {
				return first;
			}
		}
		return next;
	}

	private @Nullable IContainer getJumpTarget(InsnNode jump) {
		LoopLabelAttr labelAttr = jump.get(AType.LOOP_LABEL);
		if (jump.getType() == InsnType.CONTINUE) {
			return labelAttr == null ? loops.peek() : getLoop(labelAttr);
		}
		return nextAfterBreak.get(labelAttr == null ? breakRegions.peek() : getLoop(labelAttr));
	}

	private @Nullable LoopRegion getLoop(LoopLabelAttr labelAttr) {
		for (LoopRegion loop : loops) {
			if (loop.getInfo() == labelAttr.getLoop()) {
				return loop;
			}
		}
		return null;
	}

	private static boolean isEmptyOrJump(IContainer container) {
		if (container instanceof IBlock) {
			return !hasCode((IBlock) container);
		}
		return ((IRegion) container).getSubBlocks().stream().allMatch(ContinueInserter::isEmptyOrJump);
	}

	private static boolean hasCode(IBlock block) {
		InsnNode firstInsn = getFirstCodeInsn(block);
		return firstInsn != null && getJump(firstInsn) == null;
	}

	private static @Nullable InsnNode getFirstCodeInsn(IBlock block) {
		for (InsnNode insn : block.getInstructions()) {
			if (!insn.contains(AFlag.DONT_GENERATE)) {
				return insn;
			}
		}
		return null;
	}

	private static boolean isSwitchBreak(IContainer container) {
		if (container instanceof InsnContainer) {
			InsnNode insn = BlockUtils.getLastInsn((InsnContainer) container);
			return insn != null && insn.getType() == InsnType.BREAK && insn.contains(AType.REGION_REF);
		}
		return false;
	}

	private static @Nullable InsnNode getJump(@Nullable InsnNode insn) {
		if (insn != null && (insn.getType() == InsnType.BREAK || insn.getType() == InsnType.CONTINUE)) {
			return insn;
		}
		return null;
	}
}
