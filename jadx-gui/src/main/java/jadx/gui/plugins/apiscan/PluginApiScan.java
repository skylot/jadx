package jadx.gui.plugins.apiscan;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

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
	private static final String PLUGIN_SERVICE_NAME = "jadx.api.plugins.jadxplugin"; // in lower case
	private static final Pattern NOT_PRINTABLE_ASCII = Pattern.compile("[^!-~]");
	private static final Pattern FILE_NAME_END = Pattern.compile("(?<![. ])[. ]++$"); // removed by Windows
	private static final Pattern CURRENT_DIR = Pattern.compile("(?:[a-z]:)?[.\\\\]*");

	private final List<String> entryClasses;
	private final ZipReader zipReader;
	private volatile List<String> hiddenClasses = Collections.emptyList();
	private @Nullable JadxGuiContextExt guiContextExt;
	private volatile @Nullable ApiScanResult result;

	public static @Nullable PluginApiScan register(JadxDecompiler decompiler) {
		List<String> entryClasses = getPluginEntryClasses(decompiler);
		if (entryClasses == null) {
			return null;
		}
		PluginApiScan plugin = new PluginApiScan(entryClasses, decompiler.getZipReader());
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
				return searchServiceFile(inputFile);
			}
			if (fileName.endsWith(".zip")) {
				return searchInPluginZip(decompiler, inputFile);
			}
		} catch (Exception e) {
			LOG.warn("Plugin scan skipped for file: {}", inputFile, e);
		}
		return null;
	}

	// plugin loader uses java classes to read jar, results of jadx zip reader can be different
	private static @Nullable List<String> searchServiceFile(File jarFile) throws IOException {
		try (ZipFile jar = new ZipFile(jarFile)) {
			ZipEntry serviceFile = jar.getEntry(PLUGIN_SERVICE_FILE);
			if (serviceFile == null) {
				return null;
			}
			try (InputStream in = jar.getInputStream(serviceFile)) {
				return parseServiceFile(in);
			}
		}
	}

	/**
	 * Plugin zip is unpacked on install and jars from its root are loaded,
	 * these jars can also load any other unpacked file.
	 * File names can be changed by file system on unpack, so names are checked in a loose way:
	 * scan of not a plugin is better than a missed plugin.
	 */
	private static @Nullable List<String> searchInPluginZip(JadxDecompiler decompiler, File zipFile) throws IOException {
		List<String> entryClasses = null;
		try (ZipContent zip = decompiler.getZipReader().open(zipFile)) {
			if (zip.getEntries().stream().noneMatch(entry -> isInRootJar(entry.getName()))) {
				return null;
			}
			// temp dir is removed when the previous project is closed
			Path tempDir = Files.createDirectories(decompiler.getArgs().getFilesGetter().getTempDir());
			for (IZipEntry entry : zip.getEntries()) {
				try {
					List<String> classes = searchInZipEntry(entry, tempDir);
					if (classes != null) {
						if (entryClasses == null) {
							entryClasses = new ArrayList<>();
						}
						entryClasses.addAll(classes);
					}
				} catch (Exception e) {
					LOG.warn("Plugin scan skipped for file in zip: {}", entry.getName(), e);
				}
			}
		}
		return entryClasses;
	}

	/**
	 * Directory with '.jar' extension is also loaded
	 */
	private static boolean isInRootJar(String entryName) {
		for (String part : entryName.split("/")) {
			String name = toLooseName(part);
			// skip references to the same directory
			if (!CURRENT_DIR.matcher(name).matches()) {
				return name.contains(".jar");
			}
		}
		return false;
	}

	/**
	 * Remove differences which file system can ignore: letters case and special symbols
	 */
	private static String toLooseName(String name) {
		return NOT_PRINTABLE_ASCII.matcher(name.toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT)).replaceAll("");
	}

	private static @Nullable List<String> searchInZipEntry(IZipEntry entry, Path tempDir) throws IOException {
		if (toLooseName(entry.getName()).contains(PLUGIN_SERVICE_NAME)) {
			// can be a service file, directory with class names or a jar: collect names from all variants
			List<String> classes = new ArrayList<>();
			for (String name : entry.getName().split("[/\\\\]")) {
				classes.add(FILE_NAME_END.matcher(name).replaceFirst(""));
			}
			if (!entry.isDirectory()) {
				try (InputStream in = entry.getInputStream()) {
					classes.addAll(parseServiceFile(in));
				} catch (Exception e) {
					LOG.warn("Failed to read plugin service file: {}", entry.getName(), e);
				}
				try {
					List<String> jarClasses = searchInFile(entry, tempDir);
					if (jarClasses != null) {
						classes.addAll(jarClasses);
					}
				} catch (Exception e) {
					LOG.debug("Not a plugin jar: {}", entry.getName(), e);
				}
			}
			return classes;
		}
		return entry.isDirectory() ? null : searchInFile(entry, tempDir);
	}

	private static @Nullable List<String> searchInFile(IZipEntry entry, Path tempDir) throws IOException {
		try (InputStream in = entry.getInputStream()) {
			// file names in jar are not compressed, so other files can be skipped without unpacking
			if (!contains(in, PLUGIN_SERVICE_FILE.getBytes(StandardCharsets.US_ASCII))) {
				return null;
			}
		}
		Path file = Files.createTempFile(tempDir, FileUtils.JADX_TMP_PREFIX, ".jar");
		try {
			try (InputStream in = entry.getInputStream()) {
				Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
			}
			return searchServiceFile(file.toFile());
		} catch (ZipException e) {
			LOG.debug("Not a jar: {}", entry.getName(), e);
			return null;
		} finally {
			Files.deleteIfExists(file);
		}
	}

	/**
	 * First byte of the searched data must be unique in it
	 */
	static boolean contains(InputStream in, byte[] data) throws IOException {
		byte[] buf = new byte[32 * 1024];
		int matched = 0;
		int len;
		while ((len = in.read(buf)) != -1) {
			for (int i = 0; i < len; i++) {
				if (buf[i] == data[matched]) {
					matched++;
					if (matched == data.length) {
						return true;
					}
				} else {
					matched = buf[i] == data[0] ? 1 : 0;
				}
			}
		}
		return false;
	}

	/**
	 * Keep only class names, comments and spaces can have any size
	 */
	private static List<String> parseServiceFile(InputStream in) throws IOException {
		Set<String> classes = new LinkedHashSet<>();
		StringBuilder clsName = new StringBuilder();
		boolean comment = false;
		Reader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
		int ch;
		// file with many different classes will not be loaded
		while ((ch = reader.read()) != -1 && classes.size() < 1000) {
			if (ch == '\n' || ch == '\r') {
				classes.add(clsName.toString());
				clsName.setLength(0);
				comment = false;
			} else if (ch == '#') {
				comment = true;
			} else if (!comment && ch > ' ' && clsName.length() < 4096) {
				clsName.append((char) ch);
			}
		}
		classes.add(clsName.toString());
		classes.remove("");
		return new ArrayList<>(classes);
	}

	private PluginApiScan(List<String> entryClasses, ZipReader zipReader) {
		this.entryClasses = entryClasses;
		this.zipReader = zipReader;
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

	/**
	 * Code which java can load from this plugin, but it is not shown and not scanned
	 */
	public List<String> getHiddenClasses() {
		return hiddenClasses;
	}

	private void showResults() {
		ApiScanResult scanResult = result;
		if (scanResult == null || guiContextExt == null) {
			return;
		}
		ApiScanNode scanResultsNode = new ApiScanNode(guiContextExt, scanResult, hiddenClasses);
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
			hiddenClasses = HiddenClassSearch.search(root, zipReader, root.getArgs().getInputFiles().get(0));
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
