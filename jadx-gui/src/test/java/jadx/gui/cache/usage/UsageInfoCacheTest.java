package jadx.gui.cache.usage;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.usage.IUsageInfoData;
import jadx.core.Jadx;
import jadx.core.dex.nodes.RootNode;
import jadx.core.plugins.PluginContext;
import jadx.core.plugins.PluginRuntime;
import jadx.core.utils.files.FileUtils;
import jadx.tests.api.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

class UsageInfoCacheTest extends IntegrationTest {

	@TempDir
	public Path tempDir;

	private Path usageFile;
	private List<File> inputs;
	private RootNode root;

	@BeforeEach
	public void saveUsageData() throws IOException {
		usageFile = tempDir.resolve("usage");
		inputs = Collections.singletonList(Files.createFile(tempDir.resolve("input.jar")).toFile());
		disableCompilation();
		getArgs().setUsageInfoCache(new UsageInfoCache(tempDir, inputs));
		root = getClassNode(UsageInfoCacheTest.class).root();
		assertThat(usageFile).exists();
	}

	@Test
	public void loadSavedData() {
		assertThat(loadUsageData()).isNotNull();
	}

	@Test
	public void ignoreDataWithoutVersion() throws IOException {
		changeSavedHash(hash -> inputsHash());
		assertThat(loadUsageData()).isNull();
		assertThat(usageFile).doesNotExist();
	}

	@Test
	public void ignoreDataFromOtherVersion() throws IOException {
		changeSavedHash(hash -> hash.replace(Jadx.getVersion(), "1.0.0"));
		assertThat(loadUsageData()).isNull();
		assertThat(usageFile).doesNotExist();
	}

	@Test
	public void ignoreDataFromOtherOptions() {
		getArgs().setMoveInnerClasses(false);
		assertThat(loadUsageData()).isNull();
		assertThat(usageFile).doesNotExist();
	}

	@Test
	public void ignoreDataFromOtherPluginOptions() {
		getArgs().setPluginOptions(Collections.singletonMap("java-convert.d8-desugar", "yes"));
		assertThat(loadUsageData()).isNull();
		assertThat(usageFile).doesNotExist();
	}

	@Test
	public void keepDataIfSaveFailed() {
		IUsageInfoData data = getArgs().getUsageInfoCache().get(root);
		getPluginContext().registerInputsHashSupplier(() -> {
			throw new IllegalStateException("Test plugin error");
		});
		UsageInfoCache cache = new UsageInfoCache(tempDir, inputs);
		cache.set(root, data);
		assertThat(cache.get(root)).isSameAs(data);
		assertThat(usageFile).doesNotExist();
	}

	private PluginContext getPluginContext() {
		return root.getDecompiler().getPluginManager().getResolvedPlugins().stream()
				.map(PluginRuntime::getPluginContext)
				.filter(Objects::nonNull)
				.findFirst().orElseThrow();
	}

	private Object loadUsageData() {
		return new UsageInfoCache(tempDir, inputs).get(root);
	}

	private String inputsHash() {
		return FileUtils.buildInputsHash(Collections.singletonList(inputs.get(0).toPath()));
	}

	private void changeSavedHash(UnaryOperator<String> change) throws IOException {
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(Files.readAllBytes(usageFile)));
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(bytes);
		out.write(in.readNBytes("jadx.usage".length()));
		out.writeInt(in.readInt());
		out.writeUTF(change.apply(in.readUTF()));
		in.transferTo(out);
		Files.write(usageFile, bytes.toByteArray());
	}
}
