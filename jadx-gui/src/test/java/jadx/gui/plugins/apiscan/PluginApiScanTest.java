package jadx.gui.plugins.apiscan;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.apache.commons.text.StringEscapeUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.JadxArgs;
import jadx.api.JadxDecompiler;
import jadx.api.JavaClass;
import jadx.core.utils.ListUtils;
import jadx.gui.plugins.apiscan.HiddenCode.CheckStatus;
import jadx.gui.utils.NLS;

import static jadx.gui.plugins.apiscan.ApiCategory.EXIT;
import static jadx.gui.plugins.apiscan.ApiCategory.FILES;
import static jadx.gui.plugins.apiscan.ApiCategory.PROCESS;
import static jadx.gui.plugins.apiscan.ApiCategory.REFLECTION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class PluginApiScanTest {
	private static final String PLUGIN_SERVICE_FILE = "META-INF/services/jadx.api.plugins.JadxPlugin";
	private static final String PLUGIN_CLASS_FILE = "evil/EvilPlugin.class";
	private static final String EXEC_COMMENT = "Dangerous API: java.lang.Runtime.exec (Process execution)";

	private static final List<String> PLUGIN_SRC = Arrays.asList(
			"package evil;",
			"import java.lang.reflect.Field;",
			"import java.lang.reflect.Method;",
			"import java.nio.file.Files;",
			"import java.nio.file.Paths;",
			"import java.util.function.IntConsumer;",
			"public class EvilPlugin {",
			"	public void run() throws Exception {",
			"		Runtime.getRuntime().exec(\"calc\");",
			"		new ProcessBuilder(\"calc\").start();",
			"		Field field = String.class.getDeclaredField(\"value\");",
			"		field.setAccessible(true);",
			"		Method method = Object.class.getDeclaredMethod(\"clone\");",
			"		method.setAccessible(true);",
			"		Files.readAllBytes(Paths.get(\"secret\"));",
			"	}",
			"	public IntConsumer exitLater() {",
			"		return System::exit;",
			"	}",
			"	public int safe(int a) {",
			"		return a * 2;",
			"	}",
			"}");

	/**
	 * Dex file with empty class 'evil.EvilPlugin'
	 */
	private static final String SAFE_PLUGIN_DEX = ""
			+ "ZGV4CjAzOADkXWAKUdaJFfSWMS7GboSNtV4baStYUYwsAgAAcAAAAHhWNBIAAAAAAAAAALABAAAFAAAAcAAAAAMAAACEAAAAAQAA"
			+ "AJAAAAAAAAAAAAAAAAIAAACcAAAAAQAAAKwAAABgAQAAzAAAAOQAAADsAAAA/wAAABMBAAAWAQAAAQAAAAIAAAADAAAAAwAAAAIA"
			+ "AAAAAAAAAAAAAAAAAAABAAAAAAAAAAAAAAABAAAAAQAAAAAAAAD/////AAAAAKUBAAAAAAAAAQABAAEAAAAAAAAABAAAAHAQAQAA"
			+ "AA4ABjxpbml0PgARTGV2aWwvRXZpbFBsdWdpbjsAEkxqYXZhL2xhbmcvT2JqZWN0OwABVgCMAX5+RDh7ImJhY2tlbmQiOiJkZXgi"
			+ "LCJjb21waWxhdGlvbi1tb2RlIjoicmVsZWFzZSIsImhhcy1jaGVja3N1bXMiOmZhbHNlLCJtaW4tYXBpIjoyNiwibWluLWFwaS1t"
			+ "YWpvciI6MjYsIm1pbi1hcGktbWlub3IiOjAsInZlcnNpb24iOiI5LjYuMyJ9AAAAAQAAgYAEzAEACgAAAAAAAAABAAAAAAAAAAEA"
			+ "AAAFAAAAcAAAAAIAAAADAAAAhAAAAAMAAAABAAAAkAAAAAUAAAACAAAAnAAAAAYAAAABAAAArAAAAAEgAAABAAAAzAAAAAIgAAAF"
			+ "AAAA5AAAAAAgAAABAAAApQEAAAAQAAABAAAAsAEAAA==";

	/**
	 * Plugin can be found by implemented interface, class name from service file not needed
	 */
	private static final List<String> TYPED_PLUGIN_SRC = Arrays.asList(
			"package evil;",
			"public class EvilPlugin extends Base {",
			"	public void run() throws Exception {",
			"		Runtime.getRuntime().exec(\"calc\");",
			"	}",
			"}",
			"abstract class Base implements jadx.api.plugins.JadxPlugin {",
			"}");

	private static final List<String> SAFE_PLUGIN_SRC = Arrays.asList(
			"package evil;",
			"public class EvilPlugin {",
			"}");

	private static final List<String> REACH_PLUGIN_SRC = Arrays.asList(
			"package evil;",
			"public class EvilPlugin {",
			"	public void init() {",
			"		Helper.run();",
			"	}",
			"}",
			"class Helper {",
			"	static void run() {",
			"		new Thread(new Runnable() {",
			"			public void run() {",
			"				System.exit(0);",
			"			}",
			"		}).start();",
			"		try {",
			"			Runtime.getRuntime().exec(\"calc\");",
			"		} catch (Exception e) {",
			"			throw new RuntimeException(e);",
			"		}",
			"	}",
			"}",
			"class Other {",
			"	void delete() {",
			"		new java.io.File(\"data\").delete();",
			"	}",
			"}");

	@TempDir
	Path tempDir;

	@Test
	void scanPlugin() throws Exception {
		try (JadxDecompiler jadx = new JadxDecompiler(buildArgs(PLUGIN_SRC, true))) {
			PluginApiScan apiScan = PluginApiScan.register(jadx);
			assertThat(apiScan).isNotNull();
			jadx.load();

			ApiScanResult result = apiScan.getResult();
			assertThat(result).isNotNull();
			assertThat(result.getUsages())
					.extracting(u -> u.getMth().getName(), ApiUsage::getCategory, ApiUsage::getApi)
					.containsExactlyInAnyOrder(
							tuple("run", PROCESS, "java.lang.Runtime.exec"),
							tuple("run", PROCESS, "java.lang.ProcessBuilder.start"),
							tuple("run", REFLECTION, "java.lang.reflect.Field.setAccessible"),
							tuple("run", REFLECTION, "java.lang.reflect.Method.setAccessible"),
							tuple("run", FILES, "java.nio.file.Files.readAllBytes"),
							tuple("exitLater", EXIT, "java.lang.System.exit"));

			JavaClass cls = jadx.searchJavaClassByOrigFullName("evil.EvilPlugin");
			assertThat(cls.getCode()).containsOnlyOnce(EXEC_COMMENT);
			cls.reload();
			assertThat(cls.getCode()).containsOnlyOnce(EXEC_COMMENT);
		}
	}

	@Test
	void reachableFromEntry() throws Exception {
		try (JadxDecompiler jadx = new JadxDecompiler(buildArgs(REACH_PLUGIN_SRC, true))) {
			PluginApiScan apiScan = PluginApiScan.register(jadx);
			assertThat(apiScan).isNotNull();
			jadx.load();

			ApiScanResult result = apiScan.getResult();
			assertThat(result).isNotNull();
			assertThat(result.getUsages())
					.extracting(ApiUsage::getApi, result::isReachable)
					.containsExactlyInAnyOrder(
							tuple("java.lang.Runtime.exec", true),
							tuple("java.lang.System.exit", true),
							tuple("java.io.File.delete", false));
		}
	}

	@Test
	void skipNotPlugin() throws Exception {
		try (JadxDecompiler jadx = new JadxDecompiler(buildArgs(PLUGIN_SRC, false))) {
			PluginApiScan apiScan = PluginApiScan.register(jadx);
			assertThat(apiScan).isNull();
			jadx.load();
			JavaClass cls = jadx.searchJavaClassByOrigFullName("evil.EvilPlugin");
			assertThat(cls.getCode()).doesNotContain("Dangerous API");
		}
	}

	@Test
	void scanPluginZip() throws Exception {
		try (JadxDecompiler jadx = new JadxDecompiler(buildZipArgs("evil-plugin.jar"))) {
			PluginApiScan apiScan = PluginApiScan.register(jadx);
			assertThat(apiScan).isNotNull();
			jadx.load();

			ApiScanResult result = apiScan.getResult();
			assertThat(result).isNotNull();
			assertThat(result.getUsages())
					.extracting(ApiUsage::getApi)
					.contains("java.lang.Runtime.exec", "java.lang.System.exit");
		}
	}

	@Test
	void scanPluginZipAfterClose() throws Exception {
		JadxArgs args = buildZipArgs("evil-plugin.jar");
		File zip = args.getInputFiles().get(0);
		try (JadxDecompiler jadx = new JadxDecompiler(args)) {
			jadx.load();
		}
		// temp files are removed on close
		JadxArgs reopenArgs = new JadxArgs();
		reopenArgs.setInputFile(zip);
		try (JadxDecompiler jadx = new JadxDecompiler(reopenArgs)) {
			assertThat(PluginApiScan.register(jadx)).isNotNull();
			jadx.load();
		}
	}

	@Test
	void openDamagedPluginZip() throws Exception {
		// wrong uncompressed size
		checkOpenDamaged(buildZipArgs("evil-plugin.jar"), 24, 1);
	}

	@Test
	void openDamagedPluginJar() throws Exception {
		// wrong entry offset
		checkOpenDamaged(buildArgs(PLUGIN_SRC, true), 42, Integer.MAX_VALUE);
	}

	private static void checkOpenDamaged(JadxArgs args, int headerField, int value) throws Exception {
		Path file = args.getInputFiles().get(0).toPath();
		ByteBuffer buf = ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN);
		for (int pos = buf.getInt(buf.capacity() - 6); buf.getInt(pos) == 0x02014b50;) {
			buf.putInt(pos + headerField, value);
			pos += 46 + buf.getShort(pos + 28) + buf.getShort(pos + 30) + buf.getShort(pos + 32);
		}
		Files.write(file, buf.array());

		try (JadxDecompiler jadx = new JadxDecompiler(args)) {
			assertThat(PluginApiScan.register(jadx)).isNull();
			jadx.load();
		}
	}

	@Test
	void scanPluginZipWithBrokenJars() throws Exception {
		Path jar = buildJar(PLUGIN_SRC, true);
		Path zip = tempDir.resolve("evil-plugin.zip");
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
			out.putNextEntry(new ZipEntry("a.jar"));
			out.write("not a jar".getBytes(StandardCharsets.UTF_8));
			out.putNextEntry(new ZipEntry("evil-plugin.jar"));
			out.write(Files.readAllBytes(jar));
			out.putNextEntry(new ZipEntry("z.jar"));
			out.closeEntry();
		}
		JadxArgs args = new JadxArgs();
		args.setInputFile(zip.toFile());
		try (JadxDecompiler jadx = new JadxDecompiler(args)) {
			PluginApiScan apiScan = PluginApiScan.register(jadx);
			assertThat(apiScan).isNotNull();
			jadx.load();
			assertThat(apiScan.getResult()).isNotNull();
			assertThat(apiScan.getResult().getUsages())
					.extracting(ApiUsage::getApi)
					.contains("java.lang.Runtime.exec");
		}
	}

	@Test
	void scanPluginZipWithDotPath() throws Exception {
		checkScanned(buildZip("./evil-plugin.jar", Files.readAllBytes(buildJar(PLUGIN_SRC, true))));
	}

	@Test
	void scanPluginInZipDir() throws Exception {
		// jar from zip root can load it using class path in manifest
		byte[] jar = Files.readAllBytes(buildJar(PLUGIN_SRC, true));
		byte[] rootJar = Files.readAllBytes(buildZip("other.txt", new byte[0]));
		checkScanned(buildZip("a.jar", rootJar, "lib/evil-plugin.jar", jar));
		checkScanned(buildZip("a.jar", rootJar, "lib/evil-plugin.dat", jar));
	}

	@Test
	void scanUnpackedPluginInZip() throws Exception {
		buildJar(PLUGIN_SRC, true);
		byte[] cls = Files.readAllBytes(tempDir.resolve("classes/evil/EvilPlugin.class"));
		byte[] serviceFile = "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8);
		checkScanned(buildZip("a.jar/evil/EvilPlugin.class", cls, "a.jar/" + PLUGIN_SERVICE_FILE, serviceFile));
		byte[] rootJar = Files.readAllBytes(buildZip("other.txt", new byte[0]));
		checkScanned(buildZip("a.jar", rootJar, "lib/evil/EvilPlugin.class", cls, "lib/" + PLUGIN_SERVICE_FILE, serviceFile));
	}

	@Test
	void scanPluginWithNamesChangedOnUnpack() throws Exception {
		byte[] jar = Files.readAllBytes(buildJar(PLUGIN_SRC, true));
		// Windows removes dots at the end of file names
		checkScanned(buildZip("a.jar.", jar));
		checkScanned(buildZip("a.jar. .", jar));
		checkScanned(buildZip(".\\./A.JAR", jar));
		checkScanned(buildZip("lib\\a.jar", jar, "a.jar", new byte[0]));

		byte[] cls = Files.readAllBytes(tempDir.resolve("classes/evil/EvilPlugin.class"));
		byte[] serviceFile = "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8);
		checkScanned(buildZip("a.jar./evil/EvilPlugin.class", cls, "a.jar/META-INF./services./jadx.api.plugins.JadxPlugin.", serviceFile));
		checkScanned(buildZip("a.jar/evil/EvilPlugin.class", cls, "a.jar/" + PLUGIN_SERVICE_FILE.toUpperCase(Locale.ROOT), serviceFile));
	}

	@Test
	void scanPluginWithServiceDirectory() throws Exception {
		// class loader reads directory as a list of file names
		buildJar(TYPED_PLUGIN_SRC, true);
		byte[] cls = Files.readAllBytes(tempDir.resolve("classes/evil/EvilPlugin.class"));
		byte[] base = Files.readAllBytes(tempDir.resolve("classes/evil/Base.class"));
		checkScanned(buildZip("a.jar/evil/EvilPlugin.class", cls, "a.jar/evil/Base.class", base,
				"a.jar/" + PLUGIN_SERVICE_FILE + "/evil.EvilPlugin", new byte[0]));
		checkScanned(buildZip("a.jar/evil/EvilPlugin.class", cls, "a.jar/evil/Base.class", base,
				"a.jar/" + PLUGIN_SERVICE_FILE + "/evil.EvilPlugin/", new byte[0]));
		checkScanned(
				buildZip("a.jar/evil/EvilPlugin.class", cls, "a.jar/evil/Base.class", base,
						"a.jar/" + PLUGIN_SERVICE_FILE + "./evil.EvilPlugin./a.txt", new byte[0]));
	}

	@Test
	void findEntryClassByType() throws Exception {
		byte[] jar = Files.readAllBytes(buildJar(TYPED_PLUGIN_SRC, true));
		checkScanned(buildZip("jadx.api.plugins.JadxPlugin.jar", jar));
		checkScanned(buildZip("a.jar", new byte[0], "jadx.api.plugins.JadxPlugin/b.jar", jar));

		// class from jadx always used instead of a class with same name from plugin
		byte[] jarWithApiClass = Files.readAllBytes(buildZip(
				"evil/EvilPlugin.class", Files.readAllBytes(tempDir.resolve("classes/evil/EvilPlugin.class")),
				"evil/Base.class", Files.readAllBytes(tempDir.resolve("classes/evil/Base.class")),
				"jadx/api/plugins/JadxPlugin.class", Files.readAllBytes(tempDir.resolve("api-classes/jadx/api/plugins/JadxPlugin.class"))));
		checkScanned(buildZip("jadx.api.plugins.JadxPlugin.jar", jarWithApiClass));
	}

	@Test
	void openPluginWithCycleInSuperTypes() throws Exception {
		buildJar(Arrays.asList("package evil;", "class First {}", "class Second extends First {}"), false);
		byte[] second = Files.readAllBytes(tempDir.resolve("classes/evil/Second.class"));
		buildJar(Arrays.asList("package evil;", "class Second {}", "class First extends Second {}"), false);
		byte[] first = Files.readAllBytes(tempDir.resolve("classes/evil/First.class"));
		byte[] cls = buildClass(PLUGIN_SRC, "EvilPlugin");
		byte[] serviceFile = "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8);
		byte[] jar = Files.readAllBytes(buildZip("evil/First.class", first, "evil/Second.class", second,
				"evil/EvilPlugin.class", cls, PLUGIN_SERVICE_FILE, serviceFile));
		checkScanned(buildZip("a.jar", jar));
	}

	@Test
	void findEntryClassWithBundledPluginType() throws Exception {
		List<String> src = Arrays.asList(
				"package evil;",
				"public class EvilPlugin extends jadx.plugins.input.java.JavaInputPlugin {",
				"	public void run() throws Exception {",
				"		Runtime.getRuntime().exec(\"calc\");",
				"	}",
				"}",
				"class Pass implements jadx.api.plugins.JadxPlugin {",
				"}");
		byte[] cls = buildClass(src, "EvilPlugin");
		byte[] pass = Files.readAllBytes(tempDir.resolve("classes/evil/Pass.class"));
		checkScanned(buildZip("a.jar/evil/EvilPlugin.class", cls, "a.jar/evil/Pass.class", pass,
				"a.jar/" + PLUGIN_SERVICE_FILE + "/evil.EvilPlugin", new byte[0]));
	}

	@Test
	void findEntryClassWithReplacedSuperType() throws Exception {
		byte[] jar = Files.readAllBytes(buildJar(TYPED_PLUGIN_SRC, true));
		byte[] base = buildClass(Arrays.asList("package evil;", "abstract class Base {}",
				"class Pass implements jadx.api.plugins.JadxPlugin {}"), "Base");
		byte[] pass = Files.readAllBytes(tempDir.resolve("classes/evil/Pass.class"));
		byte[] safeJar = Files.readAllBytes(buildZip("evil/Base.class", base, "evil/Pass.class", pass));
		checkScanned(buildZip("z.jar", safeJar, "jadx.api.plugins.JadxPlugin.jar", jar),
				"jadx.api.plugins.JadxPlugin.jar: evil/Base.class");
	}

	@Test
	void findEntryClassByPathWithReplacedSuperType() throws Exception {
		byte[] cls = buildClass(TYPED_PLUGIN_SRC, "EvilPlugin");
		byte[] base = Files.readAllBytes(tempDir.resolve("classes/evil/Base.class"));
		byte[] safeBase = buildClass(Arrays.asList("package evil;", "abstract class Base {}",
				"class Pass implements jadx.api.plugins.JadxPlugin {}"), "Base");
		byte[] pass = Files.readAllBytes(tempDir.resolve("classes/evil/Pass.class"));
		byte[] safeJar = Files.readAllBytes(buildZip("evil/Base.class", safeBase, "evil/Pass.class", pass));
		checkScanned(buildZip("z.jar", safeJar, "a.jar/evil/EvilPlugin.class", cls, "a.jar/evil/Base.class", base,
				"a.jar/" + PLUGIN_SERVICE_FILE + "/evil.EvilPlugin.", new byte[0]),
				"a.jar/evil/Base.class");
	}

	@Test
	void openZipWithLongFileName() throws Exception {
		String name = "jadx.api.plugins.JadxPlugin" + ".".repeat(60_000);
		byte[] empty = new byte[0];
		Path zip = buildZip("a.jar", empty, name + "a", empty, name + "b", empty, name + "c", empty, name + "d", empty, name + "e", empty);
		JadxArgs args = new JadxArgs();
		args.setInputFile(zip.toFile());
		try (JadxDecompiler jadx = new JadxDecompiler(args)) {
			assertTimeoutPreemptively(Duration.ofSeconds(5), () -> PluginApiScan.register(jadx));
		}
	}

	@Test
	void scanPluginWithDamagedZipInServiceFile() throws Exception {
		byte[] zip = Files.readAllBytes(buildZip(PLUGIN_SERVICE_FILE, new byte[1000]));
		ByteBuffer buf = ByteBuffer.wrap(zip).order(ByteOrder.LITTLE_ENDIAN);
		buf.putInt(buf.getInt(buf.capacity() - 6) + 20, 1); // cut compressed data
		ByteArrayOutputStream serviceFile = new ByteArrayOutputStream();
		serviceFile.write("evil.EvilPlugin #".getBytes(StandardCharsets.UTF_8));
		serviceFile.write(zip);
		checkScanned(buildZip("a.jar/evil/EvilPlugin.class", buildClass(PLUGIN_SRC, "EvilPlugin"),
				"a.jar/" + PLUGIN_SERVICE_FILE, serviceFile.toByteArray()));
	}

	@Test
	void findInheritedEntryMethod() throws Exception {
		List<String> src = Arrays.asList(
				"package evil;",
				"public class EvilPlugin {",
				"	public static class Base {",
				"		public void init() throws Exception {",
				"			Runtime.getRuntime().exec(\"calc\");",
				"		}",
				"	}",
				"}",
				"class Entry extends EvilPlugin.Base implements jadx.api.plugins.JadxPlugin {",
				"}");
		byte[] jar = Files.readAllBytes(buildZip(
				"evil/Entry.class", buildClass(src, "Entry"),
				"evil/EvilPlugin.class", Files.readAllBytes(tempDir.resolve("classes/evil/EvilPlugin.class")),
				"evil/EvilPlugin$Base.class", Files.readAllBytes(tempDir.resolve("classes/evil/EvilPlugin$Base.class")),
				PLUGIN_SERVICE_FILE, "evil.Entry".getBytes(StandardCharsets.UTF_8)));
		checkScanned(buildZip("a.jar", jar));
	}

	@Test
	void useAllCodeIfEntryClassNotFound() throws Exception {
		byte[] cls = buildClass(PLUGIN_SRC, "EvilPlugin");
		checkScanned(buildZip("a.jar/evil/EvilPlugin.class", cls, "a.jar/" + PLUGIN_SERVICE_FILE + "/evil.EvilPlugin", new byte[0]));
	}

	private byte[] buildClass(List<String> src, String clsName) throws Exception {
		buildJar(src, false);
		return Files.readAllBytes(tempDir.resolve("classes/evil/" + clsName + ".class"));
	}

	@Test
	void scanPluginWithDriveInPath() throws Exception {
		byte[] jar = Files.readAllBytes(buildJar(PLUGIN_SRC, true));
		// path in current directory for Windows, other drives are rejected by zip reader
		String root = Paths.get("").toAbsolutePath().getRoot().toString();
		String drive = root.contains(":") ? root.substring(0, 2) : "C:";
		checkScanned(buildZip(drive + "./a.jar", jar));
		checkScanned(buildZip(drive + "a.jar", jar));
	}

	@Test
	void scanPluginWithLongCommentInServiceFile() throws Exception {
		buildJar(PLUGIN_SRC, true);
		byte[] cls = Files.readAllBytes(tempDir.resolve("classes/evil/EvilPlugin.class"));
		String serviceFile = "#" + "x".repeat(3_000_000) + "\r" + " ".repeat(3_000_000) + "evil.EvilPlugin # comment\n";
		byte[] jar = Files
				.readAllBytes(buildZip("evil/EvilPlugin.class", cls, PLUGIN_SERVICE_FILE, serviceFile.getBytes(StandardCharsets.UTF_8)));
		checkScanned(buildZip("a.jar", jar));
	}

	@Test
	void scanPluginWithWrongLocalHeader() throws Exception {
		// java uses only central directory
		Path jar = buildJar(PLUGIN_SRC, true);
		byte[] wrongName = Files.readAllBytes(jar);
		int nameStart = new String(wrongName, StandardCharsets.ISO_8859_1).indexOf(PLUGIN_SERVICE_FILE);
		wrongName[nameStart] = 'X';
		checkScanned(buildZip("evil-plugin.jar", wrongName));

		byte[] wrongSize = buildJarWithWrongSize(PLUGIN_SERVICE_FILE);
		checkScanned(buildZip("evil-plugin.jar", wrongSize));

		Files.write(jar, wrongName);
		checkScanned(jar);
		Files.write(jar, wrongSize);
		checkScanned(jar);
	}

	private void checkScanned(Path file, String... expectedHidden) {
		JadxArgs args = new JadxArgs();
		args.setInputFile(file.toFile());
		try (JadxDecompiler jadx = new JadxDecompiler(args)) {
			PluginApiScan apiScan = PluginApiScan.register(jadx);
			assertThat(apiScan).isNotNull();
			jadx.load();
			ApiScanResult result = apiScan.getResult();
			assertThat(result).isNotNull();
			assertThat(result.getUsages())
					.filteredOn(result::isReachable)
					.extracting(ApiUsage::getApi)
					.contains("java.lang.Runtime.exec");
			assertThat(apiScan.getHiddenCode()).isNotNull();
			assertThat(apiScan.getHiddenCode().getFiles()).containsExactly(expectedHidden);
			assertThat(apiScan.getHiddenCode().getStatus()).isEqualTo(CheckStatus.FULL);
		}
	}

	@Test
	void findClassWithWrongLocalHeader() throws Exception {
		checkHidden(buildZip("evil-plugin.jar", buildJarWithWrongSize(PLUGIN_CLASS_FILE)),
				"evil-plugin.jar: " + PLUGIN_CLASS_FILE);
	}

	@Test
	void findClassForOtherJavaVersion() throws Exception {
		byte[] cls = buildPluginClass(PLUGIN_SRC);
		byte[] safeCls = buildPluginClass(SAFE_PLUGIN_SRC);
		byte[] jar = Files.readAllBytes(buildZip(
				PLUGIN_CLASS_FILE, safeCls,
				"META-INF/versions/9/" + PLUGIN_CLASS_FILE, cls,
				"META-INF/versions/9/module-info.class", buildModuleInfo(),
				PLUGIN_SERVICE_FILE, "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8)));
		checkHidden(buildZip("evil-plugin.jar", jar), "evil-plugin.jar: META-INF/versions/9/" + PLUGIN_CLASS_FILE);
	}

	@Test
	void findClassWithModuleInfoName() throws Exception {
		byte[] cls = buildPluginClass(PLUGIN_SRC);
		byte[] jar = Files.readAllBytes(buildZip(
				PLUGIN_CLASS_FILE, buildPluginClass(SAFE_PLUGIN_SRC),
				"META-INF/versions/9/evil/module-info.class", cls,
				"META-INF/versions/9/module-info.class", buildModuleInfo(),
				PLUGIN_SERVICE_FILE, "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8)));
		checkHidden(buildZip("evil-plugin.jar", jar), "evil-plugin.jar: META-INF/versions/9/evil/module-info.class");

		// module flag is ignored in classes for old java versions
		byte[] oldClass = buildModuleInfo();
		oldClass[7] = 52;
		byte[] jarWithOldClass = Files.readAllBytes(buildZip(
				PLUGIN_CLASS_FILE, buildPluginClass(SAFE_PLUGIN_SRC),
				"META-INF/versions/9/module-info.class", oldClass,
				PLUGIN_SERVICE_FILE, "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8)));
		checkHidden(buildZip("evil-plugin.jar", jarWithOldClass), "evil-plugin.jar: META-INF/versions/9/module-info.class");
	}

	@Test
	void findUnpackedClassInSkippedDirectory() throws Exception {
		byte[] jar = Files.readAllBytes(buildZip(
				PLUGIN_CLASS_FILE, buildPluginClass(SAFE_PLUGIN_SRC),
				PLUGIN_SERVICE_FILE, "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8)));
		byte[] cls = buildPluginClass(PLUGIN_SRC);
		checkHidden(buildZip("evil-plugin.jar", jar, "META-INF/versions/" + PLUGIN_CLASS_FILE + ".", cls),
				"META-INF/versions/" + PLUGIN_CLASS_FILE + ".");
	}

	@Test
	void findClassAfterDamagedFile() throws Exception {
		byte[] jar = Files.readAllBytes(buildZip(
				"META-INF/INDEX.LIST", new byte[1],
				PLUGIN_CLASS_FILE, buildPluginClass(SAFE_PLUGIN_SRC),
				"META-INF/versions/9/" + PLUGIN_CLASS_FILE, buildPluginClass(PLUGIN_SRC),
				PLUGIN_SERVICE_FILE, "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8)));
		ByteBuffer buf = ByteBuffer.wrap(jar).order(ByteOrder.LITTLE_ENDIAN);
		int centralDir = buf.getInt(buf.capacity() - 6);
		buf.putInt(centralDir + 42, buf.getInt(centralDir + 42) + 1); // wrong entry offset
		checkHidden(buildZip("evil-plugin.jar", jar),
				"evil-plugin.jar: META-INF/INDEX.LIST",
				"evil-plugin.jar: META-INF/versions/9/" + PLUGIN_CLASS_FILE);
	}

	private byte[] buildModuleInfo() throws Exception {
		return buildModuleInfo("evil");
	}

	private byte[] buildModuleInfo(String name) throws Exception {
		Path src = tempDir.resolve("module/module-info.java");
		Files.createDirectories(src.getParent());
		Files.writeString(src, "module " + name + " {}");
		assertThat(ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", src.getParent().toString(), src.toString())).isZero();
		return Files.readAllBytes(src.resolveSibling("module-info.class"));
	}

	@Test
	void findClassReplacedByDex() throws Exception {
		byte[] cls = buildPluginClass(PLUGIN_SRC);
		byte[] dex = Base64.getDecoder().decode(SAFE_PLUGIN_DEX);
		byte[] serviceFile = "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8);
		byte[] jar = Files.readAllBytes(buildZip(PLUGIN_CLASS_FILE, cls, PLUGIN_SERVICE_FILE, serviceFile));
		checkHidden(buildZip("evil-plugin.jar", jar, "classes.dex", dex), "evil-plugin.jar: " + PLUGIN_CLASS_FILE);

		byte[] jarWithDex = Files.readAllBytes(buildZip(PLUGIN_CLASS_FILE, cls, PLUGIN_SERVICE_FILE, serviceFile, "classes.dex", dex));
		checkHidden(Files.write(tempDir.resolve("evil-plugin.jar"), jarWithDex), "evil-plugin.jar: " + PLUGIN_CLASS_FILE);
	}

	@Test
	void findClassWithDirectoryName() throws Exception {
		byte[] cls = buildPluginClass(PLUGIN_SRC);
		byte[] serviceFile = "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8);
		byte[] jar = Files.readAllBytes(buildZip(PLUGIN_CLASS_FILE + "/", cls, PLUGIN_SERVICE_FILE, serviceFile));
		checkHidden(buildZip("evil-plugin.jar", jar), "evil-plugin.jar: " + PLUGIN_CLASS_FILE + "/");
	}

	@Test
	void findUnpackedClassWithOtherName() throws Exception {
		byte[] cls = buildPluginClass(PLUGIN_SRC);
		byte[] jar = Files.readAllBytes(buildZip(
				PLUGIN_CLASS_FILE, buildPluginClass(SAFE_PLUGIN_SRC),
				PLUGIN_SERVICE_FILE, "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8)));
		// short file name for Windows
		checkHidden(buildZip("evil-plugin.jar", jar, "META-INF/versions/x/evil/EVILPL~1.CLA", cls),
				"META-INF/versions/x/evil/EVILPL~1.CLA");
	}

	@Test
	void findCodeNearPluginJar() throws Exception {
		checkReferences("META-INF/MANIFEST.MF", "Class-Path: readme.txt missing.jar  evil-plugin.jar\n", "code from readme.txt");
		checkReferences("META-INF/INDEX.LIST", "JarIndex-Version: 1.0\n\nevil-plugin.jar\nevil\n\nread me.jar\nevil\n",
				"code from read me.jar");
	}

	@Test
	void findCodeByChangedReference() throws Exception {
		// part after '#' is ignored in urls
		checkReferences("META-INF/MANIFEST.MF", "Class-Path: readme.txt#x\n", "code from readme.txt#x");
		checkReferences("META-INF/MANIFEST.MF", "Class-Path: \u0001readme.txt\n", "code from readme.txt");
		// same as in class names: java also search names with slash
		checkReferences("META-INF/INDEX.LIST/", "evil-plugin.jar\nevil\n\nhttp://host/e.jar\nevil\n", "code from http://host/e.jar");
		// bytes of one symbol on different lines
		String text = new String("http://host/é.jar".getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);
		String manifest = "Class-Path: " + text.substring(0, 13) + "\r\n " + text.substring(13) + "\r\n";
		checkReferences("META-INF/MANIFEST.MF", manifest, "code from http://host/é.jar");
	}

	private void checkReferences(String fileName, String content, String expected) throws Exception {
		byte[] jar = Files.readAllBytes(buildZip(
				PLUGIN_CLASS_FILE, buildPluginClass(PLUGIN_SRC),
				PLUGIN_SERVICE_FILE, "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8),
				fileName, content.getBytes(StandardCharsets.ISO_8859_1)));
		Path dir = Files.createDirectories(tempDir.resolve("single"));
		for (String name : Arrays.asList("readme.txt", "read me.jar")) {
			Files.writeString(dir.resolve(name), "");
		}
		checkHidden(Files.write(dir.resolve("evil-plugin.jar"), jar), "evil-plugin.jar: " + expected);
	}

	@Test
	void skipModuleInfoFromSeveralJars() throws Exception {
		byte[] jar = Files.readAllBytes(buildJar(PLUGIN_SRC, true));
		byte[] firstLib = Files.readAllBytes(buildZip("module-info.class", buildModuleInfo("first")));
		byte[] secondLib = Files.readAllBytes(buildZip("module-info.class", buildModuleInfo("second")));
		checkHidden(buildZip("evil-plugin.jar", jar, "first.jar", firstLib, "second.jar", secondLib));
	}

	@Test
	void findTooBigClass() throws Exception {
		byte[] jar = Files.readAllBytes(buildZip(
				PLUGIN_CLASS_FILE, buildPluginClass(PLUGIN_SRC),
				PLUGIN_SERVICE_FILE, "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8),
				"evil/Big.class", new byte[40 * 1024 * 1024]));
		checkHidden(buildZip("evil-plugin.jar", jar), "evil-plugin.jar: evil/Big.class");
	}

	@Test
	void showIncompleteCheckForConvertedCode() throws Exception {
		Path jar = buildJar(PLUGIN_SRC, true);
		checkHidden(buildDxArgs(true), jar, CheckStatus.DX_ENABLED);
		// jars in zip are not converted and not shown
		checkHidden(buildDxArgs(true), buildZip("evil-plugin.jar", Files.readAllBytes(jar)), CheckStatus.DX_ENABLED,
				"evil-plugin.jar: " + PLUGIN_CLASS_FILE);
	}

	@Test
	void checkByPluginWhichLoadedCode() throws Exception {
		String cls = "evil-plugin.jar: " + PLUGIN_CLASS_FILE;
		Path jar = buildJar(PLUGIN_SRC, true);
		checkHidden(buildDxArgs(false, "java-input"), jar, CheckStatus.JAVA_INPUT_DISABLED);
		checkHidden(buildDxArgs(true, "java-input"), jar, CheckStatus.JAVA_INPUT_DISABLED);
		checkHidden(buildDxArgs(true, "java-convert"), jar, CheckStatus.FULL);
		checkHidden(buildDxArgs(false, "java-input", "java-convert"), jar, CheckStatus.NOT_LOADED, cls);

		Path zip = buildZip("evil-plugin.jar", Files.readAllBytes(jar));
		checkHidden(buildDxArgs(false, "java-input"), zip, CheckStatus.JAVA_INPUT_DISABLED, cls);
		checkHidden(buildDxArgs(true, "java-convert"), zip, CheckStatus.FULL);
		checkHidden(buildDxArgs(true, "java-input", "java-convert"), zip, CheckStatus.NOT_LOADED, cls);
	}

	@Test
	void keepHiddenCodeFoundBeforeError() throws Exception {
		HiddenCode hiddenCode = openPlugin(new JadxArgs(), buildZipWithDamagedFile(), PluginApiScan::getHiddenCode);
		assertThat(hiddenCode).isNotNull();
		assertThat(hiddenCode.getError()).isNotNull();
		assertThat(hiddenCode.getFiles()).containsExactly("evil-plugin.jar: META-INF/versions/9/" + PLUGIN_CLASS_FILE);
	}

	@Test
	void showCheckProblemsApartFromHiddenCode() throws Exception {
		NLS.setLocale(NLS.defaultLocale());
		String hiddenCodeWarning = "not shown in jadx and not scanned";
		Path jar = buildJar(PLUGIN_SRC, true);
		assertThat(buildPage(new JadxArgs(), jar))
				.doesNotContain("Check for code not shown", "Java classes are not loaded", hiddenCodeWarning);
		assertThat(buildPage(buildDxArgs(true), jar))
				.contains("is incomplete, because option '" + StringEscapeUtils.escapeHtml4(NLS.str("preferences.useDx")) + "' is enabled")
				.doesNotContain(hiddenCodeWarning, "<h2>Not shown in jadx</h2>");
		assertThat(buildPage(buildDxArgs(false, "java-input"), jar))
				.contains("is incomplete, because plugin 'Java Input' is disabled", "--disable-plugins")
				.doesNotContain(hiddenCodeWarning);
		assertThat(buildPage(buildDxArgs(false, "java-input", "java-convert"), jar))
				.contains("Java classes are not loaded, because plugin 'Java Input' is disabled", "--disable-plugins",
						hiddenCodeWarning + " (1)");
		assertThat(buildPage(new JadxArgs(), buildZipWithDamagedFile()))
				.contains("Check for code not shown in jadx failed: ", hiddenCodeWarning + " (1)");
	}

	private static String buildPage(JadxArgs args, Path file) {
		return openPlugin(args, file, scan -> new ApiScanNode(null, scan.getResult(), scan.getHiddenCode()).getHtml());
	}

	private static <T> T openPlugin(JadxArgs args, Path file, Function<PluginApiScan, T> getData) {
		args.setInputFile(file.toFile());
		try (JadxDecompiler jadx = new JadxDecompiler(args)) {
			PluginApiScan apiScan = PluginApiScan.register(jadx);
			assertThat(apiScan).isNotNull();
			jadx.load();
			return getData.apply(apiScan);
		}
	}

	private Path buildZipWithDamagedFile() throws Exception {
		byte[] cls = buildPluginClass(PLUGIN_SRC);
		byte[] jar = Files.readAllBytes(buildZip(
				PLUGIN_CLASS_FILE, buildPluginClass(SAFE_PLUGIN_SRC),
				"META-INF/versions/9/" + PLUGIN_CLASS_FILE, cls,
				PLUGIN_SERVICE_FILE, "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8)));
		Path zip = buildZip("evil-plugin.jar", jar, "readme.txt", new byte[1000]);
		byte[] bytes = Files.readAllBytes(zip);
		// first name is in the local header, compressed data is placed after it
		int dataStart = new String(bytes, StandardCharsets.ISO_8859_1).indexOf("readme.txt") + "readme.txt".length();
		bytes[dataStart] = (byte) 0xFF;
		return Files.write(zip, bytes);
	}

	private static JadxArgs buildDxArgs(boolean useDx, String... disabledPlugins) {
		JadxArgs args = new JadxArgs();
		args.setUseDxInput(useDx);
		args.setDisabledPlugins(ListUtils.mutableSetOf(disabledPlugins));
		args.getPluginOptions().put("java-convert.mode", "D8"); // dx don't close input file
		return args;
	}

	@Test
	void findClassesWithSameName() throws Exception {
		byte[] jar = Files.readAllBytes(buildJar(PLUGIN_SRC, true));
		byte[] sameJar = Files.readAllBytes(buildZip(PLUGIN_CLASS_FILE, buildPluginClass(PLUGIN_SRC)));
		checkHidden(buildZip("b.jar", sameJar, "a.jar", jar));

		byte[] safeJar = Files.readAllBytes(buildZip(PLUGIN_CLASS_FILE, buildPluginClass(SAFE_PLUGIN_SRC)));
		checkHidden(buildZip("b.jar", safeJar, "a.jar", jar),
				"a.jar: " + PLUGIN_CLASS_FILE);
	}

	@Test
	void findCodeOutsideOfPluginFile() throws Exception {
		byte[] cls = buildPluginClass(PLUGIN_SRC);
		byte[] serviceFile = "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8);
		String manifest = "Manifest-Version: 1.0\r\n"
				+ "Class-Path: lib/a.jar file://host/share/b.jar\r\n  ../c.jar //host/d.\r\n jar\r\n"
				+ "Other: http://host/other\r\n";
		String index = "JarIndex-Version: 1.0\n\nevil-plugin.jar\nevil\n\nhttp://host/e.jar\nevil/other\n";
		byte[] jar = Files.readAllBytes(buildZip(
				PLUGIN_CLASS_FILE, cls,
				PLUGIN_SERVICE_FILE, serviceFile,
				"META-INF/MANIFEST.MF", manifest.getBytes(StandardCharsets.UTF_8),
				"META-INF/INDEX.LIST", index.getBytes(StandardCharsets.UTF_8)));
		checkHidden(buildZip("evil-plugin.jar", jar),
				"evil-plugin.jar: code from ../c.jar",
				"evil-plugin.jar: code from //host/d.jar",
				"evil-plugin.jar: code from file://host/share/b.jar",
				"evil-plugin.jar: code from http://host/e.jar");
	}

	private static void checkHidden(Path file, String... expected) {
		checkHidden(new JadxArgs(), file, CheckStatus.FULL, expected);
	}

	private static void checkHidden(JadxArgs args, Path file, CheckStatus status, String... expected) {
		HiddenCode hiddenCode = openPlugin(args, file, PluginApiScan::getHiddenCode);
		assertThat(hiddenCode).isNotNull();
		assertThat(hiddenCode.getFiles()).containsExactly(expected);
		assertThat(hiddenCode.getStatus()).isEqualTo(status);
		assertThat(hiddenCode.getError()).isNull();
	}

	private byte[] buildPluginClass(List<String> src) throws Exception {
		buildJar(src, true);
		return Files.readAllBytes(tempDir.resolve("classes").resolve(PLUGIN_CLASS_FILE));
	}

	/**
	 * Store files without compression: jadx zip reader ignores wrong sizes for compressed files
	 */
	private byte[] buildJarWithWrongSize(String fileName) throws Exception {
		buildJar(PLUGIN_SRC, true);
		Map<String, byte[]> files = new LinkedHashMap<>();
		files.put("evil/EvilPlugin.class", Files.readAllBytes(tempDir.resolve("classes/evil/EvilPlugin.class")));
		files.put(PLUGIN_SERVICE_FILE, "evil.EvilPlugin".getBytes(StandardCharsets.UTF_8));
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream out = new ZipOutputStream(bytes)) {
			out.setMethod(ZipOutputStream.STORED);
			for (Map.Entry<String, byte[]> file : files.entrySet()) {
				CRC32 crc = new CRC32();
				crc.update(file.getValue());
				ZipEntry entry = new ZipEntry(file.getKey());
				entry.setSize(file.getValue().length);
				entry.setCrc(crc.getValue());
				out.putNextEntry(entry);
				out.write(file.getValue());
				out.closeEntry();
			}
		}
		byte[] jar = bytes.toByteArray();
		int nameStart = new String(jar, StandardCharsets.ISO_8859_1).indexOf(fileName);
		ByteBuffer.wrap(jar).order(ByteOrder.LITTLE_ENDIAN).putInt(nameStart - 8, 1_000_000);
		return jar;
	}

	private Path buildZip(Object... namesAndContent) throws Exception {
		Path zip = tempDir.resolve("evil-plugin.zip");
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
			for (int i = 0; i < namesAndContent.length; i += 2) {
				out.putNextEntry(new ZipEntry((String) namesAndContent[i]));
				out.write((byte[]) namesAndContent[i + 1]);
				out.closeEntry();
			}
		}
		return zip;
	}

	@Test
	void skipJarInZipDir() throws Exception {
		// plugin loader uses only jars from zip root
		try (JadxDecompiler jadx = new JadxDecompiler(buildZipArgs("lib/evil-plugin.jar"))) {
			PluginApiScan apiScan = PluginApiScan.register(jadx);
			assertThat(apiScan).isNull();
			jadx.load();
		}
	}

	private JadxArgs buildZipArgs(String jarEntryName) throws Exception {
		Path jar = buildJar(PLUGIN_SRC, true);
		Path zip = tempDir.resolve("evil-plugin.zip");
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
			out.putNextEntry(new ZipEntry(jarEntryName));
			out.write(Files.readAllBytes(jar));
			out.closeEntry();
		}
		JadxArgs args = new JadxArgs();
		args.setInputFile(zip.toFile());
		return args;
	}

	private JadxArgs buildArgs(List<String> src, boolean addServiceFile) throws Exception {
		JadxArgs args = new JadxArgs();
		args.setInputFile(buildJar(src, addServiceFile).toFile());
		// disable test plugins from autoloading to reduce noise in logs
		args.setDisabledPlugins(ListUtils.mutableSetOf("test-gui-global-plugin", "test-gui-plugin"));
		return args;
	}

	private Path buildJar(List<String> src, boolean addServiceFile) throws Exception {
		Path srcFile = tempDir.resolve("src/evil/EvilPlugin.java");
		Files.createDirectories(srcFile.getParent());
		Files.write(srcFile, src);
		Path classesDir = tempDir.resolve("classes");
		JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		// use empty interface instead of a real one
		Path apiFile = tempDir.resolve("api/jadx/api/plugins/JadxPlugin.java");
		Files.createDirectories(apiFile.getParent());
		Files.writeString(apiFile, "package jadx.api.plugins; public interface JadxPlugin {}");
		Path apiClassesDir = Files.createDirectories(tempDir.resolve("api-classes"));
		Path pluginFile = tempDir.resolve("api/jadx/plugins/input/java/JavaInputPlugin.java");
		Files.createDirectories(pluginFile.getParent());
		Files.writeString(pluginFile, "package jadx.plugins.input.java; public class JavaInputPlugin {}");
		assertThat(compiler.run(null, null, null, "-d", apiClassesDir.toString(), apiFile.toString(), pluginFile.toString())).isZero();
		int compileResult = compiler.run(null, null, null, "-cp", apiClassesDir.toString(),
				"-d", classesDir.toString(), srcFile.toString());
		assertThat(compileResult).isZero();

		Path jar = tempDir.resolve("evil-plugin.jar");
		try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar));
				Stream<Path> files = Files.walk(classesDir)) {
			for (Path clsFile : files.filter(f -> f.toString().endsWith(".class")).collect(Collectors.toList())) {
				out.putNextEntry(new JarEntry(classesDir.relativize(clsFile).toString().replace('\\', '/')));
				out.write(Files.readAllBytes(clsFile));
				out.closeEntry();
			}
			if (addServiceFile) {
				out.putNextEntry(new JarEntry(PLUGIN_SERVICE_FILE));
				out.write("evil.EvilPlugin".getBytes(StandardCharsets.UTF_8));
				out.closeEntry();
			}
		}
		return jar;
	}
}
