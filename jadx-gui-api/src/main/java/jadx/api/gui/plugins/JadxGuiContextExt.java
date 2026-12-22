package jadx.api.gui.plugins;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;

import javax.swing.JComponent;

import jadx.api.gui.IMainWindow;
import jadx.api.gui.dock.DockableOptions;
import jadx.api.gui.dock.JadxDockable;
import jadx.api.gui.task.TaskProgress;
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
	 * Run a background task shown in the GUI progress panel.
	 * The task is canceled automatically when the user cancels it, the project closes,
	 * or the returned future is canceled.
	 * Safe to call from any thread.
	 */
	<T> CompletableFuture<T> runBackgroundTask(String title, Function<TaskProgress, T> task);
}
