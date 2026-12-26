package jadx.core.dex.visitors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.SpecialEdgeAttr;
import jadx.core.dex.attributes.nodes.SpecialEdgeAttr.SpecialEdgeType;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.visitors.regions.RegionMakerVisitor;
import jadx.core.dex.visitors.typeinference.FinishTypeInference;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.InsnRemover;

@JadxVisitor(
		name = "AdjustForIfMergeVisitor",
		desc = "Move instructions between if blocks that can't be inlined but are safe to push through the if to allow the ifs to merge",
		runBefore = { RegionMakerVisitor.class },
		runAfter = { FinishTypeInference.class }
)
public class AdjustForIfMergeVisitor extends AbstractVisitor {

	@Override
	public void visit(MethodNode mth) {
		if (mth.isNoCode() || mth.getBasicBlocks() == null) {
			return;
		}
		// Find candidates for adjustment by selecting blocks between two if statements
		List<BlockNode> blocks = mth.getBasicBlocks();

		for (BlockNode blk : blocks) {
			if (areSurroundingsCorrectShape(blk)) {
				BlockNode pred = blk.getPredecessors().get(0);
				BlockNode succ = blk.getCleanSuccessors().get(0);

				if (isSimpleIf(pred) && isSimpleIf(succ) && couldMerge(mth, blk, succ)) {
					moveSafeInstructions(mth, blk, succ);
				}
			}
		}
	}

	private boolean areSurroundingsCorrectShape(BlockNode blk) {
		return blk.getPredecessors().size() == 1 && blk.getCleanSuccessors().size() == 1;
	}

	private boolean isSimpleIf(BlockNode blk) {
		return blk.getInstructions().size() == 1 && blk.getInstructions().get(0).getType() == InsnType.IF;
	}

	private boolean couldMerge(MethodNode mth, BlockNode blk, BlockNode succ) {
		// we cannot merge if the edge from blk to succ is a back edge
		List<SpecialEdgeAttr> specialEdges = mth.getAll(AType.SPECIAL_EDGE);
		for (SpecialEdgeAttr edge : specialEdges) {
			if (edge.getStart() == blk && edge.getEnd() == succ && edge.getType() == SpecialEdgeType.BACK_EDGE) {
				mth.addDebugComment("Refusing to push insns through at block " + blk + " : edge to successor is a back edge.");
				return false;
			}
		}
		return true;
	}

	private void moveSafeInstructions(MethodNode mth, BlockNode target, BlockNode bottomIf) {
		List<BlockNode> bottomSuccs = bottomIf.getCleanSuccessors();
		if (bottomSuccs.isEmpty()) {
			return;
		}
		List<MovePlan> plans = collectMovePlans(mth, target, bottomIf, bottomSuccs);
		if (plans.isEmpty()) {
			return;
		}
		// preserving instruction ordering when inserting at index 0
		Collections.reverse(plans);
		for (MovePlan plan : plans) {
			if (plan.destination == null) {
				InsnRemover.remove(mth, target, plan.insn);
				continue;
			}
			target.getInstructions().remove(plan.insn);
			plan.destination.getInstructions().add(0, plan.insn);
			if (plan.destination.contains(AFlag.LOOP_START)) {
				plan.destination.add(AFlag.ALLOW_MULTIPLE_INSNS_LOOP_COND);
			}
		}
	}

	private List<MovePlan> collectMovePlans(MethodNode mth, BlockNode blk, BlockNode bottomIf, List<BlockNode> bottomSuccs) {
		List<MovePlan> plans = new ArrayList<>();
		for (InsnNode insn : blk.getInstructions()) {
			if (insn.getType() != InsnType.MOVE) {
				continue;
			}
			if (!(insn.getArg(0) instanceof RegisterArg)) {
				continue;
			}
			RegisterArg source = (RegisterArg) insn.getArg(0);
			RegisterArg target = insn.getResult();
			if (target == null || target.getSVar() == null || source.getRegNum() != target.getRegNum()) {
				continue;
			}
			SSAVar sVar = target.getSVar();
			if (isUsedInBlock(sVar, bottomIf)) {
				continue;
			}
			List<RegisterArg> uses = sVar.getUseList();
			if (uses.isEmpty()) {
				plans.add(new MovePlan(insn, null));
				continue;
			}
			BlockNode singleDest = resolveSingleDestination(mth, uses, bottomSuccs);
			if (singleDest != null) {
				plans.add(new MovePlan(insn, singleDest));
			}
		}
		return plans;
	}

	private boolean isUsedInBlock(SSAVar sVar, BlockNode block) {
		for (RegisterArg use : sVar.getUseList()) {
			if (BlockUtils.blockContains(block, use.getParentInsn())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Never place the same {@link InsnNode} instance into multiple successor blocks (issue #2951).
	 * Returns a single destination block when either there is only one successor, or every use of
	 * the moved variable is dominated by a single successor with no other predecessors.
	 */
	private @Nullable BlockNode resolveSingleDestination(MethodNode mth, List<RegisterArg> uses, List<BlockNode> bottomSuccs) {
		if (bottomSuccs.size() == 1) {
			BlockNode onlySucc = bottomSuccs.get(0);
			return onlySucc.getPredecessors().size() == 1 ? onlySucc : null;
		}
		BlockNode candidate = null;
		for (RegisterArg use : uses) {
			InsnNode parentInsn = use.getParentInsn();
			if (parentInsn == null) {
				return null;
			}
			BlockNode useBlock = BlockUtils.getBlockByInsn(mth, parentInsn);
			if (useBlock == null) {
				return null;
			}
			BlockNode dominatingSucc = findDominatingSuccessor(bottomSuccs, useBlock);
			if (dominatingSucc == null) {
				return null;
			}
			if (candidate == null) {
				candidate = dominatingSucc;
			} else if (candidate != dominatingSucc) {
				return null;
			}
		}
		return candidate != null && candidate.getPredecessors().size() == 1 ? candidate : null;
	}

	private @Nullable BlockNode findDominatingSuccessor(List<BlockNode> bottomSuccs, BlockNode useBlock) {
		for (BlockNode succ : bottomSuccs) {
			if (succ == useBlock || useBlock.isDominator(succ)) {
				return succ;
			}
		}
		return null;
	}

	private static final class MovePlan {
		final InsnNode insn;
		final @Nullable BlockNode destination;

		MovePlan(InsnNode insn, @Nullable BlockNode destination) {
			this.insn = insn;
			this.destination = destination;
		}
	}
}
