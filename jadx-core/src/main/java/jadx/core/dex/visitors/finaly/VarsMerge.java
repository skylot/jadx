package jadx.core.dex.visitors.finaly;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.BooleanSupplier;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.instructions.args.CodeVar;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.utils.ListUtils;

/**
 * Variables of the finally body should be used also in the code before its copies,
 * but only if this doesn't change other values.
 */
final class VarsMerge {
	/**
	 * Values assigned before a copy with their variables
	 */
	private final Map<SSAVar, CodeVar> copyVars = new LinkedHashMap<>();
	/**
	 * Variable from a copy to variable of the finally body
	 */
	private final Map<CodeVar, CodeVar> mergeVars = new LinkedHashMap<>();
	/**
	 * Args which can't be replaced with a value
	 */
	private final List<RegisterArg> changedVars = new ArrayList<>();

	/**
	 * Copies which use the same value as the finally body, so nothing should be changed for them.
	 * But if another copy changes the variable of the finally body, these copies must assign it too.
	 */
	private final Map<CodeVar, List<BooleanSupplier>> sameValues = new HashMap<>();
	private final Set<CodeVar> changedFinallyVars = new HashSet<>();

	void keepVar(RegisterArg finallyReg, RegisterArg copyReg) {
		CodeVar copyVar = copyReg.getSVar().getCodeVar();
		if (copyVar != finallyReg.getSVar().getCodeVar()) {
			copyVars.putIfAbsent(copyReg.getSVar(), copyVar);
		}
	}

	/**
	 * @return false if the variable was already changed and can't be used for this copy
	 */
	boolean addSameValue(MethodNode mth, RegisterArg finallyReg, RegisterArg copyReg, Set<InsnNode> copyInsns) {
		CodeVar finallyVar = finallyReg.getSVar().getCodeVar();
		if (changedFinallyVars.contains(finallyVar)) {
			return add(mth, finallyReg, copyReg, copyInsns);
		}
		sameValues.computeIfAbsent(finallyVar, codeVar -> new ArrayList<>())
				.add(() -> add(mth, finallyReg, copyReg, copyInsns));
		return true;
	}

	/**
	 * @param copyInsns instructions of the copy, which will be removed
	 * @return false if the finally body and the copy can't use the same variable
	 */
	boolean add(MethodNode mth, RegisterArg finallyReg, RegisterArg copyReg, Set<InsnNode> copyInsns) {
		CodeVar finallyVar = finallyReg.getSVar().getCodeVar();
		CodeVar copyVar = copyReg.getSVar().getCodeVar();
		if (finallyVar != copyVar && mergeVars.get(copyVar) != finallyVar) {
			if (!canMerge(mth, finallyVar, copyVar, copyInsns)) {
				return false;
			}
			mergeVars.put(copyVar, finallyVar);
		}
		changedVars.add(finallyReg);
		changedVars.add(copyReg.getSVar().getAssign());
		if (finallyReg.getSVar() != copyReg.getSVar()) {
			changedFinallyVars.add(finallyVar);
			List<BooleanSupplier> copies = sameValues.remove(finallyVar);
			return copies == null || ListUtils.allMatch(copies, BooleanSupplier::getAsBoolean);
		}
		return true;
	}

	private boolean canMerge(MethodNode mth, CodeVar finallyVar, CodeVar copyVar, Set<InsnNode> copyInsns) {
		if (mergeVars.containsKey(copyVar) || mergeVars.containsKey(finallyVar) || mergeVars.containsValue(copyVar)) {
			return false;
		}
		return !VarsOverlap.isOverlap(mth, finallyVar, copyVar, copyInsns)
				&& ListUtils.noneMatch(mergeVars.entrySet(), entry -> entry.getValue() == finallyVar
						&& VarsOverlap.isOverlap(mth, entry.getKey(), copyVar, copyInsns));
	}

	void apply() {
		copyVars.forEach(VarsMerge::restoreVar);
		for (Entry<CodeVar, CodeVar> entry : mergeVars.entrySet()) {
			CodeVar copyVar = entry.getKey();
			CodeVar finallyVar = entry.getValue();
			finallyVar.mergeFlagsFrom(copyVar);
			new ArrayList<>(copyVar.getSsaVars()).forEach(ssaVar -> ssaVar.setCodeVar(finallyVar));
		}
		changedVars.forEach(arg -> arg.add(AFlag.DONT_INLINE));
	}

	private static void restoreVar(SSAVar ssaVar, CodeVar codeVar) {
		CodeVar currentVar = ssaVar.getCodeVar();
		if (currentVar != codeVar) {
			currentVar.getSsaVars().remove(ssaVar);
			ssaVar.setCodeVar(codeVar);
		}
	}
}
