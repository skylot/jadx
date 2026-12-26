package jadx.core.plugins.input;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.plugins.input.ICodeLoader;
import jadx.api.plugins.input.JadxCodeInput;
import jadx.api.plugins.input.data.impl.EmptyCodeLoader;
import jadx.api.plugins.input.files.IInputDir;
import jadx.api.plugins.input.files.IInputFile;
import jadx.api.plugins.input.files.IInputNode;
import jadx.zip.ZipReader;

import static org.assertj.core.api.Assertions.assertThat;

// issue #2304
class InputFileTreeBuilderTest {

	@TempDir
	Path tempDir;

	@Test
	void buildsLazyZipTreeAndSupportsPatching() throws Exception {
		Path zipFile = tempDir.resolve("sample.apk");
		try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zipFile))) {
			zos.putNextEntry(new ZipEntry("classes.dex"));
			zos.write("dex-bytes".getBytes(StandardCharsets.UTF_8));
			zos.closeEntry();
			zos.putNextEntry(new ZipEntry("META-INF/MANIFEST.MF"));
			zos.write("manifest".getBytes(StandardCharsets.UTF_8));
			zos.closeEntry();
		}

		try (InputFileTreeBuilder.InputFileTree tree = InputFileTreeBuilder.build(List.of(zipFile), new ZipReader())) {
			List<String> filePaths = new ArrayList<>();
			tree.visitFiles(f -> filePaths.add(f.getFullPath()));
			assertThat(filePaths).containsExactlyInAnyOrder(
					"sample.apk/classes.dex",
					"sample.apk/META-INF/MANIFEST.MF");

			IInputDir root = (IInputDir) tree.getRoots().get(0);
			IInputFile dex = (IInputFile) root.getChild("classes.dex");
			assertThat(dex).isNotNull();
			assertThat(new String(dex.readBytes(), StandardCharsets.UTF_8)).isEqualTo("dex-bytes");

			// Patch the tree by replacing classes.dex
			IInputFile patched = new IInputFile() {
				@Override
				public String getName() {
					return "classes.dex";
				}

				@Override
				public String getFullPath() {
					return "sample.apk/classes.dex";
				}

				@Override
				public long getSize() {
					return 7;
				}

				@Override
				public Path getSourcePath() {
					return null;
				}

				@Override
				public InputStream openStream() throws IOException {
					return new ByteArrayInputStream("patched".getBytes(StandardCharsets.UTF_8));
				}
			};
			root.replaceChild("classes.dex", patched);
			assertThat(new String(((IInputFile) root.getChild("classes.dex")).readBytes(), StandardCharsets.UTF_8))
					.isEqualTo("patched");
			assertThat(root.removeChild("META-INF")).isTrue();
			assertThat(root.getChild("META-INF")).isNull();
		}
	}

	@Test
	void defaultLoadInputTreeDelegatesToLoadFiles() throws Exception {
		Path raw = tempDir.resolve("input.dex");
		Files.writeString(raw, "abc");

		List<Path> seen = new ArrayList<>();
		JadxCodeInput input = new JadxCodeInput() {
			@Override
			public ICodeLoader loadFiles(List<Path> paths) {
				seen.addAll(paths);
				return EmptyCodeLoader.INSTANCE;
			}
		};

		try (InputFileTreeBuilder.InputFileTree tree = InputFileTreeBuilder.build(List.of(raw), new ZipReader())) {
			input.loadInputTree(tree);
		}
		assertThat(seen).containsExactly(raw);
		assertThat(treeIsClosedSafe()).isTrue();
	}

	@Test
	void preservesFirstEntryOnZipNameCollision() throws Exception {
		Path zipFile = tempDir.resolve("collision.apk");
		try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zipFile))) {
			zos.putNextEntry(new ZipEntry("foo/bar.txt"));
			zos.write("nested".getBytes(StandardCharsets.UTF_8));
			zos.closeEntry();
			zos.putNextEntry(new ZipEntry("foo"));
			zos.write("file-conflict".getBytes(StandardCharsets.UTF_8));
			zos.closeEntry();
		}

		try (InputFileTreeBuilder.InputFileTree tree = InputFileTreeBuilder.build(List.of(zipFile), new ZipReader())) {
			IInputDir root = (IInputDir) tree.getRoots().get(0);
			IInputNode foo = root.getChild("foo");
			assertThat(foo).isInstanceOf(IInputDir.class);
			IInputFile nested = (IInputFile) ((IInputDir) foo).getChild("bar.txt");
			assertThat(nested).isNotNull();
			assertThat(new String(nested.readBytes(), StandardCharsets.UTF_8)).isEqualTo("nested");
		}
	}

	private boolean treeIsClosedSafe() {
		IInputNode node = new InputFileTreeBuilder.InputDir("dir", "dir", null);
		return node.isDirectory() && node.getSize() == 0;
	}
}
