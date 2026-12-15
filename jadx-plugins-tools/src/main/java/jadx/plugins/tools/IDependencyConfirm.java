package jadx.plugins.tools;

import jadx.plugins.tools.data.JadxPluginMetadata;

/**
 * Asked before a missing dependency plugin is downloaded and loaded
 */
@FunctionalInterface
public interface IDependencyConfirm {

	IDependencyConfirm ALWAYS = (plugin, dependency, location) -> true;

	boolean confirm(JadxPluginMetadata plugin, String dependency, String location);
}
