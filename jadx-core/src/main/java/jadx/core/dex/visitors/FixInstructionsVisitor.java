package jadx.core.dex.visitors;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.instructions.ArithNode;
import jadx.core.dex.instructions.ConstStringNode;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.nodes.IBlock;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.visitors.regions.CheckRegions;
import jadx.core.dex.visitors.regions.DepthRegionTraversal;
import jadx.core.dex.visitors.regions.IRegionVisitor;
import jadx.core.utils.exceptions.JadxException;

@JadxVisitor(
		name = "FixInstructionsVisitor",
		desc = "Verify and fix instructions (args, casts, compiler inference)",
		runAfter = {
				SimplifyVisitor.class, // run STR_CONCAT fix after conversion from StringBuilder
				CheckRegions.class // work with Regions IR
		}
)
public class FixInstructionsVisitor extends AbstractVisitor implements IRegionVisitor {

	@Override
	public void visit(MethodNode mth) throws JadxException {
		if (mth.isNoCode()) {
			return;
		}
		DepthRegionTraversal.traverse(mth, this);
	}

	@Override
	public void processBlock(MethodNode mth, IBlock container) {
		for (InsnNode insn : container.getInstructions()) {
			insn.visitInsns(this::fixInsn);
		}
	}

	private void fixInsn(InsnNode insn) {
		switch (insn.getType()) {
			case STR_CONCAT:
				// check if we need to insert empty string arg to force '+' to use string concatenation
				if (forceStringConcat(insn)) {
					insn.getArgList().add(0, InsnArg.wrapInsnIntoArg(new ConstStringNode("")));
				}
				break;

			case ARITH:
				if (forceExplicitLong((ArithNode) insn)) {
					insn.getArg(0).add(AFlag.EXPLICIT_PRIMITIVE_TYPE);
				}
				break;
		}
	}

	/**
	 * Without 'L' suffix long constant is an int, so compiler will use an int operation
	 * if type of the second arg doesn't matter (shift) or the second arg is also a constant.
	 */
	private static boolean forceExplicitLong(ArithNode arith) {
		InsnArg firstArg = arith.getArg(0);
		return firstArg.isLiteral()
				&& firstArg.getType() == ArgType.LONG
				&& (arith.getOp().isShift() || arith.getArg(1).isLiteral());
	}

	private static boolean forceStringConcat(InsnNode insn) {
		int argsCount = insn.getArgsCount();
		if (argsCount == 0 || insn.getArg(0).getType().equals(ArgType.STRING)) {
			return false;
		}
		// a single non-string arg (`c + ""`) also needs the empty string to stay a string
		return argsCount == 1 || !insn.getArg(1).getType().equals(ArgType.STRING);
	}

	@Override
	public boolean enterRegion(MethodNode mth, IRegion region) {
		return true;
	}

	@Override
	public void leaveRegion(MethodNode mth, IRegion region) {
	}
}
