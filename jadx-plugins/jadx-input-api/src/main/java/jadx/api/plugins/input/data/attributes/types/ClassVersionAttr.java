package jadx.api.plugins.input.data.attributes.types;

import jadx.api.plugins.input.data.attributes.IJadxAttrType;
import jadx.api.plugins.input.data.attributes.JadxAttrType;
import jadx.api.plugins.input.data.attributes.PinnedAttribute;

public class ClassVersionAttr extends PinnedAttribute {

	private final String version;

	public ClassVersionAttr(String version) {
		this.version = version;
	}

	public String getVersion() {
		return version;
	}

	@Override
	public IJadxAttrType<ClassVersionAttr> getAttrType() {
		return JadxAttrType.CLASS_VERSION;
	}

	@Override
	public String toString() {
		return "CLASS_VERSION:" + version;
	}
}
