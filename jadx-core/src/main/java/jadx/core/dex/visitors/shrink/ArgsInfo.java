package jadx.core.dex.visitors.shrink;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import jadx.core.Consts;
import jadx.core.dex.info.FieldInfo;
import jadx.core.dex.info.MethodInfo;
import jadx.core.dex.instructions.BaseInvokeNode;
import jadx.core.dex.instructions.IndexInsnNode;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.InsnWrapArg;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.mods.TernaryInsn;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.regions.conditions.IfCondition;
import jadx.core.utils.EmptyBitSet;
import jadx.core.utils.Utils;
import jadx.core.utils.exceptions.JadxRuntimeException;

final class ArgsInfo {
	private final InsnNode insn;
	private final List<ArgsInfo> argsList;
	private final List<RegisterArg> args;
	private final int pos;
	private int inlineBorder;
	private ArgsInfo inlinedInsn;
	private @Nullable List<ArgsInfo> wrappedInsns;

	public ArgsInfo(InsnNode insn, List<ArgsInfo> argsList, int pos) {
		this.insn = insn;
		this.argsList = argsList;
		this.pos = pos;
		this.inlineBorder = pos;
		this.args = getArgs(insn);
	}

	public static List<RegisterArg> getArgs(InsnNode insn) {
		List<RegisterArg> args = new ArrayList<>();
		addArgs(insn, args);
		return args;
	}

	private static void addArgs(InsnNode insn, List<RegisterArg> args) {
		if (insn.getType() == InsnType.TERNARY) {
			args.addAll(((TernaryInsn) insn).getCondition().getRegisterArgs());
		}
		List<InsnArg> operands = getOperandsInEvalOrder(insn);
		for (InsnArg arg : operands) {
			if (arg.isRegister()) {
				args.add((RegisterArg) arg);
			}
		}
		for (InsnArg arg : operands) {
			if (arg.isInsnWrap()) {
				addArgs(((InsnWrapArg) arg).getWrapInsn(), args);
			}
		}
	}

	public InsnNode getInsn() {
		return insn;
	}

	List<RegisterArg> getArgs() {
		return args;
	}

	public BitSet getArgsSet() {
		if (args.isEmpty() && Utils.isEmpty(wrappedInsns)) {
			return EmptyBitSet.EMPTY;
		}
		BitSet set = new BitSet();
		fillArgsSet(set);
		return set;
	}

	private void fillArgsSet(BitSet set) {
		for (RegisterArg arg : args) {
			set.set(arg.getRegNum());
		}
		List<ArgsInfo> wrapList = wrappedInsns;
		if (wrapList != null) {
			for (ArgsInfo wrappedInsn : wrapList) {
				wrappedInsn.fillArgsSet(set);
			}
		}
	}

	public WrapInfo checkInline(int assignPos, RegisterArg arg) {
		// The border preserves argument order, but each argument moves all the way to this instruction.
		if (assignPos >= inlineBorder || !canMove(assignPos, pos)) {
			return null;
		}
		inlineBorder = assignPos;
		return inline(assignPos, arg);
	}

	private boolean canMove(int from, int to) {
		ArgsInfo startInfo = argsList.get(from);
		int start = from + 1;
		// Avoid collecting registers for arguments already adjacent after inlining.
		while (start < to && argsList.get(start).getInlinedInsn() == this) {
			start++;
		}
		if (start == to) {
			return true;
		}
		if (start > to) {
			throw new JadxRuntimeException("Invalid inline insn positions: " + start + " - " + to);
		}
		BitSet movedSet = startInfo.getArgsSet();
		if (movedSet == EmptyBitSet.EMPTY && startInfo.insn.isConstInsn()) {
			return true;
		}
		boolean canReorder = startInfo.canReorder();
		for (int i = start; i < to; i++) {
			ArgsInfo argsInfo = argsList.get(i);
			if (argsInfo.getInlinedInsn() == this) {
				continue;
			}
			InsnNode curInsn = argsInfo.insn;
			if (canReorder) {
				if (usedArgAssign(curInsn, movedSet)) {
					return false;
				}
			} else {
				if (!curInsn.canReorder() || usedArgAssign(curInsn, movedSet)) {
					return false;
				}
			}
		}
		return true;
	}

	private boolean canReorder() {
		if (!insn.canReorder()) {
			return false;
		}
		List<ArgsInfo> wrapList = wrappedInsns;
		if (wrapList != null) {
			for (ArgsInfo wrapInsn : wrapList) {
				if (!wrapInsn.canReorder()) {
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * The expression of {@code useInsn} can already contain instructions from a previous code shrink.
	 * {@code insn} can't become a part of {@code arg} if one of them is evaluated before {@code arg},
	 * but was executed after {@code insn} (has a greater offset) and the order is observable.
	 */
	static boolean canMoveIntoExpression(InsnNode insn, InsnNode useInsn, RegisterArg arg) {
		boolean calls = anyInsn(insn, ArgsInfo::isCall);
		if (!calls && !anyInsn(insn, ArgsInfo::isMutableRead)) {
			return true;
		}
		for (InsnArg useArg : getArgsInEvalOrder(useInsn)) {
			if (useArg == arg) {
				return true;
			}
			if (useArg.isInsnWrap()) {
				InsnNode wrapInsn = ((InsnWrapArg) useArg).getWrapInsn();
				if (contains(wrapInsn, arg)) {
					return canMoveIntoExpression(insn, wrapInsn, arg);
				}
				if (anyInsn(wrapInsn, w -> w.getOffset() > insn.getOffset() && (isCall(w) || calls && isMutableRead(w)))) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean isCall(InsnNode insn) {
		return (insn.getType() == InsnType.INVOKE || insn.getType() == InsnType.CONSTRUCTOR)
				&& !isStringBuilding(((BaseInvokeNode) insn).getCallMth());
	}

	/**
	 * D8 creates a StringBuilder for string concatenation after all parts are computed.
	 * Moving a part into it is not observable.
	 */
	private static boolean isStringBuilding(MethodInfo mth) {
		return mth.getDeclClass().getFullName().equals(Consts.CLASS_STRING_BUILDER)
				&& (mth.isConstructor() || mth.getName().equals("append"))
				&& mth.getArgumentsTypes().stream().allMatch(t -> t.isPrimitive() || t.equals(ArgType.STRING));
	}

	private static boolean isMutableRead(InsnNode insn) {
		switch (insn.getType()) {
			case AGET:
				return true;
			case IGET:
			case SGET:
				return !((FieldInfo) ((IndexInsnNode) insn).getIndex()).isFinal();
			default:
				return false;
		}
	}

	private static boolean anyInsn(InsnNode insn, Predicate<InsnNode> test) {
		if (test.test(insn)) {
			return true;
		}
		for (InsnArg arg : getArgsInEvalOrder(insn)) {
			if (arg.isInsnWrap() && anyInsn(((InsnWrapArg) arg).getWrapInsn(), test)) {
				return true;
			}
		}
		return false;
	}

	private static boolean contains(InsnNode insn, RegisterArg arg) {
		for (InsnArg useArg : getArgsInEvalOrder(insn)) {
			if (useArg == arg
					|| useArg.isInsnWrap() && contains(((InsnWrapArg) useArg).getWrapInsn(), arg)) {
				return true;
			}
		}
		return false;
	}

	private static List<InsnArg> getArgsInEvalOrder(InsnNode insn) {
		List<InsnArg> args = new ArrayList<>();
		if (insn.getType() == InsnType.TERNARY) {
			addConditionArgs(((TernaryInsn) insn).getCondition(), args);
		}
		args.addAll(getOperandsInEvalOrder(insn));
		return args;
	}

	private static List<InsnArg> getOperandsInEvalOrder(InsnNode insn) {
		List<InsnArg> operands = new ArrayList<>(insn.getArgList());
		if (insn.getType() == InsnType.IPUT) {
			// the instance is the second argument, but it is evaluated before the value
			Collections.reverse(operands);
		}
		return operands;
	}

	private static void addConditionArgs(IfCondition condition, List<InsnArg> args) {
		if (condition.isCompare()) {
			for (InsnArg arg : condition.getCompare().getInsn().getArguments()) {
				args.add(arg);
			}
		} else {
			condition.getArgs().forEach(c -> addConditionArgs(c, args));
		}
	}

	static boolean usedArgAssign(InsnNode insn, BitSet args) {
		if (args.isEmpty()) {
			return false;
		}
		RegisterArg result = insn.getResult();
		if (result == null) {
			return false;
		}
		return args.get(result.getRegNum());
	}

	WrapInfo inline(int assignInsnPos, RegisterArg arg) {
		ArgsInfo argsInfo = argsList.get(assignInsnPos);
		argsInfo.inlinedInsn = this;
		if (wrappedInsns == null) {
			wrappedInsns = new ArrayList<>(args.size());
		}
		wrappedInsns.add(argsInfo);
		return new WrapInfo(argsInfo.insn, arg);
	}

	ArgsInfo getInlinedInsn() {
		if (inlinedInsn != null) {
			ArgsInfo parent = inlinedInsn.getInlinedInsn();
			if (parent != null) {
				inlinedInsn = parent;
			}
		}
		return inlinedInsn;
	}

	@Override
	public String toString() {
		return "ArgsInfo: |" + inlineBorder
				+ " ->" + (inlinedInsn == null ? "-" : inlinedInsn.pos)
				+ ' ' + args + " : " + insn;
	}
}
