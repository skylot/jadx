package jadx.core.dex.visitors.ssa;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.PhiListAttr;
import jadx.core.dex.instructions.ArithNode;
import jadx.core.dex.instructions.ArithOp;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.PhiInsn;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.trycatch.CatchAttr;
import jadx.core.dex.trycatch.ExceptionHandler;
import jadx.core.dex.visitors.typeinference.TypeCompare;
import jadx.core.utils.ListUtils;

/**
 * Jumps from instructions inside 'try' to exception handlers.
 * <br>
 * In blocks graph handler is connected only to splitters placed before and after 'try' block,
 * so variables assigned inside 'try' can be not visible in handler.
 * This class provides missing jumps for build correct PHI instructions.
 */
final class ThrowEdges {
	private final Map<BlockNode, Set<BlockNode>> handlersMap;
	private final Map<BlockNode, BitSet> domFrontiers;
	private final Map<PhiInsn, Map<SSAVar, BlockNode>> phiVars = new LinkedHashMap<>();

	static ThrowEdges collect(MethodNode mth) {
		if (mth.isNoExceptionHandlers()) {
			return new ThrowEdges(Collections.emptyMap());
		}
		Map<BlockNode, Set<BlockNode>> map = new HashMap<>();
		for (BlockNode block : mth.getBasicBlocks()) {
			Set<BlockNode> handlers = new LinkedHashSet<>();
			for (InsnNode insn : block.getInstructions()) {
				handlers.addAll(getHandlers(block, insn));
			}
			if (!handlers.isEmpty()) {
				map.put(block, handlers);
			}
		}
		return new ThrowEdges(map);
	}

	private ThrowEdges(Map<BlockNode, Set<BlockNode>> handlersMap) {
		this.handlersMap = handlersMap;
		this.domFrontiers = buildDomFrontiers(handlersMap);
	}

	private static List<BlockNode> getHandlers(BlockNode block, InsnNode insn) {
		CatchAttr catchAttr = insn.get(AType.EXC_CATCH);
		if (catchAttr == null || !canThrow(insn)) {
			return Collections.emptyList();
		}
		List<BlockNode> list = new ArrayList<>();
		for (ExceptionHandler handler : catchAttr.getHandlers()) {
			BlockNode handlerBlock = handler.getHandlerBlock();
			if (handlerBlock != null && !handler.isRemoved() && !handler.getBlocks().contains(block)) {
				list.add(handlerBlock);
			}
		}
		return list;
	}

	/**
	 * More strict check than {@link InsnNode#canThrowException()}:
	 * registers can be already reused if instruction never throws an exception
	 */
	private static boolean canThrow(InsnNode insn) {
		switch (insn.getType()) {
			case ARITH:
				ArithOp op = ((ArithNode) insn).getOp();
				return op == ArithOp.DIV || op == ArithOp.REM;

			case CAST:
			case NOT:
			case SWITCH:
			case MOVE_RESULT:
			case MOVE_MULTI:
				return false;

			default:
				return insn.canThrowException();
		}
	}

	/**
	 * Handlers for exceptions thrown in block
	 */
	Set<BlockNode> getHandlers(BlockNode block) {
		return handlersMap.getOrDefault(block, Collections.emptySet());
	}

	/**
	 * Dominance frontier of block with added handlers
	 */
	BitSet getDomFrontier(BlockNode block) {
		BitSet domFrontier = domFrontiers.get(block);
		return domFrontier != null ? domFrontier : block.getDomFrontier();
	}

	private static Map<BlockNode, BitSet> buildDomFrontiers(Map<BlockNode, Set<BlockNode>> handlersMap) {
		Map<BlockNode, BitSet> domFrontiers = new HashMap<>();
		handlersMap.forEach((block, handlers) -> {
			for (BlockNode handler : handlers) {
				BlockNode runner = block;
				while (runner != null && runner != handler.getIDom()) {
					domFrontiers.computeIfAbsent(runner, ThrowEdges::copyDomFrontier).set(handler.getId());
					runner = runner.getIDom();
				}
			}
		});
		return domFrontiers;
	}

	private static BitSet copyDomFrontier(BlockNode block) {
		BitSet copy = new BitSet();
		copy.or(block.getDomFrontier());
		return copy;
	}

	/**
	 * Save current variables if exception can be thrown by instruction
	 */
	void saveVars(RenameState state, InsnNode insn) {
		if (handlersMap.isEmpty()) {
			return;
		}
		for (BlockNode handler : getHandlers(state.getBlock(), insn)) {
			PhiListAttr phiList = handler.get(AType.PHI_LIST);
			if (phiList == null) {
				continue;
			}
			for (PhiInsn phi : phiList.getList()) {
				SSAVar var = state.getVar(phi.getResult().getRegNum());
				if (var != null) {
					phiVars.computeIfAbsent(phi, p -> new LinkedHashMap<>()).putIfAbsent(var, state.getBlock());
				}
			}
		}
	}

	boolean isVarVisible(PhiInsn phi, SSAVar var) {
		return phiVars.getOrDefault(phi, Collections.emptyMap()).containsKey(var);
	}

	void addMissingPhiArgs() {
		phiVars.forEach((phi, vars) -> vars.forEach((var, block) -> {
			if (phi.getArgBySsaVar(var) == null && isTypeAllowed(phi, var)) {
				var.use(phi.bindThrowArg(block));
				var.addUsedInPhi(phi);
			}
		}));
	}

	/**
	 * Check if type of variable before 'try' conflicts with types of all variables visible in handler:
	 * register was reused before first instruction which can throw an exception.
	 */
	boolean isTypeConflict(MethodNode mth, PhiInsn phi, SSAVar var) {
		Set<ArgType> visibleTypes = collectVisibleTypes(phi);
		if (visibleTypes.isEmpty()) {
			return false;
		}
		TypeCompare typeCompare = mth.root().getTypeCompare();
		return ListUtils.anyMatch(collectTypes(Collections.singleton(var)),
				type -> ListUtils.allMatch(visibleTypes, visibleType -> typeCompare.compareTypes(type, visibleType).isConflict()));
	}

	private Set<ArgType> collectVisibleTypes(PhiInsn phi) {
		Set<ArgType> types = collectTypes(phiVars.getOrDefault(phi, Collections.emptyMap()).keySet());
		return types.isEmpty() ? collectUseTypes(phi.getResult().getSVar()) : types;
	}

	/**
	 * Types of variables, for PHI result use types of its args.
	 * Constants which can be a number or null are ignored.
	 */
	private static Set<ArgType> collectTypes(Collection<SSAVar> startVars) {
		Set<ArgType> types = new HashSet<>();
		Set<SSAVar> visited = new HashSet<>(startVars);
		Deque<SSAVar> queue = new ArrayDeque<>(startVars);
		while (!queue.isEmpty()) {
			RegisterArg assign = queue.remove().getAssign();
			InsnNode assignInsn = assign.getAssignInsn();
			if (assignInsn instanceof PhiInsn) {
				for (InsnArg arg : assignInsn.getArguments()) {
					SSAVar argVar = ((RegisterArg) arg).getSVar();
					if (visited.add(argVar)) {
						queue.add(argVar);
					}
				}
			} else if (isObjectOrNumber(assign.getInitType())) {
				types.add(assign.getInitType());
			}
		}
		return types;
	}

	/**
	 * Types required by instructions which use variable directly or after PHI and MOVE
	 */
	private static Set<ArgType> collectUseTypes(SSAVar startVar) {
		Set<ArgType> types = new HashSet<>();
		Set<SSAVar> visited = new HashSet<>();
		Deque<SSAVar> queue = new ArrayDeque<>();
		queue.add(startVar);
		while (!queue.isEmpty()) {
			SSAVar var = queue.remove();
			if (!visited.add(var)) {
				continue;
			}
			for (RegisterArg use : var.getUseList()) {
				InsnNode useInsn = use.getParentInsn();
				if (useInsn != null && (useInsn.getType() == InsnType.PHI || useInsn.getType() == InsnType.MOVE)) {
					queue.add(useInsn.getResult().getSVar());
				} else if (isObjectOrNumber(use.getInitType())) {
					types.add(use.getInitType());
				}
			}
		}
		return types;
	}

	private static boolean isObjectOrNumber(ArgType type) {
		return type.isTypeKnown() || (!type.isArray() && !type.canBeObject());
	}

	/**
	 * Object can't be used as a primitive and vice versa.
	 * JVM will reject such code, but it can be still found in obfuscated or broken files.
	 */
	private static boolean isTypeAllowed(PhiInsn phi, SSAVar var) {
		ArgType type = var.getAssign().getInitType();
		if (!type.isTypeKnown()) {
			return true;
		}
		for (RegisterArg useArg : phi.getResult().getSVar().getUseList()) {
			ArgType useType = useArg.getInitType();
			if (useType.isTypeKnown() && useType.isPrimitive() != type.isPrimitive()) {
				return false;
			}
		}
		return true;
	}
}
