package jadx.plugins.tools;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.Manifest;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.plugins.JadxPlugin;
import jadx.plugins.tools.data.JadxPluginMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JadxPluginSourceTest {
	private static final String SERVICE_FILE = "META-INF/services/" + JadxPlugin.class.getName();
	private static final String MANIFEST_FILE = "META-INF/MANIFEST.MF";

	@TempDir
	Path tempDir;

	@Test
	void refuseJarWithPluginClassInOtherFile() throws Exception {
		Path other = zip("ext/other.jar", pluginClass("other"));
		Path jar = zip("plugin.jar", classPath(other.toUri().toString()), services("other"));
		checkInstallRefused(jar);
	}

	@Test
	void refuseJarWithoutPlugin() throws Exception {
		Path other = zip("ext/other.jar", pluginClass("other"), services("other"));
		Path jar = zip("plugin.jar", classPath(other.toUri().toString()));
		checkInstallRefused(jar);
	}

	@Test
	void refuseJarWithPluginClassInNeighborFile() throws Exception {
		zip("other.jar", pluginClass("other"));
		Path jar = zip("plugin.jar", classPath("other.jar"), services("other"));
		checkInstallRefused(jar);
	}

	@Test
	void refuseJarWithNotConvertibleUrlInClassPath() throws Exception {
		// java loads this file, but its url is not a valid uri
		zip("[1].jar", pluginClass("other"));
		Path jar = zip("plugin.jar", classPath("[1].jar"), services("other"));
		checkInstallRefused(jar);
	}

	@Test
	void refuseJarWithPluginClassInOtherDir() throws Exception {
		Path classFile = tempDir.resolve("ext/classes/other/TestPlugin.class");
		Files.createDirectories(classFile.getParent());
		Files.write(classFile, pluginClass("other").get("other/TestPlugin.class"));
		Path jar = zip("plugin.jar", classPath(tempDir.resolve("ext/classes").toUri().toString()), services("other"));
		checkInstallRefused(jar);
	}

	@Test
	void refuseZipWithPluginClassInOtherFile() throws Exception {
		Path other = zip("ext/other.jar", pluginClass("other"));
		Path jar = zip("build/plugin.jar", classPath(other.toUri().toString()), services("other"));
		checkInstallRefused(zip("plugin.zip", file("plugin.jar", jar)));
	}

	@Test
	void refusedUpdateKeepsInstalledVersion() throws Exception {
		JadxPluginsTools tools = tools();
		tools.install("file:" + zip("good.jar", pluginClass("good"), services("good")));

		Path other = zip("ext/other.jar", pluginClass("good"));
		Path update = zip("update.jar", classPath(other.toUri().toString()), services("good"));
		assertThatThrownBy(() -> tools.installFile(update, "file:" + update, "2.0", IDependencyConfirm.ALWAYS))
				.isInstanceOf(PluginSourceException.class);
		assertThat(tools.getInstalled()).extracting(JadxPluginMetadata::getVersion).containsOnlyNulls();
		assertThat(loadPlugins(tools)).containsExactly("good");
	}

	@Test
	void loadZipWithPluginClassInBundledFile() throws Exception {
		Path lib = zip("build/lib.jar", pluginClass("good"));
		Path jar = zip("build/plugin.jar", classPath("lib/good.jar"), services("good"));
		JadxPluginsTools tools = tools("plugins #1 %20 [x]");
		tools.install("file:" + zip("plugin.zip", file("plugin.jar", jar), file("lib/good.jar", lib)));
		assertThat(loadPlugins(tools)).containsExactly("good");
	}

	@Test
	void loadZipWithServiceFileInOtherJar() throws Exception {
		Path lib = zip("build/lib.jar", pluginClass("good"));
		Path jar = zip("build/plugin.jar", services("good"));
		JadxPluginsTools tools = tools();
		tools.install("file:" + zip("plugin.zip", file("a.jar", jar), file("b.jar", lib)));
		assertThat(loadPlugins(tools)).containsExactly("good");
	}

	@Test
	void loadChildWithParentInClassPath() throws Exception {
		zip("dropins/parent.jar", pluginClass("parent"), services("parent"));
		zip("dropins/child.jar", pluginClass("child", ".parentPlugin(\"parent\")"), services("child"), classPath("parent.jar"));

		try (JadxExternalPluginsLoader loader = new JadxExternalPluginsLoader(c -> true, tools())) {
			List<JadxPlugin> plugins = loader.load();
			assertThat(pluginIds(plugins)).containsExactly("child", "parent");
			ClassLoader childLoader = findPlugin(plugins, "child").getClass().getClassLoader();
			ClassLoader parentLoader = findPlugin(plugins, "parent").getClass().getClassLoader();
			assertThat(childLoader.getParent()).isSameAs(parentLoader);
		}
	}

	@Test
	void installChildWithParentInClassPath() throws Exception {
		Path parent = zip("parent.jar", pluginClass("parent"), services("parent"));
		Path child = zip("child.jar", pluginClass("child", ".parentPlugin(\"parent\")"), services("child"), classPath("parent.jar"));
		JadxPluginsTools tools = tools();
		tools.install("file:" + parent);
		tools.install("file:" + child);
		assertThat(loadPlugins(tools)).containsExactly("child", "parent");
	}

	@Test
	void loadOnlyOwnPluginClass() throws Exception {
		Path other = zip("ext/other.jar", pluginClass("other"));
		Path jar = zip("plugin.jar", pluginClass("good"), services("other", "good"), classPath(other.toUri().toString()));
		JadxPluginsTools tools = tools();
		tools.install("file:" + jar);
		assertThat(loadPlugins(tools)).containsExactly("good");
		assertThat(marker("other")).doesNotExist();
	}

	@Test
	void skipDropinWithPluginClassInOtherFile() throws Exception {
		Path jar = otherSourceJar("dropins/plugin.jar");
		zip("dropins/good.jar", pluginClass("good"), services("good"));
		checkOnlyGoodLoaded(tools(), jar);
	}

	@Test
	void skipDropinDirWithPluginClassInOtherFile() throws Exception {
		zip("ext/other.jar", pluginClass("other"));
		Path jar = zip("dropins/plugin/plugin.jar", classPath("%2e%2e/%2e%2e/ext/other.jar"), services("other"));
		zip("dropins/good.jar", pluginClass("good"), services("good"));
		checkOnlyGoodLoaded(tools(), jar);
	}

	@Test
	void skipInstalledPluginWithClassInOtherFile() throws Exception {
		JadxPluginsTools tools = tools();
		tools.install("file:" + zip("good.jar", pluginClass("good"), services("good")));
		Path jar = tools.getInstalledPluginPath(
				tools.install("file:" + zip("changed.jar", pluginClass("changed"), services("changed"))));
		otherSourceJar(jar.toString());
		checkOnlyGoodLoaded(tools, jar);
	}

	@Test
	void skipInstalledChildWithClassInOtherFile() throws Exception {
		JadxPluginsTools tools = tools();
		tools.install("file:" + zip("good.jar", pluginClass("good"), services("good")));
		Path jar = tools.getInstalledPluginPath(
				tools.install("file:" + zip("child.jar", pluginClass("child", ".parentPlugin(\"good\")"), services("child"))));
		otherSourceJar(jar.toString());
		checkOnlyGoodLoaded(tools, jar);
	}

	@Test
	void skipPluginWithClassInOtherFileOnSingleLoad() throws Exception {
		Path jar = otherSourceJar("plugin.jar");
		try (JadxExternalPluginsLoader loader = new JadxExternalPluginsLoader(c -> true, tools())) {
			assertThat(loader.loadPluginsFromPath(jar)).isEmpty();
			assertThat(marker("other")).doesNotExist();
			Files.delete(jar);
		}
	}

	private Path otherSourceJar(String path) throws IOException {
		Path other = zip("ext/other.jar", pluginClass("other"));
		return zip(path, classPath(other.toUri().toString()), services("other"));
	}

	private void checkOnlyGoodLoaded(JadxPluginsTools tools, Path skippedJar) throws IOException {
		try (JadxExternalPluginsLoader loader = new JadxExternalPluginsLoader(c -> true, tools)) {
			assertThat(pluginIds(loader.load())).containsExactly("good");
			assertThat(marker("other")).doesNotExist();
			// file of skipped plugin should not be locked
			Files.delete(skippedJar);
		}
	}

	private void checkInstallRefused(Path file) throws Exception {
		JadxPluginsTools tools = tools();
		assertThatThrownBy(() -> tools.install("file:" + file))
				.isInstanceOf(PluginSourceException.class)
				.hasMessageContaining("other.TestPlugin")
				.hasMessageContaining(tempDir.toUri().toURL().toString());
		assertThat(tools.getInstalled()).isEmpty();
		assertThat(tempDir.resolve("installed")).isEmptyDirectory();
		assertThat(marker("other")).doesNotExist();
	}

	private JadxPluginsTools tools() {
		return tools("installed");
	}

	private JadxPluginsTools tools(String installedDir) {
		return new JadxPluginsTools(tempDir.resolve("plugins.json"),
				tempDir.resolve(installedDir), tempDir.resolve("dropins"), Collections::emptyList);
	}

	private static List<String> loadPlugins(JadxPluginsTools tools) {
		try (JadxExternalPluginsLoader loader = new JadxExternalPluginsLoader(c -> true, tools)) {
			return pluginIds(loader.load());
		}
	}

	private static List<String> pluginIds(List<JadxPlugin> plugins) {
		return plugins.stream()
				.map(p -> p.getPluginInfo().getPluginId())
				.sorted()
				.collect(Collectors.toList());
	}

	private static JadxPlugin findPlugin(List<JadxPlugin> plugins, String pluginId) {
		return plugins.stream()
				.filter(p -> pluginId.equals(p.getPluginInfo().getPluginId()))
				.findFirst()
				.orElseThrow();
	}

	/**
	 * Created on any execution of plugin code
	 */
	private Path marker(String pluginId) {
		return tempDir.resolve("marker-" + pluginId);
	}

	private Map<String, byte[]> pluginClass(String pluginId) throws IOException {
		return pluginClass(pluginId, "");
	}

	private Map<String, byte[]> pluginClass(String pluginId, String infoCalls) throws IOException {
		Path workDir = Files.createTempDirectory(tempDir, "compile");
		Path srcFile = workDir.resolve("TestPlugin.java");
		Files.writeString(srcFile, String.join("\n",
				"package " + pluginId + ";",
				"import jadx.api.plugins.*;",
				"public class TestPlugin implements JadxPlugin {",
				"	static {",
				"		new java.io.File(java.net.URI.create(\"" + marker(pluginId).toUri() + "\")).mkdir();",
				"	}",
				"	public JadxPluginInfo getPluginInfo() {",
				"		return JadxPluginInfoBuilder.pluginId(\"" + pluginId + "\")",
				"				.name(\"test\").description(\"test\")" + infoCalls + ".build();",
				"	}",
				"	public void init(JadxPluginContext context) {",
				"	}",
				"}"));
		JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		int result = compiler.run(null, null, null,
				"-cp", System.getProperty("java.class.path"),
				"-d", workDir.toString(), srcFile.toString());
		assertThat(result).isZero();
		return file(pluginId + "/TestPlugin.class", workDir.resolve(pluginId + "/TestPlugin.class"));
	}

	private static Map<String, byte[]> services(String... pluginIds) {
		StringBuilder sb = new StringBuilder();
		for (String pluginId : pluginIds) {
			sb.append(pluginId).append(".TestPlugin\n");
		}
		return Map.of(SERVICE_FILE, bytes(sb.toString()));
	}

	private static Map<String, byte[]> classPath(String classPath) throws IOException {
		Manifest manifest = new Manifest();
		manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
		manifest.getMainAttributes().put(Attributes.Name.CLASS_PATH, classPath);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		manifest.write(out);
		return Map.of(MANIFEST_FILE, out.toByteArray());
	}

	private static Map<String, byte[]> file(String name, Path file) throws IOException {
		return Map.of(name, Files.readAllBytes(file));
	}

	private static byte[] bytes(String str) {
		return str.getBytes(StandardCharsets.UTF_8);
	}

	@SafeVarargs
	private final Path zip(String path, Map<String, byte[]>... parts) throws IOException {
		Map<String, byte[]> files = new LinkedHashMap<>();
		for (Map<String, byte[]> part : parts) {
			files.putAll(part);
		}
		Path zipFile = tempDir.resolve(path);
		Files.createDirectories(zipFile.getParent());
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zipFile))) {
			for (Map.Entry<String, byte[]> file : files.entrySet()) {
				out.putNextEntry(new ZipEntry(file.getKey()));
				out.write(file.getValue());
				out.closeEntry();
			}
		}
		return zipFile;
	}
}
