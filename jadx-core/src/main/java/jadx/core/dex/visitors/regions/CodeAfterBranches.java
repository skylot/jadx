package jadx.core.dex.visitors.regions;

import java.util.ArrayList;
import java.util.List;

import jadx.core.dex.attributes.AFlag;
import jadx.core.dex.instructions.InsnType;
import jadx.core.dex.nodes.IBlock;
import jadx.core.dex.nodes.IBranchRegion;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.regions.Region;
import jadx.core.dex.regions.SwitchRegion;
import jadx.core.dex.regions.loops.LoopRegion;
import jadx.core.utils.BlockUtils;
import jadx.core.utils.ListUtils;
import jadx.core.utils.RegionUtils;

/**
 * Code of 'switch' region which will be executed after a branch region ('if' or 'try/catch') if
 * its branches don't have an exit
 */
final class CodeAfterBranches {
	private final IRegion region;
	private final List<IContainer> code;

	CodeAfterBranches(IRegion region, SwitchRegion switchRegion) {
		this.region = region;
		this.code = collectCode(region, switchRegion);
	}

	private static List<IContainer> collectCode(IRegion region, SwitchRegion switchRegion) {
		List<IContainer> code = new ArrayList<>();
		IRegion current = region;
		IRegion parent = region.getParent();
		while (parent != null && parent != switchRegion && !(parent instanceof LoopRegion)) {
			if (parent instanceof Region) {
				for (IContainer next : getNotEmptyAfter(parent.getSubBlocks(), current)) {
					if (isBreak(next)) {
						return code;
					}
					code.add(next);
				}
			}
			current = parent;
			parent = parent.getParent();
		}
		if (parent == switchRegion && current.contains(AFlag.FALL_THROUGH)) {
			code.addAll(getNotEmptyAfter(switchRegion.getCaseContainers(), current));
		}
		return code;
	}

	private static List<IContainer> getNotEmptyAfter(List<IContainer> list, IContainer container) {
		return ListUtils.filter(list.subList(list.indexOf(container) + 1, list.size()), RegionUtils::notEmpty);
	}

	private static boolean isBreak(IContainer container) {
		InsnNode insn = container instanceof IBlock ? BlockUtils.getFirstInsn((IBlock) container) : null;
		return insn != null && insn.getType() == InsnType.BREAK;
	}

	/**
	 * Check if a common 'break' for all branches can be added directly after the region
	 */
	boolean isCommonBreakAllowed() {
		if (code.isEmpty()) {
			return true;
		}
		return !region.getParent().getSubBlocks().contains(code.get(0))
				&& ListUtils.allMatch(((IBranchRegion) region).getBranches(),
						branch -> branch != null && RegionUtils.hasExitEdge(branch));
	}

	List<IContainer> getCode() {
		return code;
	}
}
