package jadx.gui.plugins.apiscan;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.JadxArgs;
import jadx.api.JadxDecompiler;
import jadx.api.JavaClass;
import jadx.core.utils.ListUtils;

import static jadx.gui.plugins.apiscan.ApiCategory.EXIT;
import static jadx.gui.plugins.apiscan.ApiCategory.FILES;
import static jadx.gui.plugins.apiscan.ApiCategory.PROCESS;
import static jadx.gui.plugins.apiscan.ApiCategory.REFLECTION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class PluginApiScanTest {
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
		int compileResult = compiler.run(null, null, null, "-d", classesDir.toString(), srcFile.toString());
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
				out.putNextEntry(new JarEntry("META-INF/services/jadx.api.plugins.JadxPlugin"));
				out.write("evil.EvilPlugin".getBytes(StandardCharsets.UTF_8));
				out.closeEntry();
			}
		}
		return jar;
	}
}
