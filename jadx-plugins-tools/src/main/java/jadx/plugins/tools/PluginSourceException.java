package jadx.plugins.tools;

import java.net.URL;
import java.nio.file.Path;

import jadx.core.utils.exceptions.JadxRuntimeException;

/**
 * Plugin class is loaded from a file which is not a part of the plugin
 */
public class PluginSourceException extends JadxRuntimeException {
	private static final long serialVersionUID = 2946104872263351907L;

	public PluginSourceException(Class<?> pluginClass, Path pluginPath, URL source) {
		super("Plugin class '" + pluginClass.getName() + "' is not in plugin file: " + pluginPath
				+ ", it comes from another file: " + source);
	}
}
