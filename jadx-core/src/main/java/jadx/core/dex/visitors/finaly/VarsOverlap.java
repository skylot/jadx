package jadx.core.dex.visitors.finaly;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.instructions.PhiInsn;
import jadx.core.dex.instructions.args.CodeVar;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.ListUtils;
import jadx.core.utils.blocks.BlockSet;

/**
 * Check if a value of one variable is needed after an assign of another one.
 * Such variables can't be merged.
 */
final class VarsOverlap {

	/**
	 * @param notCoveredInsns instructions which will not be executed inside the 'try' block
	 */
	static boolean isOverlap(MethodNode mth, CodeVar firstVar, CodeVar secondVar, Set<InsnNode> notCoveredInsns) {
		return ListUtils.anyMatch(firstVar.getSsaVars(), first -> ListUtils.anyMatch(secondVar.getSsaVars(),
				second -> new VarsOverlap(mth, notCoveredInsns, first).isUsedAfterAssign(second)
						|| new VarsOverlap(mth, notCoveredInsns, second).isUsedAfterAssign(first)));
	}

	private final MethodNode mth;
	private final Set<InsnNode> notCoveredInsns;
	private final InsnNode assignInsn;
	private final Set<InsnNode> useInsns = new HashSet<>();
	private final Set<BlockNode> useInPhi = new HashSet<>();
	private final Set<BlockNode> useInHandlerPhi = new HashSet<>();
	private final BlockSet visited;
	private final BlockSet visitedWithThrow;

	private VarsOverlap(MethodNode mth, Set<InsnNode> notCoveredInsns, SSAVar usedVar) {
		this.mth = mth;
		this.notCoveredInsns = notCoveredInsns;
		this.assignInsn = usedVar.getAssignInsn();
		this.visited = new BlockSet(mth);
		this.visitedWithThrow = new BlockSet(mth);
		for (RegisterArg use : usedVar.getUseList()) {
			InsnNode useInsn = use.getParentInsn();
			if (useInsn instanceof PhiInsn) {
				BlockNode phiBlock = BlockUtils.getBlockByInsn(mth, useInsn);
				boolean inHandler = phiBlock != null && phiBlock.contains(AType.EXC_HANDLER);
				(inHandler ? useInHandlerPhi : useInPhi).add(((PhiInsn) useInsn).getBlockByArg(use));
			} else {
				useInsns.add(useInsn);
			}
		}
	}

	private boolean isUsedAfterAssign(SSAVar otherVar) {
		InsnNode otherAssign = otherVar.getAssignInsn();
		if (otherAssign == null) {
			// both variables are method args
			return assignInsn == null;
		}
		BlockNode block = BlockUtils.getBlockByInsn(mth, otherAssign);
		return block == null || isUsedFrom(block, block.getInstructions().indexOf(otherAssign) + 1, false);
	}

	/**
	 * @param thrown an exception can be thrown after the assign, so a path to the exception handler is
	 *               possible
	 */
	private boolean isUsedFrom(BlockNode block, int startPos, boolean thrown) {
		List<InsnNode> insns = block.getInstructions();
		boolean canThrow = thrown;
		for (InsnNode insn : insns.subList(startPos, insns.size())) {
			if (useInsns.contains(insn)) {
				return true;
			}
			if (insn == assignInsn) {
				return false;
			}
			canThrow |= insn.canThrowException() && !notCoveredInsns.contains(insn);
		}
		if (useInPhi.contains(block) || (canThrow && useInHandlerPhi.contains(block))) {
			return true;
		}
		for (BlockNode successor : block.getSuccessors()) {
			if (successor.contains(AFlag.EXC_BOTTOM_SPLITTER) && !canThrow) {
				continue;
			}
			BlockSet set = canThrow ? visitedWithThrow : visited;
			if (!set.addChecked(successor) && isUsedFrom(successor, 0, canThrow)) {
				return true;
			}
		}
		return false;
	}
}
