package jadx.plugins.tools;

import jadx.plugins.tools.data.JadxPluginMetadata;

/**
 * Asked before a missing dependency plugin is downloaded and loaded
 */
@FunctionalInterface
public interface IDependencyConfirm {

	IDependencyConfirm ALWAYS = (plugin, dependency, location) -> true;

	/**
	 * @param plugin     plugin which requires the dependency
	 * @param dependency dependency plugin id or location id
	 * @param location   location id to install the dependency from
	 * @return false to cancel install
	 */
	boolean confirm(JadxPluginMetadata plugin, String dependency, String location);
}
