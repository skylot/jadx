package jadx.api;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import jadx.api.metadata.ICodeAnnotation;
import jadx.api.metadata.ICodeNodeRef;
import jadx.core.dex.info.AccessInfo;
import jadx.core.dex.info.MethodInfo;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.utils.Utils;

public final class JavaMethod implements JavaNode {
	private final MethodNode mth;
	private final JavaClass parent;

	JavaMethod(JavaClass cls, MethodNode m) {
		this.parent = cls;
		this.mth = m;
	}

	@Override
	public String getName() {
		return mth.getAlias();
	}

	@Override
	public String getFullName() {
		return mth.getMethodInfo().getFullName();
	}

	public String getRawName() {
		return mth.getName();
	}

	public String getShortId() {
		return mth.getMethodInfo().getShortId();
	}

	@Override
	public JavaClass getDeclaringClass() {
		return parent;
	}

	@Override
	public JavaClass getTopParentClass() {
		return parent.getTopParentClass();
	}

	public AccessInfo getAccessFlags() {
		return mth.getAccessFlags();
	}

	public List<ArgType> getArguments() {
		List<ArgType> infoArgTypes = mth.getMethodInfo().getArgumentsTypes();
		if (infoArgTypes.isEmpty()) {
			return Collections.emptyList();
		}
		List<ArgType> arguments = mth.getArgTypes();
		return Utils.collectionMap(arguments,
				type -> ArgType.tryToResolveClassAlias(mth.root(), type));
	}

	public ArgType getReturnType() {
		ArgType retType = mth.getReturnType();
		return ArgType.tryToResolveClassAlias(mth.root(), retType);
	}

	@Override
	public List<JavaNode> getUseIn() {
		return getDeclaringClass().getRootDecompiler().convertNodes(mth.getUseIn());
	}

	public List<JavaNode> getUsed() {
		return getDeclaringClass().getRootDecompiler().convertNodes(mth.getUsed());
	}

	public List<MethodInfo> getUnresolvedUsed() {
		return mth.getUnresolvedUsed();
	}

	public boolean callsSelf() {
		return mth.callsSelf();
	}

	/**
	 * Methods from the same override hierarchy, including methods linked by a bridge.
	 * Current method included, empty if there are no other methods.
	 */
	public List<JavaMethod> getOverrideRelatedMethods() {
		JadxDecompiler decompiler = getDeclaringClass().getRootDecompiler();
		return mth.root().getMethodUtils().collectRelatedMethods(mth)
				.stream()
				.map(decompiler::convertMethodNode)
				.collect(Collectors.toList());
	}

	public boolean isConstructor() {
		return mth.getMethodInfo().isConstructor();
	}

	public boolean isClassInit() {
		return mth.getMethodInfo().isClassInit();
	}

	@Override
	public int getDefPos() {
		MethodNode currentMth = mth.getParentClass().searchMethod(mth.getMethodInfo());
		if (currentMth == null) {
			currentMth = mth;
		}
		int defPos = currentMth.getDefPosition();
		if (defPos != 0) {
			return defPos;
		}
		// definition of a method merged with its bridge is linked to the bridge
		for (MethodNode linkedMth : currentMth.root().getMethodUtils().getBridgeLinkedMethods(currentMth)) {
			if (linkedMth.getDefPosition() != 0) {
				return linkedMth.getDefPosition();
			}
		}
		return 0;
	}

	public String getCodeStr() {
		return mth.getCodeStr();
	}

	@Override
	public void removeAlias() {
		this.mth.getMethodInfo().removeAlias();
	}

	@Override
	public boolean isOwnCodeAnnotation(ICodeAnnotation ann) {
		if (ann.getAnnType() == ICodeAnnotation.AnnType.METHOD) {
			return ann.equals(mth);
		}
		return false;
	}

	@Override
	public ICodeNodeRef getCodeNodeRef() {
		return mth;
	}

	public MethodNode getMethodNode() {
		return mth;
	}

	@Override
	public int hashCode() {
		return mth.hashCode();
	}

	@Override
	public boolean equals(Object o) {
		return this == o || o instanceof JavaMethod && mth.equals(((JavaMethod) o).mth);
	}

	@Override
	public String toString() {
		return mth.toString();
	}
}
