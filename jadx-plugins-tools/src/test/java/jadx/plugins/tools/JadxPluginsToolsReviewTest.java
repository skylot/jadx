package jadx.plugins.tools;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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

import com.sun.net.httpserver.HttpServer;

import jadx.plugins.tools.data.JadxPluginMetadata;
import jadx.plugins.tools.resolvers.IJadxPluginResolver;

import static org.assertj.core.api.Assertions.assertThat;

class JadxPluginsToolsReviewTest {
	private static final String PLUGIN_ID = "review-test";

	@TempDir
	Path tempDir;

	private Path marker;

	@BeforeEach
	void setUp() {
		marker = tempDir.resolve("marker.txt");
	}

	@Test
	void fetchVersionsWithoutLoad() throws Exception {
		Path jar = buildPluginJar("v1");
		IJadxPluginResolver resolver = new StubResolver(false,
				List.of(version("1.1", "https://example.invalid/review-test-1.1.jar"), version("1.0", jar.toString())));
		List<JadxPluginMetadata> versions = tools(resolver).fetchVersions("mock:review-test", 1, 10);
		assertThat(versions).extracting(JadxPluginMetadata::getVersion).containsExactly("1.1", "1.0");
		assertThat(versions).extracting(JadxPluginMetadata::getPluginId).containsOnlyNulls();
		assertThat(marker).doesNotExist();
	}

	@Test
	void fetchVersionsForLocationWithVersion() {
		IJadxPluginResolver resolver = new StubResolver(true,
				List.of(version("1.0", "https://example.invalid/review-test-1.0.jar")));
		JadxPluginsTools tools = tools(resolver);
		assertThat(tools.fetchVersions("mock:review-test:1.0", 1, 10))
				.extracting(JadxPluginMetadata::getVersion).containsExactly("1.0");
		assertThat(tools.fetchVersions("mock:review-test:1.0", 2, 10)).isEmpty();
	}

	@Test
	void downloadWithoutLoad() throws Exception {
		byte[] jarBytes = Files.readAllBytes(buildPluginJar("v1"));
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/owner/repo/releases/download/v1.0/review-test-1.0.jar", exchange -> {
			exchange.sendResponseHeaders(200, jarBytes.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(jarBytes);
			}
		});
		server.start();
		try {
			String url = "http://127.0.0.1:" + server.getAddress().getPort()
					+ "/owner/repo/releases/download/v1.0/review-test-1.0.jar";
			Path dir = tempDir.resolve("review");
			Path file = tools(null).download(version("1.0", url), dir);
			assertThat(file).isEqualTo(dir.resolve("review-test-1.0.jar"));
			assertThat(file).hasBinaryContent(jarBytes);
			assertThat(marker).doesNotExist();
		} finally {
			server.stop(0);
		}
	}

	@Test
	void downloadKeepsLocalFile() throws Exception {
		Path jar = buildPluginJar("v1");
		Path file = tools(null).download(version(null, jar.toString()), tempDir.resolve("review"));
		assertThat(file).isEqualTo(jar);
		assertThat(tempDir.resolve("review")).doesNotExist();
	}

	@Test
	void installFileWithoutVersionSearch() throws Exception {
		Path jar = buildPluginJar("v1");
		// resolver will fail on any call
		JadxPluginsTools tools = tools(null);
		List<JadxPluginMetadata> installed = tools.installFile(jar, "mock:review-test", "1.0", IDependencyConfirm.ALWAYS);

		assertThat(installed).extracting(JadxPluginMetadata::getPluginId).containsExactly(PLUGIN_ID);
		JadxPluginMetadata plugin = tools.getInstalled().get(0);
		assertThat(plugin.getPluginId()).isEqualTo(PLUGIN_ID);
		assertThat(plugin.getVersion()).isEqualTo("1.0");
		assertThat(plugin.getLocationId()).isEqualTo("mock:review-test");
		assertThat(tools.getInstalledPluginPath(plugin)).isRegularFile();
		assertThat(jar).isRegularFile();
		assertThat(marker).hasContent("v1");
	}

	@Test
	void installFileReplacesInstalledVersion() throws Exception {
		JadxPluginsTools tools = tools(null);
		tools.installFile(buildPluginJar("v1"), "mock:review-test", "1.0", IDependencyConfirm.ALWAYS);
		Path oldPath = tools.getInstalledPluginPath(tools.getInstalled().get(0));

		tools.installFile(buildPluginJar("v2"), "mock:review-test", "2.0", IDependencyConfirm.ALWAYS);
		assertThat(tools.getInstalled()).extracting(JadxPluginMetadata::getVersion).containsExactly("2.0");
		assertThat(oldPath).doesNotExist();
		assertThat(marker).hasContent("v2");
	}

	private JadxPluginsTools tools(IJadxPluginResolver resolver) {
		return new JadxPluginsTools(tempDir.resolve("plugins.json"),
				tempDir.resolve("installed"), tempDir.resolve("dropins"), Collections::emptyList) {
			@Override
			protected IJadxPluginResolver getResolver(String locationId) {
				if (resolver == null) {
					throw new IllegalStateException("Unexpected resolver usage");
				}
				return resolver;
			}
		};
	}

	private static JadxPluginMetadata version(String version, String path) {
		JadxPluginMetadata metadata = new JadxPluginMetadata();
		metadata.setVersion(version);
		metadata.setLocationId("mock:review-test");
		metadata.setPath(path);
		return metadata;
	}

	private Path buildPluginJar(String markerText) throws Exception {
		String markerPath = marker.toAbsolutePath().toString().replace("\\", "\\\\");
		String src = "package reviewtest;\n"
				+ "import jadx.api.plugins.*;\n"
				+ "public class ReviewTestPlugin implements JadxPlugin {\n"
				+ "    static {\n"
				+ "        try {\n"
				+ "            java.nio.file.Files.writeString(java.nio.file.Paths.get(\"" + markerPath + "\"), \""
				+ markerText + "\");\n"
				+ "        } catch (java.io.IOException e) { throw new RuntimeException(e); }\n"
				+ "    }\n"
				+ "    @Override public JadxPluginInfo getPluginInfo() {\n"
				+ "        return JadxPluginInfoBuilder.pluginId(\"" + PLUGIN_ID + "\")\n"
				+ "                .name(\"Review test\").description(\"test\").build();\n"
				+ "    }\n"
				+ "    @Override public void init(JadxPluginContext context) {}\n"
				+ "}\n";
		Path workDir = Files.createTempDirectory(tempDir, "compile");
		Path srcFile = workDir.resolve("src/reviewtest/ReviewTestPlugin.java");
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

		Path jarPath = workDir.resolve("review-test-" + markerText + ".jar");
		try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jarPath));
				Stream<Path> walk = Files.walk(classesDir)) {
			for (Path classFile : walk.filter(Files::isRegularFile).collect(Collectors.toList())) {
				out.putNextEntry(new JarEntry(classesDir.relativize(classFile).toString().replace('\\', '/')));
				out.write(Files.readAllBytes(classFile));
				out.closeEntry();
			}
			out.putNextEntry(new JarEntry("META-INF/services/jadx.api.plugins.JadxPlugin"));
			out.write("reviewtest.ReviewTestPlugin\n".getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
		}
		return jarPath;
	}

	private static final class StubResolver implements IJadxPluginResolver {
		private final boolean hasVersion;
		private final List<JadxPluginMetadata> versions;

		private StubResolver(boolean hasVersion, List<JadxPluginMetadata> versions) {
			this.hasVersion = hasVersion;
			this.versions = versions;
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
			return Optional.of(versions.get(0));
		}

		@Override
		public List<JadxPluginMetadata> resolveVersions(String locationId, int page, int perPage) {
			return versions;
		}

		@Override
		public boolean hasVersion(String locationId) {
			return hasVersion;
		}
	}
}
