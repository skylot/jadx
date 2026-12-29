package jadx.gui.plugins.apiscan;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.JadxDecompiler;
import jadx.api.gui.plugins.JadxGuiContextExt;
import jadx.api.gui.tree.BaseTreeNodeEnum;
import jadx.api.gui.tree.IJadxTree;
import jadx.api.plugins.JadxPlugin;
import jadx.api.plugins.JadxPluginContext;
import jadx.api.plugins.JadxPluginInfo;
import jadx.api.plugins.JadxPluginInfoBuilder;
import jadx.api.plugins.gui.JadxGuiContext;
import jadx.api.plugins.pass.JadxPassInfo;
import jadx.api.plugins.pass.impl.OrderedJadxPassInfo;
import jadx.api.plugins.pass.impl.SimpleJadxPassInfo;
import jadx.api.plugins.pass.types.JadxDecompilePass;
import jadx.api.plugins.pass.types.JadxPreparePass;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.MethodNode;
import jadx.core.dex.nodes.RootNode;
import jadx.core.utils.files.FileUtils;
import jadx.zip.IZipEntry;
import jadx.zip.ZipContent;
import jadx.zip.ZipReader;

/**
 * Scan opened jadx plugin for dangerous API usage to help with plugin code review
 */
public class PluginApiScan implements JadxPlugin {
	private static final Logger LOG = LoggerFactory.getLogger(PluginApiScan.class);
	private static final String PLUGIN_SERVICE_FILE = "META-INF/services/jadx.api.plugins.JadxPlugin";

	private final List<String> entryClasses;
	private @Nullable JadxGuiContextExt guiContextExt;
	private volatile @Nullable ApiScanResult result;

	public static @Nullable PluginApiScan register(JadxDecompiler decompiler) {
		List<String> entryClasses = getPluginEntryClasses(decompiler);
		if (entryClasses == null) {
			return null;
		}
		PluginApiScan plugin = new PluginApiScan(entryClasses);
		decompiler.registerPlugin(plugin);
		return plugin;
	}

	/**
	 * Plugin classes listed in services file, null if input is not a jadx plugin
	 */
	private static @Nullable List<String> getPluginEntryClasses(JadxDecompiler decompiler) {
		List<File> inputFiles = decompiler.getArgs().getInputFiles();
		if (inputFiles.size() != 1) {
			return null;
		}
		File inputFile = inputFiles.get(0);
		String fileName = inputFile.getName().toLowerCase(Locale.ROOT);
		try {
			if (fileName.endsWith(".jar")) {
				return searchServiceFile(decompiler.getZipReader(), inputFile);
			}
			if (fileName.endsWith(".zip")) {
				return searchInPluginZip(decompiler, inputFile);
			}
		} catch (Exception e) {
			LOG.warn("Plugin scan skipped for file: {}", inputFile, e);
		}
		return null;
	}

	private static @Nullable List<String> searchServiceFile(ZipReader zipReader, File jarFile) throws IOException {
		try (ZipContent jar = zipReader.open(jarFile)) {
			IZipEntry serviceFile = jar.searchEntry(PLUGIN_SERVICE_FILE);
			return serviceFile != null ? parseServiceFile(serviceFile) : null;
		}
	}

	/**
	 * Plugin zip is unpacked on install and only jars from its root are loaded
	 */
	private static @Nullable List<String> searchInPluginZip(JadxDecompiler decompiler, File zipFile) throws IOException {
		ZipReader zipReader = decompiler.getZipReader();
		// temp dir is removed when the previous project is closed
		Path tempDir = Files.createDirectories(decompiler.getArgs().getFilesGetter().getTempDir());
		List<String> entryClasses = null;
		try (ZipContent zip = zipReader.open(zipFile)) {
			for (IZipEntry entry : zip.getEntries()) {
				String name = entry.getName();
				if (name.indexOf('/') != -1 || !name.toLowerCase(Locale.ROOT).endsWith(".jar")) {
					continue;
				}
				Path jar = Files.createTempFile(tempDir, FileUtils.JADX_TMP_PREFIX, ".jar");
				try {
					try (InputStream in = entry.getInputStream()) {
						Files.copy(in, jar, StandardCopyOption.REPLACE_EXISTING);
					}
					List<String> classes = searchServiceFile(zipReader, jar.toFile());
					if (classes != null) {
						if (entryClasses == null) {
							entryClasses = new ArrayList<>();
						}
						entryClasses.addAll(classes);
					}
				} catch (Exception e) {
					LOG.warn("Plugin scan skipped for jar in zip: {}", name, e);
				} finally {
					Files.deleteIfExists(jar);
				}
			}
		}
		return entryClasses;
	}

	private static List<String> parseServiceFile(IZipEntry serviceFile) {
		List<String> classes = new ArrayList<>();
		String content = new String(serviceFile.getBytes(), StandardCharsets.UTF_8);
		for (String line : content.split("\n")) {
			int commentStart = line.indexOf('#');
			String clsName = (commentStart == -1 ? line : line.substring(0, commentStart)).trim();
			if (!clsName.isEmpty()) {
				classes.add(clsName);
			}
		}
		return classes;
	}

	private PluginApiScan(List<String> entryClasses) {
		this.entryClasses = entryClasses;
	}

	@Override
	public JadxPluginInfo getPluginInfo() {
		return JadxPluginInfoBuilder.pluginId("jadx-plugin-api-scan")
				.name("Jadx Plugin API Scan")
				.description("Scan jadx plugin for dangerous API usage")
				.build();
	}

	@Override
	public void init(JadxPluginContext context) {
		context.addPass(new ScanPass());
		context.addPass(new CommentsPass());
		JadxGuiContext guiContext = context.getGuiContext();
		if (guiContext instanceof JadxGuiContextExt) {
			guiContextExt = (JadxGuiContextExt) guiContext;
		}
	}

	@Override
	public void unload() {
		result = null;
	}

	public @Nullable ApiScanResult getResult() {
		return result;
	}

	private void showResults() {
		ApiScanResult scanResult = result;
		if (scanResult == null || guiContextExt == null) {
			return;
		}
		ApiScanNode scanResultsNode = new ApiScanNode(guiContextExt, scanResult);
		IJadxTree tree = guiContextExt.getMainWindow().getTree();
		tree.addNode(BaseTreeNodeEnum.ROOT, scanResultsNode);
		tree.openTreeNodeContent(scanResultsNode);
	}

	private final class ScanPass implements JadxPreparePass {
		@Override
		public JadxPassInfo getInfo() {
			// anonymous classes marked by this pass are used for reachability
			return new OrderedJadxPassInfo("PluginApiScan", "Scan jadx plugin for dangerous API usage")
					.after("ProcessAnonymous");
		}

		@Override
		public void init(RootNode root) {
			result = new ApiScanner(root, entryClasses).scan();
			showResults();
		}
	}

	// Code comments removed on method unload, so add them on every decompilation
	private final class CommentsPass implements JadxDecompilePass {
		@Override
		public JadxPassInfo getInfo() {
			return new SimpleJadxPassInfo("PluginApiScanComments", "Add dangerous API usage comments");
		}

		@Override
		public void init(RootNode root) {
		}

		@Override
		public boolean visit(ClassNode cls) {
			return result != null;
		}

		@Override
		public void visit(MethodNode mth) {
			ApiScanResult scanResult = result;
			if (scanResult != null) {
				scanResult.getComments(mth).forEach(mth::addCodeComment);
			}
		}
	}
}
