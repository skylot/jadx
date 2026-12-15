package jadx.plugins.tools;

import jadx.core.utils.exceptions.JadxRuntimeException;

public class PluginNotCompatibleException extends JadxRuntimeException {
	private static final long serialVersionUID = 6914553067618234025L;

	private final String requiredVersion;
	private final String jadxVersion;

	public PluginNotCompatibleException(String requiredVersion, String jadxVersion) {
		super("Can't install plugin, required version: \"" + requiredVersion + '\"'
				+ " is not compatible with current jadx version: " + jadxVersion);
		this.requiredVersion = requiredVersion;
		this.jadxVersion = jadxVersion;
	}

	public String getRequiredVersion() {
		return requiredVersion;
	}

	public String getJadxVersion() {
		return jadxVersion;
	}
}
