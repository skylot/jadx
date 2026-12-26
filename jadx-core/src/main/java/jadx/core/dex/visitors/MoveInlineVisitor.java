package jadx.core.dex.visitors;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Deque;
import java.util.List;
import java.util.Set;

import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.RegDebugInfoAttr;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.visitors.shrink.CodeShrinkVisitor;
import jadx.core.dex.visitors.ssa.SSATransform;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.InsnList;
import jadx.core.utils.InsnRemover;

@JadxVisitor(
		name = "MoveInlineVisitor",
		desc = "Inline redundant move instructions",
		runAfter = SSATransform.class,
		runBefore = CodeShrinkVisitor.class
)
public class MoveInlineVisitor extends AbstractVisitor {
	@Override
	public void visit(MethodNode mth) {
		if (mth.isNoCode()) {
			return;
		}
		moveInline(mth);
	}

	public static void moveInline(MethodNode mth) {
		InsnRemover remover = new InsnRemover(mth);
		for (BlockNode block : mth.getBasicBlocks()) {
			remover.setBlock(block);
			for (InsnNode insn : block.getInstructions()) {
				if (insn.getType() != InsnType.MOVE) {
					continue;
				}
				if (processMove(mth, insn)) {
					remover.addAndUnbind(insn);
				}
			}
			remover.perform();
		}
	}

	private static boolean processMove(MethodNode mth, InsnNode move) {
		RegisterArg resultArg = move.getResult();
		InsnArg moveArg = move.getArg(0);
		if (resultArg.sameRegAndSVar(moveArg)) {
			return true;
		}
		if (moveArg.isRegister()) {
			RegisterArg moveReg = (RegisterArg) moveArg;
			if (moveReg.getSVar().isAssignInPhi()) {
				// don't mix already merged variables
				return false;
			}
		}
		SSAVar ssaVar = resultArg.getSVar();
		if (ssaVar.getUseList().isEmpty()) {
			// unused result
			return true;
		}

		if (ssaVar.isUsedInPhi()) {
			return false;
			// TODO: review conditions of 'up' move inline (test TestMoveInline)
			// return deleteMove(mth, move);
		}
		RegDebugInfoAttr debugInfo = moveArg.get(AType.REG_DEBUG_INFO);
		for (RegisterArg useArg : ssaVar.getUseList()) {
			InsnNode useInsn = useArg.getParentInsn();
			if (useInsn == null) {
				return false;
			}
			if (debugInfo == null) {
				RegDebugInfoAttr debugInfoAttr = useArg.get(AType.REG_DEBUG_INFO);
				if (debugInfoAttr != null) {
					debugInfo = debugInfoAttr;
				}
			}
		}

		if (isMoveSourceReassigned(mth, move)) {
			return false;
		}

		// all checks passed, execute inline
		for (RegisterArg useArg : new ArrayList<>(ssaVar.getUseList())) {
			InsnNode useInsn = useArg.getParentInsn();
			if (useInsn == null) {
				continue;
			}
			InsnArg replaceArg;
			if (moveArg.isRegister()) {
				replaceArg = ((RegisterArg) moveArg).duplicate(useArg.getInitType());
			} else {
				replaceArg = moveArg.duplicate();
			}
			useInsn.inheritMetadata(move);
			replaceArg.copyAttributesFrom(useArg);
			if (debugInfo != null) {
				replaceArg.addAttr(debugInfo);
			}
			if (!useInsn.replaceArg(useArg, replaceArg)) {
				mth.addWarnComment("Failed to replace arg in insn: " + useInsn);
			}
		}
		return true;
	}

	/**
	 * Variables connected by PHI share one code variable, so an assign to any of them also changes
	 * the source of the move. Example: {@code tmp = a; a = b; b = tmp;}
	 * <br>
	 * Search such assign on all paths from the move to the usages of its result.
	 */
	private static boolean isMoveSourceReassigned(MethodNode mth, InsnNode move) {
		InsnArg moveArg = move.getArg(0);
		if (!moveArg.isRegister()) {
			return false;
		}
		SSAVar srcVar = ((RegisterArg) moveArg).getSVar();
		if (!srcVar.isUsedInPhi()) {
			return false;
		}
		Set<SSAVar> mergedVars = InitCodeVariables.collectMergedVars(srcVar);
		mergedVars.remove(srcVar);

		BitSet visited = BlockUtils.newBlocksBitSet(mth);
		Deque<BlockNode> queue = new ArrayDeque<>();
		for (RegisterArg useArg : move.getResult().getSVar().getUseList()) {
			InsnNode useInsn = useArg.getParentInsn();
			BlockNode useBlock = BlockUtils.getBlockByInsn(mth, useInsn);
			if (useBlock == null) {
				return true;
			}
			List<InsnNode> insns = useBlock.getInstructions();
			if (searchAssignBackward(insns.subList(0, InsnList.getIndex(insns, useInsn)), move, mergedVars, useBlock, queue)) {
				return true;
			}
			while (!queue.isEmpty()) {
				BlockNode block = queue.pop();
				if (!visited.get(block.getId())) {
					visited.set(block.getId());
					if (searchAssignBackward(block.getInstructions(), move, mergedVars, block, queue)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/**
	 * Stop at the move instruction, otherwise add block predecessors to the queue
	 */
	private static boolean searchAssignBackward(List<InsnNode> insns, InsnNode move, Set<SSAVar> vars,
			BlockNode block, Deque<BlockNode> queue) {
		for (int i = insns.size() - 1; i >= 0; i--) {
			InsnNode insn = insns.get(i);
			if (insn == move) {
				return false;
			}
			RegisterArg result = insn.getResult();
			if (result != null && vars.contains(result.getSVar())) {
				return true;
			}
		}
		queue.addAll(block.getPredecessors());
		return false;
	}

	private static boolean deleteMove(MethodNode mth, InsnNode move) {
		InsnArg moveArg = move.getArg(0);
		if (!moveArg.isRegister()) {
			return false;
		}
		RegisterArg moveReg = (RegisterArg) moveArg;
		SSAVar ssaVar = moveReg.getSVar();
		if (ssaVar.getUseCount() != 1 || ssaVar.isUsedInPhi()) {
			return false;
		}
		RegisterArg assignArg = ssaVar.getAssign();
		InsnNode parentInsn = assignArg.getParentInsn();
		if (parentInsn == null) {
			return false;
		}
		if (parentInsn.getSourceLine() != move.getSourceLine()
				|| moveArg.contains(AType.REG_DEBUG_INFO)) {
			// preserve debug info
			return false;
		}
		// set move result into parent insn result
		InsnRemover.unbindAllArgs(mth, move);
		InsnRemover.unbindResult(mth, parentInsn);

		RegisterArg resArg = parentInsn.getResult();
		RegisterArg newResArg = move.getResult().duplicate(resArg.getInitType());
		newResArg.copyAttributesFrom(resArg);
		parentInsn.setResult(newResArg);
		return true;
	}
}
