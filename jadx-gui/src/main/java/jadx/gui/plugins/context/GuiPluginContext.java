package jadx.gui.plugins.context;

import java.awt.Container;
import java.util.Collections;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.KeyStroke;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.JadxDecompiler;
import jadx.api.JavaClass;
import jadx.api.JavaNode;
import jadx.api.gui.IMainWindow;
import jadx.api.gui.dock.DockableOptions;
import jadx.api.gui.dock.JadxDockable;
import jadx.api.gui.plugins.JadxGuiContextExt;
import jadx.api.gui.task.TaskProgress;
import jadx.api.gui.tree.ITreeNode;
import jadx.api.metadata.ICodeNodeRef;
import jadx.api.plugins.events.IJadxEvents;
import jadx.api.plugins.events.types.NodeRenamedByUser;
import jadx.api.plugins.gui.ISettingsGroup;
import jadx.api.plugins.gui.JadxGuiSettings;
import jadx.api.plugins.options.JadxPluginOptions;
import jadx.api.plugins.options.OptionDescription;
import jadx.api.plugins.options.OptionFlag;
import jadx.api.utils.tasks.ITaskExecutor;
import jadx.core.plugins.PluginContext;
import jadx.core.plugins.PluginRuntime;
import jadx.core.utils.exceptions.JadxRuntimeException;
import jadx.core.utils.tasks.TaskExecutor;
import jadx.gui.jobs.IBackgroundTask;
import jadx.gui.jobs.ITaskInfo;
import jadx.gui.jobs.ITaskProgress;
import jadx.gui.jobs.TaskStatus;
import jadx.gui.settings.data.ITabStatePersist;
import jadx.gui.treemodel.JNode;
import jadx.gui.ui.codearea.AbstractCodeArea;
import jadx.gui.ui.codearea.AbstractCodeContentPanel;
import jadx.gui.ui.codearea.CodeArea;
import jadx.gui.ui.dialog.UsageDialog;
import jadx.gui.ui.panel.ContentPanel;
import jadx.gui.utils.IconsCache;
import jadx.gui.utils.UiUtils;

public class GuiPluginContext implements JadxGuiContextExt {
	private static final Logger LOG = LoggerFactory.getLogger(GuiPluginContext.class);

	private final CommonGuiPluginsContext commonContext;
	private final GuiPluginsRegistry registry;
	private final PluginRuntime pluginRuntime;

	private @Nullable ISettingsGroup customSettingsGroup;

	GuiPluginContext(CommonGuiPluginsContext commonContext, GuiPluginsRegistry registry, PluginRuntime pluginRuntime) {
		this.commonContext = commonContext;
		this.registry = registry;
		this.pluginRuntime = pluginRuntime;
	}

	@Override
	public IMainWindow getMainWindow() {
		return commonContext.getMainWindow();
	}

	@Override
	public void registerOptions(JadxPluginOptions options) {
		if (options != null && commonContext.isGlobalPlugin(this)) {
			verifyGlobalOptions(options);
		}
		pluginRuntime.registerOptions(options);
	}

	public CommonGuiPluginsContext getCommonContext() {
		return commonContext;
	}

	GuiPluginsRegistry getRegistry() {
		return registry;
	}

	public String getPluginId() {
		return pluginRuntime.getPluginId();
	}

	/**
	 * Internal method with plugin load guard
	 */
	PluginContext getPluginContext() {
		PluginContext pluginContext = pluginRuntime.getPluginContext();
		if (pluginContext == null) {
			throw new JadxRuntimeException("Plugin not yet loaded");
		}
		return pluginContext;
	}

	@Override
	public JFrame getMainFrame() {
		return commonContext.getMainWindow();
	}

	@Override
	public void uiRun(Runnable runnable) {
		UiUtils.uiRun(runnable);
	}

	@Override
	public void addMenuAction(String name, Runnable action) {
		commonContext.addMenuAction(registry, name, action);
	}

	@Override
	public void addPopupMenuAction(String name, @Nullable Function<ICodeNodeRef, Boolean> enabled,
			@Nullable String keyBinding, Consumer<ICodeNodeRef> action) {
		registry.getCodePopupActions().add(new CodePopupAction(name, enabled, keyBinding, action));
	}

	@Override
	public void addTreePopupMenuEntry(String name, Predicate<ITreeNode> addPredicate, Consumer<ITreeNode> action) {
		registry.getTreePopupMenuEntries().add(new TreePopupMenuEntry(name, addPredicate, action));
	}

	public void registerTreeInputCategory(ITreeInputCategory inputCategory) {
		registry.getTreeInputCategories().add(inputCategory);
	}

	public void registerTabStatePersistAdapter(ITabStatePersist tabStatePersist) {
		registry.getTabStatePersistAdapters().add(tabStatePersist);
	}

	@Override
	public JadxDockable addDockable(DockableOptions options, Supplier<JComponent> content) {
		return commonContext.addDockable(registry, getPluginId(), options, content);
	}

	@Override
	public <T> CompletableFuture<T> runBackgroundTask(String title, Function<TaskProgress, T> task) {
		Objects.requireNonNull(title, "title");
		Objects.requireNonNull(task, "task");
		AtomicBoolean canceled = new AtomicBoolean(false);
		AtomicLong progressCurrent = new AtomicLong(0);
		AtomicLong progressTotal = new AtomicLong(1);
		AtomicReference<T> resultRef = new AtomicReference<>();
		AtomicReference<Throwable> errorRef = new AtomicReference<>();
		CompletableFuture<T> future = new CompletableFuture<T>() {
			@Override
			public boolean cancel(boolean mayInterruptIfRunning) {
				canceled.set(true);
				return super.cancel(mayInterruptIfRunning);
			}
		};
		TaskProgress progress = new TaskProgress() {
			@Override
			public boolean isCanceled() {
				return canceled.get() || Thread.currentThread().isInterrupted();
			}

			@Override
			public void setProgress(long current, long total) {
				progressCurrent.set(Math.max(0, current));
				progressTotal.set(Math.max(1, total));
			}
		};
		ITaskProgress taskProgress = new ITaskProgress() {
			@Override
			public int progress() {
				return (int) Math.min(Integer.MAX_VALUE, progressCurrent.get());
			}

			@Override
			public int total() {
				return (int) Math.min(Integer.MAX_VALUE, progressTotal.get());
			}
		};
		IBackgroundTask bgTask = new IBackgroundTask() {
			@Override
			public String getTitle() {
				return title;
			}

			@Override
			public ITaskExecutor scheduleTasks() {
				TaskExecutor executor = new TaskExecutor();
				executor.addParallelTasks(Collections.singletonList(() -> {
					try {
						if (!progress.isCanceled()) {
							resultRef.set(task.apply(progress));
						}
					} catch (Throwable t) {
						errorRef.set(t);
					}
				}));
				return executor;
			}

			@Override
			public void onDone(ITaskInfo taskInfo) {
				Throwable err = errorRef.get();
				if (err != null) {
					future.completeExceptionally(err);
				} else if (canceled.get() || taskInfo.getStatus() != TaskStatus.COMPLETE) {
					future.cancel(false);
				} else {
					future.complete(resultRef.get());
				}
			}

			@Override
			public boolean canBeCanceled() {
				return true;
			}

			@Override
			public boolean checkMemoryUsage() {
				return true;
			}

			@Override
			public boolean isCanceled() {
				return canceled.get();
			}

			@Override
			public void cancel() {
				canceled.set(true);
			}

			@Override
			public ITaskProgress getTaskProgress() {
				return taskProgress;
			}
		};
		commonContext.getMainWindow().getBackgroundExecutor().execute(bgTask);
		return future;
	}

	@Override
	public boolean registerGlobalKeyBinding(String id, String keyBinding, Runnable action) {
		KeyStroke keyStroke = KeyStroke.getKeyStroke(keyBinding);
		if (keyStroke == null) {
			throw new IllegalArgumentException("Failed to parse key binding: " + keyBinding);
		}
		return commonContext.addKeyBinding(registry, new KeyBindingEntry(id, keyStroke, action));
	}

	@Override
	public void copyToClipboard(String str) {
		UiUtils.copyToClipboard(str);
	}

	@Override
	public JadxGuiSettings settings() {
		return new GuiSettingsContext(this);
	}

	void setCustomSettings(ISettingsGroup customSettingsGroup) {
		this.customSettingsGroup = customSettingsGroup;
	}

	public @Nullable ISettingsGroup getCustomSettingsGroup() {
		return customSettingsGroup;
	}

	@Nullable
	private CodeArea getCodeArea() {
		Container contentPane = commonContext.getMainWindow().getTabbedPane().getSelectedContentPanel();
		if (contentPane instanceof AbstractCodeContentPanel) {
			AbstractCodeArea codeArea = ((AbstractCodeContentPanel) contentPane).getCodeArea();
			if (codeArea instanceof CodeArea) {
				return (CodeArea) codeArea;
			}
		}
		return null;
	}

	@Override
	public ImageIcon getSVGIcon(String name) {
		try {
			return IconsCache.getSVGIcon(name);
		} catch (Exception e) {
			LOG.error("Failed to load icon: {}", name, e);
			return IconsCache.getSVGIcon("ui/error");
		}
	}

	@Override
	public @Nullable ICodeNodeRef getNodeUnderCaret() {
		CodeArea codeArea = getCodeArea();
		if (codeArea != null) {
			JNode nodeUnderCaret = codeArea.getNodeUnderCaret();
			if (nodeUnderCaret != null) {
				return nodeUnderCaret.getCodeNodeRef();
			}
		}
		return null;
	}

	@Override
	public @Nullable ICodeNodeRef getNodeUnderMouse() {
		CodeArea codeArea = getCodeArea();
		if (codeArea != null) {
			JNode nodeUnderMouse = codeArea.getNodeUnderMouse();
			if (nodeUnderMouse != null) {
				return nodeUnderMouse.getCodeNodeRef();
			}
		}
		return null;
	}

	@Override
	public @Nullable ICodeNodeRef getEnclosingNodeUnderCaret() {
		CodeArea codeArea = getCodeArea();
		if (codeArea != null) {
			JNode nodeUnderMouse = codeArea.getEnclosingNodeUnderCaret();
			if (nodeUnderMouse != null) {
				return nodeUnderMouse.getCodeNodeRef();
			}
		}
		return null;
	}

	@Override
	public @Nullable ICodeNodeRef getEnclosingNodeUnderMouse() {
		CodeArea codeArea = getCodeArea();
		if (codeArea != null) {
			JNode nodeUnderMouse = codeArea.getEnclosingNodeUnderMouse();
			if (nodeUnderMouse != null) {
				return nodeUnderMouse.getCodeNodeRef();
			}
		}
		return null;
	}

	@Override
	public boolean open(ICodeNodeRef ref) {
		commonContext.getMainWindow().getTabsController().codeJump(getJNodeFromRef(ref));
		return true;
	}

	@Override
	public void openUsageDialog(ICodeNodeRef ref) {
		UsageDialog.open(commonContext.getMainWindow(), getJNodeFromRef(ref));
	}

	private JNode getJNodeFromRef(ICodeNodeRef ref) {
		return commonContext.getMainWindow().getCacheObject().getNodeCache().makeFrom(ref);
	}

	@Override
	public void reloadActiveTab() {
		UiUtils.uiRun(() -> {
			CodeArea codeArea = getCodeArea();
			if (codeArea != null) {
				codeArea.refreshClass();
			}
		});
	}

	@Override
	public void reloadAllTabs() {
		UiUtils.uiRun(() -> {
			for (ContentPanel contentPane : commonContext.getMainWindow().getTabbedPane().getTabs()) {
				if (contentPane instanceof AbstractCodeContentPanel) {
					AbstractCodeArea codeArea = ((AbstractCodeContentPanel) contentPane).getCodeArea();
					if (codeArea instanceof CodeArea) {
						((CodeArea) codeArea).refreshClass();
					}
				}
			}
		});
	}

	@Override
	public void applyNodeRename(ICodeNodeRef nodeRef) {
		JadxDecompiler decompiler = commonContext.getMainWindow().getWrapper().getDecompiler();
		JavaNode javaNode = decompiler.getJavaNodeByRef(nodeRef);
		if (javaNode == null) {
			throw new JadxRuntimeException("Failed to resolve node ref: " + nodeRef);
		}
		String newName;
		if (javaNode instanceof JavaClass) {
			// package can have alias
			newName = javaNode.getFullName();
		} else {
			newName = javaNode.getName();
		}
		IJadxEvents events = commonContext.getMainWindow().events();
		events.send(new NodeRenamedByUser(nodeRef, "", newName));
	}

	private static void verifyGlobalOptions(JadxPluginOptions options) {
		for (OptionDescription option : options.getOptionsDescriptions()) {
			if (option.getFlags().contains(OptionFlag.PER_PROJECT)) {
				throw new IllegalArgumentException("Per project option not allowed in global plugin: " + option.name());
			}
		}
	}
}
