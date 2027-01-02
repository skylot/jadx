package jadx.core.dex.visitors.regions;

import java.util.List;

import jadx.core.dex.attributes.AType;
import jadx.core.dex.attributes.nodes.EdgeInsnAttr;
import jadx.core.dex.attributes.nodes.LoopInfo;
import jadx.core.dex.nodes.IContainer;
import jadx.core.dex.nodes.IRegion;
import jadx.core.dex.nodes.InsnContainer;
import jadx.core.dex.nodes.InsnNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.regions.Region;
import jadx.core.dex.regions.SwitchRegion;
import jadx.core.dex.regions.loops.LoopRegion;
import jadx.core.dex.visitors.regions.maker.SwitchRegionMaker;

public final class PostProcessRegions extends AbstractRegionVisitor {
	private static final IRegionVisitor INSTANCE = new PostProcessRegions();

	static void process(MethodNode mth) {
		DepthRegionTraversal.traverse(mth, INSTANCE);
	}

	@Override
	public void leaveRegion(MethodNode mth, IRegion region) {
		if (region instanceof LoopRegion) {
			// merge conditions in loops
			LoopRegion loop = (LoopRegion) region;
			loop.mergePreCondition();
		} else if (region instanceof SwitchRegion) {
			SwitchRegionMaker.insertBreaks(mth, (SwitchRegion) region);
		} else if (region instanceof Region) {
			insertEdgeInsn(mth, (Region) region);
		}
	}

	/**
	 * Insert insn block from edge insn attribute.
	 */
	private static void insertEdgeInsn(MethodNode mth, Region region) {
		List<IContainer> subBlocks = region.getSubBlocks();
		if (subBlocks.isEmpty()) {
			return;
		}
		IContainer last = subBlocks.get(subBlocks.size() - 1);
		List<EdgeInsnAttr> edgeInsnAttrs = last.getAll(AType.EDGE_INSN);
		if (edgeInsnAttrs.isEmpty()) {
			return;
		}
		EdgeInsnAttr insnAttr = edgeInsnAttrs.get(0);
		if (!insnAttr.getStart().equals(last)) {
			return;
		}
		// block can be used in several regions: don't change it and skip regions outside of the loop
		if (isInsideLoop(mth, region, insnAttr.getInsn())) {
			region.add(new InsnContainer(insnAttr.getInsn()));
		}
	}

	private static boolean isInsideLoop(MethodNode mth, IRegion region, InsnNode loopInsn) {
		List<LoopInfo> loops = loopInsn.getAll(AType.LOOP);
		if (loops.isEmpty()) {
			return true;
		}
		IRegion top = region;
		for (IRegion parent = region; parent != null; parent = parent.getParent()) {
			if (parent instanceof LoopRegion && loops.contains(((LoopRegion) parent).getInfo())) {
				return true;
			}
			top = parent;
		}
		// regions of exception handlers don't have a parent, so the place is unknown
		return top != mth.getRegion();
	}

	private PostProcessRegions() {
		// singleton
	}
}
