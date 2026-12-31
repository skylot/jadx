package jadx.gui.plugins.apiscan;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.JadxDecompiler;
import jadx.api.plugins.input.data.IClassData;
import jadx.core.dex.instructions.args.ArgType;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.RootNode;
import jadx.core.plugins.JadxPluginManager;
import jadx.core.plugins.PluginRuntime;
import jadx.core.utils.files.FileUtils;
import jadx.gui.plugins.apiscan.HiddenCode.CheckStatus;
import jadx.plugins.input.java.JavaClassReader;
import jadx.plugins.input.java.data.JavaClassData;
import jadx.zip.IZipEntry;
import jadx.zip.ZipContent;
import jadx.zip.ZipReader;

/**
 * Search code which java can load with plugin, but jadx doesn't show
 */
final class HiddenClassSearch {
	private static final Logger LOG = LoggerFactory.getLogger(HiddenClassSearch.class);

	private static final byte[] CLASS_FILE_MAGIC = { (byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE };
	private static final byte[] ZIP_END_SIGN = { 'P', 'K', 5, 6 };
	private static final int MAX_CLASS_SIZE = 32 * 1024 * 1024;
	private static final int MAX_TEXT_SIZE = 1024 * 1024;
	private static final int ACC_MODULE = 0x8000;
	private static final int JAVA_9_CLASS_VERSION = 53;

	private static final Pattern LINE_CONTINUE = Pattern.compile("(?:\\r\\n|\\r|\\n) ");
	private static final Pattern CLASS_PATH_ATTR =
			Pattern.compile("^Class-Path:([^\\r\\n]*)", Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);
	/**
	 * Absolute path, parent directory or special symbols for url
	 */
	private static final Pattern OUTSIDE_REFERENCE = Pattern.compile("^[/\\\\]|\\.\\.|[:%#?]");

	private final RootNode root;
	private final ZipReader zipReader;
	private final CheckStatus status;

	private final Set<String> hidden = new TreeSet<>();
	/**
	 * Set if plugin is a single jar: it can load files placed near it
	 */
	private @Nullable File singleJar;

	static HiddenCode search(JadxDecompiler decompiler, RootNode root, File pluginFile) {
		HiddenClassSearch search = new HiddenClassSearch(decompiler, root);
		String error = null;
		try {
			search.process(pluginFile);
		} catch (Exception e) {
			LOG.error("Hidden classes search failed for file: {}", pluginFile, e);
			error = e.toString();
		}
		return new HiddenCode(new ArrayList<>(search.hidden), search.status, error);
	}

	private HiddenClassSearch(JadxDecompiler decompiler, RootNode root) {
		this.root = root;
		this.zipReader = decompiler.getZipReader();
		this.status = getCheckStatus(decompiler.getPluginManager());
	}

	// if one of these plugins is disabled, other one is used with any value of dx/d8 option
	private static CheckStatus getCheckStatus(JadxPluginManager pluginManager) {
		if (contains(pluginManager.getResolvedPlugins(), "java-input")) {
			return CheckStatus.FULL;
		}
		if (!contains(pluginManager.getResolvedPlugins(), "java-convert")) {
			return CheckStatus.NOT_LOADED;
		}
		return contains(pluginManager.getAllPlugins(), "java-input") ? CheckStatus.DX_ENABLED : CheckStatus.JAVA_INPUT_DISABLED;
	}

	private static boolean contains(Set<PluginRuntime> plugins, String pluginId) {
		return plugins.stream().anyMatch(p -> p.getPluginId().equals(pluginId));
	}

	private void process(File pluginFile) throws IOException {
		if (pluginFile.getName().toLowerCase(Locale.ROOT).endsWith(".zip")) {
			checkZip(pluginFile);
		} else {
			singleJar = pluginFile;
			checkJar(pluginFile, pluginFile.getName());
		}
	}

	private void checkZip(File zipFile) throws IOException {
		try (ZipContent zip = zipReader.open(zipFile)) {
			for (IZipEntry entry : zip.getEntries()) {
				if (entry.isDirectory()) {
					continue;
				}
				// file name can be changed by file system on unpack
				if (entry.getName().toLowerCase(Locale.ROOT).contains(".class") || isClass(entry)) {
					try (InputStream in = entry.getInputStream()) {
						checkClass(in, entry.getName());
					}
				}
				if (isZip(entry)) {
					checkZipEntry(entry);
				}
			}
		}
	}

	private static boolean isClass(IZipEntry entry) throws IOException {
		try (InputStream in = entry.getInputStream()) {
			return Arrays.equals(in.readNBytes(CLASS_FILE_MAGIC.length), CLASS_FILE_MAGIC);
		}
	}

	private static boolean isZip(IZipEntry entry) throws IOException {
		try (InputStream in = entry.getInputStream()) {
			return PluginApiScan.contains(in, ZIP_END_SIGN);
		}
	}

	private void checkZipEntry(IZipEntry entry) throws IOException {
		Path tempDir = Files.createDirectories(root.getArgs().getFilesGetter().getTempDir());
		Path file = Files.createTempFile(tempDir, FileUtils.JADX_TMP_PREFIX, ".jar");
		try {
			try (InputStream in = entry.getInputStream()) {
				Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
			}
			checkJar(file.toFile(), entry.getName());
		} finally {
			Files.deleteIfExists(file);
		}
	}

	// plugin loader uses java classes to read jar, results of jadx zip reader can be different
	private void checkJar(File jarFile, String jarName) throws IOException {
		try (ZipFile jar = openJar(jarFile, jarName)) {
			if (jar == null) {
				return;
			}
			for (ZipEntry entry : Collections.list(jar.entries())) {
				String name = entry.getName();
				// java also accept names with slash at the end
				String fileName = name.endsWith("/") ? name.substring(0, name.length() - 1) : name;
				try {
					if (fileName.equalsIgnoreCase("META-INF/MANIFEST.MF")) {
						checkReferences(jarName, parseClassPath(readText(jar, entry, jarName)));
					} else if (fileName.equalsIgnoreCase("META-INF/INDEX.LIST")) {
						checkReferences(jarName, parseJarIndex(readText(jar, entry, jarName)));
					} else if (fileName.endsWith(".class")) {
						try (InputStream in = jar.getInputStream(entry)) {
							checkClass(in, jarName + ": " + name);
						}
					}
				} catch (Exception e) {
					LOG.warn("Failed to check file: {} from jar: {}", name, jarName, e);
					hidden.add(jarName + ": " + name);
				}
			}
		}
	}

	private static @Nullable ZipFile openJar(File jarFile, String jarName) throws IOException {
		try {
			return new ZipFile(jarFile);
		} catch (ZipException e) {
			LOG.debug("Not a jar: {}", jarName, e);
			return null;
		}
	}

	private byte[] readText(ZipFile jar, ZipEntry entry, String jarName) throws IOException {
		try (InputStream in = jar.getInputStream(entry)) {
			byte[] bytes = in.readNBytes(MAX_TEXT_SIZE);
			if (bytes.length == MAX_TEXT_SIZE) {
				hidden.add(jarName + ": " + entry.getName() + " is too big to check");
			}
			return bytes;
		}
	}

	private static String[] parseClassPath(byte[] manifest) {
		// decode text only after lines join, because bytes of one symbol can be on different lines
		String text = LINE_CONTINUE.matcher(new String(manifest, StandardCharsets.ISO_8859_1)).replaceAll("");
		Matcher matcher = CLASS_PATH_ATTR.matcher(text);
		StringBuilder sb = new StringBuilder();
		while (matcher.find()) {
			sb.append(matcher.group(1)).append(' ');
		}
		return new String(sb.toString().getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8).split("[ \\t\\f]+");
	}

	private static String[] parseJarIndex(byte[] index) {
		return Stream.of(new String(index, StandardCharsets.UTF_8).split("[\\r\\n]+"))
				.filter(line -> line.endsWith(".jar")) // other lines are packages
				.toArray(String[]::new);
	}

	/**
	 * Class path in manifest and jar index can add other files, only files from the same zip are
	 * checked here
	 */
	private void checkReferences(String jarName, String[] references) throws IOException {
		for (String str : references) {
			String reference = str.trim();
			// check pattern first: network paths must not be accessed
			if (OUTSIDE_REFERENCE.matcher(reference).find() || isFileNearPlugin(reference)) {
				hidden.add(jarName + ": code from " + reference);
			}
		}
	}

	private boolean isFileNearPlugin(String reference) throws IOException {
		if (singleJar == null || reference.isEmpty()) {
			return false;
		}
		File file = new File(singleJar.getAbsoluteFile().getParentFile(), reference);
		return file.exists() && !Files.isSameFile(file.toPath(), singleJar.toPath());
	}

	private void checkClass(InputStream in, String source) {
		try {
			byte[] bytes = in.readNBytes(MAX_CLASS_SIZE);
			if (isShown(bytes, source) || isModuleInfo(bytes, source)) {
				return;
			}
		} catch (Exception e) {
			LOG.warn("Failed to read class: {}", source, e);
		}
		hidden.add(source);
	}

	/**
	 * Module info doesn't contain code, java refuse to load it as a class.
	 * But module flag is ignored in classes for older java versions.
	 */
	private static boolean isModuleInfo(byte[] bytes, String source) {
		return source.endsWith("module-info.class")
				&& bytes.length > 8 && ByteBuffer.wrap(bytes).getShort(6) >= JAVA_9_CLASS_VERSION
				&& (new JavaClassReader(0, source, bytes).loadClassData().getAccessFlags() & ACC_MODULE) != 0;
	}

	/**
	 * Compare with really shown class: jadx can prefer other class with the same name
	 */
	private boolean isShown(byte[] bytes, String source) {
		String type = new JavaClassReader(0, source, bytes).loadClassData().getType();
		ClassNode cls = root.resolveRawClass(ArgType.parse(type).getObject());
		IClassData clsData = cls == null ? null : cls.getClsData();
		if (clsData == null) {
			return false;
		}
		if (clsData instanceof JavaClassData) {
			return Arrays.equals(((JavaClassData) clsData).getClsReader().getData(), bytes);
		}
		// converted code is loaded from temp files, dex files from plugin have a relative path
		boolean converted = status == CheckStatus.DX_ENABLED || status == CheckStatus.JAVA_INPUT_DISABLED;
		return converted && new File(clsData.getInputFileName()).isAbsolute();
	}
}
