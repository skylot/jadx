package jadx.core.dex.visitors;

import java.util.Collections;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.core.dex.attributes.nodes.GenericInfoAttr;
import jadx.core.dex.instructions.BaseInvokeNode;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.instructions.mods.ConstructorInsn;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.visitors.shrink.CodeShrinkVisitor;
import jadx.core.dex.visitors.typeinference.TypeInferenceVisitor;
import jadx.core.utils.exceptions.JadxException;

@JadxVisitor(
		name = "GenericTypesVisitor",
		desc = "Fix and apply generic type info",
		runAfter = TypeInferenceVisitor.class,
		runBefore = { CodeShrinkVisitor.class, MethodInvokeVisitor.class }
)
public class GenericTypesVisitor extends AbstractVisitor {
	private static final Logger LOG = LoggerFactory.getLogger(GenericTypesVisitor.class);

	@Override
	public void visit(MethodNode mth) throws JadxException {
		if (mth.isNoCode()) {
			return;
		}
		for (BlockNode block : mth.getBasicBlocks()) {
			for (InsnNode insn : block.getInstructions()) {
				if (insn.getType() == InsnType.CONSTRUCTOR) {
					attachGenericTypesInfo(mth, (ConstructorInsn) insn);
				}
			}
		}
	}

	private void attachGenericTypesInfo(MethodNode mth, ConstructorInsn insn) {
		try {
			RegisterArg resultArg = insn.getResult();
			if (resultArg == null) {
				return;
			}
			ArgType argType = resultArg.getSVar().getCodeVar().getType();
			if (argType == null) {
				return;
			}
			ClassNode cls = mth.root().resolveClass(insn.getClassType());
			if (cls != null && cls.getGenericTypeParameters().isEmpty()) {
				return;
			}
			if (argType.getGenericTypes() == null) {
				if (cls != null && isInheritedGenericUsed(mth, cls, resultArg.getSVar())) {
					// raw type also erases generics in super types, use diamond to keep them
					insn.addAttr(new GenericInfoAttr(Collections.emptyList()));
				}
				return;
			}
			insn.addAttr(new GenericInfoAttr(argType.getGenericTypes()));
		} catch (Exception e) {
			LOG.error("Failed to attach constructor generic info", e);
		}
	}

	/**
	 * Check if instance used only to invoke super class method with return type resolved by super type
	 * generics
	 */
	private static boolean isInheritedGenericUsed(MethodNode mth, ClassNode cls, SSAVar instanceVar) {
		if (instanceVar.getUseCount() != 1) {
			return false;
		}
		RegisterArg useArg = instanceVar.getUseList().get(0);
		InsnNode useInsn = useArg.getParentInsn();
		if (!(useInsn instanceof BaseInvokeNode)) {
			return false;
		}
		BaseInvokeNode invokeInsn = (BaseInvokeNode) useInsn;
		if (invokeInsn.getInstanceArg() != useArg) {
			return false;
		}
		MethodNode callMth = mth.root().getMethodUtils().resolveMethod(invokeInsn);
		return callMth != null
				&& !callMth.getParentClass().equals(cls)
				&& callMth.getReturnType().containsTypeVariable();
	}
}
