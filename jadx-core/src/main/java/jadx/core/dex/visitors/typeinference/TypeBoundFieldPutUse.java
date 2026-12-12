package jadx.core.dex.visitors.typeinference;

import jadx.core.dex.info.FieldInfo;
import jadx.core.dex.instructions.IndexInsnNode;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.nodes.RootNode;

/**
 * Dynamic bound for value put into instance field of generic type.
 * Bound type calculated using instance generic type.
 */
public final class TypeBoundFieldPutUse implements ITypeBoundDynamic {
	private final RootNode root;
	private final IndexInsnNode putNode;
	private final FieldInfo fieldInfo;
	private final RegisterArg arg;
	private final ArgType initType;

	public TypeBoundFieldPutUse(RootNode root, IndexInsnNode putNode, RegisterArg arg, ArgType initType) {
		this.root = root;
		this.putNode = putNode;
		this.fieldInfo = (FieldInfo) putNode.getIndex();
		this.arg = arg;
		this.initType = initType;
	}

	@Override
	public BoundEnum getBound() {
		return BoundEnum.USE;
	}

	@Override
	public ArgType getType(TypeUpdateInfo updateInfo) {
		return getValueType(updateInfo.getType(getInstanceArg()));
	}

	@Override
	public ArgType getType() {
		return getValueType(getInstanceArg().getType());
	}

	private ArgType getValueType(ArgType instanceType) {
		ArgType resultGeneric = root.getTypeUtils().replaceClassGenerics(instanceType, initType);
		if (resultGeneric != null && !resultGeneric.isWildcard()) {
			return resultGeneric;
		}
		return initType;
	}

	private InsnArg getInstanceArg() {
		return putNode.getArg(1);
	}

	@Override
	public RegisterArg getArg() {
		return arg;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (o == null || getClass() != o.getClass()) {
			return false;
		}
		TypeBoundFieldPutUse that = (TypeBoundFieldPutUse) o;
		return putNode.equals(that.putNode);
	}

	@Override
	public int hashCode() {
		return putNode.hashCode();
	}

	@Override
	public String toString() {
		return "FieldPutUse{" + fieldInfo
				+ ", type=" + getType()
				+ ", instanceArg=" + getInstanceArg()
				+ '}';
	}
}
