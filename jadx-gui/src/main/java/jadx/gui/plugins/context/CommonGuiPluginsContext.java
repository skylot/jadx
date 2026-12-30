package jadx.gui.plugins.context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import javax.swing.Action;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.gui.code.IContentStatePersist;
import jadx.api.gui.dock.DockableOptions;
import jadx.api.gui.dock.JadxDockable;
import jadx.core.plugins.PluginRuntime;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.action.ActionModel;
import jadx.gui.ui.codearea.CodeArea;
import jadx.gui.ui.codearea.JNodePopupBuilder;
import jadx.gui.ui.dock.PluginDock;
import jadx.gui.utils.UiUtils;
import jadx.gui.utils.shortcut.ShortcutsController;
import jadx.gui.utils.ui.ActionHandler;

public class CommonGuiPluginsContext {
	private static final Logger LOG = LoggerFactory.getLogger(CommonGuiPluginsContext.class);

	private final MainWindow mainWindow;

	// each plugin has own registry to allow unload
	private final Map<PluginRuntime, GuiPluginContext> globalPlugins = new ConcurrentSkipListMap<>();
	private final Map<PluginRuntime, GuiPluginContext> projectPlugins = new ConcurrentSkipListMap<>();

	// key bindings added to main window, changed only in UI thread
	private final Map<KeyStroke, KeyBindingEntry> appliedKeyBindings = new ConcurrentHashMap<>();

	public CommonGuiPluginsContext(MainWindow mainWindow) {
		this.mainWindow = mainWindow;
	}

	public GuiPluginContext buildForPlugin(PluginRuntime pluginRuntime, boolean isGlobalPlugin) {
		GuiPluginContext guiPluginContext = new GuiPluginContext(this, new GuiPluginsRegistry(), pluginRuntime);
		if (isGlobalPlugin) {
			globalPlugins.put(pluginRuntime, guiPluginContext);
		} else {
			projectPlugins.put(pluginRuntime, guiPluginContext);
		}
		return guiPluginContext;
	}

	public void copyGlobalPluginData(PluginRuntime globalContext, PluginRuntime projectContext) {
		GuiPluginContext globalGuiContext = globalPlugins.get(globalContext);
		GuiPluginContext projectGuiContext = projectPlugins.get(projectContext);
		if (globalGuiContext != null && projectGuiContext != null) {
			projectGuiContext.setCustomSettings(globalGuiContext.getCustomSettingsGroup());
		}
	}

	public void resetProjectScope() {
		projectPlugins.values().forEach(context -> context.getRegistry().clear());
		projectPlugins.clear();
		updatePluginEntries();
	}

	public void removeGlobalPlugin(PluginRuntime pluginRuntime) {
		removePlugin(globalPlugins.remove(pluginRuntime));
	}

	public void removeProjectPlugin(PluginRuntime pluginRuntime) {
		removePlugin(projectPlugins.remove(pluginRuntime));
	}

	private void removePlugin(@Nullable GuiPluginContext context) {
		if (context != null) {
			GuiPluginsRegistry registry = context.getRegistry();
			List<CodePopupAction> popupActions = List.copyOf(registry.getCodePopupActions());
			registry.clear();
			if (!popupActions.isEmpty()) {
				UiUtils.uiRunAndWait(() -> popupActions.forEach(CodePopupAction::removeFromPopups));
			}
		}
		updatePluginEntries();
	}

	/**
	 * Input nodes are created only on project load
	 */
	public boolean hasTreeInputs(PluginRuntime pluginRuntime) {
		return Stream.of(globalPlugins, projectPlugins)
				.map(plugins -> plugins.get(pluginRuntime))
				.anyMatch(context -> context != null && !context.getRegistry().getTreeInputCategories().isEmpty());
	}

	JadxDockable addDockable(GuiPluginsRegistry registry, String pluginId, DockableOptions options, Supplier<JComponent> content) {
		KeyStroke keyStroke = null;
		String keyBinding = options.getKeyBinding();
		if (keyBinding != null) {
			keyStroke = KeyStroke.getKeyStroke(keyBinding);
			if (keyStroke == null) {
				throw new IllegalArgumentException("Failed to parse key binding: " + keyBinding);
			}
		}
		PluginDock dock = mainWindow.getDocking().registerPlugin(pluginId + ':' + options.getId(), options, content);
		registry.getDockables().add(dock);
		if (keyStroke != null && !addKeyBinding(registry, new KeyBindingEntry(dock.getPersistentID(), keyStroke, () -> toggle(dock)))) {
			LOG.warn("Failed to register key binding '{}' for dockable '{}'", keyBinding, dock.getPersistentID());
		}
		updateDockablesMenu();
		return dock;
	}

	private static void toggle(PluginDock dock) {
		if (dock.isShown()) {
			dock.hide();
		} else {
			dock.show();
		}
	}

	private void updateDockablesMenu() {
		List<PluginDock> docks = new ArrayList<>();
		for (PluginDock dock : collect(GuiPluginsRegistry::getDockables)) {
			if (dock.getOptions().isMenuEntry()) {
				docks.add(dock);
			}
		}
		mainWindow.setPluginDockablesMenu(docks);
	}

	private void updatePluginEntries() {
		mainWindow.resetPluginsMenu();
		for (Action menuAction : collect(GuiPluginsRegistry::getMenuActions)) {
			mainWindow.addToPluginsMenu(menuAction);
		}
		updateDockablesMenu();
		List<KeyBindingEntry> keyBindings = collect(GuiPluginsRegistry::getKeyBindings);
		UiUtils.uiRun(() -> {
			JComponent mainPanel = getMainPanel();
			for (KeyBindingEntry keyBinding : appliedKeyBindings.values()) {
				getInputMap().remove(keyBinding.getKeyStroke());
				mainPanel.getActionMap().remove(keyBinding.getId());
			}
			appliedKeyBindings.clear();
			keyBindings.forEach(this::applyKeyBinding);
		});
	}

	boolean addKeyBinding(GuiPluginsRegistry registry, KeyBindingEntry keyBinding) {
		KeyStroke keyStroke = keyBinding.getKeyStroke();
		for (KeyBindingEntry registered : collect(GuiPluginsRegistry::getKeyBindings)) {
			if (registered.getKeyStroke().equals(keyStroke)) {
				return false;
			}
		}
		if (getInputMap().get(keyStroke) != null && !appliedKeyBindings.containsKey(keyStroke)) {
			// used by jadx-gui
			return false;
		}
		if (isJadxShortcut(keyStroke)) {
			return false;
		}
		registry.getKeyBindings().add(keyBinding);
		UiUtils.uiRun(() -> applyKeyBinding(keyBinding));
		return true;
	}

	private boolean isJadxShortcut(KeyStroke keyStroke) {
		ShortcutsController shortcutsController = mainWindow.getShortcutsController();
		for (ActionModel actionModel : ActionModel.values()) {
			if (keyStroke.equals(shortcutsController.getKeyStroke(actionModel))) {
				return true;
			}
		}
		return false;
	}

	private void applyKeyBinding(KeyBindingEntry keyBinding) {
		getInputMap().put(keyBinding.getKeyStroke(), keyBinding.getId());
		getMainPanel().getActionMap().put(keyBinding.getId(), new ActionHandler(keyBinding.getAction()));
		appliedKeyBindings.put(keyBinding.getKeyStroke(), keyBinding);
	}

	private JComponent getMainPanel() {
		return (JComponent) mainWindow.getContentPane();
	}

	private InputMap getInputMap() {
		return getMainPanel().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
	}

	public MainWindow getMainWindow() {
		return mainWindow;
	}

	public List<CodePopupAction> getCodePopupActionList() {
		return collect(GuiPluginsRegistry::getCodePopupActions);
	}

	public List<TreePopupMenuEntry> getTreePopupMenuEntries() {
		return collect(GuiPluginsRegistry::getTreePopupMenuEntries);
	}

	public List<ITreeInputCategory> getTreeInputCategories() {
		return collect(GuiPluginsRegistry::getTreeInputCategories);
	}

	public List<IContentStatePersist> getTabStatePersistAdapters() {
		return collect(GuiPluginsRegistry::getTabStatePersistAdapters);
	}

	private <T> List<T> collect(Function<GuiPluginsRegistry, List<T>> getter) {
		List<T> list = new ArrayList<>();
		for (GuiPluginContext globalPlugin : globalPlugins.values()) {
			list.addAll(getter.apply(globalPlugin.getRegistry()));
		}
		for (GuiPluginContext projectPlugin : projectPlugins.values()) {
			list.addAll(getter.apply(projectPlugin.getRegistry()));
		}
		return list;
	}

	void addMenuAction(GuiPluginsRegistry registry, String name, Runnable action) {
		ActionHandler item = new ActionHandler(ev -> {
			try {
				mainWindow.getBackgroundExecutor().execute(name, action);
			} catch (Exception e) {
				LOG.error("Error running action for menu item: {}", name, e);
			}
		});
		item.setNameAndDesc(name);
		registry.getMenuActions().add(item);
		mainWindow.addToPluginsMenu(item);
	}

	public void appendPopupMenus(CodeArea codeArea, JNodePopupBuilder popup) {
		List<CodePopupAction> codePopupActionList = getCodePopupActionList();
		if (codePopupActionList.isEmpty()) {
			return;
		}
		popup.addSeparator();
		for (CodePopupAction codePopupAction : codePopupActionList) {
			codePopupAction.addTo(codeArea, popup);
		}
	}

	boolean isGlobalPlugin(GuiPluginContext guiPluginContext) {
		return globalPlugins.containsValue(guiPluginContext);
	}
}
