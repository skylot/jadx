package jadx.core.dex.visitors;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.LoopInfo;
import jadx.core.dex.instructions.IfNode;
import jadx.core.dex.instructions.IfOp;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.tests.api.IntegrationTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

// issue #2951
class TestAdjustForIfMerge extends IntegrationTest {

	public static class TestCls {
		public int test(int x, boolean a, boolean b) {
			if (a) {
				x = x + 1;
			}
			if (b) {
				return x + 2;
			}
			return x + 3;
		}
	}

	@Test
	void testNoDuplicateInsnInstances() {
		ClassNode cls = getClassNode(TestCls.class);
		MethodNode mth = cls.searchMethodByShortName("test");
		assertThat(mth).isNotNull();

		Map<InsnNode, BlockNode> seen = new IdentityHashMap<>();
		for (BlockNode block : mth.getBasicBlocks()) {
			for (InsnNode insn : block.getInstructions()) {
				BlockNode prev = seen.put(insn, block);
				assertThat(prev)
						.withFailMessage("Duplicate InsnNode %s in %s and %s", insn, prev, block)
						.isNull();
			}
		}
		assertThat(cls).code().doesNotContain("JADX WARN: Failed");
	}

	@Test
	void testDoesNotMovePastExcludedLoopSuccessor() {
		MethodNode mth = getMethodNode();
		BlockNode pred = new BlockNode(0, 0, 0);
		BlockNode blk = new BlockNode(1, 1, 1);
		BlockNode bottomIf = new BlockNode(2, 2, 2);
		BlockNode exitBlock = new BlockNode(3, 3, 3);
		BlockNode loopStart = new BlockNode(4, 4, 4);

		link(pred, blk);
		link(blk, bottomIf);
		link(bottomIf, exitBlock);
		link(bottomIf, loopStart);

		setDom(loopStart, pred, blk, bottomIf);
		setDom(exitBlock, pred, blk, bottomIf);

		bottomIf.add(AFlag.LOOP_END);
		bottomIf.addAttr(AType.LOOP, new LoopInfo(loopStart, bottomIf, Set.of(loopStart, bottomIf)));

		pred.getInstructions().add(new IfNode(IfOp.EQ, 0, InsnArg.reg(0, ArgType.INT), InsnArg.lit(0, ArgType.INT)));
		bottomIf.getInstructions().add(new IfNode(IfOp.EQ, 0, InsnArg.reg(2, ArgType.INT), InsnArg.lit(0, ArgType.INT)));

		InsnNode move = sameRegMove(1);
		blk.getInstructions().add(move);

		InsnNode useInLoopStart = new InsnNode(InsnType.RETURN, 1);
		RegisterArg useArg = InsnArg.reg(1, ArgType.INT);
		useInLoopStart.addArg(useArg);
		move.getResult().getSVar().use(useArg);
		loopStart.getInstructions().add(useInLoopStart);

		setBlocks(mth, List.of(pred, blk, bottomIf, exitBlock, loopStart));

		new AdjustForIfMergeVisitor().visit(mth);

		assertThat(blk.getInstructions()).containsExactly(move);
		assertThat(exitBlock.getInstructions()).isEmpty();
	}

	@Test
	void testSingleDestinationMoveIsRelocated() {
		MethodNode mth = getMethodNode();
		BlockNode pred = new BlockNode(0, 0, 0);
		BlockNode blk = new BlockNode(1, 1, 1);
		BlockNode bottomIf = new BlockNode(2, 2, 2);
		BlockNode succA = new BlockNode(3, 3, 3);
		BlockNode succB = new BlockNode(4, 4, 4);

		link(pred, blk);
		link(blk, bottomIf);
		link(bottomIf, succA);
		link(bottomIf, succB);

		setDom(succA, pred, blk, bottomIf);
		setDom(succB, pred, blk, bottomIf);

		pred.getInstructions().add(new IfNode(IfOp.EQ, 0, InsnArg.reg(0, ArgType.INT), InsnArg.lit(0, ArgType.INT)));
		bottomIf.getInstructions().add(new IfNode(IfOp.EQ, 0, InsnArg.reg(2, ArgType.INT), InsnArg.lit(0, ArgType.INT)));

		InsnNode move = sameRegMove(1);
		blk.getInstructions().add(move);

		InsnNode useInSuccA = new InsnNode(InsnType.RETURN, 1);
		RegisterArg useArg = InsnArg.reg(1, ArgType.INT);
		useInSuccA.addArg(useArg);
		move.getResult().getSVar().use(useArg);
		succA.getInstructions().add(useInSuccA);

		setBlocks(mth, List.of(pred, blk, bottomIf, succA, succB));

		new AdjustForIfMergeVisitor().visit(mth);

		assertThat(blk.getInstructions()).isEmpty();
		assertThat(succA.getInstructions()).containsExactly(move, useInSuccA);
		assertThat(succB.getInstructions()).isEmpty();
	}

	@Test
	void testDoesNotMoveIntoSourceBlockInCycle() {
		MethodNode mth = getMethodNode();
		BlockNode blk = new BlockNode(0, 0, 0);
		BlockNode bottomIf = new BlockNode(1, 1, 1);
		BlockNode exitBlock = new BlockNode(2, 2, 2);

		link(bottomIf, blk);
		link(blk, bottomIf);
		link(bottomIf, exitBlock);

		setDom(blk, bottomIf);
		setDom(exitBlock, bottomIf);

		bottomIf.getInstructions().add(new IfNode(IfOp.EQ, 0, InsnArg.reg(2, ArgType.INT), InsnArg.lit(0, ArgType.INT)));

		InsnNode earlier = new InsnNode(InsnType.NOP, 0);
		InsnNode move = sameRegMove(1);
		RegisterArg useArg = InsnArg.reg(1, ArgType.INT);
		InsnNode useInBlk = new InsnNode(InsnType.RETURN, 1);
		useInBlk.addArg(useArg);
		move.getResult().getSVar().use(useArg);
		blk.getInstructions().addAll(List.of(earlier, move, useInBlk));

		setBlocks(mth, List.of(blk, bottomIf, exitBlock));

		new AdjustForIfMergeVisitor().visit(mth);

		assertThat(blk.getInstructions()).containsExactly(earlier, move, useInBlk);
	}

	private MethodNode getMethodNode() {
		ClassNode cls = getClassNode(TestCls.class);
		MethodNode mth = cls.searchMethodByShortName("test");
		assertThat(mth).isNotNull();
		return mth;
	}

	private static InsnNode sameRegMove(int regNum) {
		InsnNode move = new InsnNode(InsnType.MOVE, 1);
		RegisterArg result = InsnArg.reg(regNum, ArgType.INT);
		move.setResult(result);
		move.addArg(InsnArg.reg(regNum, ArgType.INT));
		new SSAVar(regNum, 0, result);
		return move;
	}

	private static void link(BlockNode from, BlockNode to) {
		from.getSuccessors().add(to);
		to.getPredecessors().add(from);
	}

	private static void setDom(BlockNode node, BlockNode... dominators) {
		BitSet doms = new BitSet();
		for (BlockNode d : dominators) {
			doms.set(d.getId());
		}
		node.setDoms(doms);
	}

	private static void setBlocks(MethodNode mth, List<BlockNode> blocks) {
		mth.setBasicBlocks(new ArrayList<>(blocks));
		for (BlockNode block : blocks) {
			block.updateCleanSuccessors();
		}
	}
}
