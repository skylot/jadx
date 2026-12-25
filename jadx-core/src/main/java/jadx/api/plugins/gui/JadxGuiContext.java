package jadx.api.plugins.gui;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.KeyStroke;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import jadx.api.gui.tree.ITreeNode;
import jadx.api.metadata.ICodeNodeRef;

public interface JadxGuiContext {

	/**
	 * Run code in UI Thread
	 */
	void uiRun(Runnable runnable);

	/**
	 * Add global menu entry ('Plugins' section)
	 */
	void addMenuAction(String name, Runnable action);

	/**
	 * Add code viewer popup menu entry
	 *
	 * @param name       entry title
	 * @param enabled    check if entry should be enabled, called on popup creation
	 * @param keyBinding optional assigned keybinding {@link KeyStroke#getKeyStroke(String)}
	 */
	void addPopupMenuAction(String name,
			@Nullable Function<ICodeNodeRef, Boolean> enabled,
			@Nullable String keyBinding,
			Consumer<ICodeNodeRef> action);

	/**
	 * Add popup menu entry for tree node
	 *
	 * @param name         entry title
	 * @param addPredicate check if entry should be added for provided node, called on popup creation
	 */
	@ApiStatus.Experimental
	void addTreePopupMenuEntry(String name, Predicate<ITreeNode> addPredicate, Consumer<ITreeNode> action);

	/**
	 * Attach new key binding to main window
	 *
	 * @param id         unique ID string
	 * @param keyBinding keybinding string {@link KeyStroke#getKeyStroke(String)}
	 * @param action     runnable action
	 * @return false if already registered
	 */
	boolean registerGlobalKeyBinding(String id, String keyBinding, Runnable action);

	void copyToClipboard(String str);

	/**
	 * Access to GUI settings
	 */
	JadxGuiSettings settings();

	/**
	 * Main window component.
	 * Can be used as a parent for creating new windows or dialogs.
	 */
	JFrame getMainFrame();

	/**
	 * Load SVG icon from jadx resources.
	 * All available icons can be found in "jadx-gui/src/main/resources/icons".
	 * Method is thread-safe.
	 *
	 * @param name short name in form: "category/iconName", example: "nodes/publicClass"
	 * @return loaded and cached icon, if icon not found returns default icon: "ui/error"
	 */
	ImageIcon getSVGIcon(String name);

	ICodeNodeRef getNodeUnderCaret();

	ICodeNodeRef getNodeUnderMouse();

	ICodeNodeRef getEnclosingNodeUnderCaret();

	ICodeNodeRef getEnclosingNodeUnderMouse();

	/**
	 * Jump to a code ref
	 *
	 * @return if successfully jumped to the code ref
	 */
	boolean open(ICodeNodeRef ref);

	/**
	 * Open usage dialog for a node
	 */
	void openUsageDialog(ICodeNodeRef ref);

	/**
	 * Reload code in active tab
	 */
	void reloadActiveTab();

	/**
	 * Reload code in all open tabs
	 */
	void reloadAllTabs();

	/**
	 * Save node rename in a project and run all needed UI updates
	 */
	void applyNodeRename(ICodeNodeRef node);

	/**
	 * Apply multiple node renames or resets in a single project update and refresh without showing
	 * dialogs.
	 *
	 * @param requests rename or reset requests to apply
	 * @return future completed with the applied count and any per-node failures after refresh finishes
	 */
	default CompletableFuture<BatchRenameResult> applyNodeRenames(List<BatchRenameRequest> requests) {
		return CompletableFuture.failedFuture(new UnsupportedOperationException("Batch rename is not supported"));
	}
}
