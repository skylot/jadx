package jadx.gui.search.providers;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.JadxDecompiler;
import jadx.api.ResourceFile;
import jadx.api.ResourceType;
import jadx.gui.jobs.SilentTask;
import jadx.gui.search.SearchSettings;
import jadx.gui.treemodel.JNode;
import jadx.gui.treemodel.JResource;

import static org.assertj.core.api.Assertions.assertThat;

class ResourceSearchProviderTest {
	private final SilentTask task = new SilentTask(() -> {
	});

	@Test
	void matchLineEnds(@TempDir Path dir) throws Exception {
		Path file = Files.writeString(dir.resolve("sample.txt"), "\nA\r\nB\nC");
		try (JadxDecompiler jadx = new JadxDecompiler()) {
			ResourceSearchProvider provider = search(jadx, file, ResourceType.TEXT, "(?m)$");
			int[] positions = { 0, 2, 5, 7 };
			String[] lines = { "", "A", "B", "C" };
			for (int i = 0; i < positions.length; i++) {
				JNode match = provider.next(task);
				assertThat(match).isNotNull();
				assertThat(match.getPos()).isEqualTo(positions[i]);
				assertThat(match.makeDescString()).isEqualTo(lines[i]);
			}
			assertThat(provider.next(task)).isNull();
		}
	}

	@Test
	void matchEndOfBinaryResource(@TempDir Path dir) throws Exception {
		Path file = Files.writeString(dir.resolve("sample.bin"), "abc");
		try (JadxDecompiler jadx = new JadxDecompiler()) {
			ResourceSearchProvider provider = search(jadx, file, ResourceType.UNKNOWN_BIN, "c$");
			JNode match = provider.next(task);
			assertThat(match).isNotNull();
			assertThat(match.getPos()).isEqualTo(2);
			assertThat(provider.next(task)).isNull();
		}
	}

	private static ResourceSearchProvider search(JadxDecompiler jadx, Path file, ResourceType type, String regex) {
		ResourceFile resource = ResourceFile.createResourceFile(jadx, file.toFile(), type);
		SearchSettings settings = new SearchSettings(regex);
		settings.setUseRegex(true);
		settings.setSearchPkgStr("");
		settings.setResFilterStr("$TEXT|$BIN");
		settings.setActiveResource(new JResource(resource, file.getFileName().toString(), JResource.JResType.FILE));
		assertThat(settings.prepare(null)).isNull();
		return new ResourceSearchProvider(null, settings, null);
	}
}
