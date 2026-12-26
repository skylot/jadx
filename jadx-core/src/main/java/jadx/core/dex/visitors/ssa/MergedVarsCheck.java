package jadx.core.dex.visitors.ssa;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.PhiInsn;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.visitors.InitCodeVariables;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.InsnList;

/**
 * SSA variables connected by PHI will be merged into one code variable (see
 * {@link InitCodeVariables}).
 * Such variables can't be merged if one of them is assigned while the value of another one is still
 * needed.
 */
class MergedVarsCheck {
	private final MethodNode mth;

	MergedVarsCheck(MethodNode mth) {
		this.mth = mth;
	}

	/**
	 * Check if PHI result can be replaced with {@code source}, if all PHI args are moves of this
	 * variable.
	 */
	boolean canReplacePhi(PhiInsn phi, SSAVar source) {
		Set<SSAVar> sourceVars = InitCodeVariables.collectMergedVars(source);
		Set<SSAVar> resultVars = InitCodeVariables.collectMergedVars(phi.getResult().getSVar());
		if (resultVars.contains(source)) {
			// already merged
			return true;
		}
		// these variables have the same value as source
		Set<SSAVar> copies = new HashSet<>();
		copies.add(phi.getResult().getSVar());
		phi.getArguments().forEach(arg -> copies.add(((RegisterArg) arg).getSVar()));
		Set<SSAVar> notCopies = new HashSet<>(resultVars);
		notCopies.removeAll(copies);

		for (SSAVar var : sourceVars) {
			if (isAnyAssignedWhileLive(var, var == source ? notCopies : resultVars)) {
				return false;
			}
		}
		for (SSAVar var : resultVars) {
			if (isAnyAssignedWhileLive(var, sourceVars)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Go back from every usage of {@code var} to its assign and search assigns of {@code others}
	 */
	private boolean isAnyAssignedWhileLive(SSAVar var, Set<SSAVar> others) {
		if (others.isEmpty()) {
			return false;
		}
		Set<BlockNode> visited = new HashSet<>();
		Deque<BlockNode> queue = new ArrayDeque<>();
		for (RegisterArg useArg : var.getUseList()) {
			InsnNode useInsn = useArg.getParentInsn();
			if (useInsn instanceof PhiInsn) {
				// value used at the end of predecessor
				queue.add(((PhiInsn) useInsn).getBlockByArg(useArg));
			} else {
				BlockNode useBlock = BlockUtils.getBlockByInsn(mth, useInsn);
				if (useBlock == null) {
					return true;
				}
				List<InsnNode> insns = useBlock.getInstructions();
				if (searchAssignBackward(useBlock, insns.subList(0, InsnList.getIndex(insns, useInsn)), var, others, queue)) {
					return true;
				}
			}
			while (!queue.isEmpty()) {
				BlockNode block = queue.pop();
				if (visited.add(block)
						&& searchAssignBackward(block, block.getInstructions(), var, others, queue)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Stop at {@code var} assign, otherwise add block predecessors to the queue
	 */
	private boolean searchAssignBackward(BlockNode block, List<InsnNode> insns, SSAVar var, Set<SSAVar> others, Deque<BlockNode> queue) {
		for (int i = insns.size() - 1; i >= 0; i--) {
			InsnNode insn = insns.get(i);
			if (isAssign(insn, others)) {
				return true;
			}
			if (isAssign(insn, Collections.singleton(var))) {
				// all PHI in block are assigned at the same time
				return insn.getType() == InsnType.PHI
						&& insns.stream().anyMatch(p -> p.getType() == InsnType.PHI && isAssign(p, others));
			}
		}
		if (block == mth.getEnterBlock()) {
			// all method arguments are assigned at method start
			return others.stream().anyMatch(v -> v.getAssign().contains(AFlag.METHOD_ARGUMENT));
		}
		queue.addAll(block.getPredecessors());
		return false;
	}

	private static boolean isAssign(InsnNode insn, Set<SSAVar> vars) {
		RegisterArg result = insn.getResult();
		return result != null && vars.contains(result.getSVar());
	}
}
