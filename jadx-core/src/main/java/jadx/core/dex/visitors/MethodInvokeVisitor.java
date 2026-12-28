package jadx.core.dex.visitors;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.core.Consts;
import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.info.MethodInfo;
import jadx.core.dex.instructions.BaseInvokeNode;
import jadx.core.dex.instructions.ConstClassNode;
import jadx.core.dex.instructions.IndexInsnNode;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.InsnWrapArg;
import jadx.core.dex.instructions.args.LiteralArg;
import jadx.core.dex.instructions.args.PrimitiveType;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.mods.ConstructorInsn;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.IMethodDetails;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.nodes.RootNode;
import jadx.core.dex.nodes.utils.TypeUtils;
import jadx.core.dex.visitors.methods.MutableMethodDetails;
import jadx.core.dex.visitors.shrink.CodeShrinkVisitor;
import jadx.core.dex.visitors.typeinference.TypeCompare;
import jadx.core.dex.visitors.typeinference.TypeCompareEnum;
import jadx.core.utils.InsnUtils;
import jadx.core.utils.Utils;
import jadx.core.utils.exceptions.JadxRuntimeException;

@JadxVisitor(
		name = "MethodInvokeVisitor",
		desc = "Process additional info for method invocation (overload, vararg)",
		runAfter = {
				CodeShrinkVisitor.class,
				ModVisitor.class
		},
		runBefore = {
				SimplifyVisitor.class // run before cast remove and StringBuilder replace
		}
)
public class MethodInvokeVisitor extends AbstractVisitor {
	private static final Logger LOG = LoggerFactory.getLogger(MethodInvokeVisitor.class);

	private RootNode root;

	@Override
	public void init(RootNode root) {
		this.root = root;
	}

	@Override
	public void visit(MethodNode mth) {
		if (mth.isNoCode()) {
			return;
		}
		for (BlockNode block : mth.getBasicBlocks()) {
			if (block.contains(AFlag.DONT_GENERATE)) {
				continue;
			}
			for (InsnNode insn : block.getInstructions()) {
				if (insn.contains(AFlag.DONT_GENERATE)) {
					continue;
				}
				insn.visitInsns(in -> {
					if (in instanceof BaseInvokeNode) {
						processInvoke(mth, ((BaseInvokeNode) in));
					}
				});
			}
		}
	}

	private void processInvoke(MethodNode parentMth, BaseInvokeNode invokeInsn) {
		MethodInfo callMth = invokeInsn.getCallMth();
		if (callMth.getArgsCount() == 0) {
			return;
		}
		IMethodDetails mthDetails = root.getMethodUtils().getMethodDetails(invokeInsn);
		if (mthDetails == null) {
			if (Consts.DEBUG) {
				parentMth.addDebugComment("Method info not found: " + callMth);
			}
			processUnknown(invokeInsn);
		} else {
			if (mthDetails.isVarArg()) {
				ArgType last = Utils.last(mthDetails.getArgTypes());
				if (last != null && last.isArray()) {
					invokeInsn.add(AFlag.VARARG_CALL);
				}
			}
			processOverloaded(parentMth, invokeInsn, mthDetails);
		}
	}

	private void processOverloaded(MethodNode parentMth, BaseInvokeNode invokeInsn, IMethodDetails mthDetails) {
		MethodInfo callMth = invokeInsn.getCallMth();
		ArgType callCls = getCallClassFromInvoke(parentMth, invokeInsn, callMth);
		List<IMethodDetails> overloadMethods = root.getMethodUtils().collectOverloadedMethods(callCls, callMth);
		if (overloadMethods.isEmpty()) {
			// not overloaded
			return;
		}

		// resolve generic type variables
		TypeUtils typeUtils = root.getTypeUtils();
		ArgType instanceType = getClsCallType(invokeInsn);
		ArgType declClsType = typeUtils.getAsSuperType(instanceType, mthDetails.getMethodInfo().getDeclClass().getType().getObject());
		Map<ArgType, ArgType> clsTypeVars = typeUtils.getTypeVariablesMapping(declClsType == null ? instanceType : declClsType);
		// type variables of method can hide variables of class
		Map<ArgType, ArgType> visibleClsTypeVars = removeTypeParameters(clsTypeVars, mthDetails);
		Map<ArgType, ArgType> argsTypeVars = typeUtils.getTypeVarMappingForInvoke(invokeInsn, collectArgTypes(invokeInsn));
		// type variables set in declaration of a not generic subclass don't depend on args
		boolean fixedClsTypeVars = declClsType != null && !instanceType.isGeneric();
		Map<ArgType, ArgType> typeVarsMapping = fixedClsTypeVars
				? Utils.mergeMaps(argsTypeVars, visibleClsTypeVars)
				: Utils.mergeMaps(visibleClsTypeVars, argsTypeVars);
		IMethodDetails effectiveMthDetails = resolveTypeVars(mthDetails, typeVarsMapping);
		List<ArgType> clsArgTypes = eraseTypeParameters(mthDetails, clsTypeVars).getArgTypes();
		boolean rawInstance = !invokeInsn.isStaticCall() && clsTypeVars.isEmpty()
				&& !typeUtils.getClassGenerics(callMth.getDeclClass().getType()).isEmpty();
		List<IMethodDetails> otherMethods = overloadMethods.stream()
				// differs only in return type => bridge method
				.filter(m -> !m.getMethodInfo().getArgumentsTypes().equals(callMth.getArgumentsTypes()))
				.map(m -> eraseTypeParameters(m, clsTypeVars))
				// same args with type variables of class resolved => overridden method
				.filter(m -> !m.getArgTypes().equals(clsArgTypes))
				// compiler ignores all type arguments in methods of a raw type
				.map(m -> rawInstance ? withArgTypes(m, m.getMethodInfo().getArgumentsTypes()) : m)
				.collect(Collectors.toList());
		if (otherMethods.isEmpty()) {
			return;
		}
		List<IMethodDetails> effectiveOverloadMethods = new ArrayList<>(otherMethods);
		effectiveOverloadMethods.add(effectiveMthDetails);

		// search cast types to resolve overloading
		int argsOffset = invokeInsn.getFirstArgOffset();
		List<ArgType> compilerVarTypes = collectCompilerVarTypes(invokeInsn, argsOffset);
		List<ArgType> castTypes = searchCastTypes(parentMth, effectiveMthDetails, effectiveOverloadMethods, compilerVarTypes);
		boolean unknownArrayType = mthDetails.getArgTypes().stream().anyMatch(t -> isArrayOfUnknownClsType(t, mthDetails, clsTypeVars));
		IMethodDetails erasedMthDetails = eraseTypeParameters(mthDetails, unknownArrayType ? clsTypeVars : typeVarsMapping);
		if (isOtherMethodPreferred(erasedMthDetails, otherMethods, castTypes)) {
			castTypes = erasedMthDetails.getArgTypes();
			effectiveMthDetails = resolveTypeVars(mthDetails, useErasedTypes(typeVarsMapping, mthDetails, castTypes));
		}
		List<ArgType> resultCastTypes = expandTypes(parentMth, effectiveMthDetails, castTypes);
		fixGenericCasts(invokeInsn, otherMethods, compilerVarTypes, resultCastTypes);
		applyArgsCast(invokeInsn, argsOffset, compilerVarTypes, resultCastTypes);
		if (invokeInsn.contains(AFlag.VARARG_CALL)
				&& (isArrayOfUnknownClsType(Utils.last(mthDetails.getArgTypes()), mthDetails, clsTypeVars)
						|| isOtherAcceptVarArg(invokeInsn, otherMethods, resultCastTypes))) {
			// keep array creation
			invokeInsn.remove(AFlag.VARARG_CALL);
		}
	}

	/**
	 * If an arg is cast to the erased type of type variable, all other args should use the same type
	 */
	private static Map<ArgType, ArgType> useErasedTypes(Map<ArgType, ArgType> typeVarsMapping, IMethodDetails mthDetails,
			List<ArgType> erasedTypes) {
		Map<ArgType, ArgType> map = new HashMap<>(typeVarsMapping);
		List<ArgType> argTypes = mthDetails.getArgTypes();
		for (int i = 0; i < argTypes.size(); i++) {
			if (argTypes.get(i).isGenericType()) {
				map.put(argTypes.get(i), erasedTypes.get(i));
			}
		}
		return map;
	}

	/**
	 * Type arguments of a generic method call are inferred from the expected type, but not from a cast:
	 * {@code Collections.singletonMap("k", "v")} is accepted as {@code Map<String, Object>},
	 * but under a cast it is {@code Map<String, String>}, so a cast to the first type is an error.
	 * Type arguments of a variable also can't be changed with a cast.
	 * <br>
	 * Remove such cast if it is not needed to select the method, otherwise add a cast to the raw type
	 * before it.
	 */
	private void fixGenericCasts(BaseInvokeNode invokeInsn, List<IMethodDetails> otherMethods,
			List<ArgType> compilerVarTypes, List<ArgType> castTypes) {
		int argsOffset = invokeInsn.getFirstArgOffset();
		// types without inferred type arguments, should be used to check other methods
		List<ArgType> selectTypes = new ArrayList<>(castTypes);
		for (int i = 0; i < castTypes.size(); i++) {
			ArgType castType = castTypes.get(i);
			ArgType compilerType = compilerVarTypes.get(i);
			if (!castType.isGeneric() || castType.equals(compilerType)) {
				continue;
			}
			InsnArg arg = invokeInsn.getArg(i + argsOffset);
			if (isTypeInferred(arg, castType)) {
				selectTypes.set(i, eraseTypeArgs(compilerType));
				if (otherMethods.stream().noneMatch(m -> isApplicableWithBoxing(m.getArgTypes(), selectTypes))) {
					castTypes.set(i, compilerType);
					continue;
				}
				selectTypes.set(i, castType);
			}
			if (!isGenericCastAllowed(getSourceArg(arg), castType)) {
				InsnArg castArg = InsnUtils.isWrapped(arg, InsnType.CHECK_CAST) ? ((InsnWrapArg) arg).getWrapInsn().getArg(0) : arg;
				invokeInsn.setArg(i + argsOffset, wrapWithCast(castArg, eraseTypeArgs(castType)));
			}
		}
	}

	/**
	 * Check if compiler infers type arguments for the expression result.
	 * Constructors are not included: diamond operator is not used in method args.
	 */
	private boolean isTypeArgsInferred(InsnArg arg) {
		InsnNode insn = InsnUtils.getWrappedInsn(arg);
		if (insn == null) {
			return false;
		}
		switch (insn.getType()) {
			case INVOKE:
				IMethodDetails mthDetails = root.getMethodUtils().getMethodDetails((BaseInvokeNode) insn);
				return mthDetails != null && mthDetails.getReturnType().isGeneric()
						&& mthDetails.getReturnType().visitTypes(t -> isTypeParameter(t, mthDetails) ? t : null) != null;
			case TERNARY:
				return isTypeArgsInferred(insn.getArg(0)) || isTypeArgsInferred(insn.getArg(1));
			default:
				return false;
		}
	}

	private static boolean isTypeParameter(ArgType type, IMethodDetails mthDetails) {
		return type.isGenericType() && mthDetails.getTypeParameters().stream().anyMatch(t -> t.getObject().equals(type.getObject()));
	}

	/**
	 * Check if compiler can infer the expected type.
	 * It can't if the arg was passed with an unchecked conversion.
	 */
	private boolean isTypeInferred(InsnArg arg, ArgType expectedType) {
		if (!isTypeArgsInferred(arg)) {
			return false;
		}
		InsnNode insn = ((InsnWrapArg) arg).getWrapInsn();
		if (insn.getType() == InsnType.TERNARY) {
			return isTypeInferred(insn.getArg(0), expectedType) && isTypeInferred(insn.getArg(1), expectedType);
		}
		BaseInvokeNode invokeInsn = (BaseInvokeNode) insn;
		Map<ArgType, ArgType> typeVars = root.getTypeUtils().getTypeVarMappingForInvoke(invokeInsn, collectArgTypes(invokeInsn));
		IMethodDetails mthDetails = root.getMethodUtils().getMethodDetails(invokeInsn);
		ArgType type = root.getTypeUtils().replaceTypeVariablesUsingMap(mthDetails.getReturnType(), typeVars);
		// type is null if args give nothing for type variables
		return type == null || isTypeArgsMatch(type, expectedType,
				(typeArg, expectedArg) -> expectedArg.getWildcardBound() == ArgType.WildcardBound.SUPER
						|| isTypeApplicable(root.getTypeCompare().compareTypes(TypeUtils.boxType(typeArg), getBound(expectedArg))));
	}

	/**
	 * Skip casts and methods which return own arg, like {@code <T> T checkNotNull(T obj)}
	 */
	private InsnArg getSourceArg(InsnArg arg) {
		InsnNode insn = InsnUtils.getWrappedInsn(arg);
		if (insn == null) {
			return arg;
		}
		if (insn.getType() == InsnType.CHECK_CAST) {
			return getSourceArg(insn.getArg(0));
		}
		if (insn.getType() == InsnType.INVOKE) {
			BaseInvokeNode invokeInsn = (BaseInvokeNode) insn;
			IMethodDetails mthDetails = root.getMethodUtils().getMethodDetails(invokeInsn);
			if (mthDetails != null && mthDetails.getReturnType().isGenericType()) {
				int argPos = mthDetails.getArgTypes().indexOf(mthDetails.getReturnType());
				if (argPos != -1) {
					return getSourceArg(invokeInsn.getArg(argPos + invokeInsn.getFirstArgOffset()));
				}
			}
		}
		return arg;
	}

	private boolean isGenericCastAllowed(InsnArg arg, ArgType castType) {
		if (isTypeArgsInferred(arg)) {
			// type is not known here, so allow only a cast which accepts any type arguments
			List<ArgType> typeArgs = castType.getGenericTypes();
			return typeArgs != null && typeArgs.stream().allMatch(t -> t.isWildcard()
					&& t.getWildcardBound() != ArgType.WildcardBound.SUPER
					&& t.getWildcardType().equals(ArgType.OBJECT));
		}
		return isTypeArgsMatch(getCompilerVarType(arg), castType, this::isTypeArgCastAllowed);
	}

	private boolean isTypeArgCastAllowed(ArgType typeArg, ArgType castTypeArg) {
		if (typeArg.equals(castTypeArg) || typeArg.isGenericType() || castTypeArg.isGenericType()) {
			return true;
		}
		TypeCompare typeCompare = root.getTypeCompare();
		if (typeArg.isWildcard() && castTypeArg.isWildcard()) {
			return !typeCompare.compareTypes(typeArg.getWildcardType(), castTypeArg.getWildcardType()).isConflict();
		}
		if (!typeArg.isWildcard() && !castTypeArg.isWildcard()) {
			return false;
		}
		// compiler allows only a type from wildcard bounds
		ArgType wildcard = typeArg.isWildcard() ? typeArg : castTypeArg;
		ArgType exactType = typeArg.isWildcard() ? castTypeArg : typeArg;
		if (wildcard.getWildcardBound() == ArgType.WildcardBound.SUPER) {
			return isTypeApplicable(typeCompare.compareTypes(wildcard.getWildcardType(), exactType));
		}
		return isTypeApplicable(typeCompare.compareTypes(exactType, wildcard.getWildcardType()));
	}

	/**
	 * Compare type arguments after conversion of both types to the same class
	 */
	private boolean isTypeArgsMatch(ArgType type, ArgType otherType, BiPredicate<ArgType, ArgType> check) {
		if (!type.isObject()) {
			// null
			return true;
		}
		TypeUtils typeUtils = root.getTypeUtils();
		ArgType firstType = typeUtils.getAsSuperType(type, otherType.getObject());
		ArgType secondType = otherType;
		if (firstType == null) {
			firstType = type;
			secondType = typeUtils.getAsSuperType(otherType, type.getObject());
		}
		List<ArgType> first = firstType.getGenericTypes();
		List<ArgType> second = secondType == null ? null : secondType.getGenericTypes();
		if (first == null || second == null || first.size() != second.size()) {
			return true;
		}
		for (int i = 0; i < first.size(); i++) {
			if (!check.test(first.get(i), second.get(i))) {
				return false;
			}
		}
		return true;
	}

	private static ArgType getBound(ArgType type) {
		return type.isWildcard() ? type.getWildcardType() : type;
	}

	private static ArgType eraseTypeArgs(ArgType type) {
		return type.isGeneric() ? ArgType.object(type.getObject()) : type;
	}

	/**
	 * Check if compiler can select another method for provided arg types.
	 * Type variables in the expected method accept any args, so matched types are not enough:
	 * the expected method should be more specific than all other applicable methods.
	 */
	private boolean isOtherMethodPreferred(IMethodDetails erasedMthDetails, List<IMethodDetails> otherMethods, List<ArgType> types) {
		boolean boxingNeeded = !isMethodAcceptable(erasedMthDetails, types, MethodInvokeVisitor::isTypeApplicable);
		return filterApplicableMethods(otherMethods, types, MethodInvokeVisitor::isTypeApplicable).stream()
				.anyMatch(other -> boxingNeeded
						|| !isMethodAcceptable(other, erasedMthDetails.getArgTypes(), MethodInvokeVisitor::isTypeApplicable));
	}

	/**
	 * Arg is an array of type variable of class, but instance type is raw.
	 * Compiler will create an array of another type.
	 */
	private static boolean isArrayOfUnknownClsType(ArgType argType, IMethodDetails mthDetails, Map<ArgType, ArgType> clsTypeVars) {
		ArgType elementType = argType.getArrayElement();
		return elementType != null && elementType.isGenericType()
				&& !clsTypeVars.containsKey(elementType)
				&& mthDetails.getTypeParameters().stream().noneMatch(t -> t.getObject().equals(elementType.getObject()));
	}

	/**
	 * Check if another method accepts a single element of vararg array.
	 * Compiler checks methods with variable arity last, so boxing is also allowed.
	 */
	private boolean isOtherAcceptVarArg(BaseInvokeNode invokeInsn, List<IMethodDetails> otherMethods, List<ArgType> types) {
		InsnArg lastArg = invokeInsn.getArg(invokeInsn.getArgsCount() - 1);
		if (!InsnUtils.isWrapped(lastArg, InsnType.FILLED_NEW_ARRAY)) {
			return false;
		}
		InsnNode arrInsn = ((InsnWrapArg) lastArg).getWrapInsn();
		if (arrInsn.getArgsCount() != 1) {
			return false;
		}
		List<ArgType> expandedTypes = new ArrayList<>(types);
		expandedTypes.set(types.size() - 1, getArgType(arrInsn.getArg(0)));
		return otherMethods.stream().anyMatch(m -> isApplicableWithBoxing(m.getArgTypes(), expandedTypes));
	}

	private boolean isApplicableWithBoxing(List<ArgType> mthTypes, List<ArgType> types) {
		TypeCompare typeCompare = root.getTypeCompare();
		for (int i = 0; i < types.size(); i++) {
			ArgType mthType = mthTypes.get(i);
			ArgType type = types.get(i);
			if (!isTypeApplicable(typeCompare.compareTypes(type, mthType))
					&& !isTypeApplicable(typeCompare.compareTypes(TypeUtils.boxType(type), mthType))
					&& !isTypeApplicable(typeCompare.compareTypes(unboxType(type), mthType))) {
				return false;
			}
		}
		return true;
	}

	private static ArgType unboxType(ArgType type) {
		for (PrimitiveType primitiveType : PrimitiveType.values()) {
			if (type.equals(primitiveType.getBoxType())) {
				return ArgType.convertFromPrimitiveType(primitiveType);
			}
		}
		return type;
	}

	/**
	 * Method details not found => add cast for 'null' args
	 */
	private void processUnknown(BaseInvokeNode invokeInsn) {
		int argsOffset = invokeInsn.getFirstArgOffset();
		List<ArgType> compilerVarTypes = collectCompilerVarTypes(invokeInsn, argsOffset);
		List<ArgType> castTypes = new ArrayList<>(compilerVarTypes);
		if (replaceUnknownTypes(castTypes, invokeInsn.getCallMth().getArgumentsTypes())) {
			applyArgsCast(invokeInsn, argsOffset, compilerVarTypes, castTypes);
		}
	}

	private ArgType getCallClassFromInvoke(MethodNode parentMth, BaseInvokeNode invokeInsn, MethodInfo callMth) {
		if (invokeInsn instanceof ConstructorInsn) {
			ConstructorInsn constrInsn = (ConstructorInsn) invokeInsn;
			if (constrInsn.isSuper()) {
				return parentMth.getParentClass().getSuperClass();
			}
		}
		InsnArg instanceArg = invokeInsn.getInstanceArg();
		if (instanceArg != null) {
			return instanceArg.getType();
		}
		// static call
		return callMth.getDeclClass().getType();
	}

	/**
	 * Resolve only type variables of class, use erased types for type variables declared in method
	 */
	private IMethodDetails eraseTypeParameters(IMethodDetails mthDetails, Map<ArgType, ArgType> typeVarsMapping) {
		return resolveTypeVars(mthDetails, removeTypeParameters(typeVarsMapping, mthDetails));
	}

	private static Map<ArgType, ArgType> removeTypeParameters(Map<ArgType, ArgType> typeVarsMapping, IMethodDetails mthDetails) {
		Map<ArgType, ArgType> map = new HashMap<>(typeVarsMapping);
		for (ArgType typeParam : mthDetails.getTypeParameters()) {
			map.keySet().removeIf(typeVar -> typeVar.getObject().equals(typeParam.getObject()));
		}
		return map;
	}

	private ArgType getClsCallType(BaseInvokeNode invokeInsn) {
		InsnArg instanceArg = invokeInsn.getInstanceArg();
		if (instanceArg != null) {
			return instanceArg.getType();
		}
		if (invokeInsn.getType() == InsnType.CONSTRUCTOR && invokeInsn.getResult() != null) {
			return invokeInsn.getResult().getType();
		}
		return invokeInsn.getCallMth().getDeclClass().getType();
	}

	private void applyArgsCast(BaseInvokeNode invokeInsn, int argsOffset, List<ArgType> compilerVarTypes, List<ArgType> castTypes) {
		int argsCount = invokeInsn.getArgsCount();
		for (int i = argsOffset; i < argsCount; i++) {
			InsnArg arg = invokeInsn.getArg(i);
			int origPos = i - argsOffset;
			ArgType compilerType = compilerVarTypes.get(origPos);
			ArgType castType = castTypes.get(origPos);
			if (castType != null) {
				if (!castType.equals(compilerType)) {
					if (arg.isLiteral() && compilerType.isPrimitive() && castType.isPrimitive()) {
						arg.setType(castType);
						arg.add(AFlag.EXPLICIT_PRIMITIVE_TYPE);
					} else if (InsnUtils.isWrapped(arg, InsnType.CHECK_CAST)) {
						IndexInsnNode wrapInsn = (IndexInsnNode) ((InsnWrapArg) arg).getWrapInsn();
						wrapInsn.updateIndex(castType);
					} else {
						if (Consts.DEBUG_TYPE_INFERENCE) {
							LOG.info("Insert cast for invoke insn arg: {}, insn: {}", arg, invokeInsn);
						}
						invokeInsn.setArg(i, wrapWithCast(arg, castType));
					}
				} else {
					// protect already existed cast
					if (arg.isInsnWrap()) {
						InsnNode wrapInsn = ((InsnWrapArg) arg).getWrapInsn();
						if (wrapInsn.getType() == InsnType.CHECK_CAST) {
							wrapInsn.add(AFlag.EXPLICIT_CAST);
						}
					}
				}
			}
		}
	}

	private static InsnArg wrapWithCast(InsnArg arg, ArgType castType) {
		InsnNode castInsn = new IndexInsnNode(InsnType.CAST, castType, 1);
		castInsn.addArg(arg);
		castInsn.add(AFlag.EXPLICIT_CAST);
		InsnArg wrapCast = InsnArg.wrapArg(castInsn);
		wrapCast.setType(castType);
		return wrapCast;
	}

	private IMethodDetails resolveTypeVars(IMethodDetails mthDetails, Map<ArgType, ArgType> typeVarsMapping) {
		List<ArgType> argTypes = mthDetails.getArgTypes();
		int argsCount = argTypes.size();
		boolean fixed = false;
		// primitive type can't be a type argument
		Map<ArgType, ArgType> boxedTypesMapping = new HashMap<>(typeVarsMapping);
		boxedTypesMapping.replaceAll((typeVar, type) -> TypeUtils.boxType(type));
		List<ArgType> fixedArgTypes = new ArrayList<>(argsCount);
		for (int argNum = 0; argNum < argsCount; argNum++) {
			ArgType argType = argTypes.get(argNum);
			if (argType == null) {
				throw new JadxRuntimeException("Null arg type in " + mthDetails + " at: " + argNum + " in: " + argTypes);
			}
			if (argType.containsTypeVariable()) {
				ArgType resolvedType = isAllTypeVarsKnown(argType, typeVarsMapping)
						? root.getTypeUtils().replaceTypeVariablesUsingMap(argType,
								argType.isGenericType() ? typeVarsMapping : boxedTypesMapping)
						: null;
				if (resolvedType == null || (argType.isGeneric() && resolvedType.equals(argType))) {
					// type variables erased from method info by compiler
					resolvedType = mthDetails.getMethodInfo().getArgumentsTypes().get(argNum);
				}
				fixedArgTypes.add(resolvedType);
				fixed = true;
			} else {
				fixedArgTypes.add(argType);
			}
		}
		ArgType returnType = mthDetails.getReturnType();
		if (returnType.containsTypeVariable()) {
			ArgType resolvedType = root.getTypeUtils().replaceTypeVariablesUsingMap(returnType, typeVarsMapping);
			if (resolvedType == null || resolvedType.containsTypeVariable()) {
				returnType = mthDetails.getMethodInfo().getReturnType();
				fixed = true;
			}
		}

		if (!fixed) {
			return mthDetails;
		}
		MutableMethodDetails mutableMethodDetails = withArgTypes(mthDetails, fixedArgTypes);
		mutableMethodDetails.setRetType(returnType);
		return mutableMethodDetails;
	}

	private static MutableMethodDetails withArgTypes(IMethodDetails mthDetails, List<ArgType> argTypes) {
		MutableMethodDetails mutableMethodDetails = new MutableMethodDetails(mthDetails);
		mutableMethodDetails.setArgTypes(argTypes);
		return mutableMethodDetails;
	}

	private static boolean isAllTypeVarsKnown(ArgType type, Map<ArgType, ArgType> typeVarsMapping) {
		return type.visitTypes(t -> t.isGenericType() && !typeVarsMapping.containsKey(t) ? t : null) == null;
	}

	private List<ArgType> searchCastTypes(MethodNode parentMth, IMethodDetails mthDetails, List<IMethodDetails> overloadedMethods,
			List<ArgType> compilerVarTypes) {
		// try compiler types
		if (isOverloadResolved(mthDetails, overloadedMethods, compilerVarTypes)) {
			return compilerVarTypes;
		}
		int argsCount = compilerVarTypes.size();
		List<ArgType> castTypes = new ArrayList<>(compilerVarTypes);

		// replace unknown types
		boolean changed = replaceUnknownTypes(castTypes, mthDetails.getArgTypes());
		if (changed && isOverloadResolved(mthDetails, overloadedMethods, castTypes)) {
			return castTypes;
		}

		// replace generic types
		changed = false;
		for (int i = 0; i < argsCount; i++) {
			ArgType castType = castTypes.get(i);
			ArgType mthType = mthDetails.getArgTypes().get(i);
			if (!castType.isGeneric() && mthType.isGeneric()) {
				castTypes.set(i, mthType);
				changed = true;
			}
		}
		if (changed && isOverloadResolved(mthDetails, overloadedMethods, castTypes)) {
			return castTypes;
		}

		// if just one arg => cast will resolve
		if (argsCount == 1) {
			return mthDetails.getArgTypes();
		}
		if (Consts.DEBUG_OVERLOADED_CASTS) {
			// TODO: try to minimize casts count
			parentMth.addDebugComment("Failed to find minimal casts for resolve overloaded methods, cast all args instead"
					+ "\n method: " + mthDetails
					+ "\n arg types: " + compilerVarTypes
					+ "\n candidates:"
					+ "\n  " + Utils.listToString(overloadedMethods, "\n  "));
		}
		// not resolved -> cast all args
		return mthDetails.getArgTypes();
	}

	private boolean replaceUnknownTypes(List<ArgType> castTypes, List<ArgType> mthArgTypes) {
		int argsCount = castTypes.size();
		boolean changed = false;
		for (int i = 0; i < argsCount; i++) {
			ArgType castType = castTypes.get(i);
			if (!castType.isTypeKnown()) {
				ArgType mthType = mthArgTypes.get(i);
				castTypes.set(i, mthType);
				changed = true;
			}
		}
		return changed;
	}

	/**
	 * Use generified types if available
	 */
	private List<ArgType> expandTypes(MethodNode parentMth, IMethodDetails methodDetails, List<ArgType> castTypes) {
		TypeCompare typeCompare = parentMth.root().getTypeCompare();
		List<ArgType> mthArgTypes = methodDetails.getArgTypes();
		int argsCount = castTypes.size();
		List<ArgType> list = new ArrayList<>(argsCount);
		for (int i = 0; i < argsCount; i++) {
			ArgType mthType = mthArgTypes.get(i);
			ArgType castType = castTypes.get(i);
			TypeCompareEnum result = typeCompare.compareTypes(mthType, castType);
			if (result == TypeCompareEnum.NARROW_BY_GENERIC) {
				list.add(mthType);
			} else {
				list.add(castType);
			}
		}
		return list;
	}

	private boolean isOverloadResolved(IMethodDetails expectedMthDetails, List<IMethodDetails> overloadedMethods, List<ArgType> castTypes) {
		if (overloadedMethods.isEmpty()) {
			return false;
		}
		// TODO: search closest method, instead filtering
		List<IMethodDetails> strictMethods = filterApplicableMethods(overloadedMethods, castTypes, MethodInvokeVisitor::isStrictTypes);
		if (strictMethods.size() == 1) {
			return strictMethods.get(0).equals(expectedMthDetails);
		}
		List<IMethodDetails> resolvedMethods = filterApplicableMethods(overloadedMethods, castTypes, MethodInvokeVisitor::isTypeApplicable);
		if (resolvedMethods.size() == 1) {
			return resolvedMethods.get(0).equals(expectedMthDetails);
		}
		return false;
	}

	private static boolean isStrictTypes(TypeCompareEnum result) {
		return result.isEqual();
	}

	private static boolean isTypeApplicable(TypeCompareEnum result) {
		return result.isNarrowOrEqual() || result == TypeCompareEnum.WIDER_BY_GENERIC;
	}

	private List<IMethodDetails> filterApplicableMethods(List<IMethodDetails> methods, List<ArgType> types,
			Function<TypeCompareEnum, Boolean> acceptFunction) {
		List<IMethodDetails> list = new ArrayList<>(methods.size());
		for (IMethodDetails m : methods) {
			if (isMethodAcceptable(m, types, acceptFunction)) {
				list.add(m);
			}
		}
		return list;
	}

	private boolean isMethodAcceptable(IMethodDetails methodDetails, List<ArgType> types,
			Function<TypeCompareEnum, Boolean> acceptFunction) {
		List<ArgType> mthTypes = methodDetails.getArgTypes();
		int argCount = mthTypes.size();
		if (argCount != types.size()) {
			return false;
		}
		TypeCompare typeCompare = root.getTypeUpdate().getTypeCompare();
		for (int i = 0; i < argCount; i++) {
			ArgType mthType = mthTypes.get(i);
			ArgType argType = types.get(i);
			TypeCompareEnum result = typeCompare.compareTypes(argType, mthType);
			if (!acceptFunction.apply(result)) {
				return false;
			}
		}
		return true;
	}

	private List<ArgType> collectCompilerVarTypes(BaseInvokeNode insn, int argOffset) {
		int argsCount = insn.getArgsCount();
		List<ArgType> result = new ArrayList<>(argsCount);
		for (int i = argOffset; i < argsCount; i++) {
			InsnArg arg = insn.getArg(i);
			result.add(getCompilerVarType(arg));
		}
		return result;
	}

	private List<ArgType> collectArgTypes(BaseInvokeNode insn) {
		List<ArgType> result = new ArrayList<>(insn.getArgsCount());
		for (int i = insn.getFirstArgOffset(); i < insn.getArgsCount(); i++) {
			result.add(getArgType(insn.getArg(i)));
		}
		return result;
	}

	private ArgType getArgType(InsnArg arg) {
		boolean primitiveLiteral = arg.isLiteral() && arg.getType().isPrimitive();
		return primitiveLiteral ? arg.getType() : getCompilerVarType(arg);
	}

	/**
	 * Return type as seen by compiler
	 */
	private ArgType getCompilerVarType(InsnArg arg) {
		if (arg instanceof LiteralArg) {
			LiteralArg literalArg = (LiteralArg) arg;
			ArgType type = literalArg.getType();
			if (literalArg.getLiteral() == 0) {
				if (type.isObject() || type.isArray()) {
					// null
					return ArgType.UNKNOWN_OBJECT;
				}
			}
			if (type.isPrimitive() && !arg.contains(AFlag.EXPLICIT_PRIMITIVE_TYPE)) {
				return ArgType.INT;
			}
			return arg.getType();
		}
		if (arg instanceof RegisterArg) {
			return arg.getType();
		}
		if (arg instanceof InsnWrapArg) {
			InsnWrapArg wrapArg = (InsnWrapArg) arg;
			return getInsnCompilerType(arg, wrapArg.getWrapInsn());
		}
		throw new JadxRuntimeException("Unknown var type for: " + arg);
	}

	private static ArgType getInsnCompilerType(InsnArg arg, InsnNode insn) {
		switch (insn.getType()) {
			case CAST:
			case CHECK_CAST:
				return ((IndexInsnNode) insn).getIndexAsType();

			case CONST_CLASS:
				if (!arg.getType().equals(ArgType.CLASS)) {
					return arg.getType();
				}
				ArgType clsType = ((ConstClassNode) insn).getClsType();
				return ArgType.generic(ArgType.CLASS, clsType.isPrimitive() ? clsType.getPrimitiveType().getBoxType() : clsType);

			default:
				if (insn.getResult() != null) {
					return insn.getResult().getType();
				}
				return arg.getType();
		}
	}
}
