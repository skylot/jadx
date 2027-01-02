package jadx.cli.commands;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.beust.jcommander.JCommander;

import jadx.core.utils.GsonUtils;
import jadx.plugins.tools.JadxPluginsTools;
import jadx.plugins.tools.data.JadxInstalledPlugins;
import jadx.plugins.tools.data.JadxPluginMetadata;
import jadx.plugins.tools.resolvers.IJadxPluginResolver;

import static org.assertj.core.api.Assertions.assertThat;

class CommandPluginsTest {
	private static final String PLUGIN_ID = "confirm-test";

	@TempDir
	Path tempDir;

	private Path marker;
	private JadxPluginsTools tools;

	@BeforeEach
	void setUp() {
		marker = tempDir.resolve("marker.txt");
		tools = new JadxPluginsTools(tempDir.resolve("plugins.json"),
				tempDir.resolve("installed"), tempDir.resolve("dropins"), Collections::emptyList);
	}

	@Test
	void installCanceledOnNo() throws Exception {
		Path jar = buildPluginJar("v1");
		run("n\n", "--install-jar", jar.toString());
		assertThat(tools.getInstalled()).isEmpty();
		assertThat(marker).doesNotExist();
	}

	@Test
	void installCanceledWithoutAnswer() throws Exception {
		Path jar = buildPluginJar("v1");
		run("", "--install", "file:" + jar);
		assertThat(tools.getInstalled()).isEmpty();
		assertThat(marker).doesNotExist();
	}

	@Test
	void installOnYes() throws Exception {
		Path jar = buildPluginJar("v1");
		run("y\n", "--install-jar", jar.toString());
		assertThat(tools.getInstalled()).extracting(JadxPluginMetadata::getPluginId).containsExactly(PLUGIN_ID);
	}

	@Test
	void installWithYesOption() throws Exception {
		Path jar = buildPluginJar("v1");
		run("", "--install-jar", jar.toString(), "--yes");
		assertThat(tools.getInstalled()).extracting(JadxPluginMetadata::getPluginId).containsExactly(PLUGIN_ID);
	}

	@Test
	void listVersionsCanceledOnNo() throws Exception {
		Path jar = buildPluginJar("v1");
		run("n\n", "--list-versions", "file:" + jar);
		assertThat(marker).doesNotExist();
	}

	@Test
	void listVersionsOnYes() throws Exception {
		Path jar = buildPluginJar("v1");
		run("y\n", "--list-versions", "file:" + jar);
		assertThat(marker).hasContent("v1");
		assertThat(tools.getInstalled()).isEmpty();
	}

	@Test
	void updateCanceledOnNo() throws Exception {
		useUpdateResolver(installOldVersion(), buildPluginJar("v2"));
		run("no\n", "--update");
		assertThat(tools.getInstalled()).extracting(JadxPluginMetadata::getVersion).containsExactly("1.0");
		assertThat(marker).doesNotExist();
	}

	@Test
	void updateOnYes() throws Exception {
		useUpdateResolver(installOldVersion(), buildPluginJar("v2"));
		run("yes\n", "--update");
		assertThat(tools.getInstalled()).extracting(JadxPluginMetadata::getVersion).containsExactly("2.0");
		assertThat(marker).hasContent("v2");
	}

	private void run(String input, String... args) {
		CommandPlugins cmd = new CommandPlugins(() -> tools,
				new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
		JCommander jc = JCommander.newBuilder().addObject(cmd).acceptUnknownOptions(true).build();
		jc.parse(args);
		cmd.process(null, jc);
	}

	private Path installOldVersion() throws Exception {
		Path pluginsJson = tempDir.resolve("plugins.json");
		JadxPluginMetadata old = new JadxPluginMetadata();
		old.setPluginId(PLUGIN_ID);
		old.setName("Confirm test");
		old.setVersion("1.0");
		old.setLocationId("mock:" + PLUGIN_ID);
		old.setPath("old.jar");
		Files.createDirectories(tempDir.resolve("installed"));
		Files.writeString(tempDir.resolve("installed").resolve("old.jar"), "");
		JadxInstalledPlugins data = new JadxInstalledPlugins();
		data.setInstalled(new ArrayList<>(List.of(old)));
		Files.writeString(pluginsJson, GsonUtils.buildGson().toJson(data));
		return pluginsJson;
	}

	private void useUpdateResolver(Path pluginsJson, Path newJar) {
		IJadxPluginResolver resolver = new StubResolver("2.0", newJar);
		tools = new JadxPluginsTools(pluginsJson, tempDir.resolve("installed"), tempDir.resolve("dropins"),
				Collections::emptyList) {
			@Override
			protected IJadxPluginResolver getResolver(String locationId) {
				return resolver;
			}
		};
	}

	private Path buildPluginJar(String markerText) throws Exception {
		String markerPath = marker.toAbsolutePath().toString().replace("\\", "\\\\");
		String src = "package confirmtest;\n"
				+ "import jadx.api.plugins.*;\n"
				+ "public class ConfirmTestPlugin implements JadxPlugin {\n"
				+ "    static {\n"
				+ "        try {\n"
				+ "            java.nio.file.Files.writeString(java.nio.file.Paths.get(\"" + markerPath + "\"), \""
				+ markerText + "\");\n"
				+ "        } catch (java.io.IOException e) { throw new RuntimeException(e); }\n"
				+ "    }\n"
				+ "    @Override public JadxPluginInfo getPluginInfo() {\n"
				+ "        return JadxPluginInfoBuilder.pluginId(\"" + PLUGIN_ID + "\")\n"
				+ "                .name(\"Confirm test\").description(\"test\").build();\n"
				+ "    }\n"
				+ "    @Override public void init(JadxPluginContext context) {}\n"
				+ "}\n";
		Path workDir = Files.createTempDirectory(tempDir, "compile");
		Path srcFile = workDir.resolve("src/confirmtest/ConfirmTestPlugin.java");
		Path classesDir = workDir.resolve("classes");
		Files.createDirectories(srcFile.getParent());
		Files.createDirectories(classesDir);
		Files.writeString(srcFile, src, StandardCharsets.UTF_8);

		JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		int result = compiler.run(null, null, null,
				"-cp", System.getProperty("java.class.path"),
				"-d", classesDir.toString(),
				srcFile.toString());
		assertThat(result).isZero();

		Path jarPath = workDir.resolve("plugin-" + markerText + ".jar");
		try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jarPath));
				Stream<Path> walk = Files.walk(classesDir)) {
			for (Path classFile : walk.filter(Files::isRegularFile).collect(Collectors.toList())) {
				out.putNextEntry(new JarEntry(classesDir.relativize(classFile).toString().replace('\\', '/')));
				out.write(Files.readAllBytes(classFile));
				out.closeEntry();
			}
			out.putNextEntry(new JarEntry("META-INF/services/jadx.api.plugins.JadxPlugin"));
			out.write("confirmtest.ConfirmTestPlugin\n".getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
		}
		return jarPath;
	}

	private static final class StubResolver implements IJadxPluginResolver {
		private final String version;
		private final Path jar;

		private StubResolver(String version, Path jar) {
			this.version = version;
			this.jar = jar;
		}

		@Override
		public String id() {
			return "mock";
		}

		@Override
		public boolean isUpdateSupported() {
			return true;
		}

		@Override
		public Optional<JadxPluginMetadata> resolve(String locationId) {
			JadxPluginMetadata metadata = new JadxPluginMetadata();
			metadata.setVersion(version);
			metadata.setLocationId(locationId);
			metadata.setPath(jar.toAbsolutePath().toString());
			return Optional.of(metadata);
		}

		@Override
		public List<JadxPluginMetadata> resolveVersions(String locationId, int page, int perPage) {
			return List.of();
		}

		@Override
		public boolean hasVersion(String locationId) {
			return false;
		}
	}
}
