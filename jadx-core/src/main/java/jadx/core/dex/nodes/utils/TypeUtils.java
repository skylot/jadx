package jadx.core.dex.nodes.utils;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import jadx.core.clsp.ClspClass;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.ClassTypeVarsAttr;
import jadx.core.dex.attributes.nodes.MethodTypeVarsAttr;
import jadx.core.dex.attributes.nodes.NotificationAttrNode;
import jadx.core.dex.instructions.BaseInvokeNode;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.IMethodDetails;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.nodes.RootNode;
import jadx.core.dex.visitors.typeinference.TypeCompareEnum;
import jadx.core.utils.Utils;

import static jadx.core.utils.Utils.isEmpty;
import static jadx.core.utils.Utils.notEmpty;

public class TypeUtils {
	private final RootNode root;

	public TypeUtils(RootNode rootNode) {
		this.root = rootNode;
	}

	public List<ArgType> getClassGenerics(ArgType type) {
		ClassNode classNode = root.resolveClass(type);
		if (classNode != null) {
			return classNode.getGenericTypeParameters();
		}
		ClspClass clsDetails = root.getClsp().getClsDetails(type);
		if (clsDetails == null || clsDetails.getTypeParameters().isEmpty()) {
			return Collections.emptyList();
		}
		List<ArgType> generics = clsDetails.getTypeParameters();
		return generics == null ? Collections.emptyList() : generics;
	}

	@Nullable
	public ClassTypeVarsAttr getClassTypeVars(ArgType type) {
		ClassNode classNode = root.resolveClass(type);
		if (classNode == null) {
			return null;
		}
		ClassTypeVarsAttr typeVarsAttr = classNode.get(AType.CLASS_TYPE_VARS);
		if (typeVarsAttr != null) {
			return typeVarsAttr;
		}
		return buildClassTypeVarsAttr(classNode);
	}

	public ArgType expandTypeVariables(ClassNode cls, ArgType type) {
		if (type.containsTypeVariable()) {
			expandTypeVar(cls, type, getKnownTypeVarsAtClass(cls));
		}
		return type;
	}

	public ArgType expandTypeVariables(MethodNode mth, ArgType type) {
		if (type.containsTypeVariable()) {
			expandTypeVar(mth, type, getKnownTypeVarsAtMethod(mth));
		}
		return type;
	}

	private void expandTypeVar(NotificationAttrNode node, ArgType type, Collection<ArgType> typeVars) {
		if (typeVars.isEmpty()) {
			return;
		}
		boolean allExtendsEmpty = true;
		for (ArgType argType : typeVars) {
			if (notEmpty(argType.getExtendTypes())) {
				allExtendsEmpty = false;
				break;
			}
		}
		if (allExtendsEmpty) {
			return;
		}
		type.visitTypes(t -> {
			if (t.isGenericType()) {
				String typeVarName = t.getObject();
				for (ArgType typeVar : typeVars) {
					if (typeVar.getObject().equals(typeVarName)) {
						t.setExtendTypes(typeVar.getExtendTypes());
						return null;
					}
				}
				node.addWarnComment("Unknown type variable: " + typeVarName + " in type: " + type);
			}
			return null;
		});
	}

	public Set<ArgType> getKnownTypeVarsAtMethod(MethodNode mth) {
		MethodTypeVarsAttr typeVarsAttr = mth.get(AType.METHOD_TYPE_VARS);
		if (typeVarsAttr != null) {
			return typeVarsAttr.getTypeVars();
		}
		Set<ArgType> typeVars = collectKnownTypeVarsAtMethod(mth);
		MethodTypeVarsAttr varsAttr = MethodTypeVarsAttr.build(typeVars);
		mth.addAttr(varsAttr);
		return varsAttr.getTypeVars();
	}

	private static Collection<ArgType> getKnownTypeVarsAtClass(ClassNode cls) {
		if (cls.isInner()) {
			Set<ArgType> typeVars = new HashSet<>(cls.getGenericTypeParameters());
			cls.visitParentClasses(parent -> typeVars.addAll(parent.getGenericTypeParameters()));
			return typeVars;
		}
		return cls.getGenericTypeParameters();
	}

	private static Set<ArgType> collectKnownTypeVarsAtMethod(MethodNode mth) {
		Set<ArgType> typeVars = new HashSet<>();
		typeVars.addAll(getKnownTypeVarsAtClass(mth.getParentClass()));
		typeVars.addAll(mth.getTypeParameters());
		return typeVars.isEmpty() ? Collections.emptySet() : typeVars;
	}

	/**
	 * Search for unknown type vars at current method. Return only first.
	 *
	 * @return unknown type var, null if not found
	 */
	@Nullable
	public ArgType checkForUnknownTypeVars(MethodNode mth, ArgType checkType) {
		Set<ArgType> knownTypeVars = getKnownTypeVarsAtMethod(mth);
		return checkType.visitTypes(type -> {
			if (type.isGenericType() && !knownTypeVars.contains(type)) {
				return type;
			}
			return null;
		});
	}

	public boolean containsUnknownTypeVar(MethodNode mth, ArgType type) {
		return checkForUnknownTypeVars(mth, type) != null;
	}

	/**
	 * Replace generic types in {@code typeWithGeneric} using instance types
	 * <br>
	 * Example:
	 * <ul>
	 * <li>{@code instanceType: Set<String>}
	 * <li>{@code typeWithGeneric: Iterator<E>}
	 * <li>{@code return: Iterator<String>}
	 * </ul>
	 */
	@Nullable
	public ArgType replaceClassGenerics(ArgType instanceType, ArgType typeWithGeneric) {
		return replaceClassGenerics(null, instanceType, instanceType, typeWithGeneric);
	}

	@Nullable
	public ArgType replaceClassGenerics(ArgType instanceType, ArgType genericSourceType, ArgType typeWithGeneric) {
		return replaceClassGenerics(null, instanceType, genericSourceType, typeWithGeneric);
	}

	@Nullable
	public ArgType replaceClassGenerics(@Nullable MethodNode mth, ArgType instanceType, ArgType typeWithGeneric) {
		return replaceClassGenerics(mth, instanceType, instanceType, typeWithGeneric);
	}

	@Nullable
	public ArgType replaceClassGenerics(@Nullable MethodNode mth, ArgType instanceType, ArgType genericSourceType,
			ArgType typeWithGeneric) {
		if (typeWithGeneric == null || genericSourceType == null) {
			return null;
		}
		Map<ArgType, ArgType> typeVarsMap = Collections.emptyMap();
		ClassTypeVarsAttr typeVars = getClassTypeVars(instanceType);
		if (typeVars != null) {
			typeVarsMap = mergeTypeMaps(typeVarsMap, typeVars.getTypeVarsMapFor(genericSourceType));
		}
		typeVarsMap = mergeTypeMaps(typeVarsMap, getTypeVariablesMapping(instanceType));
		ArgType outerType = instanceType.getOuterType();
		while (outerType != null) {
			typeVarsMap = mergeTypeMaps(typeVarsMap, getTypeVariablesMapping(outerType));
			outerType = outerType.getOuterType();
		}
		ArgType result = replaceTypeVariablesUsingMap(typeWithGeneric, typeVarsMap);
		if (mth != null) {
			ArgType checkType = result != null ? result : typeWithGeneric;
			if (containsUnknownTypeVar(mth, checkType)) {
				ArgType erased = eraseUnknownTypeVars(mth, instanceType, genericSourceType, checkType);
				if (erased != null) {
					return erased;
				}
			}
		}
		return result;
	}

	@Nullable
	private ArgType eraseUnknownTypeVars(MethodNode mth, ArgType instanceType, ArgType genericSourceType, ArgType type) {
		Set<ArgType> knownTypeVars = getKnownTypeVarsAtMethod(mth);
		Map<ArgType, ArgType> eraseMap = new HashMap<>();
		List<ArgType> sourceGenerics = getClassGenerics(genericSourceType);
		List<ArgType> instanceGenerics = instanceType.equals(genericSourceType)
				? Collections.emptyList()
				: getClassGenerics(instanceType);
		type.visitTypes(t -> {
			if (t.isGenericType() && !knownTypeVars.contains(t) && !eraseMap.containsKey(t)) {
				eraseMap.put(t, resolveErasedBound(t, sourceGenerics, instanceGenerics));
			}
			return null;
		});
		if (eraseMap.isEmpty()) {
			return null;
		}
		return replaceTypeVariablesUsingMap(type, eraseMap);
	}

	private static ArgType resolveErasedBound(ArgType typeVar, List<ArgType> sourceGenerics, List<ArgType> instanceGenerics) {
		ArgType bound = firstExtendType(typeVar);
		if (bound == null) {
			bound = findDeclaredBound(typeVar.getObject(), sourceGenerics);
		}
		if (bound == null) {
			bound = findDeclaredBound(typeVar.getObject(), instanceGenerics);
		}
		if (bound == null) {
			return ArgType.OBJECT;
		}
		if (bound.isGeneric()) {
			return ArgType.object(bound.getObject());
		}
		if (bound.containsTypeVariable()) {
			return ArgType.OBJECT;
		}
		return bound;
	}

	@Nullable
	private static ArgType findDeclaredBound(String typeVarName, List<ArgType> classGenerics) {
		for (ArgType param : classGenerics) {
			if (param.isGenericType() && typeVarName.equals(param.getObject())) {
				return firstExtendType(param);
			}
		}
		return null;
	}

	@Nullable
	private static ArgType firstExtendType(ArgType typeVar) {
		List<ArgType> extendTypes = typeVar.getExtendTypes();
		if (notEmpty(extendTypes)) {
			return extendTypes.get(0);
		}
		return null;
	}

	private static Map<ArgType, ArgType> mergeTypeMaps(Map<ArgType, ArgType> base, Map<ArgType, ArgType> addition) {
		if (base.isEmpty()) {
			return addition;
		}
		if (addition.isEmpty()) {
			return base;
		}
		Map<ArgType, ArgType> map = new HashMap<>(base.size() + addition.size());
		for (Map.Entry<ArgType, ArgType> entry : base.entrySet()) {
			ArgType value = entry.getValue();
			ArgType type = addition.remove(value);
			if (type != null) {
				map.put(entry.getKey(), type);
			} else {
				map.put(entry.getKey(), entry.getValue());
			}
		}
		map.putAll(addition);
		return map;
	}

	public Map<ArgType, ArgType> getTypeVariablesMapping(ArgType clsType) {
		if (!clsType.isGeneric()) {
			return Collections.emptyMap();
		}
		List<ArgType> typeParameters = root.getTypeUtils().getClassGenerics(clsType);
		if (typeParameters.isEmpty()) {
			return Collections.emptyMap();
		}
		List<ArgType> actualTypes = clsType.getGenericTypes();
		if (isEmpty(actualTypes)) {
			return Collections.emptyMap();
		}
		int genericParamsCount = actualTypes.size();
		if (genericParamsCount != typeParameters.size()) {
			return Collections.emptyMap();
		}
		Map<ArgType, ArgType> replaceMap = new HashMap<>(genericParamsCount);
		for (int i = 0; i < genericParamsCount; i++) {
			ArgType actualType = actualTypes.get(i);
			ArgType typeVar = typeParameters.get(i);
			if (typeVar.getExtendTypes() != null) {
				// force short form (only type var name)
				typeVar = ArgType.genericType(typeVar.getObject());
			}
			replaceMap.put(typeVar, actualType);
		}
		return replaceMap;
	}

	/**
	 * Search types for type variables of the invoked method.
	 * If a variable is used in several args, it should accept all of them, so the widest type is used.
	 * Variables without such type are not included in the result.
	 *
	 * @param argTypes types of method args (without instance)
	 */
	public Map<ArgType, ArgType> getTypeVarMappingForInvoke(BaseInvokeNode invokeInsn, List<ArgType> argTypes) {
		IMethodDetails mthDetails = root.getMethodUtils().getMethodDetails(invokeInsn);
		if (mthDetails == null) {
			return Collections.emptyMap();
		}
		Map<ArgType, ArgType> map = new HashMap<>(1 + argTypes.size());
		int argCount = Math.min(mthDetails.getArgTypes().size(), argTypes.size());
		for (int i = 0; i < argCount; i++) {
			addTypeVarMapping(map, mthDetails.getArgTypes().get(i), argTypes.get(i));
		}
		map.values().removeIf(type -> !type.isTypeKnown());
		ArgType returnType = mthDetails.getReturnType();
		if (invokeInsn.getResult() != null && returnType.isGenericType()) {
			ArgType resultType = invokeInsn.getResult().getType();
			if (!resultType.equals(ArgType.OBJECT)) {
				map.putIfAbsent(returnType, resultType);
			}
		}
		return map;
	}

	private void addTypeVarMapping(Map<ArgType, ArgType> map, ArgType typeWithVar, ArgType type) {
		if (typeWithVar.isGenericType()) {
			ArgType varType = type.isWildcard() ? ArgType.UNKNOWN : type;
			map.merge(typeWithVar, varType, (first, second) -> selectWiderType(typeWithVar, first, second));
		} else if (typeWithVar.isArray()) {
			addTypeVarMapping(map, typeWithVar.getArrayElement(), type.isArray() ? type.getArrayElement() : ArgType.UNKNOWN);
		} else if (typeWithVar.isWildcard()) {
			if (typeWithVar.getWildcardBound() == ArgType.WildcardBound.EXTENDS) {
				boolean sameBound = type.getWildcardBound() == ArgType.WildcardBound.EXTENDS;
				addTypeVarMapping(map, typeWithVar.getWildcardType(), sameBound ? type.getWildcardType() : type);
			}
		} else if (typeWithVar.containsTypeVariable() && notEmpty(typeWithVar.getGenericTypes())) {
			List<ArgType> vars = typeWithVar.getGenericTypes();
			ArgType sameClsType = getAsSuperType(type, typeWithVar.getObject());
			List<ArgType> types = sameClsType == null ? null : sameClsType.getGenericTypes();
			boolean typesKnown = types != null && types.size() == vars.size();
			for (int i = 0; i < vars.size(); i++) {
				addTypeVarMapping(map, vars.get(i), typesKnown ? types.get(i) : ArgType.UNKNOWN);
			}
		}
	}

	/**
	 * Primitive type is allowed only if a variable is not used with other types
	 */
	private ArgType selectWiderType(ArgType typeVar, ArgType first, ArgType second) {
		if (first.equals(second)) {
			return first;
		}
		ArgType firstObj = boxType(first);
		ArgType secondObj = boxType(second);
		if (!firstObj.isTypeKnown() || !secondObj.isTypeKnown()) {
			return firstObj.isTypeKnown() ? firstObj : secondObj;
		}
		TypeCompareEnum result = root.getTypeCompare().compareTypes(firstObj, secondObj);
		if (result.isWiderOrEqual()) {
			return firstObj;
		}
		return result.isNarrow() ? secondObj : resolveErasedBound(typeVar, Collections.emptyList(), Collections.emptyList());
	}

	public static ArgType boxType(ArgType type) {
		return type.isPrimitive() ? type.getPrimitiveType().getBoxType() : type;
	}

	/**
	 * Get type as the super class with resolved type variables.
	 * Example: {@code ArrayList<String>} as {@code java.util.Collection} is {@code Collection<String>}
	 */
	@Nullable
	public ArgType getAsSuperType(ArgType type, String superClsName) {
		if (!type.isObject() || type.equals(ArgType.OBJECT)) {
			return null;
		}
		Map<String, ArgType> superTypes = new HashMap<>();
		superTypes.put(type.getObject(), type);
		visitSuperTypes(type, (cls, superType) -> {
			Map<ArgType, ArgType> typeVars = getTypeVariablesMapping(superTypes.getOrDefault(cls.getObject(), cls));
			ArgType resolvedType = replaceTypeVariablesUsingMap(superType, typeVars);
			if (resolvedType == null) {
				resolvedType = superType.containsTypeVariable() ? ArgType.object(superType.getObject()) : superType;
			}
			superTypes.putIfAbsent(superType.getObject(), resolvedType);
		});
		return superTypes.get(superClsName);
	}

	@Nullable
	public ArgType replaceMethodGenerics(BaseInvokeNode invokeInsn, IMethodDetails details, ArgType typeWithGeneric) {
		if (typeWithGeneric == null) {
			return null;
		}
		List<ArgType> methodArgTypes = details.getArgTypes();
		if (methodArgTypes.isEmpty()) {
			return null;
		}
		int firstArgOffset = invokeInsn.getFirstArgOffset();
		int argsCount = methodArgTypes.size();
		for (int i = 0; i < argsCount; i++) {
			ArgType methodArgType = methodArgTypes.get(i);
			InsnArg insnArg = invokeInsn.getArg(i + firstArgOffset);
			ArgType insnType = insnArg.getType();
			if (methodArgType.equals(typeWithGeneric)) {
				return insnType;
			}
		}
		// TODO build complete map for type variables
		return null;
	}

	@Nullable
	public ArgType replaceTypeVariablesUsingMap(ArgType replaceType, Map<ArgType, ArgType> replaceMap) {
		if (replaceMap.isEmpty()) {
			return null;
		}
		if (replaceType.isGenericType()) {
			return replaceMap.get(replaceType);
		}
		if (replaceType.isArray()) {
			ArgType replaced = replaceTypeVariablesUsingMap(replaceType.getArrayElement(), replaceMap);
			if (replaced == null) {
				return null;
			}
			return ArgType.array(replaced);
		}

		ArgType wildcardType = replaceType.getWildcardType();
		if (wildcardType != null && wildcardType.containsTypeVariable()) {
			ArgType newWildcardType = replaceTypeVariablesUsingMap(wildcardType, replaceMap);
			if (newWildcardType == null) {
				return null;
			}
			return ArgType.wildcard(newWildcardType, replaceType.getWildcardBound());
		}

		if (replaceType.isGeneric()) {
			ArgType outerType = replaceType.getOuterType();
			if (outerType != null) {
				ArgType replacedOuter = replaceTypeVariablesUsingMap(outerType, replaceMap);
				if (replacedOuter == null) {
					return null;
				}
				ArgType innerType = replaceType.getInnerType();
				ArgType replacedInner = replaceTypeVariablesUsingMap(innerType, replaceMap);
				return ArgType.outerGeneric(replacedOuter, replacedInner == null ? innerType : replacedInner);
			}
			List<ArgType> genericTypes = replaceType.getGenericTypes();
			if (notEmpty(genericTypes)) {
				List<ArgType> newTypes = Utils.collectionMap(genericTypes, t -> {
					ArgType type = replaceTypeVariablesUsingMap(t, replaceMap);
					return type == null ? t : type;
				});
				return ArgType.generic(replaceType, newTypes);
			}
		}
		return null;
	}

	private ClassTypeVarsAttr buildClassTypeVarsAttr(ClassNode cls) {
		Map<String, Map<ArgType, ArgType>> map = new HashMap<>();
		ArgType currentClsType = cls.getClassInfo().getType();
		map.put(currentClsType.getObject(), getTypeVariablesMapping(currentClsType));

		cls.visitSuperTypes((parent, type) -> {
			List<ArgType> currentVars = type.getGenericTypes();
			if (Utils.isEmpty(currentVars)) {
				return;
			}
			int varsCount = currentVars.size();
			List<ArgType> sourceTypeVars = getClassGenerics(type);
			if (varsCount == sourceTypeVars.size()) {
				Map<ArgType, ArgType> parentTypeMap = map.get(parent.getObject());
				Map<ArgType, ArgType> varsMap = new HashMap<>(varsCount);
				for (int i = 0; i < varsCount; i++) {
					ArgType currentTypeVar = currentVars.get(i);
					ArgType resultType = parentTypeMap != null ? parentTypeMap.get(currentTypeVar) : null;
					varsMap.put(sourceTypeVars.get(i), resultType != null ? resultType : currentTypeVar);
				}
				map.put(type.getObject(), varsMap);
			}
		});
		List<ArgType> currentTypeVars = cls.getGenericTypeParameters();
		ClassTypeVarsAttr typeVarsAttr = new ClassTypeVarsAttr(currentTypeVars, map);
		cls.addAttr(typeVarsAttr);
		return typeVarsAttr;
	}

	public void visitSuperTypes(ArgType type, BiConsumer<ArgType, ArgType> consumer) {
		ClassNode cls = root.resolveClass(type);
		if (cls != null) {
			cls.visitSuperTypes(consumer);
		} else {
			ClspClass clspClass = root.getClsp().getClsDetails(type);
			if (clspClass != null) {
				for (ArgType superType : clspClass.getParents()) {
					if (!superType.equals(ArgType.OBJECT)) {
						consumer.accept(type, superType);
						visitSuperTypes(superType, consumer);
					}
				}
			}
		}
	}
}
