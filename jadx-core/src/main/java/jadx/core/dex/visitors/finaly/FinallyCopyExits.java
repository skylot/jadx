package jadx.core.dex.visitors.finaly;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.PhiInsn;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.ListUtils;

/**
 * Code executed after a copy of the 'finally' body.
 * Conditions of the copy are removed with it, so this code must be the same for every branch.
 */
final class FinallyCopyExits {

	/**
	 * Check code after all conditions which will be removed with the copies
	 */
	static boolean isSameForAllBranches(MethodNode mth, Collection<List<InsnNode>> copies) {
		Set<InsnNode> copyInsns = new HashSet<>();
		copies.forEach(copyInsns::addAll);
		return ListUtils.allMatch(mth.getBasicBlocks(),
				block -> !isCopyCondition(block, copyInsns) || new FinallyCopyExits(block, copyInsns).isAllSame());
	}

	private static boolean isCopyCondition(BlockNode block, Set<InsnNode> copyInsns) {
		InsnNode lastInsn = BlockUtils.getLastInsn(block);
		return lastInsn != null && lastInsn.getType() == InsnType.IF && copyInsns.contains(lastInsn);
	}

	/**
	 * Block with the condition and blocks of the copy after it
	 */
	private final Set<BlockNode> copyBlocks = new HashSet<>();

	/**
	 * First blocks which are not (or not completely) a part of the copy
	 */
	private final List<BlockNode> exits = new ArrayList<>();

	private FinallyCopyExits(BlockNode ifBlock, Set<InsnNode> copyInsns) {
		copyBlocks.add(ifBlock);
		Deque<BlockNode> queue = new ArrayDeque<>(getSuccessors(ifBlock));
		while (!queue.isEmpty()) {
			BlockNode block = queue.remove();
			if (ListUtils.anyMatch(getCodeInsns(block), insn -> !isCopyInsn(insn, copyInsns))) {
				exits.add(block);
			} else if (copyBlocks.add(block)) {
				queue.addAll(getSuccessors(block));
			}
		}
	}

	private static List<BlockNode> getSuccessors(BlockNode block) {
		return ListUtils.filter(block.getSuccessors(),
				s -> !s.contains(AFlag.MTH_EXIT_BLOCK) && !BlockUtils.isExceptionHandlerPath(s));
	}

	private static List<InsnNode> getCodeInsns(BlockNode block) {
		return ListUtils.filter(block.getInstructions(),
				insn -> insn.getType() != InsnType.GOTO && insn.getType() != InsnType.PHI);
	}

	/**
	 * Constant used only in the copy is a part of it, even if it was not matched
	 */
	private static boolean isCopyInsn(InsnNode insn, Set<InsnNode> copyInsns) {
		return copyInsns.contains(insn)
				|| (insn.getType() == InsnType.CONST
						&& !ListUtils.anyMatch(insn.getResult().getSVar().getUseList(), use -> !copyInsns.contains(use.getParentInsn())));
	}

	private boolean isAllSame() {
		return !ListUtils.anyMatch(exits, exit -> exit != exits.get(0) && !isSameMethodEnd(exits.get(0), exit));
	}

	/**
	 * Every branch can have its own copy of the block with 'return' or 'throw' (made by BlockProcessor)
	 */
	private boolean isSameMethodEnd(BlockNode first, BlockNode second) {
		List<InsnNode> firstInsns = getCodeInsns(first);
		List<InsnNode> secondInsns = getCodeInsns(second);
		if (firstInsns.size() != secondInsns.size() || !getSuccessors(first).isEmpty() || !getSuccessors(second).isEmpty()) {
			return false;
		}
		Map<SSAVar, SSAVar> blockVars = new HashMap<>();
		for (int i = 0; i < firstInsns.size(); i++) {
			InsnNode firstInsn = firstInsns.get(i);
			InsnNode secondInsn = secondInsns.get(i);
			if (!firstInsn.isSame(secondInsn) || !isSameArgs(firstInsn, secondInsn, blockVars)) {
				return false;
			}
			if (firstInsn.getResult() != null && secondInsn.getResult() != null) {
				blockVars.put(firstInsn.getResult().getSVar(), secondInsn.getResult().getSVar());
			}
		}
		return true;
	}

	private boolean isSameArgs(InsnNode firstInsn, InsnNode secondInsn, Map<SSAVar, SSAVar> blockVars) {
		for (int i = 0; i < firstInsn.getArgsCount(); i++) {
			InsnArg first = firstInsn.getArg(i);
			InsnArg second = secondInsn.getArg(i);
			if (first.isRegister() && second.isRegister()) {
				SSAVar firstVar = getVarInCopy((RegisterArg) first);
				SSAVar secondVar = getVarInCopy((RegisterArg) second);
				if (firstVar != secondVar && blockVars.get(firstVar) != secondVar) {
					return false;
				}
			} else if (!first.equals(second)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Resolve PHI if only one value comes to it from the copy
	 */
	private SSAVar getVarInCopy(RegisterArg arg) {
		SSAVar var = arg.getSVar();
		if (var.getAssignInsn() instanceof PhiInsn) {
			PhiInsn phi = (PhiInsn) var.getAssignInsn();
			Set<SSAVar> copyVars = new HashSet<>();
			for (int i = 0; i < phi.getArgsCount(); i++) {
				if (copyBlocks.contains(phi.getBlockByArgIndex(i))) {
					copyVars.add(phi.getArg(i).getSVar());
				}
			}
			if (copyVars.size() == 1) {
				return copyVars.iterator().next();
			}
		}
		return var;
	}
}
