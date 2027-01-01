package jadx.gui.ui.codearea;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.JadxArgs;
import jadx.api.JadxDecompiler;
import jadx.api.JavaClass;
import jadx.gui.device.debugger.DbgUtils;
import jadx.gui.jobs.BackgroundExecutor;
import jadx.gui.jobs.IBackgroundTask;
import jadx.gui.plugins.context.TestMainWindowShim;
import jadx.gui.settings.JadxSettings;
import jadx.gui.treemodel.JClass;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.codearea.theme.EditorThemeManager;
import jadx.gui.ui.panel.ContentPanel;
import jadx.gui.ui.panel.ProgressPanel;

import static org.assertj.core.api.Assertions.assertThat;

class SmaliAreaWindowsLineEndingsTest {

	@Test
	void loadDebugSmaliWithWindowsLineEndings(@TempDir Path tempDir) throws Exception {
		MainWindow mainWindow = buildTestMainWindow();
		mainWindow.getEditorThemeManager().setTheme("RSTA:default");
		Path smaliFile = tempDir.resolve("TestClass.smali");
		Files.writeString(smaliFile, ""
				+ ".class public LTestClass;\n"
				+ ".super Ljava/lang/Object;\n"
				+ ".method public static test()V\n"
				+ "    .registers 0\n"
				+ "    return-void\n"
				+ ".end method\n");
		JadxArgs args = new JadxArgs();
		args.setInputFile(smaliFile.toFile());
		args.setCodeNewLineStr("\r\n");
		try (JadxDecompiler decompiler = new JadxDecompiler(args)) {
			decompiler.load();
			JavaClass javaCls = decompiler.getClasses().get(0);
			JClass jClass = new JClass(javaCls, null, null);
			ContentPanel contentPanel = new ContentPanel(null, jClass) {
				private static final long serialVersionUID = 1L;

				@Override
				public void loadSettings() {
				}

				@Override
				public MainWindow getMainWindow() {
					return mainWindow;
				}
			};
			SmaliArea area = new SmaliArea(contentPanel, jClass, true);
			String code = DbgUtils.getSmaliCode(javaCls.getClassNode());
			area.setText(code);
			assertThat(code).doesNotContain("\r");
			assertThat(area.getText()).isEqualTo(code);
			area.dispose();
		}
	}

	private static MainWindow buildTestMainWindow() throws Exception {
		MainWindow mainWindow = TestMainWindowShim.build();
		JadxSettings settings = mainWindow.getSettings();
		Field themeField = MainWindow.class.getDeclaredField("editorThemeManager");
		themeField.setAccessible(true);
		themeField.set(mainWindow, new EditorThemeManager(settings));
		Field execField = MainWindow.class.getDeclaredField("backgroundExecutor");
		execField.setAccessible(true);
		execField.set(mainWindow, new BackgroundExecutor(settings, new ProgressPanel(mainWindow, false)) {
			@Override
			public void execute(IBackgroundTask task) {
			}
		});
		return mainWindow;
	}
}
