package jadx.api.gui.plugins;

import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.swing.JComponent;

import org.jetbrains.annotations.Nullable;

import jadx.api.gui.IMainWindow;
import jadx.api.gui.code.IContentStatePersist;
import jadx.api.gui.dock.DockableOptions;
import jadx.api.gui.dock.JadxDockable;
import jadx.api.gui.editor.EditorState;
import jadx.api.gui.task.IBackgroundExecutor;
import jadx.api.gui.tree.ITreeNode;
import jadx.api.plugins.gui.JadxGuiContext;
import jadx.api.plugins.options.JadxPluginOptions;

/**
 * Jadx-gui extended API
 */
public interface JadxGuiContextExt extends JadxGuiContext {

	/**
	 * Access to all UI related objects and services
	 */
	IMainWindow getMainWindow();

	/**
	 * Allow to register options from global scope plugins
	 */
	void registerOptions(JadxPluginOptions options);

	/**
	 * Add dockable panel to main window.
	 * Panel position is saved between runs.
	 *
	 * @param content panel content, created on first show
	 */
	JadxDockable addDockable(DockableOptions options, Supplier<JComponent> content);

	/**
	 * Add popup menu entry for tree node
	 *
	 * @param name         entry title
	 * @param addPredicate check if entry should be added for provided node, called on popup creation
	 */
	void addTreePopupMenuEntry(String name, Predicate<ITreeNode> addPredicate, Consumer<ITreeNode> action);

	/**
	 * Register adapter to save and restore tab state for custom tree nodes
	 */
	void registerTabStatePersistAdapter(IContentStatePersist tabStatePersist);

	/**
	 * Get a read-only snapshot of the active code editor's selection and caret state.
	 * Returns {@code null} if no code editor tab is active.
	 * Safe to call from any thread (reads on the Swing EDT when needed).
	 */
	@Nullable
	EditorState getActiveEditorState();

	/**
	 * Access to GUI background task executor.
	 */
	IBackgroundExecutor getBackgroundExecutor();
}
