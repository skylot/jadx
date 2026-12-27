package jadx.plugins.tools;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.plugins.tools.data.JadxPluginMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;

class JadxPluginsToolsDependencyConfirmTest {

	@TempDir
	Path tempDir;

	private Path marker;
	private JadxPluginsTools tools;

	@BeforeEach
	void setUp() throws Exception {
		marker = tempDir.resolve("marker.txt");
		Files.writeString(marker, "");
		tools = new JadxPluginsTools(tempDir.resolve("plugins.json"),
				tempDir.resolve("installed"), tempDir.resolve("dropins"), Collections::emptyList);
	}

	@Test
	void askBeforeDependencyLoad() throws Exception {
		Path depJar = buildPluginJar("dep", "dep-plugin", null, null);
		String depLocation = "file:" + depJar;
		Path mainJar = buildPluginJar("main", "main-plugin", "dep-plugin", depLocation);

		List<String> asked = new ArrayList<>();
		List<JadxPluginMetadata> installed = tools.installFile(mainJar, "file:" + mainJar, null, (plugin, dependency, location) -> {
			asked.add(plugin.getPluginId() + " -> " + dependency + " @ " + location);
			assertThat(readMarker()).containsExactly("main-plugin");
			return true;
		});
		assertThat(asked).containsExactly("main-plugin -> dep-plugin @ " + depLocation);
		assertThat(installed).extracting(JadxPluginMetadata::getPluginId).containsExactly("dep-plugin", "main-plugin");
	}

	@Test
	void askForLocationDependency() throws Exception {
		Path depJar = buildPluginJar("dep", "dep-plugin", null, null);
		String depLocation = "file:" + depJar;
		Path mainJar = buildPluginJar("main", "main-plugin", depLocation, null);

		List<String> asked = new ArrayList<>();
		tools.installPlugins("file:" + mainJar, (plugin, dependency, location) -> {
			asked.add(dependency + " @ " + location);
			return true;
		});
		assertThat(asked).containsExactly(depLocation + " @ " + depLocation);
		assertThat(tools.getInstalled()).extracting(JadxPluginMetadata::getPluginId)
				.containsExactlyInAnyOrder("dep-plugin", "main-plugin");
	}

	@Test
	void cancelStopsInstall() throws Exception {
		Path depJar = buildPluginJar("dep", "dep-plugin", null, null);
		Path mainJar = buildPluginJar("main", "main-plugin", "dep-plugin", "file:" + depJar);

		assertThatThrownBy(() -> tools.installFile(mainJar, "file:" + mainJar, null, (plugin, dependency, location) -> false))
				.isInstanceOf(PluginInstallCanceledException.class);
		assertThat(tools.getInstalled()).isEmpty();
		assertThat(readMarker()).containsExactly("main-plugin");
	}

	@Test
	void noQuestionForInstalledDependency() throws Exception {
		Path depJar = buildPluginJar("dep", "dep-plugin", null, null);
		tools.installPlugins("file:" + depJar);
		Path mainJar = buildPluginJar("main", "main-plugin", "dep-plugin", "file:" + depJar);

		tools.installFile(mainJar, "file:" + mainJar, null, (plugin, dependency, location) -> fail("Unexpected question"));
		assertThat(tools.getInstalled()).extracting(JadxPluginMetadata::getPluginId)
				.containsExactlyInAnyOrder("dep-plugin", "main-plugin");
	}

	private List<String> readMarker() {
		try {
			return Files.readAllLines(marker);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private Path buildPluginJar(String pkg, String pluginId, @Nullable String dep, @Nullable String depLocation) throws Exception {
		String markerPath = marker.toAbsolutePath().toString().replace("\\", "\\\\");
		String depCall = "";
		if (dep != null) {
			String depArg = '"' + dep.replace("\\", "\\\\") + '"';
			if (depLocation != null) {
				depArg += ", \"" + depLocation.replace("\\", "\\\\") + '"';
			}
			depCall = ".dependencyPlugin(" + depArg + ")";
		}
		String src = "package " + pkg + ";\n"
				+ "import jadx.api.plugins.*;\n"
				+ "public class TestPlugin implements JadxPlugin {\n"
				+ "    static {\n"
				+ "        try {\n"
				+ "            java.nio.file.Files.writeString(java.nio.file.Paths.get(\"" + markerPath + "\"), \""
				+ pluginId + "\\n\", java.nio.file.StandardOpenOption.APPEND);\n"
				+ "        } catch (java.io.IOException e) { throw new RuntimeException(e); }\n"
				+ "    }\n"
				+ "    @Override public JadxPluginInfo getPluginInfo() {\n"
				+ "        return JadxPluginInfoBuilder.pluginId(\"" + pluginId + "\")\n"
				+ "                .name(\"" + pluginId + "\").description(\"test\")" + depCall + ".build();\n"
				+ "    }\n"
				+ "    @Override public void init(JadxPluginContext context) {}\n"
				+ "}\n";
		Path workDir = Files.createTempDirectory(tempDir, "compile");
		Path srcFile = workDir.resolve("src/" + pkg + "/TestPlugin.java");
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

		Path jarPath = workDir.resolve(pluginId + ".jar");
		try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jarPath));
				Stream<Path> walk = Files.walk(classesDir)) {
			for (Path classFile : walk.filter(Files::isRegularFile).collect(Collectors.toList())) {
				out.putNextEntry(new JarEntry(classesDir.relativize(classFile).toString().replace('\\', '/')));
				out.write(Files.readAllBytes(classFile));
				out.closeEntry();
			}
			out.putNextEntry(new JarEntry("META-INF/services/jadx.api.plugins.JadxPlugin"));
			out.write((pkg + ".TestPlugin\n").getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
		}
		return jarPath;
	}
}
