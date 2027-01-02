package jadx.core.dex.visitors.regions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import jadx.api.plugins.input.data.annotations.EncodedType;
import jadx.api.plugins.input.data.annotations.EncodedValue;
import jadx.api.plugins.input.data.attributes.JadxAttrType;
import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.CodeFeaturesAttr;
import jadx.core.dex.attributes.nodes.CodeFeaturesAttr.CodeFeature;
import jadx.core.dex.attributes.nodes.LoopInfo;
import jadx.core.dex.attributes.nodes.RegionRefAttr;
import jadx.core.dex.instructions.IfNode;
import jadx.core.dex.instructions.IfOp;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.instructions.InvokeNode;
import jadx.core.dex.instructions.SwitchInsn;
import jadx.core.dex.instructions.args.InsnArg;
import jadx.core.dex.instructions.args.InsnWrapArg;
import jadx.core.dex.instructions.args.LiteralArg;
import jadx.core.dex.instructions.args.RegisterArg;
import jadx.core.dex.instructions.args.SSAVar;
import jadx.core.dex.nodes.BlockNode;
import jadx.core.dex.nodes.FieldNode;
import jadx.core.dex.nodes.IBlock;
import jadx.core.dex.nodes.IBranchRegion;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.regions.Region;
import jadx.core.dex.regions.SwitchRegion;
import jadx.core.dex.regions.conditions.IfRegion;
import jadx.core.dex.regions.loops.LoopRegion;
import jadx.core.dex.visitors.AbstractVisitor;
import jadx.core.dex.visitors.JadxVisitor;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.InsnRemover;
import jadx.core.utils.InsnUtils;
import jadx.core.utils.ListUtils;
import jadx.core.utils.RegionUtils;
import jadx.core.utils.exceptions.JadxException;

/**
 * A switch(string) java code will be compiled to two switches in class code.
 * Sometimes, android's d8/r8 will make some further modification.
 * 1st switch could be changed to ifs to reduce size of dex.
 * 2nd switch could be flattened and removed if there are many cases using a same block.
 */
@JadxVisitor(
		name = "SwitchOverStringVisitor",
		desc = "Restore switch over string",
		runAfter = IfRegionVisitor.class,
		runBefore = ReturnVisitor.class
)
public class SwitchOverStringVisitor extends AbstractVisitor implements IRegionIterativeVisitor {
	private static final Integer DEFAULT_NUM_VALUE = -1;

	@Override
	public void visit(MethodNode mth) throws JadxException {
		if (!CodeFeaturesAttr.contains(mth, CodeFeature.SWITCH)) {
			return;
		}
		DepthRegionTraversal.traverseIterative(mth, this);
	}

	@Override
	public boolean visitRegion(MethodNode mth, IRegion region) {
		if (region instanceof SwitchRegion || region instanceof IfRegion) {
			return restoreSwitchOverString(mth, region);
		}
		return false;
	}

	private boolean restoreSwitchOverString(MethodNode mth, IRegion part1Region) {
		try {
			InsnNode strHashInsn = BlockUtils.getLastInsn(RegionUtils.getFirstBlockNode(part1Region));
			InvokeNode hashcodeInv = strHashInsn != null && strHashInsn.getArgsCount() > 0
					? getStrHashcodeInvokeInsn(strHashInsn.getArg(0))
					: null;
			InsnArg strArg = hashcodeInv == null ? null : hashcodeInv.getInstanceArg();
			if (strArg == null || !strArg.isRegister()) {
				return false;
			}

			SwitchData data = new SwitchData(mth, part1Region);
			data.setHashcodeInvokeInsn(hashcodeInv);
			data.setStrArg((RegisterArg) strArg);

			IContainer nextContainer = RegionUtils.getNextContainer(mth, part1Region);
			boolean isPart1Switch = part1Region instanceof SwitchRegion;
			boolean isPart2Switch = nextContainer instanceof SwitchRegion;
			if (isPart2Switch) {
				SwitchRegion part2Region = (SwitchRegion) nextContainer;
				InsnNode part2SwInsn = BlockUtils.getLastInsnWithType(part2Region.getHeader(), InsnType.SWITCH);
				if (part2SwInsn == null || !part2SwInsn.getArg(0).isRegister()) {
					return false;
				}
				data.setType(isPart1Switch ? SwitchStringType.SWITCH_SWITCH : SwitchStringType.IF_SWITCH);
				data.setPart2Region(part2Region);
				data.setNumArg((RegisterArg) part2SwInsn.getArg(0));
			} else if (isPart1Switch) {
				data.setType(SwitchStringType.SINGLE_SWITCH);
			} else {
				return false;
			}

			if (!collectPart1RegionCases(data)) {
				return false;
			}
			if (!prepareMergedSwitchCases(data) || !replaceWithMergedSwitch(data)) {
				mth.addWarnComment("Failed to restore switch over string. Please report as a decompilation issue");
				return false;
			}
			return true;
		} catch (StackOverflowError | Exception e) {
			mth.addWarnComment("Failed to restore switch over string. Please report as a decompilation issue", e);
			return false;
		}
	}

	/**
	 * store str and num/caseBlock in switchData
	 * validate:
	 * - case key is hashcode of strValue
	 * - case block is str.equals compare
	 * - str compare thenBlock is num assign (SWITCH_SWITCH and IF_SWITCH)
	 */
	private static boolean collectPart1RegionCases(SwitchData data) {
		// a map of hashcode keys and case blocks
		Map<Integer, BlockNode> hashCases = new LinkedHashMap<>();
		boolean collected = data.getType() == SwitchStringType.IF_SWITCH
				? collectIfSwitchHashes(data, hashCases)
				: collectSwitchHashes(data, hashCases);
		if (!collected) {
			return false;
		}
		return collectStringCases(data, hashCases);
	}

	private static boolean collectIfSwitchHashes(SwitchData data, Map<Integer, BlockNode> hashCases) {
		IfRegion part1If = (IfRegion) data.getPart1Region();
		BlockNode part2Header = Objects.requireNonNull(data.getPart2Region()).getHeader();
		RegisterArg strHashArg = null;
		BlockNode ifStartBlock = part1If.getConditionBlocks().get(0);
		BlockNode hashCmpBlock = getOnlyOneInsnBlock(ifStartBlock);
		Set<BlockNode> visited = new HashSet<>();
		while (hashCmpBlock != null && visited.add(hashCmpBlock)) {
			IfNode ifNode = (IfNode) BlockUtils.getLastInsnWithType(hashCmpBlock, InsnType.IF);
			if (ifNode == null || (ifNode.getOp() != IfOp.NE && ifNode.getOp() != IfOp.EQ)) {
				return false;
			}
			boolean isNE = ifNode.getOp() == IfOp.NE;
			BlockNode thenBlock = getOnlyOneInsnBlock(isNE ? ifNode.getElseBlock() : ifNode.getThenBlock());
			BlockNode elseBlock = getOnlyOneInsnBlock(isNE ? ifNode.getThenBlock() : ifNode.getElseBlock());
			if (thenBlock == null || elseBlock == null || !ifNode.getArg(0).isRegister() || !ifNode.getArg(1).isLiteral()) {
				return false;
			}
			RegisterArg tmpStrHashArg = (RegisterArg) ifNode.getArg(0);
			LiteralArg literalArg = (LiteralArg) ifNode.getArg(1);
			if (strHashArg == null) {
				strHashArg = tmpStrHashArg;
			} else if (!strHashArg.sameCodeVar(tmpStrHashArg)) {
				return false;
			}
			hashCases.put((int) literalArg.getLiteral(), thenBlock);
			hashCmpBlock = elseBlock;
			// end of part1If: no further hash compare, next block is part2switch
			Integer fallbackNum = extractConstNumber(data, BlockUtils.getLastInsn(hashCmpBlock));
			BlockNode nextBlock = BlockUtils.getNextBlock(hashCmpBlock);
			if (elseBlock == part2Header || (DEFAULT_NUM_VALUE.equals(fallbackNum) && nextBlock == part2Header)) {
				return true;
			}
		}
		return false;
	}

	private static boolean collectSwitchHashes(SwitchData data, Map<Integer, BlockNode> hashCases) {
		SwitchRegion part1Switch = (SwitchRegion) data.getPart1Region();
		SwitchInsn swInsn = (SwitchInsn) BlockUtils.getLastInsnWithType(part1Switch.getHeader(), InsnType.SWITCH);
		Objects.requireNonNull(swInsn);
		for (int i = 0; i < swInsn.getKeys().length; i++) {
			BlockNode caseBlock = getOnlyOneInsnBlock(swInsn.getTargetBlocks()[i]);
			if (caseBlock == null) {
				return false;
			}
			hashCases.put(swInsn.getKeys()[i], caseBlock);
		}
		return true;
	}

	private static boolean collectStringCases(SwitchData data, Map<Integer, BlockNode> hashCases) {
		data.setCases(new ArrayList<>(hashCases.size()));
		Set<BlockNode> visited = new HashSet<>();
		for (Map.Entry<Integer, BlockNode> entry : hashCases.entrySet()) {
			int hashcode = entry.getKey();
			BlockNode caseBlock = entry.getValue();
			IfNode ifStrEqualsInsn = (IfNode) BlockUtils.getLastInsnWithType(caseBlock, InsnType.IF);
			if (!isIfStringEqualsInsn(ifStrEqualsInsn)) {
				return false;
			}
			do {
				InsnNode strEqualsInsn = InsnUtils.getWrappedInsn(ifStrEqualsInsn.getArg(0));
				Objects.requireNonNull(strEqualsInsn);
				InsnArg strArg = strEqualsInsn.getArg(0);
				InsnArg valArg = strEqualsInsn.getArg(1);
				Object strValue = InsnUtils.getConstValueByArg(data.getMth().root(), valArg);
				if (!data.getStrArg().equals(strArg) || !(strValue instanceof String) || strValue.hashCode() != hashcode) {
					return false;
				}
				boolean isCmpNE = (ifStrEqualsInsn.getOp() == IfOp.EQ) != ifStrEqualsInsn.getArg(1).isTrue();
				BlockNode thenBlock = isCmpNE ? ifStrEqualsInsn.getElseBlock() : ifStrEqualsInsn.getThenBlock();
				BlockNode elseBlock = isCmpNE ? ifStrEqualsInsn.getThenBlock() : ifStrEqualsInsn.getElseBlock();
				Integer numValue = resolveCaseNumValue(data, thenBlock);
				if (numValue == null
						&& (data.getType() == SwitchStringType.SWITCH_SWITCH || data.getType() == SwitchStringType.IF_SWITCH)) {
					return false;
				}
				// store str and num assign in switchData
				data.getCases().add(new CaseData(strValue, numValue, thenBlock));
				// there may be more string compare (same hashcode)
				BlockNode nextIfBlock = getOnlyOneInsnBlock(elseBlock);
				if (nextIfBlock == null || !visited.add(nextIfBlock)) {
					break;
				}
				ifStrEqualsInsn = (IfNode) BlockUtils.getLastInsnWithType(nextIfBlock, InsnType.IF);
			} while (isIfStringEqualsInsn(ifStrEqualsInsn));
		}
		return true;
	}

	private static @Nullable Integer resolveCaseNumValue(SwitchData data, @Nullable BlockNode thenBlock) {
		if (data.getType() != SwitchStringType.SWITCH_SWITCH && data.getType() != SwitchStringType.IF_SWITCH) {
			return null;
		}
		InsnNode numInsn = BlockUtils.getLastInsn(getOnlyOneInsnBlock(thenBlock));
		RegisterArg numArg = Objects.requireNonNull(data.getNumArg());
		if (thenBlock != null && (numInsn == null || numInsn.getType() == InsnType.SWITCH)) {
			// num is assigned before 1st region. find nearest assign in dominators
			BlockNode iDom = thenBlock.getIDom();
			while (iDom != null) {
				Integer numValue = null;
				for (InsnNode insn : iDom.getInstructions()) {
					Integer val = extractConstNumber(data, insn);
					if (val != null) {
						numValue = val;
					}
				}
				if (numValue != null) {
					return numValue;
				}
				iDom = iDom.getIDom();
			}
			return null;
		}
		if (numInsn != null && numArg.sameCodeVar(numInsn.getResult())) {
			return extractConstNumber(data, numInsn);
		}
		return null;
	}

	/**
	 * Collect all code which is executed after string compare:
	 * it can start with an inner region ('if' or loop) and can be continued after this compare.
	 */
	private static @Nullable Region getCaseRegion(MethodNode mth, SwitchRegion switchRegion, BlockNode caseBlock) {
		IContainer container = RegionUtils.getBlockContainer(switchRegion, caseBlock);
		if (container == null) {
			return null;
		}
		IRegion region = (IRegion) container;
		IRegion parent = region.getParent();
		while (parent != switchRegion && (parent instanceof LoopRegion || parent.getSubBlocks().get(0) == region)) {
			region = parent;
			parent = region.getParent();
		}
		Region caseRegion = new Region(switchRegion);
		if (region instanceof Region) {
			caseRegion.getSubBlocks().addAll(region.getSubBlocks());
		} else {
			caseRegion.getSubBlocks().add(region);
		}
		while (parent != switchRegion && !hasExit(mth, caseRegion)) {
			if (parent instanceof Region) {
				List<IContainer> parentBlocks = parent.getSubBlocks();
				caseRegion.getSubBlocks().addAll(parentBlocks.subList(parentBlocks.indexOf(region) + 1, parentBlocks.size()));
			}
			region = parent;
			parent = region.getParent();
		}
		return caseRegion;
	}

	/**
	 * Same as {@link RegionUtils#hasExitEdge}, but 'break' of inner loop or switch is not an exit
	 */
	private static boolean hasExit(MethodNode mth, @Nullable IContainer container) {
		if (container instanceof LoopRegion) {
			LoopRegion loop = (LoopRegion) container;
			return loop.getCondition() == null
					&& RegionUtils.collectInsns(mth, loop).stream().noneMatch(insn -> isLoopBreak(insn, loop));
		}
		if (container instanceof SwitchRegion) {
			return RegionUtils.hasExitBlock(container);
		}
		if (container instanceof IBranchRegion) {
			return ListUtils.allMatch(((IBranchRegion) container).getBranches(), branch -> hasExit(mth, branch));
		}
		if (container instanceof IRegion) {
			return hasExit(mth, ListUtils.last(((IRegion) container).getSubBlocks()));
		}
		return container != null && RegionUtils.hasExitEdge(container);
	}

	private static boolean isLoopBreak(InsnNode insn, LoopRegion loop) {
		if (insn.getType() != InsnType.BREAK) {
			return false;
		}
		RegionRefAttr switchRef = insn.get(AType.REGION_REF);
		if (switchRef != null) {
			// 'break' of outer switch also can be used to exit from loop
			return !RegionUtils.isRegionContainsRegion(loop, switchRef.getRegion());
		}
		List<LoopInfo> loops = insn.getAll(AType.LOOP);
		return loops.isEmpty() || loops.contains(loop.getInfo());
	}

	/**
	 * Same hash code can be checked by several nested 'switch' and 'if'
	 */
	private static boolean isResultUsed(InsnNode insn) {
		RegisterArg result = insn.getResult();
		return result != null && result.getSVar() != null && result.getSVar().getUseCount() != 0;
	}

	private static @Nullable IContainer getDefaultContainer(SwitchRegion switchRegion) {
		for (SwitchRegion.CaseInfo caseInfo : switchRegion.getCases()) {
			if (caseInfo.getKeys().contains(SwitchRegion.DEFAULT_CASE_KEY)) {
				return caseInfo.getContainer();
			}
		}
		return null;
	}

	/**
	 * create cases according to part2Region (part1Region if is SINGLE_SWITCH).
	 * replace keys with strings.
	 */
	private static boolean prepareMergedSwitchCases(SwitchData data) {
		SwitchRegion part2Region = data.getPart2Region();
		List<CaseData> cases = data.getCases();
		List<SwitchRegion.CaseInfo> newCases = new ArrayList<>();
		data.setNewCases(newCases);
		if (data.getType() == SwitchStringType.SWITCH_SWITCH || data.getType() == SwitchStringType.IF_SWITCH) {
			// group by num
			Map<Integer, List<Object>> casesMap = new HashMap<>(cases.size());
			for (CaseData caseData : cases) {
				casesMap.computeIfAbsent(caseData.getCodeNum(), v -> new ArrayList<>()).add(caseData.getStrValue());
			}
			for (SwitchRegion.CaseInfo caseInfo : Objects.requireNonNull(part2Region).getCases()) {
				SwitchRegion.CaseInfo newCase = new SwitchRegion.CaseInfo(new ArrayList<>(), caseInfo.getContainer());
				for (Object key : caseInfo.getKeys()) {
					Integer intKey = unwrapIntKey(key);
					if (key != SwitchRegion.DEFAULT_CASE_KEY) {
						List<Object> strings = casesMap.remove(Objects.requireNonNull(intKey));
						if (strings == null || strings.isEmpty()) {
							return false;
						}
						newCase.getKeys().addAll(strings);
					} else {
						// last case. add all remaining strings
						for (List<Object> strings : casesMap.values()) {
							newCase.getKeys().addAll(strings);
						}
						casesMap.clear();
						newCase.getKeys().add(SwitchRegion.DEFAULT_CASE_KEY);
					}
				}
				newCases.add(newCase);
			}
			if (!casesMap.isEmpty()) {
				data.getMth().addWarnComment("switch over string: strings are not added: " + casesMap.values());
			}
		} else if (data.getType() == SwitchStringType.SINGLE_SWITCH) {
			SwitchRegion part1Region = (SwitchRegion) data.getPart1Region();
			SwitchInsn swInsn = (SwitchInsn) BlockUtils.getLastInsnWithType(part1Region.getHeader(), InsnType.SWITCH);
			BlockNode defBlock = Objects.requireNonNull(swInsn).getDefTargetBlock();
			// issue #2884: only add default case if container was not pruned
			IContainer defContainer = getDefaultContainer(part1Region);
			if (defBlock != null && defContainer != null && RegionUtils.getFirstBlockNode(defContainer) != null) {
				cases.add(new CaseData(SwitchRegion.DEFAULT_CASE_KEY, DEFAULT_NUM_VALUE, defBlock));
			}
			CaseData lastCaseData = null;
			for (CaseData caseData : cases) {
				if (lastCaseData != null && lastCaseData.getCode() == caseData.getCode()) {
					// combine cases whose blocks are the same
					SwitchRegion.CaseInfo lastInfo = Objects.requireNonNull(ListUtils.last(newCases));
					lastInfo.getKeys().add(caseData.getStrValue());
				} else {
					IContainer container = caseData.getStrValue() == SwitchRegion.DEFAULT_CASE_KEY
							? defContainer
							: getCaseRegion(data.getMth(), part1Region, caseData.getCode());
					if (container == null) {
						return false;
					}
					SwitchRegion.CaseInfo newInfo = new SwitchRegion.CaseInfo(new ArrayList<>(), container);
					newInfo.getKeys().add(caseData.getStrValue());
					newCases.add(newInfo);
				}
				lastCaseData = caseData;
			}
		}
		return true;
	}

	/** replace with new switch. remove original code */
	private static boolean replaceWithMergedSwitch(SwitchData data) {
		MethodNode mth = data.getMth();
		IRegion part1Region = data.getPart1Region();
		IRegion part1Parent = part1Region.getParent();
		SwitchRegion part2Region = data.getPart2Region();
		BlockNode newHeader;
		if (data.getType() == SwitchStringType.SWITCH_SWITCH || data.getType() == SwitchStringType.SINGLE_SWITCH) {
			newHeader = ((SwitchRegion) part1Region).getHeader();
		} else {
			newHeader = Objects.requireNonNull(part2Region).getHeader();
		}
		// use string arg directly in switch
		InsnNode swInsn = BlockUtils.getLastInsnWithType(newHeader, InsnType.SWITCH);
		InsnNode newSwInsn = Objects.requireNonNull(swInsn).copyWithoutResult();
		newSwInsn.replaceArg(swInsn.getArg(0), data.getStrArg().duplicate());
		BlockUtils.replaceInsn(mth, newHeader, swInsn, newSwInsn);

		SwitchRegion replaceRegion = new SwitchRegion(part1Parent, newHeader);
		IRegion casesRegion = part2Region != null ? part2Region : part1Region;
		for (SwitchRegion.CaseInfo caseInfo : data.getNewCases()) {
			IContainer container = caseInfo.getContainer();
			RegionUtils.visitBlocks(mth, container, b -> updateBreakRegion(b, casesRegion, replaceRegion));
			replaceRegion.addCase(Collections.unmodifiableList(caseInfo.getKeys()), container);
			replaceRegion.updateParent(container, replaceRegion);
			if (container instanceof Region) {
				Region caseRegion = (Region) container;
				caseRegion.getSubBlocks().forEach(block -> caseRegion.updateParent(block, caseRegion));
			}
		}
		if (!part1Parent.replaceSubBlock(part1Region, replaceRegion)) {
			return false;
		}

		// remove original code
		try {
			List<InsnNode> removeInsns = RegionUtils.collectInsns(mth, part1Region);
			if (part2Region != null) {
				removeInsns.addAll(RegionUtils.collectInsns(mth, part2Region));
				part2Region.getParent().getSubBlocks().remove(part2Region);
			}
			// keep code of new cases, same block can also be used in other regions
			removeInsns.removeAll(RegionUtils.collectInsns(mth, mth.getRegion()));
			removeInsns.forEach(i -> i.add(AFlag.REMOVE));
			// may be assigned before 1st region
			RegisterArg numArg = data.getNumArg();
			if (numArg != null) {
				for (SSAVar ssaVar : numArg.getSVar().getCodeVar().getSsaVars()) {
					InsnNode assignInsn = ssaVar.getAssignInsn();
					if (assignInsn != null) {
						assignInsn.add(AFlag.REMOVE);
					}
					for (RegisterArg useArg : ssaVar.getUseList()) {
						InsnNode parentInsn = useArg.getParentInsn();
						if (parentInsn != null) {
							parentInsn.add(AFlag.REMOVE);
						}
					}
					mth.removeSVar(ssaVar);
				}
			}
			InsnRemover.removeAllMarked(mth);
			InsnNode hashcodeInsn = data.getHashcodeInvokeInsn();
			if (!isResultUsed(hashcodeInsn)) {
				InsnRemover.remove(mth, hashcodeInsn);
			}
		} catch (StackOverflowError | Exception e) {
			mth.addWarnComment("Failed to clean up code after switch over string restore", e);
		}
		return true;
	}

	/**
	 * Cases are moved to a new 'switch', so 'break' instructions should point to it
	 */
	private static void updateBreakRegion(IBlock block, IRegion oldRegion, SwitchRegion newRegion) {
		for (InsnNode insn : block.getInstructions()) {
			RegionRefAttr regionRefAttr = insn.get(AType.REGION_REF);
			if (insn.getType() == InsnType.BREAK && regionRefAttr != null && regionRefAttr.getRegion() == oldRegion) {
				insn.addAttr(new RegionRefAttr(newRegion));
			}
		}
	}

	private static @Nullable Integer extractConstNumber(SwitchData switchData, @Nullable InsnNode numInsn) {
		if (numInsn == null || numInsn.getArgsCount() != 1) {
			return null;
		}
		Object constVal = InsnUtils.getConstValueByArg(switchData.getMth().root(), numInsn.getArg(0));
		if (constVal instanceof LiteralArg) {
			RegisterArg numArg = switchData.getNumArg();
			if (numArg != null && numArg.sameCodeVar(numInsn.getResult())) {
				return (int) ((LiteralArg) constVal).getLiteral();
			}
		}
		return null;
	}

	private static Integer unwrapIntKey(Object key) {
		if (key instanceof Integer) {
			return (Integer) key;
		}
		if (key instanceof FieldNode) {
			EncodedValue encodedValue = ((FieldNode) key).get(JadxAttrType.CONSTANT_VALUE);
			if (encodedValue != null && encodedValue.getType() == EncodedType.ENCODED_INT) {
				return (Integer) encodedValue.getValue();
			}
			return null;
		}
		return null;
	}

	private static @Nullable InvokeNode getStrHashcodeInvokeInsn(InsnArg arg) {
		InsnNode insn = null;
		if (arg.isRegister()) {
			insn = ((RegisterArg) arg).getAssignInsn();
		} else if (arg.isInsnWrap()) {
			insn = ((InsnWrapArg) arg).getWrapInsn();
		}
		if (insn != null && insn.getType() == InsnType.INVOKE) {
			InvokeNode invInsn = (InvokeNode) insn;
			if (invInsn.getCallMth().getRawFullId().equals("java.lang.String.hashCode()I")) {
				return invInsn;
			}
		}
		return null;
	}

	private static boolean isIfStringEqualsInsn(InsnNode ifInsn) {
		if (ifInsn != null && ifInsn.getType() == InsnType.IF && ifInsn.getArgsCount() == 2) {
			InsnNode wrapped = InsnUtils.getWrappedInsn(ifInsn.getArg(0));
			return wrapped != null && wrapped.getType() == InsnType.INVOKE
					&& ((InvokeNode) wrapped).getCallMth().getRawFullId().equals("java.lang.String.equals(Ljava/lang/Object;)Z");
		}
		return false;
	}

	private static @Nullable BlockNode getOnlyOneInsnBlock(BlockNode b) {
		BlockNode slow = b;
		boolean advanceSlow = false;
		while (b != null) {
			int size = b.getInstructions().size();
			if (size == 0) {
				b = BlockUtils.getNextBlock(b);
				if (advanceSlow && slow != null) {
					slow = BlockUtils.getNextBlock(slow);
				}
				advanceSlow = !advanceSlow;
				if (b != null && b == slow) {
					return null;
				}
				continue;
			}
			return size == 1 ? b : null;
		}
		return null;
	}

	private static final class SwitchData {
		private final MethodNode mth;
		private SwitchStringType type = SwitchStringType.SWITCH_SWITCH;
		// first switch/if region
		private final IRegion part1Region;
		// second switch region, null if type is SINGLE_SWITCH
		private @Nullable SwitchRegion part2Region;
		// each case is a str in part1Region, with its num or code block
		private List<CaseData> cases;
		private List<SwitchRegion.CaseInfo> newCases;
		private RegisterArg numArg;
		private RegisterArg strArg;
		private InsnNode hashcodeInvokeInsn;

		private SwitchData(MethodNode mth, IRegion part1Region) {
			this.mth = mth;
			this.part1Region = part1Region;
		}

		public SwitchStringType getType() {
			return type;
		}

		public void setType(SwitchStringType type) {
			this.type = type;
		}

		public List<CaseData> getCases() {
			return cases;
		}

		public void setCases(List<CaseData> cases) {
			this.cases = cases;
		}

		public List<SwitchRegion.CaseInfo> getNewCases() {
			return newCases;
		}

		public void setNewCases(List<SwitchRegion.CaseInfo> cases) {
			this.newCases = cases;
		}

		public MethodNode getMth() {
			return mth;
		}

		public IRegion getPart1Region() {
			return part1Region;
		}

		public @Nullable SwitchRegion getPart2Region() {
			return part2Region;
		}

		public void setPart2Region(@Nullable SwitchRegion part2Region) {
			this.part2Region = part2Region;
		}

		public @Nullable RegisterArg getNumArg() {
			return numArg;
		}

		public void setNumArg(RegisterArg numArg) {
			this.numArg = numArg;
		}

		public RegisterArg getStrArg() {
			return strArg;
		}

		public void setStrArg(RegisterArg strArg) {
			this.strArg = strArg;
		}

		public InsnNode getHashcodeInvokeInsn() {
			return hashcodeInvokeInsn;
		}

		public void setHashcodeInvokeInsn(InsnNode hashcodeInvokeInsn) {
			this.hashcodeInvokeInsn = hashcodeInvokeInsn;
		}
	}

	private static final class CaseData {
		private final Object strValue;
		private final BlockNode code;
		private final Integer codeNum;

		private CaseData(Object strValue, Integer codeNum, BlockNode code) {
			this.strValue = strValue;
			this.code = code;
			this.codeNum = codeNum;
		}

		public Object getStrValue() {
			return strValue;
		}

		public @Nullable BlockNode getCode() {
			return code;
		}

		public Integer getCodeNum() {
			return codeNum;
		}

		@Override
		public String toString() {
			return "CaseData{" + strValue + '}';
		}
	}

	private enum SwitchStringType {
		SINGLE_SWITCH,
		IF_SWITCH,
		SWITCH_SWITCH
	}
}
