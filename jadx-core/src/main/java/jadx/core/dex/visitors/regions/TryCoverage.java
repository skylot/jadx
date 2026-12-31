package jadx.core.dex.visitors.regions;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.instructions.ArithNode;
import jadx.core.dex.instructions.ArithOp;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.nodes.IBlock;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.regions.conditions.ConditionRegion;
import jadx.core.dex.regions.conditions.IfCondition;
import jadx.core.dex.trycatch.CatchAttr;
import jadx.core.dex.trycatch.ExceptionHandler;
import jadx.core.utils.ListUtils;

/**
 * Check if code is covered by exception handlers
 */
final class TryCoverage {
	private final Set<ExceptionHandler> handlers;

	TryCoverage(Collection<ExceptionHandler> tryHandlers) {
		this.handlers = new HashSet<>(tryHandlers);
	}

	TryCoverage(MethodNode mth, Collection<ExceptionHandler> tryHandlers) {
		this(tryHandlers);
		// exceptions rethrown by handlers of inner 'try' blocks also will be caught
		boolean added;
		do {
			added = false;
			for (ExceptionHandler handler : mth.getExceptionHandlers()) {
				if (!handlers.contains(handler) && ListUtils.anyMatch(handler.getBlocks(), this::isCovered)) {
					handlers.add(handler);
					added = true;
				}
			}
		} while (added);
	}

	boolean isCovered(IContainer container) {
		if (container instanceof IBlock) {
			return isCovered(container.get(AType.EXC_CATCH))
					|| ListUtils.anyMatch(((IBlock) container).getInstructions(), this::isCovered);
		}
		return ListUtils.anyMatch(getContent((IRegion) container), this::isCovered)
				|| ListUtils.anyMatch(getConditionInsns(container), this::isCovered);
	}

	private boolean isCovered(InsnNode insn) {
		return ListUtils.anyMatch(collectInsns(insn), i -> isCovered(i.get(AType.EXC_CATCH)));
	}

	private boolean isCovered(@Nullable CatchAttr catchAttr) {
		return catchAttr != null && !Collections.disjoint(catchAttr.getHandlers(), handlers);
	}

	static boolean canThrow(IContainer container) {
		if (container instanceof IBlock) {
			return ListUtils.anyMatch(((IBlock) container).getInstructions(), TryCoverage::canThrow);
		}
		return ListUtils.anyMatch(getContent((IRegion) container), TryCoverage::canThrow)
				|| ListUtils.anyMatch(getConditionInsns(container), TryCoverage::canThrow);
	}

	private static List<IContainer> getContent(IRegion region) {
		List<IContainer> list = new ArrayList<>(region.getSubBlocks());
		if (region instanceof ConditionRegion) {
			list.addAll(((ConditionRegion) region).getConditionBlocks());
		}
		return list;
	}

	private static List<InsnNode> getConditionInsns(IContainer container) {
		if (container instanceof ConditionRegion) {
			IfCondition condition = ((ConditionRegion) container).getCondition();
			if (condition != null) {
				return condition.collectInsns();
			}
		}
		return Collections.emptyList();
	}

	static boolean canThrow(InsnNode insn) {
		return !insn.contains(AFlag.DONT_GENERATE)
				&& ListUtils.anyMatch(collectInsns(insn), TryCoverage::canThrowItself);
	}

	/**
	 * Handlers for exceptions from instruction and all wrapped instructions.
	 * Exceptions from class initialization on static field access are ignored.
	 */
	static Set<ExceptionHandler> getHandlers(InsnNode insn) {
		Set<ExceptionHandler> set = new HashSet<>();
		for (InsnNode i : collectInsns(insn)) {
			CatchAttr catchAttr = i.get(AType.EXC_CATCH);
			if (catchAttr != null && i.getType() != InsnType.SGET && canThrowItself(i)) {
				set.addAll(catchAttr.getHandlers());
			}
		}
		return set;
	}

	private static List<InsnNode> collectInsns(InsnNode insn) {
		List<InsnNode> list = new ArrayList<>();
		insn.visitInsns((Consumer<InsnNode>) list::add);
		return list;
	}

	private static boolean canThrowItself(InsnNode insn) {
		switch (insn.getType()) {
			case ARITH:
				ArithOp op = ((ArithNode) insn).getOp();
				return op == ArithOp.DIV || op == ArithOp.REM;

			case BREAK:
			case CONTINUE:
			case CAST:
			case INSTANCE_OF:
			case TERNARY:
			case SWITCH:
			case PHI:
				return false;

			default:
				return insn.canThrowException();
		}
	}
}
