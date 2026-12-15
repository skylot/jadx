package jadx.gui.plugins.review;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JOptionPane;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;

import jadx.api.plugins.events.types.ReloadProject;
import jadx.commons.app.JadxCommonFiles;
import jadx.core.utils.Utils;
import jadx.core.utils.files.FileUtils;
import jadx.gui.logs.LogOptions;
import jadx.gui.ui.MainWindow;
import jadx.gui.utils.NLS;
import jadx.gui.utils.UiUtils;
import jadx.plugins.tools.JadxPluginsTools;
import jadx.plugins.tools.PluginInstallCanceledException;
import jadx.plugins.tools.PluginNotCompatibleException;
import jadx.plugins.tools.data.JadxPluginMetadata;

public class PluginInstaller {
	private static final Logger LOG = LoggerFactory.getLogger(PluginInstaller.class);

	private static final Path REVIEW_DIR = JadxCommonFiles.getCacheDir().resolve("plugin-review");

	private final MainWindow mainWindow;

	public PluginInstaller(MainWindow mainWindow) {
		this.mainWindow = mainWindow;
	}

	/**
	 * Install latest compatible version
	 */
	public void install(String locationId) {
		runInstall(() -> JadxPluginsTools.getInstance().installPlugins(locationId, this::confirmDependency), null);
	}

	/**
	 * Install only this version
	 */
	public void install(JadxPluginMetadata version) {
		runInstall(() -> {
			Path dir = newDownloadDir();
			try {
				JadxPluginsTools tools = JadxPluginsTools.getInstance();
				Path file = tools.download(version, dir);
				return tools.installFile(file, version.getLocationId(), version.getVersion(), this::confirmDependency);
			} finally {
				FileUtils.deleteDirIfExists(dir);
			}
		}, null);
	}

	public void install(PluginReview review, Runnable onInstall) {
		runInstall(() -> JadxPluginsTools.getInstance().installFile(
				review.getFile(), review.getLocationId(), review.getVersion(), this::confirmDependency), onInstall);
	}

	/**
	 * Download plugin without loading it and open in current window for review
	 */
	public void review(JadxPluginMetadata version, String title) {
		mainWindow.closeSettings();
		AtomicReference<Path> downloaded = new AtomicReference<>();
		mainWindow.getBackgroundExecutor().execute(NLS.str("plugin_install.task.download"),
				() -> {
					try {
						deleteOldReviewFiles();
						downloaded.set(JadxPluginsTools.getInstance().download(version, newDownloadDir()));
					} catch (Exception e) {
						LOG.error("Plugin download failed", e);
						mainWindow.showLogViewer(LogOptions.forLevel(Level.ERROR));
					}
				},
				status -> {
					Path file = downloaded.get();
					if (file != null) {
						mainWindow.openPluginReview(new PluginReview(file, version.getLocationId(), version.getVersion(), title));
					}
				});
	}

	/**
	 * Ask before missing dependency plugin download, can be called from background thread
	 */
	public boolean confirmDependency(JadxPluginMetadata plugin, String dependency, String location) {
		String pluginName = Utils.getOrElse(plugin.getName(), plugin.getPluginId());
		AtomicBoolean confirmed = new AtomicBoolean(false);
		UiUtils.uiRunAndWait(() -> {
			int answer = JOptionPane.showConfirmDialog(mainWindow,
					NLS.str("plugin_install.dependency", pluginName, dependency, location),
					NLS.str("plugin_install.title"),
					JOptionPane.YES_NO_OPTION,
					JOptionPane.WARNING_MESSAGE);
			confirmed.set(answer == JOptionPane.YES_OPTION);
		});
		return confirmed.get();
	}

	private void runInstall(Callable<List<JadxPluginMetadata>> installTask, @Nullable Runnable onInstall) {
		mainWindow.getBackgroundExecutor().execute(NLS.str("preferences.plugins.task.installing"), () -> {
			try {
				List<JadxPluginMetadata> installed = installTask.call();
				for (JadxPluginMetadata metadata : installed) {
					LOG.info("Plugin installed: {}", metadata);
					mainWindow.getGuiPluginsManager().scheduleGlobalUnload(metadata.getPluginId());
					mainWindow.getGuiPluginsManager().scheduleGlobalLoad(metadata.getPluginId());
				}
				if (onInstall != null) {
					UiUtils.uiRunAndWait(onInstall);
				}
				mainWindow.events().send(ReloadProject.EVENT);
			} catch (PluginInstallCanceledException e) {
				LOG.info("Plugin install canceled: {}", e.getMessage());
			} catch (PluginNotCompatibleException e) {
				LOG.warn("Plugin install failed: {}", e.getMessage());
				UiUtils.uiRun(() -> JOptionPane.showMessageDialog(mainWindow,
						NLS.str("plugin_install.not_compatible", e.getRequiredVersion(), e.getJadxVersion()),
						NLS.str("plugin_install.title"),
						JOptionPane.WARNING_MESSAGE));
			} catch (Exception e) {
				LOG.error("Plugin install failed", e);
				mainWindow.showLogViewer(LogOptions.forLevel(Level.ERROR));
			}
		});
	}

	private static Path newDownloadDir() {
		return REVIEW_DIR.resolve(UUID.randomUUID().toString());
	}

	/**
	 * Remove review files left from previous runs
	 */
	public static void deleteReviewFiles() {
		deleteReviewFiles(null);
	}

	/**
	 * Review file is an input of opened project, so remove only files from previous reviews
	 */
	private void deleteOldReviewFiles() {
		PluginReview current = mainWindow.getProject().getPluginReview();
		deleteReviewFiles(current != null ? current.getFile().getParent() : null);
	}

	private static void deleteReviewFiles(@Nullable Path keepDir) {
		if (!Files.isDirectory(REVIEW_DIR)) {
			return;
		}
		for (Path dir : FileUtils.listFiles(REVIEW_DIR)) {
			if (!dir.equals(keepDir)) {
				FileUtils.deleteDirIfExists(dir);
			}
		}
	}
}
