package jadx.plugins.tools;

import jadx.core.utils.exceptions.JadxRuntimeException;

public class PluginInstallCanceledException extends JadxRuntimeException {
	private static final long serialVersionUID = -2350874591822470951L;

	public PluginInstallCanceledException(String message) {
		super(message);
	}
}
