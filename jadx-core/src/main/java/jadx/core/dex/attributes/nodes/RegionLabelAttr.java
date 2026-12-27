package jadx.core.dex.attributes.nodes;

import jadx.api.plugins.input.data.attributes.IJadxAttribute;
import jadx.core.dex.attributes.AType;
import jadx.core.dex.nodes.IRegion;

/**
 * Label for a region, also added to 'break' instructions which jump out of this region
 */
public class RegionLabelAttr implements IJadxAttribute {
	private final IRegion region;
	private final int id;

	public RegionLabelAttr(IRegion region, int id) {
		this.region = region;
		this.id = id;
	}

	public IRegion getRegion() {
		return region;
	}

	public int getId() {
		return id;
	}

	@Override
	public AType<RegionLabelAttr> getAttrType() {
		return AType.REGION_LABEL;
	}

	@Override
	public String toString() {
		return "REGION_LABEL: " + id;
	}
}
