package jadx.core.dex.visitors.finaly;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.PhiListAttr;
import jadx.core.dex.instructions.ArithNode;
import jadx.core.dex.instructions.ArithOp;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.trycatch.ExceptionHandler;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.ListUtils;

/**
 * A value from a copy of the finally body can also be used by code outside of this copy.
 * For example, D8 loads a field only once for 'return f' and for the copy of 'finally { use(f); }'.
 * Instructions which make such values can't be removed together with the copy.
 */
final class SharedValues {

	/**
	 * @param handlers all handlers of the 'try' block and its inner 'try' blocks
	 * @param copies   instructions of the finally body with their copies, which will be removed
	 * @return copies to keep, or null if these can't be executed without the rest of the copy
	 */
	static @Nullable Set<InsnNode> collect(MethodNode mth, List<ExceptionHandler> handlers, Map<InsnNode, List<InsnNode>> copies) {
		SharedValues values = new SharedValues(mth, handlers, copies.keySet());
		copies.values().forEach(values.removed::addAll);
		for (Map.Entry<InsnNode, List<InsnNode>> entry : copies.entrySet()) {
			RegisterArg finallyResult = entry.getKey().getResult();
			for (InsnNode copy : entry.getValue()) {
				if (values.isLost(finallyResult, copy.getResult()) && !values.keep(copy)) {
					return null;
				}
			}
		}
		if (ListUtils.anyMatch(values.kept, values::isChangeFinallyArgs)) {
			return null;
		}
		return values.kept;
	}

	/**
	 * Mark all instructions of the finally body, including those without copies
	 */
	static void markFinallyBody(List<BlockNode> finallyBlocks) {
		for (BlockNode block : finallyBlocks) {
			block.getInstructions().forEach(insn -> insn.add(AFlag.FINALLY_INSNS));
			PhiListAttr phiList = block.get(AType.PHI_LIST);
			if (phiList != null) {
				phiList.getList().forEach(phi -> phi.add(AFlag.FINALLY_INSNS));
			}
		}
	}

	/**
	 * Check if the value is made in the finally body, but the copy uses a value which is not removed.
	 * These are different variables: the finally body must not change the value used after the copy.
	 */
	static boolean isSharedValue(InsnArg finallyArg, InsnArg copyArg) {
		if (!finallyArg.isRegister() || !copyArg.isRegister()) {
			return false;
		}
		InsnNode finallyAssign = ((RegisterArg) finallyArg).getAssignInsn();
		InsnNode copyAssign = ((RegisterArg) copyArg).getAssignInsn();
		return finallyAssign != null && finallyAssign.contains(AFlag.FINALLY_INSNS)
				&& copyAssign != null && (copyAssign.getType() == InsnType.PHI || !copyAssign.contains(AFlag.DONT_GENERATE));
	}

	private final MethodNode mth;
	private final List<ExceptionHandler> handlers;
	private final Set<InsnNode> finallyInsns;
	private final Set<InsnNode> removed = new HashSet<>();
	private final Set<InsnNode> kept = new HashSet<>();

	private SharedValues(MethodNode mth, List<ExceptionHandler> handlers, Set<InsnNode> finallyInsns) {
		this.mth = mth;
		this.handlers = handlers;
		this.finallyInsns = finallyInsns;
	}

	private boolean isLost(@Nullable RegisterArg finallyResult, @Nullable RegisterArg copyResult) {
		if (finallyResult == null || copyResult == null || !isUsedOutside(copyResult, removed, new HashSet<>())) {
			return false;
		}
		boolean assignedInFinally = finallyResult.sameCodeVar(copyResult)
				&& isUsedOutside(finallyResult, finallyInsns, new HashSet<>());
		return !assignedInFinally;
	}

	private boolean isUsedOutside(RegisterArg result, Set<InsnNode> insns, Set<SSAVar> visited) {
		if (!visited.add(result.getSVar())) {
			return false;
		}
		return ListUtils.anyMatch(result.getSVar().getUseList(), use -> {
			InsnNode useInsn = use.getParentInsn();
			if (useInsn != null && useInsn.getType() == InsnType.PHI) {
				return !isInHandlerStart(useInsn) && isUsedOutside(useInsn.getResult(), insns, visited);
			}
			return !insns.contains(useInsn);
		});
	}

	/**
	 * Copies are not covered by handlers of this 'try' block, so handlers can't get values from there
	 */
	private boolean isInHandlerStart(InsnNode phiInsn) {
		BlockNode block = BlockUtils.getBlockByInsn(mth, phiInsn);
		return ListUtils.anyMatch(handlers, handler -> handler.getHandlerBlock() == block);
	}

	/**
	 * Keep instruction and all instructions of the copy which make values for it
	 */
	private boolean keep(InsnNode insn) {
		if (kept.contains(insn)) {
			return true;
		}
		if (!canKeep(insn)) {
			return false;
		}
		kept.add(insn);
		for (InsnArg arg : insn.getArguments()) {
			if (arg.isRegister()) {
				InsnNode assignInsn = ((RegisterArg) arg).getAssignInsn();
				if (removed.contains(assignInsn) && !keep(assignInsn)) {
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * Check if the result is stored in a variable which is used in the finally body
	 */
	private boolean isChangeFinallyArgs(InsnNode insn) {
		return ListUtils.anyMatch(finallyInsns, finallyInsn -> ListUtils.anyMatch(finallyInsn.getArgList(),
				arg -> arg.isRegister()
						&& !finallyInsns.contains(((RegisterArg) arg).getAssignInsn())
						&& ((RegisterArg) arg).sameCodeVar(insn.getResult())));
	}

	/**
	 * Kept instruction will be always executed, and the finally body will repeat it later.
	 * If it can throw an exception, it must be already covered by the 'try' block.
	 */
	private boolean canKeep(InsnNode insn) {
		BlockNode block = BlockUtils.getBlockByInsn(mth, insn);
		if (block == null || isPlacedAfter(insn, block, SharedValues::isBranch)) {
			return false;
		}
		if (canThrow(insn) && !isInsideTry(block)) {
			return false;
		}
		switch (insn.getType()) {
			case CONST:
			case CONST_STR:
			case CONST_CLASS:
			case MOVE:
			case NEG:
			case NOT:
			case CAST:
			case CMP_L:
			case CMP_G:
			case INSTANCE_OF:
			case ARITH:
			case CHECK_CAST:
			case ARRAY_LENGTH:
				return true;

			case IGET:
			case SGET:
			case AGET:
				return !isPlacedAfter(insn, block, SharedValues::isAction);

			default:
				return false;
		}
	}

	private static boolean canThrow(InsnNode insn) {
		switch (insn.getType()) {
			case CHECK_CAST:
			case ARRAY_LENGTH:
			case AGET:
				return true;
			case IGET:
				return !insn.getArg(0).isThis();
			case ARITH:
				ArithOp op = ((ArithNode) insn).getOp();
				return op == ArithOp.DIV || op == ArithOp.REM;
			default:
				return false;
		}
	}

	private boolean isInsideTry(BlockNode block) {
		return ListUtils.anyMatch(handlers, handler -> handler.getTryBlock().getBlocks().contains(block));
	}

	/**
	 * Check if a matching instruction, which will be removed, is placed before
	 */
	private boolean isPlacedAfter(InsnNode insn, BlockNode block, Predicate<InsnNode> matcher) {
		return ListUtils.anyMatch(removed, other -> {
			if (!matcher.test(other)) {
				return false;
			}
			BlockNode otherBlock = BlockUtils.getBlockByInsn(mth, other);
			if (otherBlock == block) {
				return BlockUtils.getInsnIndexInBlock(block, other) < BlockUtils.getInsnIndexInBlock(block, insn);
			}
			return otherBlock == null || BlockUtils.isPathExists(otherBlock, block);
		});
	}

	private static boolean isBranch(InsnNode insn) {
		return insn.getType() == InsnType.IF || insn.getType() == InsnType.SWITCH;
	}

	/**
	 * Instruction can change a field or an array
	 */
	private static boolean isAction(InsnNode insn) {
		switch (insn.getType()) {
			case INVOKE:
			case CONSTRUCTOR:
			case IPUT:
			case SPUT:
			case APUT:
			case MONITOR_ENTER:
			case MONITOR_EXIT:
				return true;
			default:
				return false;
		}
	}
}
