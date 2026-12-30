package jadx.gui.plugins;

import java.util.Collections;
import java.util.List;

import javax.swing.JOptionPane;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.JadxDecompiler;
import jadx.api.plugins.events.types.ReloadProject;
import jadx.gui.ui.MainWindow;
import jadx.gui.utils.NLS;
import jadx.gui.utils.UiUtils;

/**
 * Apply plugin changes without a project reload if possible, otherwise ask when to reload
 */
public class PluginChanges {
	private static final Logger LOG = LoggerFactory.getLogger(PluginChanges.class);

	private final MainWindow mainWindow;
	private final GuiPluginsManager pluginsManager;

	public PluginChanges(MainWindow mainWindow) {
		this.mainWindow = mainWindow;
		this.pluginsManager = mainWindow.getGuiPluginsManager();
	}

	/**
	 * Plugin was uninstalled or disabled, call from background thread
	 */
	public void removed(String pluginId) {
		if (mainWindow.isLoaded() && unloadFromProject(pluginId)) {
			LOG.info("Plugin removed without project reload: {}", pluginId);
			mainWindow.refreshSettings();
			return;
		}
		pluginsManager.scheduleGlobalUnload(pluginId);
		applyWithReload(Collections.singletonList(pluginId));
	}

	/**
	 * Plugins were installed, updated or enabled
	 */
	public void added(List<String> pluginIds) {
		for (String pluginId : pluginIds) {
			pluginsManager.scheduleGlobalUnload(pluginId);
			pluginsManager.scheduleGlobalLoad(pluginId);
		}
		applyWithReload(pluginIds);
	}

	private boolean unloadFromProject(String pluginId) {
		// same lock as in project reload
		synchronized (ReloadProject.EVENT) {
			try {
				JadxDecompiler decompiler = mainWindow.getWrapper().getCurrentDecompiler().orElse(null);
				return decompiler != null && pluginsManager.unloadFromProject(decompiler, pluginId);
			} catch (Exception e) {
				LOG.error("Failed to remove plugin from opened project: {}", pluginId, e);
				return false;
			}
		}
	}

	private void applyWithReload(List<String> pluginIds) {
		if (!mainWindow.isLoaded()) {
			// nothing to lose
			mainWindow.reopen();
			return;
		}
		pluginsManager.addPendingPlugins(pluginIds);
		UiUtils.uiRun(this::askForReload);
	}

	private void askForReload() {
		String[] options = { NLS.str("plugin_reload.now"), NLS.str("plugin_reload.later") };
		int answer = JOptionPane.showOptionDialog(mainWindow.getActiveDialogParent(),
				NLS.str("plugin_reload.message"),
				NLS.str("plugin_reload.title"),
				JOptionPane.DEFAULT_OPTION,
				JOptionPane.QUESTION_MESSAGE,
				null, options, options[1]);
		if (answer == 0) {
			mainWindow.reopen();
		} else {
			mainWindow.refreshSettings();
		}
	}
}
