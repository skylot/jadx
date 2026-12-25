package jadx.gui.plugins.mappings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Stream;

import javax.swing.Action;
import javax.swing.JFileChooser;
import javax.swing.JMenu;
import javax.swing.JOptionPane;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.mappingio.MappingReader;
import net.fabricmc.mappingio.format.MappingFormat;

import jadx.api.args.UserRenamesMappingsMode;
import jadx.api.gui.code.JadxContentPanel;
import jadx.api.plugins.utils.CommonFileUtils;
import jadx.core.dex.nodes.RootNode;
import jadx.core.utils.Utils;
import jadx.gui.jobs.TaskStatus;
import jadx.gui.settings.JadxProject;
import jadx.gui.settings.JadxSettings;
import jadx.gui.treemodel.JNode;
import jadx.gui.treemodel.JRoot;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.filedialog.FileDialogWrapper;
import jadx.gui.ui.filedialog.FileOpenMode;
import jadx.gui.ui.tab.TabbedPane;
import jadx.gui.utils.NLS;
import jadx.gui.utils.UiUtils;
import jadx.gui.utils.ui.ActionHandler;
import jadx.plugins.mappings.RenameMappingsOptions;
import jadx.plugins.mappings.save.MappingExporter;

public class RenameMappingsGui {
	private static final Logger LOG = LoggerFactory.getLogger(RenameMappingsGui.class);

	private final MainWindow mainWindow;

	private boolean renamesChanged = false;
	private JInputMapping mappingNode;

	private transient JMenu openMappingsMenu;
	private transient Action saveMappingsAction;
	private transient JMenu saveMappingsAsMenu;
	private transient Action closeMappingsAction;

	public RenameMappingsGui(MainWindow mainWindow) {
		this.mainWindow = mainWindow;
		mainWindow.addLoadListener(this::onLoad);
		mainWindow.addTreeUpdateListener(this::treeUpdate);
	}

	public void addMenuActions(JMenu menu) {
		openMappingsMenu = new JMenu(NLS.str("file.open_mappings"));
		openMappingsMenu.add(new ActionHandler(ev -> openMappings(MappingFormat.PROGUARD_FILE, true))
				.withNameAndDesc("Proguard (inverted)"));
		openMappingsMenu.add(new ActionHandler(ev -> openMappings(MappingFormat.PROGUARD_FILE, false)).withNameAndDesc("Proguard"));

		saveMappingsAction = new ActionHandler(this::saveMappings).withNameAndDesc(NLS.str("file.save_mappings"));

		saveMappingsAsMenu = new JMenu(NLS.str("file.save_mappings_as"));

		for (MappingFormat mappingFormat : MappingFormat.values()) {
			if (mappingFormat != MappingFormat.PROGUARD_FILE) {
				openMappingsMenu.add(new ActionHandler(ev -> openMappings(mappingFormat, false))
						.withNameAndDesc(mappingFormat.name));
			}
			saveMappingsAsMenu.add(new ActionHandler(ev -> saveMappingsAs(mappingFormat))
					.withNameAndDesc(mappingFormat.name));
		}

		closeMappingsAction = new ActionHandler(ev -> closeMappingsAndRemoveFromProject())
				.withNameAndDesc(NLS.str("file.close_mappings"));

		menu.addSeparator();
		menu.add(openMappingsMenu);
		menu.add(saveMappingsAction);
		menu.add(saveMappingsAsMenu);
		menu.add(closeMappingsAction);
	}

	private boolean onLoad(boolean loaded) {
		renamesChanged = false;
		mappingNode = null;
		if (loaded) {
			RootNode rootNode = mainWindow.getWrapper().getRootNode();
			rootNode.registerCodeDataUpdateListener(codeData -> onRename());
		} else {
			// project or window close
			JadxProject project = mainWindow.getProject();
			JadxSettings settings = mainWindow.getSettings();
			if (project.getMappingsPath() != null
					&& settings.getUserRenamesMappingsMode() == UserRenamesMappingsMode.READ_AND_AUTOSAVE_BEFORE_CLOSING) {
				saveMappingsBeforeClose();
			}
		}
		return false;
	}

	private void onRename() {
		JadxProject project = mainWindow.getProject();
		JadxSettings settings = mainWindow.getSettings();
		if (project.getMappingsPath() != null
				&& settings.getUserRenamesMappingsMode() == UserRenamesMappingsMode.READ_AND_AUTOSAVE_EVERY_CHANGE) {
			saveMappings();
		} else {
			renamesChanged = true;
			UiUtils.uiRun(mainWindow::update);
		}
	}

	public void onUpdate(boolean loaded) {
		JadxProject project = mainWindow.getProject();
		openMappingsMenu.setEnabled(loaded);
		saveMappingsAction.setEnabled(loaded && renamesChanged && project.getMappingsPath() != null);
		saveMappingsAsMenu.setEnabled(loaded);
		closeMappingsAction.setEnabled(project.getMappingsPath() != null);
	}

	private void treeUpdate(JRoot treeRoot) {
		if (mappingNode != null) {
			// already added
			return;
		}
		Path mappingsPath = mainWindow.getProject().getMappingsPath();
		if (mappingsPath == null) {
			return;
		}
		JNode node = treeRoot.followStaticPath("JInputs");
		JNode currentNode = node.removeNode(n -> n.getClass().equals(JInputMapping.class));
		if (currentNode != null) {
			// close opened tab
			TabbedPane tabbedPane = mainWindow.getTabbedPane();
			JadxContentPanel openedTab = tabbedPane.getTabByNode(currentNode);
			if (openedTab != null) {
				tabbedPane.closeCodePanel(openedTab);
			}
		}
		mappingNode = new JInputMapping(mappingsPath);
		node.add(mappingNode);
	}

	private void openMappings(MappingFormat mappingFormat, boolean inverted) {
		FileDialogWrapper fileDialog = new FileDialogWrapper(mainWindow, FileOpenMode.CUSTOM_OPEN);
		fileDialog.setTitle(NLS.str("file.open_mappings"));
		if (mappingFormat.hasSingleFile()) {
			fileDialog.setFileExtList(Collections.singletonList(mappingFormat.fileExt));
			fileDialog.setSelectionMode(JFileChooser.FILES_ONLY);
		} else {
			fileDialog.setSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		}
		List<Path> selectedPaths = fileDialog.show();
		if (selectedPaths.size() != 1) {
			return;
		}
		applyOpenMappings(selectedPaths.get(0), mappingFormat, inverted, null);
	}

	public CompletableFuture<Void> openMappings(Path filePath, @Nullable String format, boolean inverted) {
		CompletableFuture<Void> future = new CompletableFuture<>();
		if (filePath == null) {
			future.completeExceptionally(new IllegalArgumentException("Mappings path must not be null"));
			return future;
		}
		MappingFormat mappingFormat;
		try {
			mappingFormat = resolveMappingFormat(format, filePath, true);
		} catch (Exception e) {
			future.completeExceptionally(e);
			return future;
		}
		applyOpenMappings(filePath, mappingFormat, inverted, () -> future.complete(null));
		return future;
	}

	private void applyOpenMappings(Path filePath, MappingFormat mappingFormat, boolean inverted, @Nullable Runnable onFinish) {
		LOG.info("Loading mappings from: {}", filePath.toAbsolutePath());
		JadxProject project = mainWindow.getProject();
		project.setMappingsPath(filePath);
		project.updatePluginOptions(options -> {
			options.put(RenameMappingsOptions.FORMAT_OPT, mappingFormat.name());
			options.put(RenameMappingsOptions.INVERT_OPT, inverted ? "yes" : "no");
		});
		mainWindow.reopen(onFinish);
	}

	public void closeMappingsAndRemoveFromProject() {
		closeMappings();
	}

	public CompletableFuture<Void> closeMappings() {
		CompletableFuture<Void> future = new CompletableFuture<>();
		mainWindow.getProject().setMappingsPath(null);
		mainWindow.reopen(() -> future.complete(null));
		return future;
	}

	private void saveMappings() {
		saveMappingsAsync();
	}

	public CompletableFuture<Void> saveMappingsAsync() {
		Path mappingsPath = mainWindow.getProject().getMappingsPath();
		if (mappingsPath == null) {
			CompletableFuture<Void> future = new CompletableFuture<>();
			future.completeExceptionally(new IllegalStateException("No mappings file is currently open"));
			return future;
		}
		MappingFormat mappingFormat;
		try {
			mappingFormat = getCurrentMappingFormat();
		} catch (Exception e) {
			CompletableFuture<Void> future = new CompletableFuture<>();
			future.completeExceptionally(e);
			return future;
		}
		renamesChanged = false;
		return saveInBackground(mappingFormat, mappingsPath, s -> mainWindow.update());
	}

	public CompletableFuture<Void> saveMappingsAs(Path savePath, String format) {
		CompletableFuture<Void> future = new CompletableFuture<>();
		if (savePath == null) {
			future.completeExceptionally(new IllegalArgumentException("Mappings path must not be null"));
			return future;
		}
		MappingFormat mappingFormat;
		try {
			mappingFormat = resolveMappingFormat(format, savePath, false);
		} catch (Exception e) {
			future.completeExceptionally(e);
			return future;
		}
		return applySaveMappingsAs(savePath, mappingFormat);
	}

	private CompletableFuture<Void> applySaveMappingsAs(Path savePath, MappingFormat mappingFormat) {
		LOG.info("Saving mappings to: {}", savePath.toAbsolutePath());
		JadxProject project = mainWindow.getProject();
		project.setMappingsPath(savePath);
		project.updatePluginOptions(options -> {
			options.put(RenameMappingsOptions.FORMAT_OPT, mappingFormat.name());
			options.put(RenameMappingsOptions.INVERT_OPT, "no");
		});
		return saveInBackground(mappingFormat, savePath, s -> {
			mappingNode = null;
			mainWindow.reloadTree();
		});
	}

	private void saveMappingsAs(MappingFormat mappingFormat) {
		FileDialogWrapper fileDialog = new FileDialogWrapper(mainWindow, FileOpenMode.CUSTOM_SAVE);
		fileDialog.setTitle(NLS.str("file.save_mappings_as"));
		if (mappingFormat.hasSingleFile()) {
			Path currentDir = Utils.getOrElse(fileDialog.getCurrentDir(), CommonFileUtils.CWD_PATH);
			fileDialog.setSelectedFile(currentDir.resolve("mappings." + mappingFormat.fileExt));
			fileDialog.setFileExtList(Collections.singletonList(mappingFormat.fileExt));
			fileDialog.setSelectionMode(JFileChooser.FILES_ONLY);
		} else {
			fileDialog.setSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		}
		List<Path> selectedPaths = fileDialog.show();
		if (selectedPaths.size() != 1) {
			return;
		}
		Path selectedPath = selectedPaths.get(0);
		Path savePath;
		// Append file extension if missing
		if (mappingFormat.hasSingleFile()
				&& !selectedPath.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(mappingFormat.fileExt)) {
			savePath = selectedPath.resolveSibling(selectedPath.getFileName() + "." + mappingFormat.fileExt);
		} else {
			savePath = selectedPath;
		}
		// If the target file already exists (and it's not an empty directory), show an overwrite
		// confirmation
		if (Files.exists(savePath)) {
			boolean emptyDir = false;
			try (Stream<Path> entries = Files.list(savePath)) {
				emptyDir = entries.findFirst().isEmpty();
			} catch (IOException ignored) {
			}
			if (!emptyDir) {
				int res = JOptionPane.showConfirmDialog(
						mainWindow,
						NLS.str("confirm.save_as_message", savePath.getFileName()),
						NLS.str("confirm.save_as_title"),
						JOptionPane.YES_NO_OPTION);
				if (res == JOptionPane.NO_OPTION) {
					return;
				}
			}
		}
		applySaveMappingsAs(savePath, mappingFormat);
	}

	private CompletableFuture<Void> saveInBackground(MappingFormat mappingFormat, Path savePath,
			Consumer<TaskStatus> onFinishUiRunnable) {
		CompletableFuture<Void> future = new CompletableFuture<>();
		AtomicReference<Throwable> errorRef = new AtomicReference<>();
		mainWindow.getBackgroundExecutor().execute(NLS.str("progress.save_mappings"),
				() -> {
					try {
						exportMappings(mappingFormat, savePath);
					} catch (Throwable t) {
						errorRef.set(t);
						throw t;
					}
				},
				s -> {
					try {
						onFinishUiRunnable.accept(s);
					} finally {
						Throwable error = errorRef.get();
						if (error != null) {
							future.completeExceptionally(error);
						} else {
							future.complete(null);
						}
					}
				});
		return future;
	}

	static MappingFormat resolveMappingFormat(@Nullable String format, Path path, boolean allowDetect) {
		if (format == null || format.isBlank()) {
			if (!allowDetect) {
				throw new IllegalArgumentException("Mappings format must not be null or blank");
			}
			try {
				MappingFormat detected = MappingReader.detectFormat(path);
				if (detected == null) {
					throw new IllegalArgumentException("Failed to detect mapping format for: " + path);
				}
				return detected;
			} catch (IOException e) {
				throw new IllegalArgumentException("Failed to detect mapping format for: " + path, e);
			}
		}
		String trimmed = format.trim();
		for (MappingFormat candidate : MappingFormat.values()) {
			if (candidate.name().equalsIgnoreCase(trimmed) || candidate.name.equalsIgnoreCase(trimmed)) {
				return candidate;
			}
		}
		throw new IllegalArgumentException("Unknown mapping format: " + format);
	}

	private void saveMappingsBeforeClose() {
		try {
			exportMappings(getCurrentMappingFormat(), mainWindow.getProject().getMappingsPath());
		} catch (Exception e) {
			LOG.error("Failed to save mappings before close", e);
		}
	}

	private void exportMappings(MappingFormat mappingFormat, Path savePath) {
		new MappingExporter(mainWindow.getWrapper().getRootNode())
				.exportMappings(savePath, mainWindow.getProject().getCodeData(), mappingFormat);
	}

	private MappingFormat getCurrentMappingFormat() {
		JadxProject project = mainWindow.getProject();
		String fmtStr = project.getPluginOption(RenameMappingsOptions.FORMAT_OPT);
		if (fmtStr != null) {
			return MappingFormat.valueOf(fmtStr);
		}
		Path mappingsPath = project.getMappingsPath();
		try {
			return MappingReader.detectFormat(mappingsPath);
		} catch (IOException e) {
			throw new RuntimeException("Failed to detect mapping format for: " + mappingsPath);
		}
	}
}
