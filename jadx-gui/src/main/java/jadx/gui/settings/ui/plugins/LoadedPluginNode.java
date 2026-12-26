package jadx.gui.settings.ui.plugins;

import org.jetbrains.annotations.Nullable;

import jadx.api.plugins.JadxPluginInfo;
import jadx.core.plugins.PluginRuntime;

public class LoadedPluginNode extends BasePluginListNode {
	private final JadxPluginInfo pluginInfo;
	private final boolean disabled;

	public LoadedPluginNode(PluginRuntime plugin) {
		this(plugin.getPluginInfo(), false);
	}

	public LoadedPluginNode(PluginRuntime plugin, boolean disabled) {
		this(plugin.getPluginInfo(), disabled);
	}

	public LoadedPluginNode(JadxPluginInfo pluginInfo, boolean disabled) {
		this.pluginInfo = pluginInfo;
		this.disabled = disabled;
	}

	@Override
	public boolean isDisabled() {
		return disabled;
	}

	@Override
	public @Nullable String getTitle() {
		return pluginInfo.getName();
	}

	@Override
	public boolean hasDetails() {
		return true;
	}

	@Override
	public String getPluginId() {
		return pluginInfo.getPluginId();
	}

	@Override
	public String getDescription() {
		return pluginInfo.getDescription();
	}

	@Override
	public String getHomepage() {
		return pluginInfo.getHomepage();
	}

	@Override
	public String toString() {
		return pluginInfo.getName();
	}
}
