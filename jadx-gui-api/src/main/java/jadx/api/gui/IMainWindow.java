package jadx.api.gui;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import javax.swing.JComponent;

import jadx.api.gui.tree.IJadxTree;

/**
 * Main access point to all Jadx-GUI objects and services
 */
public interface IMainWindow {
	IJadxSettings getSettings();

	IJadxTree getTree();

	/**
	 * Add zoom action listener and change font accordingly.
	 * Before use set font from jadx settings into a component.
	 * On font change 'update' method will be called.
	 */
	void registerZoomActions(JComponent component, Runnable update);

	/**
	 * Open input files or a {@code .jadx} project without showing dialogs, failing if the current
	 * project has unsaved changes.
	 *
	 * @param paths input file paths or a single {@code .jadx} project path
	 * @return future completed when loading finishes, or failed on error
	 */
	default CompletableFuture<Void> openProject(List<Path> paths) {
		return openProject(paths, UnsavedChangesPolicy.FAIL);
	}

	/**
	 * Open input files or a {@code .jadx} project without showing dialogs.
	 *
	 * @param paths          input file paths or a single {@code .jadx} project path
	 * @param unsavedChanges how to handle unsaved changes in the current project
	 * @return future completed when loading finishes, or failed on error
	 */
	CompletableFuture<Void> openProject(List<Path> paths, UnsavedChangesPolicy unsavedChanges);

	/**
	 * Save the current project to its selected project file without showing dialogs.
	 *
	 * @return future completed when saving finishes, or failed if no project file is selected
	 */
	CompletableFuture<Void> saveProject();

	/**
	 * Save the current project to the given path without showing dialogs (appending {@code .jadx} if
	 * missing).
	 *
	 * @param path target {@code .jadx} project path
	 * @return future completed when saving finishes, or failed on invalid path or I/O error
	 */
	CompletableFuture<Void> saveProjectAs(Path path);

	/**
	 * Close the current project and start a fresh empty project without showing dialogs, failing if
	 * the current project has unsaved changes. Never closes the main window.
	 *
	 * @return future completed when the project is closed
	 */
	default CompletableFuture<Void> closeProject() {
		return closeProject(UnsavedChangesPolicy.FAIL);
	}

	/**
	 * Close the current project and start a fresh empty project without showing dialogs. Never closes
	 * the main window.
	 *
	 * @param unsavedChanges how to handle unsaved changes in the current project
	 * @return future completed when the project is closed
	 */
	CompletableFuture<Void> closeProject(UnsavedChangesPolicy unsavedChanges);

	/**
	 * Return an unmodifiable snapshot of the recent project paths.
	 */
	List<Path> getRecentProjects();
}
