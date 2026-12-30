package jadx.core.dex.visitors.finaly;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.PhiListAttr;
import jadx.core.dex.instructions.ArithNode;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.PhiInsn;
import jadx.core.dex.instructions.args.CodeVar;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.LiteralArg;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.ListUtils;
import jadx.core.utils.Pair;

/**
 * The finally body will be executed in place of the removed copies, so all its calls must be found
 * in every copy, and it must get the same values.
 * A variable can have another value there than in the exception handler,
 * for example: {@code int i = 1; try { call(); i = 2; } finally { use(i); }}
 */
final class FinallyValuesCheck {
	private final MethodNode mth;
	private final Set<InsnNode> finallyBody = new HashSet<>();
	private final List<BlockNode> copyBlocks;
	/**
	 * Instructions of the finally body with the same instructions from one copy
	 */
	private final Map<InsnNode, Set<InsnNode>> matches = new LinkedHashMap<>();
	private final Set<InsnNode> removed = new HashSet<>();
	private final Set<InsnNode> processedPhi = new HashSet<>();
	private final VarsMerge varsMerge;

	FinallyValuesCheck(MethodNode mth, VarsMerge varsMerge,
			List<BlockNode> finallyBlocks, List<BlockNode> copyBlocks, Set<Pair<InsnNode>> matchedInsns) {
		this.mth = mth;
		this.varsMerge = varsMerge;
		this.copyBlocks = copyBlocks;
		for (BlockNode block : finallyBlocks) {
			finallyBody.addAll(block.getInstructions());
			PhiListAttr phiList = block.get(AType.PHI_LIST);
			if (phiList != null && !block.contains(AType.EXC_HANDLER)) {
				finallyBody.addAll(phiList.getList());
			}
		}
		for (Pair<InsnNode> match : matchedInsns) {
			matches.computeIfAbsent(match.getFirst(), insn -> new LinkedHashSet<>()).add(match.getSecond());
			removed.add(match.getSecond());
		}
	}

	boolean isSameCode() {
		return isComplete() && ListUtils.allMatch(matches.entrySet(), match -> ListUtils.allMatch(match.getValue(),
				copyInsn -> isSameArgs(match.getKey(), copyInsn, copyInsn) && isSameCondition(match.getKey(), copyInsn)));
	}

	/**
	 * If only a part of the copy is matched, the other part will be executed twice
	 */
	private boolean isComplete() {
		return ListUtils.allMatch(finallyBody, insn -> matches.containsKey(insn) || !isEffect(insn));
	}

	private static boolean isEffect(InsnNode insn) {
		switch (insn.getType()) {
			case INVOKE:
			case CONSTRUCTOR:
			case IPUT:
			case SPUT:
			case APUT:
				return true;
			default:
				return false;
		}
	}

	/**
	 * A condition is not matched if only one of its values is a constant.
	 * It will stay in the copy, but the condition in the finally body will be used for the matched
	 * instructions.
	 */
	private boolean isSameCondition(InsnNode finallyInsn, InsnNode copyInsn) {
		InsnNode finallyCondition = getCondition(finallyInsn);
		InsnNode copyCondition = getCondition(copyInsn);
		if (finallyCondition == null || copyCondition == null
				|| !finallyBody.contains(finallyCondition)
				|| matches.containsKey(finallyCondition)) {
			return true;
		}
		return isSameArgs(finallyCondition, copyCondition, copyCondition);
	}

	/**
	 * Search 'if' which directly selects the branch with this instruction
	 */
	private @Nullable InsnNode getCondition(InsnNode insn) {
		BlockNode block = BlockUtils.getBlockByInsn(mth, insn);
		while (block != null && block.getPredecessors().size() == 1) {
			block = block.getPredecessors().get(0);
			InsnNode lastInsn = BlockUtils.getLastInsn(block);
			if (lastInsn != null && lastInsn.getType() == InsnType.IF) {
				return lastInsn;
			}
		}
		return null;
	}

	private boolean isSameArgs(InsnNode finallyInsn, InsnNode copyInsn, InsnNode matchedInsn) {
		for (int i = 0; i < finallyInsn.getArgsCount(); i++) {
			if (!isSameValue(finallyInsn.getArg(i), copyInsn.getArg(i), matchedInsn)) {
				return false;
			}
		}
		return true;
	}

	private boolean isSameValue(InsnArg finallyArg, InsnArg copyArg, InsnNode matchedInsn) {
		if (!finallyArg.isRegister() || !copyArg.isRegister()) {
			return isSameConst(finallyArg, copyArg);
		}
		RegisterArg finallyReg = (RegisterArg) finallyArg;
		RegisterArg copyReg = (RegisterArg) copyArg;
		InsnNode finallyAssign = finallyReg.getAssignInsn();
		InsnNode copyAssign = copyReg.getAssignInsn();
		if (isMatched(finallyAssign, copyAssign)) {
			return true;
		}
		varsMerge.keepVar(finallyReg, copyReg);
		boolean assignedOutside = !finallyBody.contains(finallyAssign);
		if (assignedOutside && isAssignedAfter(finallyReg, copyReg, matchedInsn)) {
			return false;
		}
		boolean same = finallyReg.getSVar() == copyReg.getSVar()
				|| isSameConst(finallyArg, copyArg)
				|| isSamePhi(finallyAssign, copyAssign, matchedInsn)
				|| isSameInsn(finallyAssign, copyAssign, matchedInsn)
				|| (isMove(finallyAssign) && isSameValue(finallyAssign.getArg(0), copyArg, matchedInsn))
				|| (isMove(copyAssign) && isSameValue(finallyArg, copyAssign.getArg(0), matchedInsn));
		if (!assignedOutside || !finallyBody.contains(finallyReg.getParentInsn())) {
			return same;
		}
		// variable is read in the finally body
		return same
				? varsMerge.addSameValue(mth, finallyReg, copyReg, removed)
				: varsMerge.add(mth, finallyReg, copyReg, removed);
	}

	private boolean isMatched(@Nullable InsnNode finallyInsn, @Nullable InsnNode copyInsn) {
		Set<InsnNode> copyInsns = matches.get(finallyInsn);
		return copyInsns != null && copyInsns.contains(copyInsn);
	}

	/**
	 * Check values from the branches, conditions are already matched
	 */
	private boolean isSamePhi(@Nullable InsnNode finallyInsn, @Nullable InsnNode copyInsn, InsnNode matchedInsn) {
		if (!(finallyInsn instanceof PhiInsn) || !(copyInsn instanceof PhiInsn)) {
			return false;
		}
		PhiInsn finallyPhi = (PhiInsn) finallyInsn;
		PhiInsn copyPhi = (PhiInsn) copyInsn;
		if (finallyPhi.getArgsCount() != copyPhi.getArgsCount()) {
			return false;
		}
		if (!processedPhi.add(finallyPhi)) {
			// values from a loop
			return true;
		}
		boolean same = true;
		for (int i = 0; i < finallyPhi.getArgsCount() && same; i++) {
			RegisterArg finallyArg = finallyPhi.getArg(i);
			same = ListUtils.anyMatch(copyPhi.getArgList(),
					arg -> isMatched(finallyArg.getAssignInsn(), ((RegisterArg) arg).getAssignInsn()))
					|| isSameValue(finallyArg, copyPhi.getArg(i), matchedInsn);
		}
		processedPhi.remove(finallyPhi);
		return same;
	}

	private boolean isSameInsn(@Nullable InsnNode finallyInsn, @Nullable InsnNode copyInsn, InsnNode matchedInsn) {
		if (finallyInsn == null || copyInsn == null || !finallyInsn.isSame(copyInsn) || !canRepeat(finallyInsn)) {
			return false;
		}
		if (finallyInsn != copyInsn && isMemoryRead(finallyInsn) && !finallyBody.contains(finallyInsn)) {
			// can be changed before the second read
			return false;
		}
		if (isSameArgs(finallyInsn, copyInsn, matchedInsn)) {
			return true;
		}
		return isCommutative(finallyInsn)
				&& isSameValue(finallyInsn.getArg(0), copyInsn.getArg(1), matchedInsn)
				&& isSameValue(finallyInsn.getArg(1), copyInsn.getArg(0), matchedInsn);
	}

	/**
	 * Check if the same instruction with the same arguments gives the same value
	 */
	private static boolean canRepeat(InsnNode insn) {
		switch (insn.getType()) {
			case PHI:
			case MOVE:
			case INVOKE:
			case CONSTRUCTOR:
			case NEW_INSTANCE:
			case NEW_ARRAY:
			case FILLED_NEW_ARRAY:
			case MOVE_EXCEPTION:
				return false;
			default:
				return true;
		}
	}

	private static boolean isMemoryRead(InsnNode insn) {
		switch (insn.getType()) {
			case IGET:
			case SGET:
			case AGET:
				return true;
			default:
				return false;
		}
	}

	private static boolean isCommutative(InsnNode insn) {
		if (insn.getType() != InsnType.ARITH || insn.getArgsCount() != 2) {
			return false;
		}
		switch (((ArithNode) insn).getOp()) {
			case ADD:
			case MUL:
			case AND:
			case OR:
			case XOR:
				return true;
			default:
				return false;
		}
	}

	private static boolean isMove(@Nullable InsnNode insn) {
		return insn != null && insn.getType() == InsnType.MOVE;
	}

	private static boolean isSameConst(InsnArg finallyArg, InsnArg copyArg) {
		LiteralArg finallyConst = getConst(finallyArg);
		LiteralArg copyConst = getConst(copyArg);
		return finallyConst != null && copyConst != null && finallyConst.getLiteral() == copyConst.getLiteral();
	}

	private static @Nullable LiteralArg getConst(InsnArg arg) {
		if (arg.isLiteral()) {
			return (LiteralArg) arg;
		}
		InsnNode assignInsn = arg.isRegister() ? ((RegisterArg) arg).getAssignInsn() : null;
		if (assignInsn != null && (assignInsn.getType() == InsnType.CONST || isMove(assignInsn))) {
			return getConst(assignInsn.getArg(0));
		}
		return null;
	}

	/**
	 * Check if the variable gets a new value from code which will be executed before the finally body
	 */
	private boolean isAssignedAfter(RegisterArg finallyReg, RegisterArg copyReg, InsnNode matchedInsn) {
		return isAssignedAfter(copyReg.getSVar().getCodeVar(), copyReg, matchedInsn)
				|| isAssignedAfter(finallyReg.getSVar().getCodeVar(), copyReg, matchedInsn);
	}

	private boolean isAssignedAfter(CodeVar codeVar, RegisterArg copyReg, InsnNode matchedInsn) {
		return ListUtils.anyMatch(codeVar.getSsaVars(), ssaVar -> {
			InsnNode assignInsn = ssaVar.getAssignInsn();
			if (assignInsn == null || assignInsn.getType() == InsnType.PHI
					|| ssaVar == copyReg.getSVar() || removed.contains(assignInsn)) {
				return false;
			}
			BlockNode assignBlock = BlockUtils.getBlockByInsn(mth, assignInsn);
			return copyBlocks.contains(assignBlock)
					&& isBefore(assignInsn, assignBlock, matchedInsn)
					&& !isBefore(assignInsn, assignBlock, copyReg.getAssignInsn());
		});
	}

	private boolean isBefore(InsnNode insn, BlockNode block, @Nullable InsnNode otherInsn) {
		BlockNode otherBlock = BlockUtils.getBlockByInsn(mth, otherInsn);
		if (block == otherBlock) {
			// PHI is not in the list, its index is -1
			List<InsnNode> insns = block.getInstructions();
			return insns.indexOf(insn) < insns.indexOf(otherInsn);
		}
		return otherBlock != null && BlockUtils.isPathExists(block, otherBlock);
	}
}
