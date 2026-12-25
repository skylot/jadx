package jadx.api.gui;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

import javax.swing.JComponent;

import org.jetbrains.annotations.Nullable;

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
	 * Open a mappings file in the current project without showing dialogs and reload the project.
	 *
	 * @param path     path to the mappings file or directory
	 * @param format   mapping format name (enum name like {@code "PROGUARD_FILE"} or display name like
	 *                 {@code "ProGuard file"}), or {@code null} to auto-detect from {@code path}
	 * @param inverted whether to invert the mappings when loading
	 * @return future completed when project reload finishes, or failed on invalid input
	 */
	CompletableFuture<Void> openMappings(Path path, @Nullable String format, boolean inverted);

	/**
	 * Save renames to the current project's mappings file without showing dialogs.
	 *
	 * @return future completed when saving finishes, or failed if no mappings file is open or export
	 *         fails
	 */
	CompletableFuture<Void> saveMappings();

	/**
	 * Save renames to the specified mappings file and format without showing dialogs,
	 * and set it as the current project's mappings file.
	 *
	 * @param path   target file or directory path
	 * @param format mapping format name (enum name like {@code "PROGUARD_FILE"} or display name like
	 *               {@code "ProGuard file"})
	 * @return future completed when saving finishes, or failed on invalid input or export failure
	 */
	CompletableFuture<Void> saveMappingsAs(Path path, String format);

	/**
	 * Close the current mappings file, remove it from the project, and reload the project.
	 *
	 * @return future completed when project reload finishes
	 */
	CompletableFuture<Void> closeMappings();
}
