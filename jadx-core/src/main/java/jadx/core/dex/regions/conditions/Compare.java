package jadx.core.dex.regions.conditions;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.instructions.IfNode;
import jadx.core.dex.instructions.IfOp;
import jadx.core.dex.instructions.args.InsnArg;

public final class Compare {
	private final IfNode insn;
	private boolean inverted;

	public Compare(IfNode insn) {
		insn.add(AFlag.HIDDEN);
		this.insn = insn;
		this.inverted = insn.isInverted();
	}

	public IfOp getOp() {
		// insn is shared if block is duplicated and can be inverted by condition from other region
		return inverted == insn.isInverted() ? insn.getOp() : insn.getOp().invert();
	}

	public InsnArg getA() {
		return insn.getArg(0);
	}

	public InsnArg getB() {
		return insn.getArg(1);
	}

	public IfNode getInsn() {
		return insn;
	}

	public Compare invert() {
		insn.invertCondition();
		inverted = !inverted;
		return this;
	}

	public void normalize() {
		insn.normalize();
	}

	@Override
	public String toString() {
		return getA() + " " + getOp().getSymbol() + ' ' + getB();
	}
}
