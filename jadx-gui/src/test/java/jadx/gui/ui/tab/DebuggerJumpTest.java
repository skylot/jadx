package jadx.gui.ui.tab;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.JadxArgs;
import jadx.api.JadxDecompiler;
import jadx.gui.jobs.BackgroundExecutor;
import jadx.gui.jobs.IBackgroundTask;
import jadx.gui.plugins.GuiPluginsManager;
import jadx.gui.plugins.context.TestMainWindowShim;
import jadx.gui.treemodel.JClass;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.codearea.ClassCodeContentPanel;
import jadx.gui.ui.codearea.theme.EditorThemeManager;
import jadx.gui.ui.panel.ProgressPanel;

import static org.assertj.core.api.Assertions.assertThat;

class DebuggerJumpTest {

	@Test
	void switchToBytecodeTab(@TempDir Path tempDir) throws Exception {
		Path smaliFile = tempDir.resolve("TestClass.smali");
		Files.writeString(smaliFile, ".class public LTestClass;\n.super Ljava/lang/Object;\n");
		JadxArgs args = new JadxArgs();
		args.setInputFile(smaliFile.toFile());
		try (JadxDecompiler decompiler = new JadxDecompiler(args)) {
			decompiler.load();
			JClass cls = new JClass(decompiler.getClasses().get(0), null, null);
			TabbedPane tabbedPane = buildTabbedPane();
			ClassCodeContentPanel panel = new ClassCodeContentPanel(tabbedPane, cls);
			setField(TabbedPane.class, tabbedPane, "byNode", Map.of(cls, List.of(panel)));
			setField(TabbedPane.class, tabbedPane, "curTab", panel);
			TabBlueprint blueprint = new TabBlueprint(cls);

			tabbedPane.onTabSmaliJump(blueprint, 1, true);
			assertThat(panel.getCurrentCodeArea()).isSameAs(panel.getBytecodeArea());

			tabbedPane.onTabSmaliJump(blueprint, 1, false);
			assertThat(panel.getCurrentCodeArea()).isSameAs(panel.getSmaliCodeArea());
		}
	}

	private static TabbedPane buildTabbedPane() throws Exception {
		MainWindow mainWindow = TestMainWindowShim.build();
		EditorThemeManager themeManager = new EditorThemeManager(mainWindow.getSettings());
		themeManager.setTheme("RSTA:default");
		setField(MainWindow.class, mainWindow, "editorThemeManager", themeManager);
		TestMainWindowShim.setPluginsManager(mainWindow, new GuiPluginsManager(mainWindow));
		setField(MainWindow.class, mainWindow, "backgroundExecutor",
				new BackgroundExecutor(mainWindow.getSettings(), new ProgressPanel(mainWindow, false)) {
					@Override
					public void execute(IBackgroundTask task) {
						// don't load code
					}
				});
		// constructor needs a docking layout
		Class<?> unsafeCls = Class.forName("sun.misc.Unsafe");
		Field theUnsafe = unsafeCls.getDeclaredField("theUnsafe");
		theUnsafe.setAccessible(true);
		TabbedPane tabbedPane = (TabbedPane) unsafeCls.getMethod("allocateInstance", Class.class)
				.invoke(theUnsafe.get(null), TabbedPane.class);
		setField(TabbedPane.class, tabbedPane, "mainWindow", mainWindow);
		setField(TabbedPane.class, tabbedPane, "controller", new TabsController(mainWindow));
		return tabbedPane;
	}

	private static void setField(Class<?> cls, Object obj, String name, Object value) throws Exception {
		Field field = cls.getDeclaredField(name);
		field.setAccessible(true);
		field.set(obj, value);
	}
}
