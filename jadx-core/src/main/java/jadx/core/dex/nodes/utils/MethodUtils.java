package jadx.core.dex.nodes.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

import org.jetbrains.annotations.Nullable;

import jadx.core.clsp.ClspClass;
import jadx.core.clsp.ClspMethod;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.MethodBridgeAttr;
import jadx.core.dex.attributes.nodes.MethodOverrideAttr;
import jadx.core.dex.attributes.nodes.MethodReplaceAttr;
import jadx.core.dex.attributes.nodes.SkipMethodArgsAttr;
import jadx.core.dex.info.ClassInfo;
import jadx.core.dex.info.MethodInfo;
import jadx.core.dex.instructions.BaseInvokeNode;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.IMethodDetails;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.nodes.RootNode;
import jadx.core.utils.ListUtils;
import jadx.core.utils.Utils;

public class MethodUtils {
	private final RootNode root;

	public MethodUtils(RootNode rootNode) {
		this.root = rootNode;
	}

	@Nullable
	public IMethodDetails getMethodDetails(BaseInvokeNode invokeNode) {
		IMethodDetails methodDetails = invokeNode.get(AType.METHOD_DETAILS);
		if (methodDetails != null) {
			return methodDetails;
		}
		return getMethodDetails(invokeNode.getCallMth());
	}

	@Nullable
	public IMethodDetails getMethodDetails(MethodInfo callMth) {
		MethodNode mthNode = root.resolveMethod(callMth);
		if (mthNode != null) {
			return mthNode;
		}
		return root.getClsp().getMethodDetails(callMth);
	}

	@Nullable
	public MethodNode resolveMethod(BaseInvokeNode invokeNode) {
		IMethodDetails methodDetails = getMethodDetails(invokeNode);
		if (methodDetails instanceof MethodNode) {
			return (MethodNode) methodDetails;
		}
		return null;
	}

	public boolean isSkipArg(BaseInvokeNode invokeNode, InsnArg arg) {
		MethodNode mth = resolveMethod(invokeNode);
		if (mth == null) {
			return false;
		}
		SkipMethodArgsAttr skipArgsAttr = mth.get(AType.SKIP_MTH_ARGS);
		if (skipArgsAttr == null) {
			return false;
		}
		int argIndex = invokeNode.getArgIndex(arg);
		return skipArgsAttr.isSkip(argIndex);
	}

	/**
	 * Search methods with same name and args count in class hierarchy starting from {@code startCls}
	 * Beware {@code startCls} can be different from {@code mthInfo.getDeclClass()}
	 */
	public boolean isMethodArgsOverloaded(ArgType startCls, MethodInfo mthInfo) {
		return processMethodArgsOverloaded(startCls, mthInfo, null);
	}

	public List<IMethodDetails> collectOverloadedMethods(ArgType startCls, MethodInfo mthInfo) {
		List<IMethodDetails> list = new ArrayList<>();
		processMethodArgsOverloaded(startCls, mthInfo, list);
		return list;
	}

	@Nullable
	public ArgType getMethodGenericReturnType(BaseInvokeNode invokeNode) {
		IMethodDetails methodDetails = getMethodDetails(invokeNode);
		if (methodDetails != null) {
			ArgType returnType = methodDetails.getReturnType();
			if (returnType != null && returnType.containsGeneric()) {
				return returnType;
			}
		}
		return null;
	}

	private boolean processMethodArgsOverloaded(ArgType startCls, MethodInfo mthInfo, @Nullable List<IMethodDetails> collectedMths) {
		if (startCls == null || !startCls.isObject()) {
			return false;
		}
		boolean isMthConstructor = mthInfo.isConstructor() || mthInfo.isClassInit();
		ClassNode classNode = root.resolveClass(startCls);
		if (classNode != null) {
			for (MethodNode mth : classNode.getMethods()) {
				if (mthInfo.isOverloadedBy(mth.getMethodInfo())) {
					if (collectedMths == null) {
						return true;
					}
					collectedMths.add(mth);
				}
			}
			if (!isMthConstructor) {
				if (processMethodArgsOverloaded(classNode.getSuperClass(), mthInfo, collectedMths)) {
					if (collectedMths == null) {
						return true;
					}
				}
				for (ArgType parentInterface : classNode.getInterfaces()) {
					if (processMethodArgsOverloaded(parentInterface, mthInfo, collectedMths)) {
						if (collectedMths == null) {
							return true;
						}
					}
				}
			}
		} else {
			ClspClass clsDetails = root.getClsp().getClsDetails(startCls);
			if (clsDetails == null) {
				// class info not available
				return false;
			}
			for (ClspMethod clspMth : clsDetails.getMethodsMap().values()) {
				if (mthInfo.isOverloadedBy(clspMth.getMethodInfo())) {
					if (collectedMths == null) {
						return true;
					}
					collectedMths.add(clspMth);
				}
			}
			if (!isMthConstructor) {
				for (ArgType parent : clsDetails.getParents()) {
					if (processMethodArgsOverloaded(parent, mthInfo, collectedMths)) {
						if (collectedMths == null) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	@Nullable
	public IMethodDetails getOverrideBaseMth(MethodNode mth) {
		MethodOverrideAttr overrideAttr = mth.get(AType.METHOD_OVERRIDE);
		if (overrideAttr == null) {
			return null;
		}
		return Utils.getOne(overrideAttr.getBaseMethods());
	}

	/**
	 * Collect all methods from override hierarchy and methods linked by a bridge.
	 * Methods called only by a bridge are skipped: they don't add new usage places.
	 *
	 * @return empty set if there are no related methods, otherwise provided method is also included
	 */
	public SortedSet<MethodNode> collectRelatedMethods(MethodNode mth) {
		SortedSet<MethodNode> result = new TreeSet<>();
		// override attributes share the same set, and it can be big => process every set only once
		Set<Set<MethodNode>> processedSets = Collections.newSetFromMap(new IdentityHashMap<>());
		Deque<MethodNode> queue = new ArrayDeque<>();
		result.add(mth);
		queue.add(mth);
		while (!queue.isEmpty()) {
			MethodNode relatedMth = queue.remove();
			for (MethodNode linkedMth : getBridgeLinkedMethods(relatedMth)) {
				if (!isUsedOnlyByBridge(linkedMth) && result.add(linkedMth)) {
					queue.add(linkedMth);
				}
			}
			MethodOverrideAttr overrideAttr = relatedMth.get(AType.METHOD_OVERRIDE);
			if (overrideAttr != null && processedSets.add(overrideAttr.getRelatedMthNodes())) {
				for (MethodNode overrideMth : overrideAttr.getRelatedMthNodes()) {
					if (result.add(overrideMth)) {
						queue.add(overrideMth);
					}
				}
			}
		}
		return result.size() == 1 ? Collections.emptySortedSet() : result;
	}

	/**
	 * Methods called by a bridge method or, for other methods, all its bridges.
	 * <br>
	 * Bridge can be merged with the called method, but this is known only after decompilation
	 * and not saved in code cache, so search using usage info.
	 */
	public List<MethodNode> getBridgeLinkedMethods(MethodNode mth) {
		if (mth.getAccessFlags().isBridge()) {
			return ListUtils.filter(mth.getUsed(), usedMth -> isBridgeFor(mth, usedMth));
		}
		return ListUtils.filter(mth.getUseIn(), useMth -> isBridgeFor(useMth, mth));
	}

	/**
	 * Bridge method merged with the provided one. Definition in generated code is linked to that
	 * bridge.
	 *
	 * @return null if method not merged or its class not yet processed
	 */
	@Nullable
	public MethodNode getMergedBridge(MethodNode mth) {
		if (mth.isConstructor()) {
			return null;
		}
		MethodReplaceAttr replaceAttr = mth.get(AType.METHOD_REPLACE);
		if (replaceAttr != null) {
			return replaceAttr.getReplaceMth();
		}
		if (mth.getDefPosition() == 0) {
			// code loaded from cache => check positions restored from code metadata
			for (MethodNode linkedMth : getBridgeLinkedMethods(mth)) {
				if (linkedMth.getDefPosition() != 0) {
					return linkedMth;
				}
			}
		}
		return null;
	}

	/**
	 * Methods merged with the provided bridge, see {@link #getMergedBridge(MethodNode)}
	 */
	public List<MethodNode> getMergedMethods(MethodNode bridgeMth) {
		// override attributes can contain methods from the state before class reload
		MethodNode currentMth = bridgeMth.getParentClass().searchMethod(bridgeMth.getMethodInfo());
		if (currentMth == null) {
			return Collections.emptyList();
		}
		return ListUtils.filter(getBridgeLinkedMethods(currentMth), mth -> currentMth.equals(getMergedBridge(mth)));
	}

	private static boolean isUsedOnlyByBridge(MethodNode mth) {
		List<MethodNode> useIn = mth.getUseIn();
		return !useIn.isEmpty() && ListUtils.allMatch(useIn, useMth -> isBridgeFor(useMth, mth));
	}

	private static boolean isBridgeFor(MethodNode bridgeMth, MethodNode mth) {
		return bridgeMth != mth
				&& bridgeMth.getAccessFlags().isBridge()
				&& !mth.getAccessFlags().isStatic()
				&& bridgeMth.getParentClass().equals(mth.getParentClass())
				&& bridgeMth.getMethodInfo().getArgsCount() == mth.getMethodInfo().getArgsCount();
	}

	public ClassInfo getMethodOriginDeclClass(MethodNode mth) {
		IMethodDetails baseMth = getOverrideBaseMth(mth);
		if (baseMth != null) {
			return baseMth.getMethodInfo().getDeclClass();
		}
		MethodBridgeAttr bridgeAttr = mth.get(AType.BRIDGED_BY);
		if (bridgeAttr != null) {
			return getMethodOriginDeclClass(bridgeAttr.getBridgeMth());
		}
		return mth.getMethodInfo().getDeclClass();
	}
}
