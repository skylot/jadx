package jadx.gui.ui.tab;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.JavaClass;
import jadx.api.gui.tree.ITreeNode;
import jadx.api.metadata.ICodeAnnotation;
import jadx.api.metadata.ICodeNodeRef;
import jadx.api.metadata.annotations.NodeDeclareRef;
import jadx.gui.jobs.SimpleTask;
import jadx.gui.jobs.TaskWithExtraOnFinish;
import jadx.gui.treemodel.JClass;
import jadx.gui.treemodel.JNode;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.codearea.EditorViewState;
import jadx.gui.utils.JumpPosition;
import jadx.gui.utils.UiUtils;

public class TabsController {
	private static final Logger LOG = LoggerFactory.getLogger(TabsController.class);

	private final MainWindow mainWindow;
	private final Map<ITreeNode, TabBlueprint> tabsMap = new HashMap<>();
	private final List<ITabStatesListener> listeners = new ArrayList<>();

	private boolean forceClose;
	private @Nullable TabBlueprint selectedTab;

	public TabsController(MainWindow mainWindow) {
		this.mainWindow = mainWindow;
		if (UiUtils.JADX_GUI_DEBUG) {
			addListener(new LogTabStates());
		}
	}

	public MainWindow getMainWindow() {
		return mainWindow;
	}

	public void addListener(ITabStatesListener listener) {
		listeners.add(listener);
	}

	public void removeListener(ITabStatesListener listener) {
		listeners.remove(listener);
	}

	public @Nullable TabBlueprint getTabByNode(ITreeNode node) {
		return tabsMap.get(node);
	}

	public TabBlueprint openTab(ITreeNode node) {
		return openTab(node, false, false);
	}

	public TabBlueprint openTab(ITreeNode node, boolean hidden, boolean preview) {
		if (!node.hasContent()) {
			LOG.warn("Can't open tab for node without content, node: {}", node);
		}
		TabBlueprint blueprint = getTabByNode(node);
		if (blueprint == null) {
			TabBlueprint newBlueprint = new TabBlueprint(node);
			newBlueprint.setHidden(hidden);
			newBlueprint.setPreviewTab(preview);
			tabsMap.put(node, newBlueprint);
			listeners.forEach(l -> l.onTabOpen(newBlueprint));
			if (hidden) {
				listeners.forEach(l -> l.onTabVisibilityChange(newBlueprint));
			}
			blueprint = newBlueprint;
		}
		setTabHiddenInternal(blueprint, hidden);
		if (!blueprint.isCreated()) {
			LOG.warn("No content panel for node: {}", node);
			closeTabForce(blueprint);
		}
		return blueprint;
	}

	public TabBlueprint previewTab(ITreeNode node) {
		TabBlueprint blueprint = getPreviewTab();
		if (blueprint != null) {
			closeTab(blueprint.getNode());
		}
		return openTab(node, false, true);
	}

	public void selectTab(ITreeNode node) {
		selectTab(node, false);
	}

	public void selectTab(ITreeNode node, boolean fromTree) {
		if (selectedTab != null && selectedTab.getNode() == node) {
			// already selected
			return;
		}
		if (mainWindow.getSettings().isEnablePreviewTab() && fromTree) {
			selectedTab = previewTab(node);
		} else {
			selectedTab = openTab(node);
		}
		listeners.forEach(l -> l.onTabSelect(selectedTab));
	}

	public void deselectTab() {
		if (selectedTab != null) {
			selectedTab = null;
			listeners.forEach(ITabStatesListener::onTabDeselect);
		}
	}

	/**
	 * Jump to node definition
	 */
	public void codeJump(JNode node) {
		codeJump(node, false);
	}

	/**
	 * Jump to node definition
	 */
	public void codeJump(JNode node, boolean fromTree) {
		JClass parentCls = node.getJParent();
		if (parentCls != null) {
			// handle jump to inner class, method or field:
			// - load parent
			// - search position and jump to it
			JavaClass cls = node.getJParent().getCls();
			JavaClass origTopCls = cls.getOriginalTopParentClass();
			JavaClass codeParent = cls.getTopParentClass();
			if (!Objects.equals(codeParent, origTopCls)) {
				JClass jumpCls = mainWindow.getCacheObject().getNodeCache().makeFrom(codeParent);
				loadCodeWithUIAction(jumpCls, () -> jumpToInnerClass(node, codeParent, jumpCls, fromTree));
				return;
			}
		}
		JClass clsRootClass = node.getRootClass();
		if (clsRootClass == null) {
			// not a class, select tab (without position scroll)
			selectTab(node, fromTree);
			return;
		}
		loadCodeWithUIAction(clsRootClass, () -> codeJump(new JumpPosition(node), fromTree));
	}

	private void loadCodeWithUIAction(JClass cls, Runnable action) {
		SimpleTask loadTask = cls.getLoadTask();
		if (loadTask == null) {
			// already loaded
			UiUtils.uiRun(action);
			return;
		}
		mainWindow.getBackgroundExecutor().execute(new TaskWithExtraOnFinish(loadTask, action));
	}

	/**
	 * Search and jump to original node in jumpCls
	 */
	private void jumpToInnerClass(JNode node, JavaClass codeParent, JClass jumpCls, boolean fromTree) {
		codeParent.getCodeInfo().getCodeMetadata().searchDown(0, (pos, ann) -> {
			if (ann.getAnnType() == ICodeAnnotation.AnnType.DECLARATION) {
				ICodeNodeRef declNode = ((NodeDeclareRef) ann).getNode();
				if (declNode.equals(node.getJavaNode().getCodeNodeRef())) {
					codeJump(new JumpPosition(jumpCls, pos), fromTree);
					return true;
				}
			}
			return null;
		});
	}

	public void codeJump(JumpPosition pos) {
		codeJump(pos, false);
	}

	/**
	 * Prefer {@link TabsController#codeJump(JNode)} method
	 */
	public void codeJump(JumpPosition pos, boolean fromTree) {
		JumpPosition currentPosition = mainWindow.getTabbedPane().getCurrentPosition();
		if (selectedTab == null || selectedTab.getNode() != pos.getNode()) {
			selectTab(pos.getNode(), fromTree);
		}
		listeners.forEach(l -> l.onTabCodeJump(selectedTab, currentPosition, pos));
	}

	public void smaliJump(JClass cls, int pos, boolean debugMode) {
		selectTab(cls);
		TabBlueprint blueprint = getTabByNode(cls);
		listeners.forEach(l -> l.onTabSmaliJump(blueprint, pos, debugMode));
	}

	public void closeTab(ITreeNode node) {
		closeTab(node, false);
	}

	public void closeTab(ITreeNode node, boolean considerPins) {
		TabBlueprint blueprint = getTabByNode(node);
		if (blueprint != null) {
			closeTab(blueprint, considerPins);
		}
	}

	public void closeTab(TabBlueprint blueprint, boolean considerPins) {
		if (forceClose) {
			closeTabForce(blueprint);
			return;
		}
		if (!considerPins || !blueprint.isPinned()) {
			if (!blueprint.isReferenced()) {
				closeTabForce(blueprint);
			} else {
				closeTabSoft(blueprint);
			}
		}
	}

	/**
	 * Close all tabs with matching nodes, including pinned and bookmarked
	 */
	public void closeTabs(Predicate<ITreeNode> nodeFilter) {
		for (TabBlueprint tab : getTabs()) {
			if (nodeFilter.test(tab.getNode())) {
				closeTabForce(tab);
			}
		}
	}

	/**
	 * Removes Tab from everywhere
	 */
	private void closeTabForce(TabBlueprint blueprint) {
		listeners.forEach(l -> l.onTabClose(blueprint));
		tabsMap.remove(blueprint.getNode());
	}

	/**
	 * Hides Tab from TabbedPane
	 */
	private void closeTabSoft(TabBlueprint blueprint) {
		setTabHidden(blueprint.getNode(), true);
	}

	public void setTabPositionFirst(ITreeNode node) {
		TabBlueprint blueprint = openTab(node);
		listeners.forEach(l -> l.onTabPositionFirst(blueprint));
	}

	public void setTabPinned(ITreeNode node, boolean pinned) {
		TabBlueprint blueprint = openTab(node);
		setTabPinnedInternal(blueprint, pinned);
	}

	public void setTabPinnedInternal(TabBlueprint blueprint, boolean pinned) {
		if (blueprint.isPinned() != pinned) {
			blueprint.setPreviewTab(false);
			blueprint.setPinned(pinned);
			listeners.forEach(l -> l.onTabPinChange(blueprint));
		}
	}

	public void setTabBookmarked(ITreeNode node, boolean bookmarked) {
		TabBlueprint blueprint = openTab(node);
		setTabBookmarkedInternal(blueprint, bookmarked);
	}

	private void setTabBookmarkedInternal(TabBlueprint blueprint, boolean bookmarked) {
		if (blueprint.isBookmarked() != bookmarked) {
			blueprint.setPreviewTab(false);
			blueprint.setBookmarked(bookmarked);
			listeners.forEach(l -> l.onTabBookmarkChange(blueprint));
			removeTabIfNotReferenced(blueprint);
		}
	}

	public void setTabHidden(ITreeNode node, boolean hidden) {
		TabBlueprint blueprint = getTabByNode(node);
		setTabHiddenInternal(blueprint, hidden);
	}

	private void setTabHiddenInternal(@Nullable TabBlueprint blueprint, boolean hidden) {
		if (blueprint != null && blueprint.isHidden() != hidden) {
			blueprint.setPreviewTab(false);
			blueprint.setHidden(hidden);
			listeners.forEach(l -> l.onTabVisibilityChange(blueprint));
		}
	}

	public void setTabPreview(ITreeNode node, boolean isPreview) {
		TabBlueprint blueprint = getTabByNode(node);
		setTabPreviewInternal(blueprint, isPreview);
	}

	private void setTabPreviewInternal(@Nullable TabBlueprint blueprint, boolean isPreview) {
		if (blueprint != null && blueprint.isPreviewTab() != isPreview) {
			blueprint.setPreviewTab(isPreview);
			listeners.forEach(l -> l.onTabPreviewChange(blueprint));
		}
	}

	private void removeTabIfNotReferenced(TabBlueprint blueprint) {
		if (blueprint.isHidden() && !blueprint.isReferenced()) {
			tabsMap.remove(blueprint.getNode());
		}
	}

	public void closeAllTabs() {
		closeAllTabs(false);
	}

	public void forceCloseAllTabs() {
		forceClose = true;
		closeAllTabs();
		forceClose = false;
		selectedTab = null;
	}

	public boolean isForceClose() {
		return forceClose;
	}

	public void closeAllTabs(boolean considerPins) {
		List.copyOf(tabsMap.values()).forEach(t -> closeTab(t.getNode(), considerPins));
	}

	public void unpinAllTabs() {
		tabsMap.values().forEach(t -> setTabPinned(t.getNode(), false));
	}

	public void unbookmarkAllTabs() {
		tabsMap.values().forEach(t -> setTabBookmarked(t.getNode(), false));
	}

	public TabBlueprint getSelectedTab() {
		return selectedTab;
	}

	public List<TabBlueprint> getTabs() {
		return List.copyOf(tabsMap.values());
	}

	public List<TabBlueprint> getOpenTabs() {
		return List.copyOf(tabsMap.values());
	}

	public List<TabBlueprint> getPinnedTabs() {
		return tabsMap.values().stream()
				.filter(TabBlueprint::isPinned)
				.collect(Collectors.toUnmodifiableList());
	}

	public List<TabBlueprint> getBookmarkedTabs() {
		return tabsMap.values().stream()
				.filter(TabBlueprint::isBookmarked)
				.collect(Collectors.toUnmodifiableList());
	}

	public @Nullable TabBlueprint getPreviewTab() {
		return tabsMap.values().stream()
				.filter(TabBlueprint::isPreviewTab)
				.findFirst()
				.orElse(null);
	}

	public void restoreEditorViewState(EditorViewState viewState) {
		ITreeNode node = viewState.getNode();
		TabBlueprint blueprint = openTab(node, viewState.isHidden(), viewState.isPreviewTab());
		setTabPinnedInternal(blueprint, viewState.isPinned());
		setTabBookmarkedInternal(blueprint, viewState.isBookmarked());
		listeners.forEach(l -> l.onTabRestore(blueprint, viewState));
		if (viewState.isActive()) {
			selectTab(node);
		}
	}

	public void notifyRestoreEditorViewStateDone() {
		if (selectedTab == null && !tabsMap.isEmpty()) {
			ITreeNode node = tabsMap.values().iterator().next().getNode();
			LOG.warn("No active tab found, select {}", node); // TODO: find the reason of this issue
			selectTab(node);
		}
		listeners.forEach(ITabStatesListener::onTabsRestoreDone);
	}

	public List<EditorViewState> getEditorViewStates() {
		List<TabBlueprint> reorderedTabs = new ArrayList<>(tabsMap.values());
		listeners.forEach(l -> l.onTabsReorder(reorderedTabs));
		List<EditorViewState> states = new ArrayList<>();
		for (TabBlueprint blueprint : reorderedTabs) {
			states.add(getEditorViewState(blueprint));
		}
		return states;
	}

	public EditorViewState getEditorViewState(TabBlueprint blueprint) {
		EditorViewState viewState = new EditorViewState(blueprint.getNode());
		listeners.forEach(l -> l.onTabSave(blueprint, viewState));
		viewState.setActive(blueprint == selectedTab);
		viewState.setPinned(blueprint.isPinned());
		viewState.setBookmarked(blueprint.isBookmarked());
		viewState.setHidden(blueprint.isHidden());
		viewState.setPreviewTab(blueprint.isPreviewTab());
		return viewState;
	}
}
