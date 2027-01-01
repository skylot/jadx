package jadx.gui.ui;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import javax.swing.JComponent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.gui.IJadxSettings;
import jadx.api.gui.IMainWindow;
import jadx.api.gui.UnsavedChangesPolicy;
import jadx.api.gui.tree.IJadxTree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProjectApiTest {

	@TempDir
	Path tempDir;

	@Test
	void normalizeProjectPathAppendsExtensionWhenMissing() {
		Path withoutExt = tempDir.resolve("sample");
		assertThat(MainWindow.normalizeProjectPath(withoutExt))
				.isEqualTo(tempDir.resolve("sample.jadx"));

		Path withExt = tempDir.resolve("sample.jadx");
		assertThat(MainWindow.normalizeProjectPath(withExt))
				.isEqualTo(withExt);

		Path upperExt = tempDir.resolve("sample.JADX");
		assertThat(MainWindow.normalizeProjectPath(upperExt))
				.isEqualTo(upperExt);
	}

	@Test
	void normalizeProjectPathRejectsRootPath() {
		Path root = Path.of("/");
		assertThatThrownBy(() -> MainWindow.normalizeProjectPath(root))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void defaultMainWindowOverloadsUseFailPolicy() {
		List<UnsavedChangesPolicy> seen = new ArrayList<>();
		IMainWindow window = new IMainWindow() {
			@Override
			public IJadxSettings getSettings() {
				return null;
			}

			@Override
			public IJadxTree getTree() {
				return null;
			}

			@Override
			public void registerZoomActions(JComponent component, Runnable update) {
			}

			@Override
			public CompletableFuture<Void> openProject(List<Path> paths, UnsavedChangesPolicy unsavedChanges) {
				seen.add(unsavedChanges);
				return CompletableFuture.completedFuture(null);
			}

			@Override
			public CompletableFuture<Void> saveProject() {
				return CompletableFuture.completedFuture(null);
			}

			@Override
			public CompletableFuture<Void> saveProjectAs(Path path) {
				return CompletableFuture.completedFuture(null);
			}

			@Override
			public CompletableFuture<Void> closeProject(UnsavedChangesPolicy unsavedChanges) {
				seen.add(unsavedChanges);
				return CompletableFuture.completedFuture(null);
			}

			@Override
			public List<Path> getRecentProjects() {
				return List.of();
			}
		};

		window.openProject(List.of(tempDir.resolve("a.apk"))).join();
		window.closeProject().join();
		assertThat(seen).containsExactly(UnsavedChangesPolicy.FAIL, UnsavedChangesPolicy.FAIL);
	}
}
