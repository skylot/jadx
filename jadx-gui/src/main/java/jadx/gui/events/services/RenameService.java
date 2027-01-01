package jadx.gui.events.services;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.JadxDecompiler;
import jadx.api.JavaNode;
import jadx.api.data.ICodeRename;
import jadx.api.data.impl.JadxCodeData;
import jadx.api.gui.code.JadxContentPanel;
import jadx.api.gui.tree.ITreeNode;
import jadx.api.metadata.ICodeNodeRef;
import jadx.api.plugins.events.JadxEvents;
import jadx.api.plugins.events.types.NodeRenamedByUser;
import jadx.api.plugins.gui.BatchRenameRequest;
import jadx.api.plugins.gui.BatchRenameResult;
import jadx.core.utils.Utils;
import jadx.core.utils.exceptions.JadxRuntimeException;
import jadx.gui.jobs.TaskStatus;
import jadx.gui.settings.JadxProject;
import jadx.gui.treemodel.JClass;
import jadx.gui.treemodel.JNode;
import jadx.gui.treemodel.JRenameNode;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.codearea.ClassCodeContentPanel;
import jadx.gui.ui.codearea.CodeArea;
import jadx.gui.ui.tab.TabbedPane;
import jadx.gui.utils.CacheObject;
import jadx.gui.utils.JNodeCache;
import jadx.gui.utils.NLS;
import jadx.gui.utils.UiUtils;

/**
 * Rename service listen for user rename events.
 * For each event:
 * - add/update rename entry in project code data
 * - update code and/or invalidate cache for related classes
 * - apply all needed UI updates (tabs, classes tree)
 */
public class RenameService {
	private static final Logger LOG = LoggerFactory.getLogger(RenameService.class);

	public static RenameService init(MainWindow mainWindow) {
		RenameService renameService = new RenameService(mainWindow);
		mainWindow.events().global().addListener(JadxEvents.NODE_RENAMED_BY_USER, renameService::process);
		return renameService;
	}

	private final MainWindow mainWindow;

	private RenameService(MainWindow mainWindow) {
		this.mainWindow = mainWindow;
	}

	private void process(NodeRenamedByUser event) {
		try {
			LOG.debug("Applying rename event: {}", event);
			long timeStarted = System.nanoTime();
			JRenameNode node = getRenameNode(event);
			updateCodeRenames(set -> processRename(node, event.getNewName(), event.isResetName(), set));
			refreshState(Collections.singletonList(node), timeStarted, true, null);
		} catch (Exception e) {
			LOG.error("Rename failed", e);
			UiUtils.errorMessage(mainWindow, "Rename failed:\n" + Utils.getStackTrace(e));
		}
	}

	public CompletableFuture<BatchRenameResult> applyBatch(List<BatchRenameRequest> requests) {
		if (requests == null) {
			return CompletableFuture.failedFuture(new IllegalArgumentException("Batch rename requests must not be null"));
		}
		long timeStarted = System.nanoTime();
		List<BatchRenameResult.Failure> failures = new ArrayList<>();
		Set<JRenameNode> appliedNodes = new LinkedHashSet<>();
		int[] appliedCount = { 0 };
		try {
			updateCodeRenames(renames -> {
				for (BatchRenameRequest request : requests) {
					if (request == null) {
						failures.add(new BatchRenameResult.Failure(null, null, "Rename request is null"));
						continue;
					}
					try {
						JRenameNode node = resolveRenameNode(request.getNode());
						String newName = request.getNewName() != null ? request.getNewName() : "";
						processRename(node, newName, request.isReset(), renames);
						appliedNodes.add(node);
						appliedCount[0]++;
					} catch (Exception e) {
						String reason = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
						LOG.warn("Batch rename entry failed for {}: {}", request.getNode(), reason);
						failures.add(new BatchRenameResult.Failure(request.getNode(), request.getNewName(), reason));
					}
				}
			});
		} catch (Exception e) {
			LOG.error("Batch rename failed", e);
			return CompletableFuture.failedFuture(e);
		}
		BatchRenameResult result = new BatchRenameResult(appliedCount[0], failures);
		if (appliedNodes.isEmpty()) {
			return CompletableFuture.completedFuture(result);
		}
		CompletableFuture<BatchRenameResult> future = new CompletableFuture<>();
		refreshState(new ArrayList<>(appliedNodes), timeStarted, false, () -> future.complete(result));
		return future;
	}

	private @NotNull JRenameNode getRenameNode(NodeRenamedByUser event) {
		Object renameNode = event.getRenameNode();
		if (renameNode instanceof JRenameNode) {
			return (JRenameNode) renameNode;
		}
		return resolveRenameNode(event.getNode());
	}

	private @NotNull JRenameNode resolveRenameNode(ICodeNodeRef nodeRef) {
		JadxDecompiler decompiler = mainWindow.getWrapper().getDecompiler();
		JavaNode javaNode = decompiler.getJavaNodeByRef(nodeRef);
		if (javaNode != null) {
			JNode node = mainWindow.getCacheObject().getNodeCache().makeFrom(javaNode);
			if (node instanceof JRenameNode) {
				return (JRenameNode) node;
			}
		}
		throw new JadxRuntimeException("Failed to resolve node: " + nodeRef);
	}

	private void processRename(JRenameNode node, String newName, boolean resetName, Set<ICodeRename> renames) {
		ICodeRename rename = node.buildCodeRename(newName, renames);
		renames.remove(rename);
		if (resetName || newName.isEmpty()) {
			node.removeAlias();
		} else {
			renames.add(rename);
		}
	}

	private void updateCodeRenames(Consumer<Set<ICodeRename>> updater) {
		JadxProject project = mainWindow.getProject();
		JadxCodeData codeData = project.getCodeData();
		if (codeData == null) {
			codeData = new JadxCodeData();
		}
		Set<ICodeRename> set = new HashSet<>(codeData.getRenames());
		updater.accept(set);
		List<ICodeRename> list = new ArrayList<>(set);
		Collections.sort(list);
		codeData.setRenames(list);
		project.setCodeData(codeData);
	}

	private void refreshState(List<JRenameNode> nodes, long timeStarted, boolean showDialogs, @Nullable Runnable onFinish) {
		List<JavaNode> toUpdate = new ArrayList<>();
		for (JRenameNode node : nodes) {
			node.addUpdateNodes(toUpdate);
		}

		JNodeCache nodeCache = mainWindow.getCacheObject().getNodeCache();
		Set<JClass> updatedTopClasses = toUpdate
				.stream()
				.map(JavaNode::getTopParentClass)
				.map(nodeCache::makeFrom)
				.filter(Objects::nonNull)
				.collect(Collectors.toSet());

		LOG.debug("Classes to update: {}", updatedTopClasses);
		if (updatedTopClasses.isEmpty()) {
			if (onFinish != null) {
				onFinish.run();
			}
			return;
		}
		mainWindow.getBackgroundExecutor().execute("Refreshing",
				() -> {
					mainWindow.getWrapper().reloadCodeData();
					// Reload all the classes in the background process, rather than using the UI thread for
					// decompilation. We don't just use codeArea.backgroundRefreshClass because it would spawn a
					// separate background process, whereas we would like it to happen in this one.
					for (JadxContentPanel tab : mainWindow.getTabbedPane().getTabs()) {
						ITreeNode tabNode = tab.getNode();
						if (tabNode instanceof JClass) {
							JClass rootClass = ((JClass) tabNode).getRootClass();
							if (updatedTopClasses.contains(rootClass)) {
								rootClass.reload(mainWindow.getCacheObject());
							}
						}
					}
					UiUtils.uiRunAndWait(() -> refreshTabs(mainWindow.getTabbedPane(), updatedTopClasses));
					refreshClasses(updatedTopClasses);
					LOG.debug("Finished rename, took " + (System.nanoTime() - timeStarted) + " ns");
				},
				(status) -> {
					try {
						if (status == TaskStatus.CANCEL_BY_MEMORY && showDialogs) {
							mainWindow.showHeapUsageBar();
							UiUtils.errorMessage(mainWindow, NLS.str("message.memoryLow"));
						}
						for (JRenameNode node : nodes) {
							node.reload(mainWindow);
						}
					} finally {
						if (onFinish != null) {
							onFinish.run();
						}
					}
				});
	}

	private void refreshClasses(Set<JClass> updatedTopClasses) {
		CacheObject cache = mainWindow.getCacheObject();
		if (updatedTopClasses.size() < 10) {
			// small batch => reload
			LOG.debug("Classes to reload: {}", updatedTopClasses.size());
			for (JClass cls : updatedTopClasses) {
				try {
					cls.reload(cache);
				} catch (Exception e) {
					LOG.error("Failed to reload class: {}", cls.getFullName(), e);
				}
			}
		} else {
			// big batch => unload
			LOG.debug("Classes to unload: {}", updatedTopClasses.size());
			for (JClass cls : updatedTopClasses) {
				try {
					cls.unload(cache);
				} catch (Exception e) {
					LOG.error("Failed to unload class: {}", cls.getFullName(), e);
				}
			}
		}
	}

	private void refreshTabs(TabbedPane tabbedPane, Set<JClass> updatedClasses) {
		for (JadxContentPanel tab : tabbedPane.getTabs()) {
			ITreeNode node = tab.getNode();
			if (node instanceof JClass) {
				JClass rootClass = ((JClass) node).getRootClass();
				if (updatedClasses.remove(rootClass)) {
					ClassCodeContentPanel contentPanel = (ClassCodeContentPanel) tab;
					CodeArea codeArea = (CodeArea) contentPanel.getJavaCodePanel().getCodeArea();
					codeArea.refreshClass(true);
				}
			}
		}
	}
}
