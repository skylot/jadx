package jadx.gui.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.DisplayMode;
import java.awt.Font;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.AffineTransform;
import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.TreeNode;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

import org.exbin.bined.swing.section.SectCodeArea;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.extras.FlatInspector;
import com.formdev.flatlaf.extras.FlatUIDefaultsInspector;
import com.formdev.flatlaf.util.UIScale;

import ch.qos.logback.classic.Level;
import hu.akarnokd.rxjava3.swing.SwingSchedulers;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

import jadx.api.JadxArgs;
import jadx.api.JavaClass;
import jadx.api.JavaNode;
import jadx.api.ResourceFile;
import jadx.api.gui.IMainWindow;
import jadx.api.gui.UnsavedChangesPolicy;
import jadx.api.plugins.events.JadxEvents;
import jadx.api.plugins.events.types.ReloadProject;
import jadx.api.plugins.events.types.ReloadSettingsWindow;
import jadx.api.plugins.utils.CommonFileUtils;
import jadx.commons.app.JadxSystemInfo;
import jadx.core.Jadx;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.FieldNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.utils.ListUtils;
import jadx.core.utils.StringUtils;
import jadx.core.utils.android.AndroidManifestParser;
import jadx.core.utils.android.AppAttribute;
import jadx.core.utils.android.ApplicationParams;
import jadx.core.utils.exceptions.JadxRuntimeException;
import jadx.core.utils.files.FileUtils;
import jadx.gui.JadxWrapper;
import jadx.gui.cache.manager.CacheManager;
import jadx.gui.device.debugger.BreakpointManager;
import jadx.gui.events.services.RenameService;
import jadx.gui.events.types.JadxGuiEventsImpl;
import jadx.gui.jobs.BackgroundExecutor;
import jadx.gui.jobs.DecompileTask;
import jadx.gui.jobs.ExportTask;
import jadx.gui.jobs.IBackgroundTask;
import jadx.gui.jobs.TaskStatus;
import jadx.gui.jobs.TaskWithExtraOnFinish;
import jadx.gui.logs.LogCollector;
import jadx.gui.logs.LogOptions;
import jadx.gui.logs.LogPanel;
import jadx.gui.plugins.GuiPluginsManager;
import jadx.gui.plugins.apiscan.ApiScanNode;
import jadx.gui.plugins.context.TreePopupMenuEntry;
import jadx.gui.plugins.mappings.RenameMappingsGui;
import jadx.gui.plugins.quark.QuarkDialog;
import jadx.gui.report.ExceptionDialog;
import jadx.gui.report.JadxExceptionHandler;
import jadx.gui.settings.JadxProject;
import jadx.gui.settings.JadxSettings;
import jadx.gui.settings.data.SaveOptionEnum;
import jadx.gui.settings.ui.JadxSettingsWindow;
import jadx.gui.tree.TreeExpansionService;
import jadx.gui.treemodel.ApkSignatureNode;
import jadx.gui.treemodel.JClass;
import jadx.gui.treemodel.JLoadableNode;
import jadx.gui.treemodel.JNode;
import jadx.gui.treemodel.JPackage;
import jadx.gui.treemodel.JResource;
import jadx.gui.treemodel.JRoot;
import jadx.gui.ui.action.ActionModel;
import jadx.gui.ui.action.JadxGuiAction;
import jadx.gui.ui.codearea.AbstractCodeArea;
import jadx.gui.ui.codearea.AbstractCodeContentPanel;
import jadx.gui.ui.codearea.EditorViewState;
import jadx.gui.ui.codearea.theme.EditorThemeManager;
import jadx.gui.ui.dialog.ADBDialog;
import jadx.gui.ui.dialog.AboutDialog;
import jadx.gui.ui.dialog.CharsetDialog;
import jadx.gui.ui.dialog.GotoAddressDialog;
import jadx.gui.ui.dialog.PluginUpdatesDialog;
import jadx.gui.ui.dialog.SearchDialog;
import jadx.gui.ui.dialog.UpdateReleaseDialog;
import jadx.gui.ui.dock.DockingManager;
import jadx.gui.ui.dock.DockingManager.Panel;
import jadx.gui.ui.dock.PluginDock;
import jadx.gui.ui.export.ExportProjectDialog;
import jadx.gui.ui.filedialog.FileDialogWrapper;
import jadx.gui.ui.filedialog.FileOpenMode;
import jadx.gui.ui.hexviewer.HexInspectorPanel;
import jadx.gui.ui.hexviewer.HexPreviewPanel;
import jadx.gui.ui.menu.HiddenMenuItem;
import jadx.gui.ui.menu.JadxMenu;
import jadx.gui.ui.menu.JadxMenuBar;
import jadx.gui.ui.panel.ContentPanel;
import jadx.gui.ui.panel.IssuesPanel;
import jadx.gui.ui.panel.JDebuggerPanel;
import jadx.gui.ui.panel.ProgressPanel;
import jadx.gui.ui.popupmenu.RecentProjectsMenuListener;
import jadx.gui.ui.startpage.StartPageNode;
import jadx.gui.ui.tab.EditorSyncManager;
import jadx.gui.ui.tab.NavigationController;
import jadx.gui.ui.tab.PluginEventsTabStates;
import jadx.gui.ui.tab.QuickTabsTree;
import jadx.gui.ui.tab.TabbedPane;
import jadx.gui.ui.tab.TabsController;
import jadx.gui.ui.treenodes.SummaryNode;
import jadx.gui.ui.treenodes.UndisplayedStringsNode;
import jadx.gui.update.IUpdateResultCallback;
import jadx.gui.update.JadxMsiUpdater;
import jadx.gui.update.JadxUpdate;
import jadx.gui.update.Release;
import jadx.gui.utils.CacheObject;
import jadx.gui.utils.DesktopEntryUtils;
import jadx.gui.utils.FontUtils;
import jadx.gui.utils.ILoadListener;
import jadx.gui.utils.Icons;
import jadx.gui.utils.LafManager;
import jadx.gui.utils.Link;
import jadx.gui.utils.NLS;
import jadx.gui.utils.TextStandardActions;
import jadx.gui.utils.UiUtils;
import jadx.gui.utils.dbg.UIWatchDog;
import jadx.gui.utils.fileswatcher.LiveReloadWorker;
import jadx.gui.utils.rx.RxUtils;
import jadx.gui.utils.shortcut.ShortcutsController;
import jadx.gui.utils.ui.ActionHandler;
import jadx.gui.utils.ui.FileOpenerHelper;
import jadx.gui.utils.ui.NodeLabel;
import jadx.plugins.tools.JadxPluginsTools;
import jadx.plugins.tools.data.JadxPluginUpdate;

public class MainWindow extends JFrame implements IMainWindow {
	private static final Logger LOG = LoggerFactory.getLogger(MainWindow.class);

	private static final String DEFAULT_TITLE = "jadx-gui";

	private static final double BORDER_RATIO = 0.15;
	private static final double WINDOW_RATIO = 1 - BORDER_RATIO * 2;

	private final transient JadxWrapper wrapper;
	private final transient JadxSettings settings;
	private final transient CacheObject cacheObject;
	private final transient CacheManager cacheManager;
	private final transient BackgroundExecutor backgroundExecutor;
	private final transient JadxGuiEventsImpl events = new JadxGuiEventsImpl();
	private final transient TreeExpansionService treeExpansionService;

	private final TabsController tabsController;
	private final NavigationController navController;
	private final EditorSyncManager editorSyncManager;
	private final EditorThemeManager editorThemeManager;

	private transient @NotNull JadxProject project;

	private transient JadxGuiAction newProjectAction;
	private transient JadxGuiAction saveProjectAction;

	private transient JPanel mainPanel;
	private transient DockingManager docking;

	private JTree tree;
	private FilterableTreeModel treeModel;
	private JRoot treeRoot;
	private TabbedPane tabbedPane;
	private HeapUsageBar heapUsageBar;
	private transient boolean treeReloading;

	private boolean isFlattenPackage;
	private JToggleButton flatPkgButton;
	private JCheckBoxMenuItem flatPkgMenuItem;

	private JToggleButton deobfToggleBtn;
	private JCheckBoxMenuItem deobfMenuItem;

	private JCheckBoxMenuItem liveReloadMenuItem;
	private final LiveReloadWorker liveReloadWorker;

	private transient Link updateLink;
	private transient JButton updateDetailsBtn;
	private transient Release availableRelease;
	private transient JButton pluginUpdatesBtn;
	private transient List<JadxPluginUpdate> availablePluginUpdates = Collections.emptyList();
	private transient ProgressPanel progressPane;

	private transient IssuesPanel issuesPanel;
	private transient @Nullable LogPanel logPanel;
	private transient @Nullable JDebuggerPanel debuggerPanel;
	private transient @Nullable QuickTabsTree quickTabsTree;
	private transient ActionHandler quickTabsAction;

	private final List<ILoadListener> loadListeners = new ArrayList<>();
	private final List<Consumer<JRoot>> treeUpdateListener = new ArrayList<>();
	private volatile boolean loaded;
	private boolean settingsOpen = false;
	private boolean showUndisplayedCharsDialog;

	private final ShortcutsController shortcutsController;
	private JadxMenuBar menuBar;
	private JMenu pluginsMenu;
	private JMenu viewMenu;
	private final List<JComponent> pluginDockableMenuItems = new ArrayList<>();
	public JMenu hexViewerMenu;

	private final transient RenameMappingsGui renameMappings;
	private final transient GuiPluginsManager guiPluginsManager;
	private JTextField treeFilterField;
	private Disposable treeFilterDisposable;
	private Disposable treeScrollDisposable;

	public MainWindow(JadxSettings settings) {
		this.settings = settings;
		this.project = new JadxProject(this);
		this.wrapper = new JadxWrapper(this);
		this.guiPluginsManager = new GuiPluginsManager(this);
		this.cacheObject = new CacheObject(wrapper);
		this.liveReloadWorker = new LiveReloadWorker(this);
		this.renameMappings = new RenameMappingsGui(this);
		this.cacheManager = new CacheManager(settings);
		this.shortcutsController = new ShortcutsController(settings);
		this.tabsController = new TabsController(this);
		this.tabsController.addListener(new PluginEventsTabStates(events()));
		this.navController = new NavigationController(this);
		this.editorThemeManager = new EditorThemeManager(settings);

		JadxEventQueue.register();
		JadxExceptionHandler.register(this);
		resetCache();
		initUI();
		this.editorSyncManager = new EditorSyncManager(this, tabbedPane);
		this.backgroundExecutor = new BackgroundExecutor(settings, progressPane);
		this.treeExpansionService = new TreeExpansionService(this, tree);
		initMenuAndToolbar();
		UiUtils.setWindowIcons(this);
		this.shortcutsController.registerMouseEventListener(this);
		loadSettings();
		initEvents();

		update();
		checkForUpdate();
		checkForPluginUpdates();
	}

	public void init() {
		pack();
		setLocationAndPosition();
		heapUsageBar.setVisible(settings.isShowHeapUsageBar());
		setVisible(true);
		if (settings.isDockQuickTabs()) {
			initQuickTabs();
			docking.restoreLayout(Panel.QUICK_TABS);
		} else {
			docking.restoreLayout();
		}
		UiUtils.bgRun(guiPluginsManager::load);
		processCommandLineArgs();
	}

	private void processCommandLineArgs() {
		if (settings.getFiles().isEmpty()) {
			tabsController.selectTab(new StartPageNode());
		} else {
			open(FileUtils.fileNamesToPaths(settings.getFiles()), this::handleSelectClassOption);
		}
	}

	private void handleSelectClassOption() {
		if (settings.getCmdSelectClass() != null) {
			JavaNode javaNode = wrapper.searchJavaClassByFullAlias(settings.getCmdSelectClass());
			if (javaNode == null) {
				javaNode = wrapper.searchJavaClassByOrigClassName(settings.getCmdSelectClass());
			}
			if (javaNode == null) {
				JOptionPane.showMessageDialog(this,
						NLS.str("msg.cmd_select_class_error", settings.getCmdSelectClass()),
						NLS.str("error_dialog.title"), JOptionPane.ERROR_MESSAGE);
				return;
			}
			tabsController.codeJump(cacheObject.getNodeCache().makeFrom(javaNode));
		}
	}

	private void checkForUpdate() {
		if (!settings.getJadxUpdateInterval().isCheckDue(settings.getLastUpdateCheckTime(), System.currentTimeMillis())) {
			return;
		}
		new JadxUpdate().check(settings.getJadxUpdateChannel(), new IUpdateResultCallback() {
			@Override
			public void onUpdate(Release release) {
				recordUpdateCheckTime();
				SwingUtilities.invokeLater(() -> showUpdateAvailableLink(release));
			}

			@Override
			public void onNoUpdate() {
				recordUpdateCheckTime();
			}

			@Override
			public void onError(Exception e) {
				// Keep previous check timestamp so transient network errors can retry next launch
			}
		});
	}

	private void checkForUpdateManually() {
		if (Jadx.isDevVersion()) {
			JOptionPane.showMessageDialog(
					this,
					NLS.str("msg.update_dev_version"),
					NLS.str("menu.check_for_updates"),
					JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		new JadxUpdate().check(settings.getJadxUpdateChannel(), new IUpdateResultCallback() {
			@Override
			public void onUpdate(Release release) {
				recordUpdateCheckTime();
				SwingUtilities.invokeLater(() -> {
					showUpdateAvailableLink(release);
					JOptionPane.showMessageDialog(
							MainWindow.this,
							NLS.str("menu.update_label", release.getName()),
							NLS.str("menu.check_for_updates"),
							JOptionPane.INFORMATION_MESSAGE);
				});
			}

			@Override
			public void onNoUpdate() {
				recordUpdateCheckTime();
				SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
						MainWindow.this,
						NLS.str("msg.update_up_to_date", Jadx.getVersion()),
						NLS.str("menu.check_for_updates"),
						JOptionPane.INFORMATION_MESSAGE));
			}

			@Override
			public void onError(Exception e) {
				SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
						MainWindow.this,
						NLS.str("msg.update_check_failed"),
						NLS.str("menu.check_for_updates"),
						JOptionPane.WARNING_MESSAGE));
			}
		});
	}

	private void recordUpdateCheckTime() {
		settings.setLastUpdateCheckTime(System.currentTimeMillis());
		settings.syncVolatile();
	}

	private void showUpdateAvailableLink(Release release) {
		switch (settings.getJadxUpdateChannel()) {
			case STABLE:
				availableRelease = release;
				if (JadxMsiUpdater.isAutoUpdateSupported() && release.findWindowsMsiAsset() != null) {
					updateDetailsBtn.setText(NLS.str("menu.update_label", release.getName()));
					updateDetailsBtn.setVisible(true);
					updateLink.setVisible(false);
					return;
				}
				updateLink.setUrl(JadxUpdate.JADX_RELEASES_URL);
				break;
			case UNSTABLE:
				updateLink.setUrl(JadxUpdate.JADX_ARTIFACTS_URL);
				break;
		}
		updateDetailsBtn.setVisible(false);
		updateLink.setText(NLS.str("menu.update_label", release.getName()));
		updateLink.setVisible(true);
	}

	private void checkForPluginUpdates() {
		if (!settings.getPluginUpdateInterval().isCheckDue(settings.getLastPluginUpdateCheckTime(), System.currentTimeMillis())) {
			return;
		}
		runPluginUpdateCheck(false);
	}

	public void checkForPluginUpdatesManually() {
		runPluginUpdateCheck(true);
	}

	private void runPluginUpdateCheck(boolean manual) {
		getBackgroundExecutor().execute(NLS.str("menu.check_plugin_updates"), () -> {
			try {
				JadxPluginsTools tools = JadxPluginsTools.getInstance();
				List<JadxPluginUpdate> updates = tools.getInstalled().isEmpty()
						? Collections.emptyList()
						: tools.checkUpdates();
				settings.setLastPluginUpdateCheckTime(System.currentTimeMillis());
				settings.syncVolatile();
				SwingUtilities.invokeLater(() -> {
					availablePluginUpdates = updates;
					if (!updates.isEmpty()) {
						pluginUpdatesBtn.setText(NLS.str("menu.plugin_updates_label", updates.size()));
						pluginUpdatesBtn.setVisible(true);
						if (manual) {
							openPluginUpdatesDialog();
						}
					} else {
						pluginUpdatesBtn.setVisible(false);
						if (manual) {
							JOptionPane.showMessageDialog(
									MainWindow.this,
									NLS.str("msg.plugin_updates_up_to_date"),
									NLS.str("menu.check_plugin_updates"),
									JOptionPane.INFORMATION_MESSAGE);
						}
					}
				});
			} catch (Exception e) {
				LOG.warn("Plugin update check failed", e);
				if (manual) {
					SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
							MainWindow.this,
							NLS.str("msg.update_check_failed"),
							NLS.str("menu.check_plugin_updates"),
							JOptionPane.WARNING_MESSAGE));
				}
			}
		});
	}

	private void openPluginUpdatesDialog() {
		if (availablePluginUpdates.isEmpty()) {
			return;
		}
		PluginUpdatesDialog dialog = new PluginUpdatesDialog(this, availablePluginUpdates, () -> {
			availablePluginUpdates = Collections.emptyList();
			pluginUpdatesBtn.setVisible(false);
		});
		dialog.setVisible(true);
	}

	public void openFileDialog() {
		showOpenDialog(FileOpenMode.OPEN);
	}

	public void openProjectDialog() {
		showOpenDialog(FileOpenMode.OPEN_PROJECT);
	}

	private void showOpenDialog(FileOpenMode mode) {
		saveAll();
		if (!ensureProjectIsSaved()) {
			return;
		}
		FileDialogWrapper fileDialog = new FileDialogWrapper(this, mode);
		List<Path> openPaths = fileDialog.show();
		if (!openPaths.isEmpty()) {
			settings.setLastOpenFilePath(fileDialog.getCurrentDir());
			open(openPaths);
		}
	}

	public void addFiles() {
		FileDialogWrapper fileDialog = new FileDialogWrapper(this, FileOpenMode.ADD);
		List<Path> addPaths = fileDialog.show();
		if (!addPaths.isEmpty()) {
			addFiles(addPaths);
		}
	}

	public void addFiles(List<Path> addPaths) {
		project.setFilePaths(ListUtils.distinctMergeSortedLists(addPaths, project.getFilePaths()));
		reopen();
	}

	private void newProject() {
		saveAll();
		if (!ensureProjectIsSaved()) {
			return;
		}
		UiUtils.bgRun(() -> {
			closeAll();
			updateProject(new JadxProject(this));
		});
	}

	private void saveProjectFromUi() {
		saveOpenTabs();
		if (!project.isSaveFileSelected()) {
			saveProjectAs();
		} else {
			project.save();
			update();
		}
	}

	private void saveProjectAs() {
		FileDialogWrapper fileDialog = new FileDialogWrapper(this, FileOpenMode.SAVE_PROJECT);
		if (project.getFilePaths().size() == 1) {
			// If there is only one file loaded we suggest saving the jadx project file next to the loaded file
			Path projectPath = getProjectPathForFile(this.project.getFilePaths().get(0));
			fileDialog.setSelectedFile(projectPath);
		}
		List<Path> saveFiles = fileDialog.show();
		if (saveFiles.isEmpty()) {
			return;
		}
		settings.setLastSaveProjectPath(fileDialog.getCurrentDir());
		Path savePath = normalizeProjectPath(saveFiles.get(0));
		if (Files.exists(savePath)) {
			int res = JOptionPane.showConfirmDialog(
					this,
					NLS.str("confirm.save_as_message", savePath.getFileName()),
					NLS.str("confirm.save_as_title"),
					JOptionPane.YES_NO_OPTION);
			if (res == JOptionPane.NO_OPTION) {
				return;
			}
		}
		project.saveAs(savePath);
		settings.addRecentProject(savePath);
		update();
	}

	static Path normalizeProjectPath(Path savePath) {
		Path fileName = savePath.getFileName();
		if (fileName == null) {
			throw new IllegalArgumentException("Project path must include a file name: " + savePath);
		}
		if (!fileName.toString().toLowerCase(Locale.ROOT).endsWith(JadxProject.PROJECT_EXTENSION)) {
			return savePath.resolveSibling(fileName + "." + JadxProject.PROJECT_EXTENSION);
		}
		return savePath;
	}

	@Override
	public CompletableFuture<Void> openProject(List<Path> paths, UnsavedChangesPolicy unsavedChanges) {
		if (paths == null || paths.isEmpty()) {
			return CompletableFuture.failedFuture(new IllegalArgumentException("Project paths must not be null or empty"));
		}
		if (unsavedChanges == null) {
			return CompletableFuture.failedFuture(new IllegalArgumentException("UnsavedChangesPolicy must not be null"));
		}
		List<Path> pathsCopy = new ArrayList<>(paths);
		CompletableFuture<Void> future = new CompletableFuture<>();
		UiUtils.bgRun(() -> {
			try {
				UiUtils.uiRunAndWait(() -> {
					saveAll();
					applyUnsavedChangesPolicy(unsavedChanges);
				});
				closeAll();
				if (pathsCopy.size() == 1
						&& openSingleFile(pathsCopy.get(0), () -> future.complete(null), future::completeExceptionally)) {
					return;
				}
				project = new JadxProject(this);
				project.setFilePaths(pathsCopy);
				showUndisplayedCharsDialog = false;
				loadFiles(() -> future.complete(null), future::completeExceptionally);
			} catch (Throwable t) {
				future.completeExceptionally(t);
			}
		});
		return future;
	}

	@Override
	public CompletableFuture<Void> saveProject() {
		CompletableFuture<Void> future = new CompletableFuture<>();
		UiUtils.uiRun(() -> {
			try {
				saveOpenTabs();
				if (!project.isSaveFileSelected()) {
					throw new IllegalStateException("No project file is selected; use saveProjectAs(Path)");
				}
				project.save();
				update();
				future.complete(null);
			} catch (Throwable t) {
				future.completeExceptionally(t);
			}
		});
		return future;
	}

	@Override
	public CompletableFuture<Void> saveProjectAs(Path path) {
		if (path == null) {
			return CompletableFuture.failedFuture(new IllegalArgumentException("Project path must not be null"));
		}
		Path savePath;
		try {
			savePath = normalizeProjectPath(path);
		} catch (Exception e) {
			return CompletableFuture.failedFuture(e);
		}
		CompletableFuture<Void> future = new CompletableFuture<>();
		UiUtils.uiRun(() -> {
			try {
				saveOpenTabs();
				project.saveAs(savePath);
				settings.addRecentProject(savePath);
				update();
				future.complete(null);
			} catch (Throwable t) {
				future.completeExceptionally(t);
			}
		});
		return future;
	}

	@Override
	public CompletableFuture<Void> closeProject(UnsavedChangesPolicy unsavedChanges) {
		if (unsavedChanges == null) {
			return CompletableFuture.failedFuture(new IllegalArgumentException("UnsavedChangesPolicy must not be null"));
		}
		CompletableFuture<Void> future = new CompletableFuture<>();
		UiUtils.bgRun(() -> {
			try {
				UiUtils.uiRunAndWait(() -> {
					saveAll();
					applyUnsavedChangesPolicy(unsavedChanges);
				});
				closeAll();
				UiUtils.uiRunAndWait(() -> updateProject(new JadxProject(this)));
				future.complete(null);
			} catch (Throwable t) {
				future.completeExceptionally(t);
			}
		});
		return future;
	}

	@Override
	public List<Path> getRecentProjects() {
		return Collections.unmodifiableList(new ArrayList<>(settings.getRecentProjects()));
	}

	private boolean hasUnsavedChanges() {
		return !project.isSaved() && !project.isInitial() && !project.getFilePaths().isEmpty();
	}

	private void applyUnsavedChangesPolicy(UnsavedChangesPolicy policy) {
		if (!hasUnsavedChanges()) {
			return;
		}
		switch (policy) {
			case FAIL:
				throw new IllegalStateException("Current project has unsaved changes");
			case SAVE:
				if (!project.isSaveFileSelected()) {
					throw new IllegalStateException("Cannot save unsaved changes: no project file is selected");
				}
				project.save();
				break;
			case DISCARD:
				break;
		}
	}

	public void removeInput(Path file) {
		int dialogResult = JOptionPane.showConfirmDialog(
				this,
				NLS.str("message.confirm_remove_script"),
				NLS.str("msg.warning_title"),
				JOptionPane.YES_NO_OPTION);
		if (dialogResult == JOptionPane.NO_OPTION) {
			return;
		}

		List<Path> inputs = project.getFilePaths();
		inputs.remove(file);
		refreshTree(inputs);
	}

	public void renameInput(Path file) {
		String newName = JOptionPane.showInputDialog(this, NLS.str("message.enter_new_name"), file.getFileName().toString());
		if (newName == null || newName.trim().isEmpty()) {
			return;
		}
		Path targetPath = file.resolveSibling(newName);

		boolean success = FileUtils.renameFile(file, targetPath);
		if (success) {
			List<Path> inputs = project.getFilePaths();
			inputs.remove(file);
			inputs.add(targetPath);

			refreshTree(inputs);
		} else {
			JOptionPane.showMessageDialog(this,
					NLS.str("message.could_not_rename"),
					NLS.str("message.errorTitle"),
					JOptionPane.ERROR_MESSAGE);
		}
	}

	private void refreshTree(List<Path> inputs) {
		project.setFilePaths(inputs);
		project.save();
		reopen();
	}

	public void open(Path path) {
		open(Collections.singletonList(path), UiUtils.EMPTY_RUNNABLE);
	}

	public void open(List<Path> paths) {
		open(paths, UiUtils.EMPTY_RUNNABLE);
	}

	private void open(List<Path> paths, Runnable onFinish) {
		saveAll();
		UiUtils.bgRun(() -> {
			closeAll();
			if (paths.size() == 1 && openSingleFile(paths.get(0), onFinish, null)) {
				return;
			}
			// start new project
			project = new JadxProject(this);
			project.setFilePaths(paths);
			showUndisplayedCharsDialog = false;
			loadFiles(onFinish);
		});
	}

	private boolean openSingleFile(Path singleFile, Runnable onFinish, @Nullable Consumer<Throwable> onError) {
		if (singleFile.getFileName() == null) {
			return false;
		}
		String fileExtension = CommonFileUtils.getFileExtension(singleFile.getFileName().toString());
		if (fileExtension != null && fileExtension.equalsIgnoreCase(JadxProject.PROJECT_EXTENSION)) {
			openProject(singleFile, onFinish, onError);
			return true;
		}
		// check if project file already saved with default name
		Path projectPath = getProjectPathForFile(singleFile);
		if (Files.exists(projectPath)) {
			openProject(projectPath, onFinish, onError);
			return true;
		}
		return false;
	}

	private static Path getProjectPathForFile(Path loadedFile) {
		String fileName = loadedFile.getFileName() + "." + JadxProject.PROJECT_EXTENSION;
		return loadedFile.resolveSibling(fileName);
	}

	public void reopen() {
		LOG.debug("starting reopen");
		UiUtils.bgRun(() -> {
			getBackgroundExecutor().waitForComplete();
			synchronized (ReloadProject.EVENT) {
				if (!loaded && project.getFilePaths().isEmpty()) {
					guiPluginsManager.runScheduledGlobalChanges();
					reopenComplete();
					return;
				}
				saveAll();
				closeAll();
				guiPluginsManager.runScheduledGlobalChanges();
				System.gc();
				loadFiles(this::reopenComplete);
			}
		});
	}

	private void reopenComplete() {
		UiUtils.uiRunAndWait(() -> {
			menuBar.reloadShortcuts();
			events().send(ReloadSettingsWindow.INSTANCE);
			LOG.debug("reopen complete");
		});
	}

	private void openProject(Path path, Runnable onFinish, @Nullable Consumer<Throwable> onError) {
		LOG.debug("Loading project: {}", path);
		project = JadxProject.load(this, path);
		settings.addRecentProject(path);
		loadFiles(onFinish, onError);
	}

	private void loadFiles(Runnable onFinish) {
		loadFiles(onFinish, null);
	}

	private void loadFiles(Runnable onFinish, @Nullable Consumer<Throwable> onError) {
		project.verifyFiles();
		if (project.getFilePaths().isEmpty()) {
			tabsController.selectTab(new StartPageNode());
			onFinish.run();
			return;
		}
		AtomicReference<Throwable> loadError = new AtomicReference<>();
		backgroundExecutor.execute(NLS.str("progress.load"),
				() -> {
					try {
						wrapper.open();
					} catch (Exception e) {
						LOG.error("Project load error", e);
						loadError.set(e);
						closeAll();
					}
				},
				status -> {
					Throwable error = loadError.get();
					if (error != null) {
						if (onError != null) {
							onError.accept(error);
						}
						return;
					}
					if (status == TaskStatus.CANCEL_BY_MEMORY) {
						showHeapUsageBar();
						if (onError != null) {
							onError.accept(new IllegalStateException(NLS.str("message.memoryLow")));
						} else {
							UiUtils.errorMessage(this, NLS.str("message.memoryLow"));
						}
						return;
					}
					if (status != TaskStatus.COMPLETE) {
						LOG.warn("Loading task incomplete, status: {}", status);
						if (onError != null) {
							onError.accept(new IllegalStateException("Loading task incomplete, status: " + status));
						}
						return;
					}
					checkLoadedStatus();
					onOpen(onFinish);
				});
	}

	private void saveAll() {
		saveOpenTabs();
		project.setTreeExpansions(treeExpansionService.save());
		BreakpointManager.saveAndExit();
	}

	private void closeAll() {
		UiUtils.notUiThreadGuard();
		cancelBackgroundJobs();
		UiUtils.uiRunAndWait(() -> {
			// before decompiler close, listeners may still need loaded data
			notifyLoadListeners(false);
			tabsController.forceCloseAllTabs();
			tabbedPane.reset();
			navController.reset();
			shortcutsController.reset();
			clearTree();
			UiUtils.resetClipboardOwner();
			update();
		});
		wrapper.close();
		LogCollector.getInstance().reset();
		resetCache();
	}

	private void checkLoadedStatus() {
		if (!wrapper.getClasses().isEmpty()) {
			return;
		}
		int errors = issuesPanel.getErrorsCount();
		if (errors > 0) {
			int result = JOptionPane.showConfirmDialog(this,
					NLS.str("message.load_errors", errors),
					NLS.str("message.errorTitle"),
					JOptionPane.OK_CANCEL_OPTION,
					JOptionPane.ERROR_MESSAGE);
			if (result == JOptionPane.OK_OPTION) {
				showLogViewer(LogOptions.allWithLevel(Level.ERROR));
			}
		} else {
			showLogViewer(LogOptions.allWithLevel(Level.WARN));
			UiUtils.showMessageBox(this, NLS.str("message.no_classes"));
		}
	}

	private void onOpen(Runnable onFinish) {
		initTree();
		updateLiveReload(project.isEnableLiveReload());
		BreakpointManager.init(project.getFilePaths().get(0).toAbsolutePath().getParent());
		List<EditorViewState> openTabs = project.getOpenTabs(this);
		backgroundExecutor.startLoading(
				() -> preLoadOpenTabs(openTabs),
				() -> {
					restoreOpenTabs(openTabs);
					update();
					notifyLoadListeners(true);
					onFinish.run();
					checkIfCodeHasNonPrintableChars();
					runInitialBackgroundJobs();
					prepareInitialView();
				});
		// queue tree state restore after loading task
		treeExpansionService.load(project.getTreeExpansions());
	}

	private void prepareInitialView() {
		UiUtils.uiThreadGuard();
		// open single class
		wrapper.getCurrentDecompiler().ifPresent(decompiler -> {
			List<JavaClass> classes = decompiler.getClasses();
			if (classes.size() == 1) {
				JClass singleCls = cacheObject.getNodeCache().makeFrom(classes.get(0));
				tabsController.codeJump(singleCls, true);
				selectNodeInTree(singleCls);
			}
		});
	}

	public void passesReloaded() {
		UiUtils.uiThreadGuard();
		tabbedPane.reloadInactiveTabs();
		reloadTreePreservingState();
	}

	private void initEvents() {
		events().global().addListener(JadxEvents.RELOAD_PROJECT, ev -> UiUtils.uiRun(this::reopen));
		RenameService.init(this);
	}

	public void updateLiveReload(boolean state) {
		if (liveReloadWorker.isStarted() == state) {
			return;
		}
		project.setEnableLiveReload(state);
		liveReloadMenuItem.setEnabled(false);
		backgroundExecutor.execute(
				(state ? "Starting" : "Stopping") + " live reload",
				() -> liveReloadWorker.updateState(state),
				s -> {
					liveReloadMenuItem.setState(state);
					liveReloadMenuItem.setEnabled(true);
				});
	}

	private void addTreeCustomNodes() {
		treeRoot.replaceCustomNode(ApkSignatureNode.getApkSignature(wrapper));
		treeRoot.replaceCustomNode(new SummaryNode(this));
		treeRoot.replaceCustomNode(ApiScanNode.build(this));
	}

	private boolean ensureProjectIsSaved() {
		if (project.isSaved() || project.isInitial()) {
			return true;
		}
		if (project.getFilePaths().isEmpty()) {
			// ignore blank project save
			return true;
		}
		// Check if we saved settings that indicate what to do
		if (settings.getSaveOption() == SaveOptionEnum.NEVER) {
			return true;
		}
		if (settings.getSaveOption() == SaveOptionEnum.ALWAYS) {
			saveProjectFromUi();
			return true;
		}

		JCheckBox remember = new JCheckBox(NLS.str("confirm.remember"));
		JLabel message = new JLabel(NLS.str("confirm.not_saved_message"));

		JPanel inner = new JPanel(new BorderLayout());
		inner.add(remember, BorderLayout.SOUTH);
		inner.add(message, BorderLayout.NORTH);

		int res = JOptionPane.showConfirmDialog(
				this,
				inner,
				NLS.str("confirm.not_saved_title"),
				JOptionPane.YES_NO_CANCEL_OPTION);
		switch (res) {
			case JOptionPane.YES_OPTION:
				if (remember.isSelected()) {
					settings.setSaveOption(SaveOptionEnum.ALWAYS);
					settings.sync();
				}
				saveProjectFromUi();
				return true;

			case JOptionPane.NO_OPTION:
				if (remember.isSelected()) {
					settings.setSaveOption(SaveOptionEnum.NEVER);
					settings.sync();
				}
				return true;

			case JOptionPane.CANCEL_OPTION:
				return false;
		}
		return true;
	}

	public void updateProject(@NotNull JadxProject jadxProject) {
		this.project = jadxProject;
		UiUtils.uiRun(this::update);
	}

	public void update() {
		UiUtils.uiThreadGuard();
		newProjectAction.setEnabled(!project.isInitial());
		saveProjectAction.setEnabled(loaded && !project.isSaved());
		deobfToggleBtn.setSelected(settings.isDeobfuscationOn());
		renameMappings.onUpdate(loaded);

		Path projectPath = project.getProjectPath();
		String pathString;
		if (projectPath == null) {
			pathString = "";
		} else {
			pathString = " [" + projectPath.toAbsolutePath().getParent() + ']';
		}
		setTitle((project.isSaved() ? "" : '*')
				+ project.getName() + pathString + " - " + DEFAULT_TITLE);
	}

	protected void resetCache() {
		cacheObject.reset();
	}

	synchronized void runInitialBackgroundJobs() {
		if (settings.isAutoStartJobs()) {
			new Timer().schedule(new TimerTask() {
				@Override
				public void run() {
					requestFullDecompilation();
				}
			}, 1000);
		}
	}

	public void requestFullDecompilation() {
		if (cacheObject.isFullDecompilationFinished()) {
			return;
		}
		backgroundExecutor.execute(new DecompileTask(this));
	}

	public void resetCodeCache() {
		backgroundExecutor.execute(
				NLS.str("preferences.cache.task.delete"),
				() -> {
					try {
						getWrapper().getCurrentDecompiler().ifPresent(jadx -> {
							try {
								jadx.getArgs().getCodeCache().close();
							} catch (Exception e) {
								LOG.error("Failed to close code cache", e);
							}
							try {
								jadx.getArgs().getUsageInfoCache().close();
							} catch (Exception e) {
								LOG.error("Failed to close usage cache", e);
							}
						});
						Path cacheDir = project.getCacheDir();
						project.resetCacheDir();
						FileUtils.deleteDirIfExists(cacheDir);
					} catch (Exception e) {
						LOG.error("Error during code cache reset", e);
					}
				},
				status -> events().send(ReloadProject.EVENT));
	}

	public void cancelBackgroundJobs() {
		backgroundExecutor.cancelAll();
	}

	public void exportProject() {
		ExportProjectDialog dialog = new ExportProjectDialog(this, props -> {
			JadxArgs args = wrapper.getArgs();
			if (props.isAsGradleMode()) {
				args.setExportGradleType(props.getExportGradleType());
				args.setSkipSources(false);
				args.setSkipResources(false);
			} else {
				args.setExportGradleType(null);
				args.setSkipSources(props.isSkipSources());
				args.setSkipResources(props.isSkipResources());
			}
			backgroundExecutor.execute(new ExportTask(this, wrapper, new File(props.getExportPath())));
		});
		dialog.setVisible(true);
	}

	public void initTree() {
		treeRoot = new JRoot(this);
		treeRoot.setFlatPackages(isFlattenPackage);
		treeModel.setRoot(treeRoot);
		treeFilterField.setText("");
		addTreeCustomNodes();
		treeRoot.update();
		reloadTree();
	}

	private void clearTree() {
		treeRoot = null;
		treeModel.setRoot(null);
		treeModel.reload();
	}

	public void reloadTree() {
		treeReloading = true;
		treeUpdateListener.forEach(listener -> listener.accept(treeRoot));
		treeModel.reload();
		treeReloading = false;
	}

	public void rebuildPackagesTree() {
		treeRoot.update();
	}

	/**
	 * Simple save and restore tree state after renaming.
	 * TODO: maybe need improve for find and update only changed node
	 */
	public void reloadTreePreservingState() {
		List<String> treePath = treeExpansionService.save();
		reloadTree();
		treeExpansionService.load(treePath);
	}

	private void toggleFlattenPackage() {
		setFlattenPackage(!isFlattenPackage);
	}

	private void setFlattenPackage(boolean value) {
		isFlattenPackage = value;
		settings.setFlattenPackage(isFlattenPackage);

		flatPkgButton.setSelected(isFlattenPackage);
		flatPkgMenuItem.setState(isFlattenPackage);

		Object root = treeModel.getRoot();
		if (root instanceof JRoot) {
			JRoot treeRoot = (JRoot) root;
			treeRoot.setFlatPackages(isFlattenPackage);
			reloadTree();
		}
	}

	private void toggleDeobfuscation() {
		boolean deobfOn = !settings.isDeobfuscationOn();
		settings.setDeobfuscationOn(deobfOn);
		settings.sync();

		deobfToggleBtn.setSelected(deobfOn);
		deobfMenuItem.setState(deobfOn);
		reopen();
	}

	private boolean nodeClickAction(@Nullable Object obj) {
		if (obj == null) {
			return false;
		}
		try {
			if (obj instanceof JResource) {
				JResource res = (JResource) obj;
				ResourceFile resFile = res.getResFile();
				if (resFile != null) {
					if (JResource.isOpenInExternalTool(resFile.getType())) {
						FileOpenerHelper.openFile(this, res);
						return true;
					}
					if (JResource.isSupportedForView(resFile.getType())) {
						tabsController.selectTab(res, true);
						return true;
					}
				}
			} else if (obj instanceof JNode) {
				JNode treeNode = (JNode) obj;
				if (treeNode.hasContent() || treeNode.getJParent() != null) {
					tabsController.codeJump(treeNode, true);
					return true;
				}
			}
		} catch (Exception e) {
			LOG.error("Content loading error", e);
		}
		return false;
	}

	private void treeRightClickAction(MouseEvent e) {
		JNode node = getJNodeUnderMouse(e);
		if (node == null) {
			return;
		}
		JPopupMenu menu = node.onTreePopupMenu(this);
		for (TreePopupMenuEntry entry : guiPluginsManager.getPluginsContext().getTreePopupMenuEntries()) {
			JMenuItem menuItem = entry.buildEntry(node);
			if (menuItem != null) {
				if (menu == null) {
					menu = new JPopupMenu();
				}
				menu.add(menuItem);
			}
		}
		if (menu != null) {
			menu.show(e.getComponent(), e.getX(), e.getY());
		}
	}

	@Nullable
	private JNode getJNodeUnderMouse(MouseEvent mouseEvent) {
		TreeNode treeNode = UiUtils.getTreeNodeUnderMouse(tree, mouseEvent);
		if (treeNode instanceof JNode) {
			return (JNode) treeNode;
		}

		return null;
	}

	// TODO: extract tree component into new class
	public void selectNodeInTree(JNode node) {
		if (node.getParent() == null && treeRoot != null) {
			// node not register in tree
			node = treeRoot.searchNode(node);
			if (node == null) {
				LOG.error("Class not found in tree");
				return;
			}
		}
		TreeNode[] pathNodes = treeModel.getPathToRoot(node);
		if (pathNodes == null) {
			return;
		}
		TreePath path = new TreePath(pathNodes);
		tree.setSelectionPath(path);
		tree.makeVisible(path);
		tree.scrollPathToVisible(path);
		tree.requestFocus();
	}

	public void textSearch() {
		ContentPanel panel = tabbedPane.getSelectedContentPanel();
		if (panel instanceof AbstractCodeContentPanel) {
			AbstractCodeArea codeArea = ((AbstractCodeContentPanel) panel).getCodeArea();
			if (codeArea != null) {
				String preferText = codeArea.getSelectedText();
				if (StringUtils.isEmpty(preferText)) {
					preferText = codeArea.getWordUnderCaret();
				}
				if (!StringUtils.isEmpty(preferText)) {
					SearchDialog.searchText(MainWindow.this, preferText);
					return;
				}
			}
		}
		SearchDialog.search(MainWindow.this, SearchDialog.SearchPreset.TEXT);
	}

	private void sendActionsToHexViewer(ActionModel action) {
		HexPreviewPanel hexPreviewPanel = getCurrentHexViewTab();
		if (hexPreviewPanel != null) {
			HexInspectorPanel inspector = hexPreviewPanel.getInspector();
			SectCodeArea hexEditor = hexPreviewPanel.getEditor();
			switch (action) {
				case HEX_VIEWER_SHOW_INSPECTOR:
					hexPreviewPanel.getInspector().setVisible(!inspector.isVisible());
					break;
				case HEX_VIEWER_CHANGE_ENCODING:
					String result = CharsetDialog.chooseCharset(this, hexEditor.getCharset().name());
					if (!StringUtils.isEmpty(result)) {
						hexEditor.setCharset(Charset.forName(result));
					}
					break;
				case HEX_VIEWER_GO_TO_ADDRESS:
					new GotoAddressDialog().showSetSelectionDialog(hexEditor);
					break;
				case HEX_VIEWER_FIND:
					hexPreviewPanel.showSearchBar();
					break;
			}
		}
	}

	public HexPreviewPanel getCurrentHexViewTab() {
		ContentPanel panel = tabbedPane.getSelectedContentPanel();
		if (panel instanceof AbstractCodeContentPanel) {
			Component childrenComponent = ((AbstractCodeContentPanel) panel).getChildrenComponent();
			if (childrenComponent instanceof HexPreviewPanel) {
				return (HexPreviewPanel) childrenComponent;
			}
		}
		return null;
	}

	public void updateHexViewMenuEnabled() {
		hexViewerMenu.setEnabled(getCurrentHexViewTab() != null);
	}

	public void goToMainActivity() {
		try {
			ApplicationParams results = getWrapper().getDecompiler().getApplicationParams(EnumSet.of(AppAttribute.MAIN_ACTIVITY));
			if (results == null) {
				JOptionPane.showMessageDialog(MainWindow.this,
						NLS.str("error_dialog.not_found", "AndroidManifest.xml"),
						NLS.str("error_dialog.title"),
						JOptionPane.ERROR_MESSAGE);
				return;
			}
			if (results.getMainActivity() == null) {
				throw new JadxRuntimeException("Failed to get main activity name from manifest");
			}
			JavaClass mainActivityClass = results.getMainActivityJavaClass(getWrapper().getDecompiler());
			if (mainActivityClass == null) {
				throw new JadxRuntimeException("Failed to find main activity class: " + results.getMainActivity());
			}
			tabsController.codeJump(getCacheObject().getNodeCache().makeFrom(mainActivityClass));
		} catch (Exception e) {
			LOG.error("Main activity not found", e);
			JOptionPane.showMessageDialog(MainWindow.this,
					NLS.str("error_dialog.not_found", "Main Activity"),
					NLS.str("error_dialog.title"),
					JOptionPane.ERROR_MESSAGE);
		}
	}

	public void goToApplication() {
		try {
			ApplicationParams results = getWrapper().getDecompiler().getApplicationParams(EnumSet.of(AppAttribute.APPLICATION));
			if (results == null) {
				JOptionPane.showMessageDialog(MainWindow.this,
						NLS.str("error_dialog.not_found", "AndroidManifest.xml"),
						NLS.str("error_dialog.title"),
						JOptionPane.ERROR_MESSAGE);
				return;
			}
			if (results.getApplication() == null) {
				throw new JadxRuntimeException("Failed to get application from manifest");
			}
			JavaClass applicationClass = results.getApplicationJavaClass(getWrapper().getDecompiler());
			if (applicationClass == null) {
				throw new JadxRuntimeException("Failed to find application class: " + results.getApplication());
			}
			tabsController.codeJump(getCacheObject().getNodeCache().makeFrom(applicationClass));
		} catch (Exception e) {
			LOG.error("Application not found", e);
			JOptionPane.showMessageDialog(MainWindow.this,
					NLS.str("error_dialog.not_found", "Application"),
					NLS.str("error_dialog.title"),
					JOptionPane.ERROR_MESSAGE);
		}
	}

	public void goToAndroidManifest() {
		ResourceFile androidManifest = AndroidManifestParser.getAndroidManifest(getWrapper().getResources());
		if (androidManifest == null) {
			JOptionPane.showMessageDialog(MainWindow.this,
					NLS.str("error_dialog.not_found", "AndroidManifest.xml"),
					NLS.str("error_dialog.title"),
					JOptionPane.ERROR_MESSAGE);
			return;
		}

		JResource res = new JResource(androidManifest, androidManifest.getDeobfName(), JResource.JResType.FILE);
		tabsController.codeJump(res);
	}

	private void initMenuAndToolbar() {
		JadxGuiAction openAction = new JadxGuiAction(ActionModel.OPEN, this::openFileDialog);
		JadxGuiAction openProject = new JadxGuiAction(ActionModel.OPEN_PROJECT, this::openProjectDialog);

		JadxGuiAction addFilesAction = new JadxGuiAction(ActionModel.ADD_FILES, () -> addFiles());
		newProjectAction = new JadxGuiAction(ActionModel.NEW_PROJECT, this::newProject);
		saveProjectAction = new JadxGuiAction(ActionModel.SAVE_PROJECT, this::saveProjectFromUi);
		JadxGuiAction saveProjectAsAction = new JadxGuiAction(ActionModel.SAVE_PROJECT_AS, () -> saveProjectAs());
		JadxGuiAction reloadAction = new JadxGuiAction(ActionModel.RELOAD, () -> UiUtils.uiRun(this::reopen));
		JadxGuiAction liveReloadAction = new JadxGuiAction(ActionModel.LIVE_RELOAD,
				() -> updateLiveReload(!project.isEnableLiveReload()));

		liveReloadMenuItem = new JCheckBoxMenuItem(liveReloadAction);
		liveReloadMenuItem.setState(project.isEnableLiveReload());

		JadxGuiAction exportAction = new JadxGuiAction(ActionModel.EXPORT, this::exportProject);

		JMenu recentProjects = new JadxMenu(NLS.str("menu.recent_projects"), shortcutsController);
		recentProjects.addMenuListener(new RecentProjectsMenuListener(this, recentProjects));

		hexViewerMenu = new JadxMenu(NLS.str("menu.hex_viewer"), shortcutsController);
		initHexViewMenu();

		JadxGuiAction prefsAction = new JadxGuiAction(ActionModel.PREFS, () -> openSettings());
		JadxGuiAction exitAction = new JadxGuiAction(ActionModel.EXIT, () -> closeWindow());

		isFlattenPackage = settings.isFlattenPackage();
		flatPkgMenuItem = new JCheckBoxMenuItem(NLS.str("menu.flatten"), Icons.FLAT_PKG);
		flatPkgMenuItem.setState(isFlattenPackage);

		JadxGuiAction enablePreviewTabAction = new JadxGuiAction(ActionModel.PREVIEW_TAB, () -> {
			settings.setEnablePreviewTab(!settings.isEnablePreviewTab());
		});
		enablePreviewTabAction.setSelected(settings.isEnablePreviewTab());

		JCheckBoxMenuItem heapUsageBarMenuItem = new JCheckBoxMenuItem(NLS.str("menu.heapUsageBar"));
		heapUsageBarMenuItem.setState(settings.isShowHeapUsageBar());
		heapUsageBarMenuItem.addActionListener(event -> {
			settings.setShowHeapUsageBar(!settings.isShowHeapUsageBar());
			heapUsageBar.setVisible(settings.isShowHeapUsageBar());
		});

		JCheckBoxMenuItem alwaysSelectOpened = new JCheckBoxMenuItem(NLS.str("menu.alwaysSelectOpened"));
		alwaysSelectOpened.setState(settings.isAlwaysSelectOpened());
		alwaysSelectOpened.addActionListener(event -> {
			settings.setAlwaysSelectOpened(!settings.isAlwaysSelectOpened());
			if (settings.isAlwaysSelectOpened()) {
				this.editorSyncManager.sync();
			}
		});

		quickTabsAction = new ActionHandler(ev -> {
			boolean visible = quickTabsTree == null;
			setQuickTabsVisibility(visible);
			settings.saveDockQuickTabs(visible);
		});
		quickTabsAction.setNameAndDesc(NLS.str("menu.dock_quick_tabs"));
		quickTabsAction.setIcon(Icons.QUICK_TABS);
		quickTabsAction.setSelected(settings.isDockQuickTabs());

		JadxGuiAction syncAction = new JadxGuiAction(ActionModel.SYNC, this.editorSyncManager::sync);
		JadxGuiAction textSearchAction = new JadxGuiAction(ActionModel.TEXT_SEARCH, this::textSearch);
		JadxGuiAction clsSearchAction = new JadxGuiAction(ActionModel.CLASS_SEARCH,
				() -> SearchDialog.search(MainWindow.this, SearchDialog.SearchPreset.CLASS));
		JadxGuiAction commentSearchAction = new JadxGuiAction(ActionModel.COMMENT_SEARCH,
				() -> SearchDialog.search(MainWindow.this, SearchDialog.SearchPreset.COMMENT));
		JadxGuiAction goToMainActivityAction = new JadxGuiAction(ActionModel.GO_TO_MAIN_ACTIVITY,
				this::goToMainActivity);
		JadxGuiAction goToApplicationAction = new JadxGuiAction(ActionModel.GO_TO_APPLICATION,
				this::goToApplication);
		JadxGuiAction goToAndroidManifestAction = new JadxGuiAction(ActionModel.GO_TO_ANDROID_MANIFEST, this::goToAndroidManifest);
		JadxGuiAction decompileAllAction = new JadxGuiAction(ActionModel.DECOMPILE_ALL, this::requestFullDecompilation);
		JadxGuiAction resetCacheAction = new JadxGuiAction(ActionModel.RESET_CACHE, this::resetCodeCache);
		JadxGuiAction deobfAction = new JadxGuiAction(ActionModel.DEOBF, this::toggleDeobfuscation);

		deobfToggleBtn = new JToggleButton(deobfAction);
		deobfToggleBtn.setSelected(settings.isDeobfuscationOn());
		deobfToggleBtn.setText("");

		deobfMenuItem = new JCheckBoxMenuItem(deobfAction);
		deobfMenuItem.setState(settings.isDeobfuscationOn());

		JadxGuiAction showLogAction = new JadxGuiAction(ActionModel.SHOW_LOG,
				() -> showLogViewer(LogOptions.current()));
		JadxGuiAction aboutAction = new JadxGuiAction(ActionModel.ABOUT, () -> new AboutDialog().setVisible(true));
		JadxGuiAction backAction = new JadxGuiAction(ActionModel.BACK, navController::navBack);
		JadxGuiAction backVariantAction = new JadxGuiAction(ActionModel.BACK_V, navController::navBack);
		JadxGuiAction forwardAction = new JadxGuiAction(ActionModel.FORWARD, navController::navForward);
		JadxGuiAction forwardVariantAction = new JadxGuiAction(ActionModel.FORWARD_V, navController::navForward);
		JadxGuiAction quarkAction = new JadxGuiAction(ActionModel.QUARK,
				() -> new QuarkDialog(MainWindow.this).setVisible(true));
		JadxGuiAction debuggerAction = new JadxGuiAction(ActionModel.OPEN_DEVICE,
				() -> new ADBDialog(MainWindow.this).setVisible(true));

		JMenu file = new JadxMenu(NLS.str("menu.file"), shortcutsController);
		file.setMnemonic(KeyEvent.VK_F);
		file.add(openAction);
		file.add(openProject);
		file.add(addFilesAction);
		file.addSeparator();
		file.add(newProjectAction);
		file.add(saveProjectAction);
		file.add(saveProjectAsAction);
		file.addSeparator();
		file.add(reloadAction);
		file.add(liveReloadMenuItem);
		renameMappings.addMenuActions(file);
		file.addSeparator();
		file.add(exportAction);
		file.addSeparator();
		file.add(recentProjects);
		file.addSeparator();
		file.add(prefsAction);
		file.addSeparator();
		file.add(exitAction);

		JMenu view = new JadxMenu(NLS.str("menu.view"), shortcutsController);
		view.setMnemonic(KeyEvent.VK_V);
		view.add(quickTabsAction.makeCheckBoxMenuItem());
		view.add(hexViewerMenu);
		view.add(flatPkgMenuItem);
		view.addSeparator();
		view.add(enablePreviewTabAction.makeCheckBoxMenuItem());
		view.add(syncAction);
		view.add(alwaysSelectOpened);
		view.addSeparator();
		view.add(heapUsageBarMenuItem);
		view.addSeparator();
		JMenuItem resetLayout = new JMenuItem(NLS.str("menu.reset_layout"));
		resetLayout.addActionListener(ev -> docking.resetLayout());
		view.add(resetLayout);
		viewMenu = view;

		JMenu nav = new JadxMenu(NLS.str("menu.navigation"), shortcutsController);
		nav.setMnemonic(KeyEvent.VK_N);
		nav.add(textSearchAction);
		nav.add(clsSearchAction);
		nav.add(commentSearchAction);
		nav.add(goToMainActivityAction);
		nav.add(goToApplicationAction);
		nav.add(goToAndroidManifestAction);
		nav.addSeparator();
		nav.add(backAction);
		nav.add(forwardAction);

		pluginsMenu = new JadxMenu(NLS.str("menu.plugins"), shortcutsController);
		pluginsMenu.setMnemonic(KeyEvent.VK_P);
		resetPluginsMenu();

		JMenu tools = new JadxMenu(NLS.str("menu.tools"), shortcutsController);
		tools.setMnemonic(KeyEvent.VK_T);
		tools.add(decompileAllAction);
		tools.add(resetCacheAction);
		tools.add(deobfMenuItem);
		tools.add(quarkAction);
		tools.add(debuggerAction);

		JMenu help = new JadxMenu(NLS.str("menu.help"), shortcutsController);
		help.setMnemonic(KeyEvent.VK_H);
		help.add(showLogAction);
		help.add(new JadxGuiAction(ActionModel.CHECK_FOR_UPDATES, this::checkForUpdateManually));
		help.add(new JadxGuiAction(ActionModel.CHECK_PLUGIN_UPDATES, this::checkForPluginUpdatesManually));
		if (JadxSystemInfo.IS_LINUX) {
			help.add(new JadxGuiAction(ActionModel.CREATE_DESKTOP_ENTRY, this::createDesktopEntry));
		}
		if (Jadx.isDevVersion()) {
			help.add(new AbstractAction("Show sample error report") {
				@Override
				public void actionPerformed(ActionEvent e) {
					ExceptionDialog.throwTestException();
				}
			});
		}
		if (UiUtils.JADX_GUI_DEBUG) {
			JCheckBoxMenuItem uiWatchDog = new JCheckBoxMenuItem(new ActionHandler("UI WatchDog", UIWatchDog::toggle));
			uiWatchDog.setState(UIWatchDog.onStart());
			help.add(uiWatchDog);
		}

		if (JadxSystemInfo.IS_MAC) {
			registerMacDesktopHandlers(aboutAction, prefsAction);
		} else {
			help.add(aboutAction);
		}

		menuBar = new JadxMenuBar();
		menuBar.add(file);
		menuBar.add(view);
		menuBar.add(nav);
		menuBar.add(tools);
		menuBar.add(pluginsMenu);
		menuBar.add(help);
		setJMenuBar(menuBar);

		flatPkgButton = new JToggleButton(Icons.FLAT_PKG);
		flatPkgButton.setSelected(isFlattenPackage);
		ActionListener flatPkgAction = e -> toggleFlattenPackage();
		flatPkgMenuItem.addActionListener(flatPkgAction);
		flatPkgButton.addActionListener(flatPkgAction);
		flatPkgButton.setToolTipText(NLS.str("menu.flatten"));

		updateLink = new Link();
		updateLink.setVisible(false);

		pluginUpdatesBtn = new JButton();
		pluginUpdatesBtn.setVisible(false);
		pluginUpdatesBtn.addActionListener(e -> openPluginUpdatesDialog());

		updateDetailsBtn = new JButton();
		updateDetailsBtn.setVisible(false);
		updateDetailsBtn.addActionListener(e -> {
			if (availableRelease != null) {
				new UpdateReleaseDialog(this, availableRelease).setVisible(true);
			}
		});

		JToolBar toolbar = new JToolBar();
		toolbar.setFloatable(false);
		toolbar.add(openAction);
		toolbar.add(addFilesAction);
		toolbar.addSeparator();
		toolbar.add(reloadAction);
		toolbar.addSeparator();
		toolbar.add(exportAction);
		toolbar.addSeparator();
		toolbar.add(syncAction);
		toolbar.add(flatPkgButton);
		toolbar.add(enablePreviewTabAction.makeToggleButton());
		toolbar.add(quickTabsAction.makeToggleButton());
		toolbar.addSeparator();
		toolbar.add(textSearchAction);
		toolbar.add(clsSearchAction);
		toolbar.add(commentSearchAction);
		toolbar.add(goToMainActivityAction);
		toolbar.add(goToApplicationAction);
		toolbar.add(goToAndroidManifestAction);
		toolbar.addSeparator();
		toolbar.add(backAction);
		toolbar.add(forwardAction);
		toolbar.addSeparator();
		toolbar.add(deobfToggleBtn);
		toolbar.add(quarkAction);
		toolbar.add(debuggerAction);
		toolbar.addSeparator();
		toolbar.add(showLogAction);
		toolbar.addSeparator();
		toolbar.add(prefsAction);
		toolbar.addSeparator();
		toolbar.add(Box.createHorizontalGlue());
		toolbar.add(pluginUpdatesBtn);
		toolbar.add(updateDetailsBtn);
		toolbar.add(updateLink);

		mainPanel.add(toolbar, BorderLayout.NORTH);

		nav.add(new HiddenMenuItem(backVariantAction));
		nav.add(new HiddenMenuItem(forwardVariantAction));

		shortcutsController.bind(backVariantAction);
		shortcutsController.bind(forwardVariantAction);

		addLoadListener(loaded -> {
			textSearchAction.setEnabled(loaded);
			clsSearchAction.setEnabled(loaded);
			commentSearchAction.setEnabled(loaded);
			goToMainActivityAction.setEnabled(loaded);
			goToApplicationAction.setEnabled(loaded);
			goToAndroidManifestAction.setEnabled(loaded);
			backAction.setEnabled(loaded);
			backVariantAction.setEnabled(loaded);
			forwardAction.setEnabled(loaded);
			forwardVariantAction.setEnabled(loaded);
			syncAction.setEnabled(loaded);
			exportAction.setEnabled(loaded);
			saveProjectAsAction.setEnabled(loaded);
			reloadAction.setEnabled(loaded);
			decompileAllAction.setEnabled(loaded);
			deobfAction.setEnabled(loaded);
			quarkAction.setEnabled(loaded);
			debuggerAction.setEnabled(loaded);
			resetCacheAction.setEnabled(loaded);
			return false;
		});
	}

	private void registerMacDesktopHandlers(JadxGuiAction aboutAction, JadxGuiAction prefsAction) {
		try {
			if (!Desktop.isDesktopSupported()) {
				return;
			}
			Desktop desktop = Desktop.getDesktop();
			if (desktop.isSupported(Desktop.Action.APP_ABOUT)) {
				desktop.setAboutHandler(e -> aboutAction.actionPerformed(null));
			}
			if (desktop.isSupported(Desktop.Action.APP_PREFERENCES)) {
				desktop.setPreferencesHandler(e -> prefsAction.actionPerformed(null));
			}
			if (desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
				desktop.setQuitHandler((e, response) -> {
					response.cancelQuit();
					UiUtils.uiRun(this::closeWindow);
				});
			}
		} catch (Throwable e) {
			LOG.error("Failed to register macOS desktop handlers", e);
		}
	}

	private void initUI() {
		setMinimumSize(new Dimension(200, 150));
		mainPanel = new JPanel(new BorderLayout());
		docking = new DockingManager(this, events());
		mainPanel.add(docking.createRootPanel(), BorderLayout.CENTER);

		DefaultMutableTreeNode treeRootNode = new DefaultMutableTreeNode(NLS.str("msg.open_file"));

		treeModel = new FilterableTreeModel(this, treeRootNode);
		tree = new JTree(treeModel);
		tree.setLargeModel(true);
		ToolTipManager.sharedInstance().registerComponent(tree);

		tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
		tree.setFocusable(false);
		tree.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				tree.setFocusable(false);
			}
		});
		tree.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				if (SwingUtilities.isLeftMouseButton(e)) {
					if (!nodeClickAction(getJNodeUnderMouse(e))) {
						// click ignored -> switch to focusable mode
						tree.setFocusable(true);
						tree.requestFocus();
					}
				} else if (SwingUtilities.isRightMouseButton(e)) {
					treeRightClickAction(e);
				}
			}
		});
		tree.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				if (e.getKeyCode() == KeyEvent.VK_ENTER) {
					nodeClickAction(tree.getLastSelectedPathComponent());
				}
			}
		});
		tree.setCellRenderer(new DefaultTreeCellRenderer() {
			@Override
			public Component getTreeCellRendererComponent(JTree tree,
					Object value, boolean selected, boolean expanded,
					boolean isLeaf, int row, boolean focused) {
				Component c = super.getTreeCellRendererComponent(tree, value, selected, expanded, isLeaf, row, focused);
				if (value instanceof JNode) {
					JNode jNode = (JNode) value;
					NodeLabel.disableHtml(this, jNode.disableHtml());
					setText(jNode.makeStringHtml());
					setIcon(jNode.getIcon());
					setToolTipText(jNode.getTooltip());
				} else {
					setToolTipText(null);
				}
				if (value instanceof JPackage) {
					setEnabled(((JPackage) value).isEnabled());
				}
				return c;
			}
		});
		tree.addTreeWillExpandListener(new TreeWillExpandListener() {
			@Override
			public void treeWillExpand(TreeExpansionEvent event) {
				TreePath path = event.getPath();
				Object node = path.getLastPathComponent();
				if (node instanceof JLoadableNode) {
					JLoadableNode treeNode = (JLoadableNode) node;
					IBackgroundTask loadTask = treeNode.getLoadTask();
					if (loadTask != null) {
						backgroundExecutor.execute(new TaskWithExtraOnFinish(loadTask,
								status -> {
									if (!treeReloading) {
										treeModel.nodeStructureChanged(treeNode);
									}
								}));
					}
				}
			}

			@Override
			public void treeWillCollapse(TreeExpansionEvent event) {
				if (!treeReloading) {
					update();
				}
			}
		});

		progressPane = new ProgressPanel(this, true);
		issuesPanel = new IssuesPanel(this);

		treeFilterField = new JTextField();
		TextStandardActions.attach(treeFilterField);
		treeFilterField.setToolTipText(NLS.str("tree.filter"));
		treeFilterField.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
		treeFilterField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, NLS.str("tree.filter"));
		treeFilterField.registerKeyboardAction(ev -> treeFilterField.setText(""),
				KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_FOCUSED);

		treeFilterDisposable = RxUtils.textFieldChanges(treeFilterField)
				.debounce(300, TimeUnit.MILLISECONDS)
				.observeOn(Schedulers.newThread())
				.subscribe(t -> treeModel.setFilter(treeFilterField.getText()));

		JPanel filterPanel = new JPanel(new BorderLayout());
		filterPanel.setBorder(BorderFactory.createEmptyBorder(5, 2, 2, 2));
		filterPanel.add(treeFilterField, BorderLayout.CENTER);

		JPanel leftPane = new JPanel(new BorderLayout());
		JScrollPane treeScrollPane = new JScrollPane(tree);
		treeScrollPane.setMinimumSize(new Dimension(100, 150));
		treeScrollDisposable = RxUtils.scrollBarEvents(treeScrollPane.getVerticalScrollBar())
				.observeOn(SwingSchedulers.edt())
				.subscribe(v -> treeModel.expandVisibleFilteredNodes(tree));

		JPanel bottomPane = new JPanel(new BorderLayout());
		bottomPane.add(issuesPanel, BorderLayout.PAGE_START);
		bottomPane.add(progressPane, BorderLayout.PAGE_END);

		leftPane.add(filterPanel, BorderLayout.PAGE_START);
		leftPane.add(treeScrollPane, BorderLayout.CENTER);
		leftPane.add(bottomPane, BorderLayout.PAGE_END);
		leftPane.setMinimumSize(new Dimension(100, 150));

		docking.setContent(Panel.TREE, leftPane);
		docking.setContent(Panel.EDITORS, emptyEditorsHint());
		tabbedPane = new TabbedPane(this, tabsController, docking.get(Panel.EDITORS));
		docking.setEditors(tabbedPane);
		docking.onClose(Panel.LOG, p -> hideDockedLog());
		docking.onClose(Panel.DEBUGGER, p -> destroyDebuggerPanel());
		docking.onClose(Panel.QUICK_TABS, p -> {
			setQuickTabsVisibility(false);
			settings.saveDockQuickTabs(false);
			quickTabsAction.setSelected(false);
		});

		new DropTarget(this, DnDConstants.ACTION_COPY, new MainDropTarget(this));

		heapUsageBar = new HeapUsageBar();
		mainPanel.add(heapUsageBar, BorderLayout.SOUTH);

		setContentPane(mainPanel);
		setTitle(DEFAULT_TITLE);

		if (UiUtils.JADX_GUI_DEBUG) {
			FlatInspector.install("ctrl shift alt X");
			FlatUIDefaultsInspector.install("ctrl shift alt Y");
		}

		setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				closeWindow();
			}
		});
	}

	public void setLocationAndPosition() {
		if (settings.loadWindowPos(this)) {
			return;
		}
		GraphicsDevice gd = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
		DisplayMode mode = gd.getDisplayMode();
		AffineTransform trans = gd.getDefaultConfiguration().getDefaultTransform();
		int w = (int) (mode.getWidth() / trans.getScaleX());
		int h = (int) (mode.getHeight() / trans.getScaleY());
		setBounds((int) (w * BORDER_RATIO), (int) (h * BORDER_RATIO),
				(int) (w * WINDOW_RATIO), (int) (h * WINDOW_RATIO));
		setLocationRelativeTo(null);
	}

	private void openSettings() {
		openSettings(null);
	}

	private void openSettings(@Nullable String navigateTo) {
		settingsOpen = true;

		JadxSettingsWindow settingsWindow = new JadxSettingsWindow(MainWindow.this, settings);
		settingsWindow.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(WindowEvent e) {
				settingsOpen = false;
			}
		});
		if (navigateTo != null) {
			settingsWindow.activatePage(navigateTo);
		}
		settingsWindow.setVisible(true);
	}

	public boolean isSettingsOpen() {
		return settingsOpen;
	}

	public void loadSettings() {
		// queue update to not interrupt current UI tasks
		UiUtils.uiRun(this::updateUiSettings);
	}

	private void updateUiSettings() {
		boolean needUpdateUI = false;
		Font defaultUiFont = UIManager.getFont("defaultFont");
		Font uiFont = settings.getUiFont();
		if (!uiFont.equals(defaultUiFont)) {
			UIManager.put("defaultFont", uiFont);
			setFont(uiFont);
			needUpdateUI = true;
		}
		if (LafManager.updateLaf(settings)) {
			needUpdateUI = true;
		}
		editorThemeManager.setTheme(settings.getEditorTheme());

		if (UIScale.setZoomFactor(settings.getUiZoom())) {
			needUpdateUI = true;
		}
		tree.setFont(settings.getCodeFont());
		tree.setRowHeight(-1);

		tabbedPane.loadSettings();
		if (logPanel != null) {
			logPanel.loadSettings();
		}
		if (quickTabsTree != null) {
			quickTabsTree.loadSettings();
		}
		shortcutsController.loadSettings();
		if (needUpdateUI) {
			FlatLaf.updateUI();
		}
	}

	/**
	 * @return false if close was aborted (e.g. user cancelled project save prompt),
	 *         true if application close was initiated
	 */
	public boolean closeWindow() {
		return closeWindow(null);
	}

	/**
	 * @param onClosed callback invoked after all close handlers complete, right before JVM exit
	 * @return false if close was aborted (e.g. user cancelled project save prompt),
	 *         true if application close was initiated
	 */
	@SuppressWarnings("finally")
	public boolean closeWindow(Runnable onClosed) {
		saveAll();
		if (!ensureProjectIsSaved()) {
			return false;
		}
		UiUtils.bgRun(() -> {
			try {
				settings.saveWindowPos(this);
				settings.setMainWindowExtendedState(getExtendedState());
				if (debuggerPanel != null) {
					saveSplittersInfo();
				}
				UiUtils.uiRunAndWait(docking::saveLayout);
				// block UI thread to avoid settings data changes during sync
				UiUtils.uiRunAndWait(settings::syncAll);

				closeAll();
				guiPluginsManager.runGlobalUnload();
				UiUtils.uiRunAndWait(() -> {
					try {
						heapUsageBar.reset();
						editorThemeManager.unload();
						treeFilterDisposable.dispose();
						treeScrollDisposable.dispose();
						docking.shutdown();
					} finally {
						dispose();
					}
				});
				if (onClosed != null) {
					onClosed.run();
				}
			} catch (Exception e) {
				LOG.error("Close window error", e);
			} finally {
				System.exit(0);
			}
		});
		return true;
	}

	private void saveOpenTabs() {
		project.saveOpenTabs(tabsController.getEditorViewStates());
	}

	private void restoreOpenTabs(List<EditorViewState> openTabs) {
		UiUtils.uiThreadGuard();
		if (openTabs.isEmpty()) {
			return;
		}
		for (EditorViewState viewState : openTabs) {
			tabsController.restoreEditorViewState(viewState);
		}
		tabsController.notifyRestoreEditorViewStateDone();
	}

	private void preLoadOpenTabs(List<EditorViewState> openTabs) {
		UiUtils.notUiThreadGuard();
		for (EditorViewState tabState : openTabs) {
			if (tabState.isHidden()) {
				continue;
			}
			JNode node = tabState.getNode();
			try {
				node.getCodeInfo();
			} catch (Exception e) {
				LOG.warn("Failed to preload code for node: {}", node, e);
			}
		}
	}

	private void saveSplittersInfo() {
		if (debuggerPanel != null) {
			settings.setDebuggerStackFrameSplitterLoc(debuggerPanel.getLeftSplitterLocation());
			settings.setDebuggerVarTreeSplitterLoc(debuggerPanel.getRightSplitterLocation());
		}
	}

	public void addLoadListener(ILoadListener loadListener) {
		this.loadListeners.add(loadListener);
		// set initial value
		loadListener.update(loaded);
	}

	public void notifyLoadListeners(boolean loaded) {
		UiUtils.uiThreadGuard();
		this.loaded = loaded;
		loadListeners.removeIf(listener -> listener.update(loaded));
	}

	public void addTreeUpdateListener(Consumer<JRoot> listener) {
		treeUpdateListener.add(listener);
	}

	public JadxWrapper getWrapper() {
		return wrapper;
	}

	public JadxProject getProject() {
		return project;
	}

	public TabbedPane getTabbedPane() {
		return tabbedPane;
	}

	public TabsController getTabsController() {
		return tabsController;
	}

	public NavigationController getNavController() {
		return navController;
	}

	public GuiPluginsManager getGuiPluginsManager() {
		return guiPluginsManager;
	}

	public JadxSettings getSettings() {
		return settings;
	}

	public CacheObject getCacheObject() {
		return cacheObject;
	}

	public BackgroundExecutor getBackgroundExecutor() {
		return backgroundExecutor;
	}

	public JTree getTree() {
		return tree;
	}

	public JRoot getTreeRoot() {
		return treeRoot;
	}

	public JTextField getTreeFilterField() {
		return treeFilterField;
	}

	public JDebuggerPanel getDebuggerPanel() {
		initDebuggerPanel();
		return debuggerPanel;
	}

	public ShortcutsController getShortcutsController() {
		return shortcutsController;
	}

	public void showDebuggerPanel() {
		initDebuggerPanel();
	}

	public void destroyDebuggerPanel() {
		saveSplittersInfo();
		if (debuggerPanel != null) {
			debuggerPanel = null;
			docking.hide(Panel.DEBUGGER);
		}
	}

	public void showHeapUsageBar() {
		settings.setShowHeapUsageBar(true);
		heapUsageBar.setVisible(true);
	}

	private void initDebuggerPanel() {
		if (debuggerPanel == null) {
			debuggerPanel = new JDebuggerPanel(this);
			debuggerPanel.loadSettings();
			docking.setContent(Panel.DEBUGGER, debuggerPanel);
		}
		docking.show(Panel.DEBUGGER);
	}

	public void showLogViewer(LogOptions logOptions) {
		UiUtils.uiRun(() -> {
			if (logPanel == null) {
				logPanel = new LogPanel(this, logOptions);
				docking.setContent(Panel.LOG, logPanel);
			} else {
				logPanel.applyLogOptions(logOptions);
			}
			docking.show(Panel.LOG);
		});
	}

	private void hideDockedLog() {
		if (logPanel == null) {
			return;
		}
		logPanel.dispose();
		logPanel = null;
		docking.hide(Panel.LOG);
	}

	private JComponent emptyEditorsHint() {
		JLabel hint = new JLabel(NLS.str("dock.editors_empty"), SwingConstants.CENTER);
		hint.setForeground(UIManager.getColor("Label.disabledForeground"));
		return hint;
	}

	private void initQuickTabs() {
		if (quickTabsTree == null) {
			quickTabsTree = new QuickTabsTree(this);
			JScrollPane quickTabsScrollPane = new JScrollPane(quickTabsTree);
			quickTabsScrollPane.setMinimumSize(new Dimension(100, 150));
			docking.setContent(Panel.QUICK_TABS, quickTabsScrollPane);
		}
	}

	private void setQuickTabsVisibility(boolean visible) {
		if (visible) {
			initQuickTabs();
			docking.show(Panel.QUICK_TABS);
		} else {
			docking.hide(Panel.QUICK_TABS);
			if (quickTabsTree != null) {
				quickTabsTree.dispose();
				quickTabsTree = null;
			}
		}
	}

	public JMenu getPluginsMenu() {
		return pluginsMenu;
	}

	public DockingManager getDocking() {
		return docking;
	}

	public void setPluginDockablesMenu(List<PluginDock> docks) {
		UiUtils.uiRun(() -> {
			for (JComponent item : pluginDockableMenuItems) {
				viewMenu.remove(item);
			}
			pluginDockableMenuItems.clear();
			if (docks.isEmpty()) {
				return;
			}
			JPopupMenu.Separator separator = new JPopupMenu.Separator();
			viewMenu.add(separator);
			pluginDockableMenuItems.add(separator);
			for (PluginDock dock : docks) {
				JCheckBoxMenuItem item = new JCheckBoxMenuItem(dock.getOptions().getTitle(), dock.getOptions().getIcon());
				item.addActionListener(ev -> {
					if (dock.isShown()) {
						dock.hide();
					} else {
						dock.show();
					}
				});
				viewMenu.add(item);
				pluginDockableMenuItems.add(item);
				docking.onPluginDockChange(dock, shown -> item.setSelected(shown));
			}
		});
	}

	public void resetPluginsMenu() {
		UiUtils.uiRun(() -> {
			pluginsMenu.removeAll();
			pluginsMenu.add(new ActionHandler(() -> openSettings("PluginSettingsGroup.class"))
					.withNameAndDesc(NLS.str("preferences.plugins.manage")));
		});
	}

	public void addToPluginsMenu(Action item) {
		UiUtils.uiRun(() -> {
			if (pluginsMenu.getMenuComponentCount() == 1) {
				pluginsMenu.addSeparator();
			}
			pluginsMenu.add(item);
		});
	}

	private void createDesktopEntry() {
		if (DesktopEntryUtils.createDesktopEntry()) {
			JOptionPane.showMessageDialog(this, NLS.str("message.desktop_entry_creation_success"),
					NLS.str("message.success_title"), JOptionPane.INFORMATION_MESSAGE);
		} else {
			JOptionPane.showMessageDialog(this, NLS.str("message.desktop_entry_creation_error"),
					NLS.str("message.errorTitle"), JOptionPane.ERROR_MESSAGE);
		}
	}

	private void checkIfCodeHasNonPrintableChars() {
		if (getSettings().isRenamePrintable() || getSettings().isDeobfuscationOn()) {
			return;
		}

		if (showUndisplayedCharsDialog) {
			return;
		}

		StringBuilder nonDisplayString = new StringBuilder();

		List<ClassNode> classes = wrapper.getRootNode().getClasses(true);
		Font font = getSettings().getCodeFont();
		boolean hasNonDisplayable = false;

		for (ClassNode cls : classes) {
			String className = cls.getRawName();
			if (!FontUtils.canStringBeDisplayed(className, font)) {
				hasNonDisplayable = true;
				nonDisplayString.append(className);
				nonDisplayString.append("\n");
			}

			for (MethodNode methodNode : cls.getMethods()) {
				String methodName = methodNode.getName();
				if (!FontUtils.canStringBeDisplayed(methodName, font)) {
					hasNonDisplayable = true;
					nonDisplayString.append(methodName);
					nonDisplayString.append("\n");
				}
			}

			for (FieldNode fieldNode : cls.getFields()) {
				String fieldName = fieldNode.getName();
				if (!FontUtils.canStringBeDisplayed(fieldName, font)) {
					hasNonDisplayable = true;
					nonDisplayString.append(fieldName);
					nonDisplayString.append("\n");
				}
			}
		}

		if (hasNonDisplayable) {
			showUndisplayedCharsDialog = true;
			int dialogResult = JOptionPane.showConfirmDialog(this,
					NLS.str("msg.non_displayable_chars", font.getFontName()),
					NLS.str("msg.warning_title"),
					JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
			if (dialogResult == JOptionPane.YES_OPTION) {
				tabsController.selectTab(new UndisplayedStringsNode(nonDisplayString.toString()));
			}
		}
	}

	public RenameMappingsGui getRenameMappings() {
		return renameMappings;
	}

	public CacheManager getCacheManager() {
		return cacheManager;
	}

	public EditorThemeManager getEditorThemeManager() {
		return editorThemeManager;
	}

	public JadxGuiEventsImpl events() {
		return events;
	}

	private void initHexViewMenu() {
		hexViewerMenu.setEnabled(false);

		JadxGuiAction showInspectorAction = new JadxGuiAction(ActionModel.HEX_VIEWER_SHOW_INSPECTOR,
				() -> sendActionsToHexViewer(ActionModel.HEX_VIEWER_SHOW_INSPECTOR));
		JCheckBoxMenuItem showInspectorMenuItem = new JCheckBoxMenuItem(showInspectorAction);

		JadxGuiAction changeEncoding = new JadxGuiAction(ActionModel.HEX_VIEWER_CHANGE_ENCODING,
				() -> sendActionsToHexViewer(ActionModel.HEX_VIEWER_CHANGE_ENCODING));
		JadxGuiAction goToAddress = new JadxGuiAction(ActionModel.HEX_VIEWER_GO_TO_ADDRESS,
				() -> sendActionsToHexViewer(ActionModel.HEX_VIEWER_GO_TO_ADDRESS));

		JadxGuiAction findAction = new JadxGuiAction(ActionModel.HEX_VIEWER_FIND,
				() -> sendActionsToHexViewer(ActionModel.HEX_VIEWER_FIND));

		hexViewerMenu.add(showInspectorMenuItem);
		hexViewerMenu.add(changeEncoding);
		hexViewerMenu.add(goToAddress);
		hexViewerMenu.addSeparator();
		hexViewerMenu.add(findAction);
	}
}
