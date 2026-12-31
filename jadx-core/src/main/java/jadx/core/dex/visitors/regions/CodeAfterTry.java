package jadx.core.dex.visitors.regions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.RegionRefAttr;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.args.CodeVar;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.IBlock;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.InsnContainer;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.regions.AbstractRegion;
import jadx.core.dex.regions.Region;
import jadx.core.dex.regions.SwitchRegion;
import jadx.core.dex.regions.SynchronizedRegion;
import jadx.core.dex.regions.TryCatchRegion;
import jadx.core.dex.regions.conditions.IfRegion;
import jadx.core.dex.regions.loops.LoopRegion;
import jadx.core.dex.trycatch.ExceptionHandler;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.ListUtils;
import jadx.core.utils.RegionUtils;

/**
 * Place code after try/catch if it is not covered by exception handlers.
 * Inside 'try' such code will be executed before 'finally' and its exceptions will be caught.
 * <br>
 * Code can be moved only from one branch: all other branches must have an exit,
 * because they can't reach this code.
 */
public final class CodeAfterTry {

	private final MethodNode mth;
	private final TryCatchRegion tryCatch;

	private CodeAfterTry(MethodNode mth, TryCatchRegion tryCatch) {
		this.mth = mth;
		this.tryCatch = tryCatch;
	}

	public static void process(MethodNode mth) {
		if (mth.isNoExceptionHandlers()) {
			return;
		}
		DepthRegionTraversal.traverse(mth, new AbstractRegionVisitor() {
			@Override
			public void leaveRegion(MethodNode mth, IRegion region) {
				if (region instanceof SynchronizedRegion
						&& ((SynchronizedRegion) region).getEnterInsn().contains(AFlag.DONT_GENERATE)) {
					// from removed copy of 'finally' code
					region.getParent().replaceSubBlock(region, ((SynchronizedRegion) region).getRegion());
				}
				if (region instanceof TryCatchRegion && region.getParent() instanceof Region) {
					new CodeAfterTry(mth, (TryCatchRegion) region).moveCode();
				}
			}
		});
	}

	/**
	 * Check if instruction covered by exception handlers will be moved to the code after try/catch
	 */
	public static boolean isMoveFromTry(MethodNode mth, InsnNode insn, BlockNode assignBlock, BlockNode useBlock, InsnNode useInsn) {
		Set<ExceptionHandler> handlers = TryCoverage.getHandlers(insn);
		if (handlers.isEmpty()) {
			return false;
		}
		if (mth.getRegion() != null) {
			if (isTryEndBetween(mth.getRegion(), handlers, assignBlock, useBlock)) {
				return true;
			}
			if (mth.getLoopForBlock(useBlock) == null) {
				return false;
			}
			// code before a counter increment can be moved only after 'for' loop is created
		}
		if (useInsn.getType() == InsnType.IF) {
			// variable for condition prevents merge with other conditions
			return false;
		}
		List<BlockNode> nextBlocks = BlockUtils.collectAllSuccessors(mth, useBlock, true);
		return ListUtils.anyMatch(nextBlocks, TryCoverage::canThrow)
				&& ListUtils.anyMatch(handlers, handler -> {
					TryCoverage coverage = new TryCoverage(mth, Collections.singletonList(handler));
					return ListUtils.noneMatch(nextBlocks, coverage::isCovered);
				});
	}

	private static boolean isTryEndBetween(IRegion region, Set<ExceptionHandler> handlers, BlockNode assignBlock, BlockNode useBlock) {
		for (IContainer subBlock : region.getSubBlocks()) {
			if (subBlock instanceof IRegion && RegionUtils.isRegionContainsBlock(subBlock, assignBlock)) {
				if (region instanceof TryCatchRegion) {
					TryCatchRegion tryCatchRegion = (TryCatchRegion) region;
					if (tryCatchRegion.getTryRegion() == subBlock
							&& !RegionUtils.isRegionContainsBlock(subBlock, useBlock)
							&& !Collections.disjoint(tryCatchRegion.getTryCatchBlock().getHandlers(), handlers)) {
						return true;
					}
				}
				return isTryEndBetween((IRegion) subBlock, handlers, assignBlock, useBlock);
			}
		}
		return false;
	}

	private void moveCode() {
		List<ExceptionHandler> handlers = tryCatch.getTryCatchBlock().getHandlers();
		if (ListUtils.anyMatch(handlers, handler -> handler.getHandlerRegion() == null) || isConditionRemoved()) {
			return;
		}
		if (moveCodeFrom(tryCatch.getTryRegion(), new TryCoverage(mth, handlers))) {
			return;
		}
		if (tryCatch.getFinallyRegion() != null) {
			// 'catch' blocks are covered only by 'finally'
			TryCoverage finallyCoverage = new TryCoverage(mth, ListUtils.filter(handlers, ExceptionHandler::isFinally));
			for (IContainer catchRegion : tryCatch.getCatchRegions().values()) {
				if (moveCodeFrom(catchRegion, finallyCoverage)) {
					return;
				}
			}
		}
	}

	/**
	 * Check conditions from removed copies of 'finally' code:
	 * such 'if' can be removed only without 'return' in its branches.
	 */
	private boolean isConditionRemoved() {
		List<IRegion> regions = new ArrayList<>();
		RegionUtils.visitRegions(mth, tryCatch, region -> {
			if (region instanceof IfRegion
					&& ListUtils.anyMatch(((IfRegion) region).getConditionBlocks(), CodeAfterTry::isLastInsnRemoved)) {
				regions.add(region);
			}
			return true;
		});
		return !regions.isEmpty();
	}

	private static boolean isLastInsnRemoved(BlockNode block) {
		InsnNode insn = BlockUtils.getLastInsn(block);
		return insn != null && insn.contains(AFlag.DONT_GENERATE);
	}

	private boolean moveCodeFrom(IContainer branch, TryCoverage coverage) {
		Region source = searchRegion(branch, coverage);
		if (source == null) {
			return false;
		}
		List<IContainer> code = getCodeAtEnd(source, coverage);
		List<IContainer> moved = new ArrayList<>(code);
		List<IContainer> otherBranches = getOtherBranches(branch);
		// region maker can add a copy of the code after try/catch to every branch
		List<List<IContainer>> copies = new ArrayList<>();
		otherBranches.removeIf(other -> {
			List<IContainer> copy = searchCopyAtEnd(other, moved);
			return copy != null && copies.add(copy);
		});
		if (isSameBreak(ListUtils.last(moved), ListUtils.firstOrNull(getNextCode()))) {
			ListUtils.removeLast(moved);
		}
		if (!isMoveAllowed(moved) || !addExits(otherBranches)) {
			return false;
		}
		code.clear();
		copies.forEach(List::clear);
		IRegion parent = tryCatch.getParent();
		parent.getSubBlocks().addAll(parent.getSubBlocks().indexOf(tryCatch) + 1, moved);
		for (IContainer container : moved) {
			if (container instanceof AbstractRegion) {
				((AbstractRegion) container).setParent(parent);
			}
		}
		return true;
	}

	private List<IContainer> getOtherBranches(IContainer branch) {
		List<IContainer> list = new ArrayList<>(tryCatch.getCatchRegions().values());
		list.add(tryCatch.getTryRegion());
		list.remove(branch);
		return list;
	}

	private static @Nullable List<IContainer> searchCopyAtEnd(IContainer container, List<IContainer> code) {
		if (!(container instanceof Region)) {
			return null;
		}
		List<IContainer> subBlocks = ((Region) container).getSubBlocks();
		for (int start = subBlocks.size() - 1; start >= 0; start--) {
			if (isSameCode(subBlocks.subList(start, subBlocks.size()), code)) {
				return subBlocks.subList(start, subBlocks.size());
			}
		}
		return subBlocks.isEmpty() ? null : searchCopyAtEnd(ListUtils.last(subBlocks), code);
	}

	private static boolean isSameCode(List<IContainer> first, List<IContainer> second) {
		return ListUtils.orderedEquals(
				ListUtils.filter(first, CodeAfterTry::isNeededForCompare),
				ListUtils.filter(second, CodeAfterTry::isNeededForCompare),
				CodeAfterTry::isSameCode);
	}

	/**
	 * Same block always goes to the same code, so 'return' at the method end can be omitted
	 */
	private static boolean isNeededForCompare(IContainer container) {
		return RegionUtils.notEmpty(container) && !(container instanceof IBlock && isVoidReturn((IBlock) container));
	}

	private static boolean isVoidReturn(IBlock block) {
		InsnNode insn = BlockUtils.getFirstInsn(block);
		return insn != null && insn.getType() == InsnType.RETURN && insn.getArgsCount() == 0;
	}

	private static boolean isSameCode(@Nullable IContainer first, @Nullable IContainer second) {
		if (first == second || isSameBreak(first, second)) {
			return true;
		}
		if (first instanceof Region && second instanceof Region) {
			return isSameCode(((Region) first).getSubBlocks(), ((Region) second).getSubBlocks());
		}
		if (first instanceof IfRegion && second instanceof IfRegion) {
			IfRegion firstIf = (IfRegion) first;
			IfRegion secondIf = (IfRegion) second;
			return firstIf.getConditionBlocks().equals(secondIf.getConditionBlocks())
					&& isSameCode(firstIf.getThenRegion(), secondIf.getThenRegion())
					&& isSameCode(firstIf.getElseRegion(), secondIf.getElseRegion());
		}
		return false;
	}

	/**
	 * Search region with not covered code at the end.
	 * All other paths must not reach the end of this region.
	 */
	private @Nullable Region searchRegion(@Nullable IContainer container, TryCoverage coverage) {
		if (container instanceof Region) {
			Region region = (Region) container;
			List<IContainer> code = getCodeAtEnd(region, coverage);
			if (ListUtils.anyMatch(code, TryCoverage::canThrow)) {
				return region;
			}
			return code.isEmpty() ? searchRegion(ListUtils.last(region.getSubBlocks()), coverage) : null;
		}
		if (container instanceof IfRegion) {
			IContainer thenRegion = ((IfRegion) container).getThenRegion();
			IContainer elseRegion = ((IfRegion) container).getElseRegion();
			Region region = hasExit(thenRegion) ? searchRegion(elseRegion, coverage) : null;
			return region == null && hasExit(elseRegion) ? searchRegion(thenRegion, coverage) : region;
		}
		return null;
	}

	private static List<IContainer> getCodeAtEnd(Region region, TryCoverage coverage) {
		List<IContainer> subBlocks = region.getSubBlocks();
		int pos = subBlocks.size();
		while (pos > 0 && !coverage.isCovered(subBlocks.get(pos - 1))) {
			pos--;
		}
		return subBlocks.subList(pos, subBlocks.size());
	}

	private boolean isMoveAllowed(List<IContainer> code) {
		if (hasExit(ListUtils.last(code)) && !getNextCode().isEmpty()) {
			return false;
		}
		if (isCoveredByInnerTry(code)) {
			return false;
		}
		Set<IBlock> blocks = new HashSet<>();
		code.forEach(container -> RegionUtils.getAllRegionBlocks(container, blocks));
		Set<CodeVar> usedVars = new HashSet<>();
		for (IBlock block : blocks) {
			List<RegisterArg> args = new ArrayList<>();
			block.getInstructions().forEach(insn -> insn.getRegisterArgs(args));
			args.forEach(arg -> usedVars.add(getCodeVar(arg)));
		}
		// null: instruction was already removed in a duplicated block
		return !usedVars.contains(null) && !isDeclaredInBranch(usedVars, blocks) && !isExceptionUsed(usedVars);
	}

	/**
	 * If order of nested 'try' blocks is wrong, the needed handler is inside of this try/catch
	 */
	private boolean isCoveredByInnerTry(List<IContainer> code) {
		Set<ExceptionHandler> innerHandlers = new HashSet<>();
		RegionUtils.visitRegions(mth, tryCatch, region -> {
			if (code.contains(region)) {
				return false;
			}
			if (region instanceof TryCatchRegion) {
				innerHandlers.addAll(((TryCatchRegion) region).getTryCatchBlock().getHandlers());
			}
			return true;
		});
		// inner block can also have handlers of outer blocks
		for (IRegion region = tryCatch; region != null; region = region.getParent()) {
			if (region instanceof TryCatchRegion) {
				((TryCatchRegion) region).getTryCatchBlock().getHandlers().forEach(innerHandlers::remove);
			}
		}
		return !innerHandlers.isEmpty() && ListUtils.anyMatch(code, new TryCoverage(innerHandlers)::isCovered);
	}

	private static @Nullable CodeVar getCodeVar(@Nullable InsnArg arg) {
		SSAVar ssaVar = arg instanceof RegisterArg ? ((RegisterArg) arg).getSVar() : null;
		return ssaVar == null ? null : ssaVar.getCodeVar();
	}

	/**
	 * Variable assigned in duplicated code can be declared in every copy and not visible after
	 * try/catch
	 */
	private boolean isDeclaredInBranch(Set<CodeVar> usedVars, Set<IBlock> movedBlocks) {
		List<IBlock> visited = new ArrayList<>();
		RegionUtils.visitBlocks(mth, mth.getRegion(), visited::add);
		visited.removeIf(movedBlocks::contains);
		new HashSet<>(visited).forEach(visited::remove);
		return ListUtils.anyMatch(visited, copy -> ListUtils.anyMatch(copy.getInstructions(),
				insn -> usedVars.contains(getCodeVar(insn.getResult()))));
	}

	private boolean isExceptionUsed(Set<CodeVar> usedVars) {
		return ListUtils.anyMatch(tryCatch.getTryCatchBlock().getHandlers(), handler -> usedVars.contains(getCodeVar(handler.getArg())));
	}

	private List<IContainer> getNextCode() {
		List<IContainer> subBlocks = tryCatch.getParent().getSubBlocks();
		return ListUtils.filter(subBlocks.subList(subBlocks.indexOf(tryCatch) + 1, subBlocks.size()), RegionUtils::notEmpty);
	}

	/**
	 * Check if both are 'break' for the same 'switch'
	 */
	private static boolean isSameBreak(@Nullable IContainer first, @Nullable IContainer second) {
		RegionRefAttr firstRef = getBreakRef(first);
		RegionRefAttr secondRef = getBreakRef(second);
		return firstRef != null && secondRef != null && firstRef.getRegion() == secondRef.getRegion();
	}

	private static @Nullable RegionRefAttr getBreakRef(@Nullable IContainer container) {
		InsnNode insn = container instanceof InsnContainer ? BlockUtils.getFirstInsn((IBlock) container) : null;
		return insn != null && insn.getType() == InsnType.BREAK ? insn.get(AType.REGION_REF) : null;
	}

	/**
	 * Check that other branches can't reach code moved after try/catch.
	 * If branch goes to the method end or the next loop iteration => add 'return' or 'continue'.
	 */
	private boolean addExits(List<IContainer> otherBranches) {
		List<IContainer> withoutExit = ListUtils.filter(otherBranches, branch -> !hasExit(branch));
		if (withoutExit.isEmpty()) {
			return true;
		}
		IBlock jump = getNextJump(tryCatch);
		if (jump == null || !ListUtils.allMatch(withoutExit, Region.class::isInstance)) {
			return false;
		}
		for (IContainer branch : withoutExit) {
			((Region) branch).add(copyJump(jump));
		}
		return true;
	}

	/**
	 * Search jump which will be executed directly after region
	 */
	private @Nullable IBlock getNextJump(IRegion region) {
		boolean finallyFound = false;
		IRegion current = region;
		IRegion parent = region.getParent();
		while (parent != null) {
			if (parent instanceof LoopRegion) {
				return new InsnContainer(new InsnNode(InsnType.CONTINUE, 0));
			}
			if (parent instanceof SwitchRegion) {
				return null;
			}
			if (parent instanceof Region) {
				List<IContainer> subBlocks = parent.getSubBlocks();
				for (IContainer next : subBlocks.subList(subBlocks.indexOf(current) + 1, subBlocks.size())) {
					if (RegionUtils.notEmpty(next)) {
						IBlock jump = RegionUtils.getFirstBlock(next);
						return isSimpleJump(jump) && !(finallyFound && hasVariable(jump)) ? jump : null;
					}
				}
			}
			finallyFound |= parent instanceof TryCatchRegion && ((TryCatchRegion) parent).getFinallyRegion() != null;
			current = parent;
			parent = parent.getParent();
		}
		return current == mth.getRegion() && mth.isVoidReturn() ? new InsnContainer(new InsnNode(InsnType.RETURN, 0)) : null;
	}

	private static boolean isSimpleJump(@Nullable IBlock block) {
		InsnNode insn = BlockUtils.getFirstInsn(block);
		if (insn == null) {
			return false;
		}
		switch (insn.getType()) {
			case RETURN:
				return !insn.containsWrappedInsn();
			case BREAK:
			case CONTINUE:
				return true;
			default:
				return false;
		}
	}

	/**
	 * Value of the returned variable can be changed in 'finally'
	 */
	private static boolean hasVariable(IBlock jump) {
		InsnNode insn = jump.getInstructions().get(0);
		return insn.getArgsCount() != 0 && insn.getArg(0).isRegister();
	}

	/**
	 * Only jumps without arguments are copied: these can be removed later if not needed
	 */
	private static IBlock copyJump(IBlock jump) {
		InsnNode insn = jump.getInstructions().get(0);
		return insn.getArgsCount() == 0 ? new InsnContainer(insn.copy()) : jump;
	}

	/**
	 * Check that all paths in container ends with a jump to other code
	 */
	private boolean hasExit(@Nullable IContainer container) {
		if (container instanceof IBlock) {
			return BlockUtils.containsExitInsn((IBlock) container);
		}
		if (container instanceof Region) {
			List<IContainer> subBlocks = ((Region) container).getSubBlocks();
			for (int i = subBlocks.size() - 1; i >= 0; i--) {
				if (RegionUtils.notEmpty(subBlocks.get(i))) {
					return hasExit(subBlocks.get(i));
				}
			}
			return false;
		}
		if (container instanceof SynchronizedRegion) {
			return hasExit(((SynchronizedRegion) container).getRegion());
		}
		if (container instanceof IfRegion) {
			return hasExit(((IfRegion) container).getThenRegion()) && hasExit(((IfRegion) container).getElseRegion());
		}
		if (container instanceof TryCatchRegion) {
			TryCatchRegion region = (TryCatchRegion) container;
			Map<ExceptionHandler, IContainer> catchRegions = region.getCatchRegions();
			return hasExit(region.getFinallyRegion())
					|| hasExit(region.getTryRegion()) && ListUtils.noneMatch(catchRegions.values(), catchRegion -> !hasExit(catchRegion));
		}
		if (container instanceof LoopRegion) {
			return ((LoopRegion) container).isEndless() && isWithoutBreak(container);
		}
		if (container instanceof SwitchRegion) {
			// without 'break' every case ends with an exit or continues in the next one
			List<SwitchRegion.CaseInfo> cases = ((SwitchRegion) container).getCases();
			return ListUtils.anyMatch(cases, c -> c.getKeys().contains(SwitchRegion.DEFAULT_CASE_KEY))
					&& hasExit(ListUtils.last(cases).getContainer())
					&& isWithoutBreak(container);
		}
		return false;
	}

	private boolean isWithoutBreak(IContainer container) {
		return ListUtils.noneMatch(RegionUtils.collectInsns(mth, container), insn -> insn.getType() == InsnType.BREAK);
	}
}
