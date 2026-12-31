package jadx.gui.ui.codearea;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Queue;

import javax.swing.SwingUtilities;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.JadxArgs;
import jadx.api.JadxDecompiler;
import jadx.api.utils.tasks.ITaskExecutor;
import jadx.gui.device.debugger.BreakpointManager;
import jadx.gui.device.debugger.DbgUtils;
import jadx.gui.jobs.BackgroundExecutor;
import jadx.gui.jobs.IBackgroundTask;
import jadx.gui.plugins.context.TestMainWindowShim;
import jadx.gui.treemodel.JClass;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.codearea.theme.EditorThemeManager;
import jadx.gui.ui.panel.ContentPanel;
import jadx.gui.ui.panel.ProgressPanel;

import static org.assertj.core.api.Assertions.assertThat;

class SmaliAreaLoadTest {
	private static final Color DEBUG_LINE_COLOR = Color.decode("#9c1138");

	@TempDir
	Path tempDir;

	private final Queue<IBackgroundTask> loadTasks = new ArrayDeque<>();
	private JadxDecompiler decompiler;
	private JClass cls;
	private SmaliArea area;
	private RTextScrollPane scrollPane;

	@BeforeEach
	void init() throws Exception {
		Path smaliFile = tempDir.resolve("TestClass.smali");
		Files.writeString(smaliFile, ""
				+ ".class public LTestClass;\n"
				+ ".super Ljava/lang/Object;\n"
				+ ".method public static first()V\n"
				+ "    .registers 0\n"
				+ "    nop\n"
				+ "    return-void\n"
				+ ".end method\n"
				+ ".method public static second()V\n"
				+ "    .registers 0\n"
				+ "    nop\n"
				+ "    return-void\n"
				+ ".end method\n");
		JadxArgs args = new JadxArgs();
		args.setInputFile(smaliFile.toFile());
		args.setCodeNewLineStr("\n");
		decompiler = new JadxDecompiler(args);
		decompiler.load();
		cls = new JClass(decompiler.getClasses().get(0), null, null);
	}

	@AfterEach
	void close() {
		BreakpointManager.saveAndExit();
		DbgUtils.resetSmaliCache();
		decompiler.close();
	}

	@Test
	void secondLoadKeepsBreakpoints() throws Exception {
		setBreakpoint();
		openBytecodeArea();
		area.load();
		assertThat(loadTasks).hasSize(2);

		runNextLoad();
		assertThat(BreakpointManager.getPositions(cls)).hasSize(1);
		runNextLoad();
		assertThat(BreakpointManager.getPositions(cls)).hasSize(1);
	}

	@Test
	void debuggerJumpWaitsForLoad() throws Exception {
		openBytecodeArea();
		int pos = methodPos("second()V");
		SwingUtilities.invokeAndWait(() -> area.scrollToDebugPos(pos));
		assertThat(area.getCaretPosition()).isEqualTo(0);

		runNextLoad();
		assertThat(area.getCaretPosition()).isEqualTo(pos);
	}

	@Test
	void lastDebuggerJumpWins() throws Exception {
		openBytecodeArea();
		area.load();
		int first = methodPos("first()V");
		int second = methodPos("second()V");
		SwingUtilities.invokeAndWait(() -> area.scrollToDebugPos(first));
		runNextLoad();
		SwingUtilities.invokeAndWait(() -> area.scrollToDebugPos(second));
		runNextLoad();
		assertThat(area.getCaretPosition()).isEqualTo(second);
	}

	@Test
	void debugLineIsVisible() throws Exception {
		openBytecodeArea();
		initForPaint();
		runNextLoad();
		int first = methodPos("first()V");
		int second = methodPos("second()V");
		SwingUtilities.invokeAndWait(() -> area.scrollToDebugPos(first));
		assertThat(paintedLineColor(first)).isEqualTo(DEBUG_LINE_COLOR);

		SwingUtilities.invokeAndWait(() -> area.scrollToDebugPos(second));
		assertThat(paintedLineColor(second)).isEqualTo(DEBUG_LINE_COLOR);
		assertThat(paintedLineColor(first)).isNotEqualTo(DEBUG_LINE_COLOR);
	}

	@Test
	void debuggerJumpExpandsCollapsedMethod() throws Exception {
		openBytecodeArea();
		runNextLoad();
		int pos = methodPos("return-void");
		int line = area.getLineOfOffset(pos);
		SwingUtilities.invokeAndWait(() -> {
			area.getFoldManager().reparse();
			for (int i = 0; i < area.getFoldManager().getFoldCount(); i++) {
				area.getFoldManager().getFold(i).setCollapsed(true);
			}
		});
		assertThat(area.getFoldManager().isLineHidden(line)).isTrue();

		SwingUtilities.invokeAndWait(() -> area.scrollToDebugPos(pos));
		assertThat(area.getFoldManager().isLineHidden(line)).isFalse();
		assertThat(area.getCaretPosition()).isEqualTo(pos);
	}

	@Test
	void loadAgainAfterCancel() throws Exception {
		setBreakpoint();
		openBytecodeArea();
		int pos = methodPos("second()V");
		SwingUtilities.invokeAndWait(() -> area.scrollToDebugPos(pos));
		cancelNextLoad();
		assertThat(area.isLoaded()).isFalse();

		area.load();
		runNextLoad();
		assertThat(area.isLoaded()).isTrue();
		assertThat(area.getText()).contains("second()V");
		assertThat(area.getCaretPosition()).isEqualTo(pos);
		assertThat(BreakpointManager.getPositions(cls)).hasSize(1);
	}

	@Test
	void closeBeforeLoad() throws Exception {
		openBytecodeArea();
		SwingUtilities.invokeAndWait(() -> {
			area.scrollToDebugPos(1);
			area.dispose();
		});
		runNextLoad();
		assertThat(area.isLoaded()).isFalse();
	}

	private Color paintedLineColor(int pos) throws Exception {
		Rectangle view = area.getVisibleRect();
		BufferedImage img = new BufferedImage(view.width, view.height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		g.setClip(0, 0, img.getWidth(), img.getHeight());
		SwingUtilities.invokeAndWait(() -> area.getUI().paint(g, area));
		g.dispose();
		int y = area.yForLineContaining(pos) + area.getLineHeight() / 2;
		return new Color(img.getRGB(img.getWidth() - 10, y));
	}

	// window isn't shown, so font metrics are not set
	private void initForPaint() throws Exception {
		scrollPane.setSize(600, 600);
		scrollPane.doLayout();
		scrollPane.getViewport().doLayout();
		assertThat(area.getVisibleRect().width).isGreaterThan(400);
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
		Method refresh = RSyntaxTextArea.class.getDeclaredMethod("refreshFontMetrics", Graphics2D.class);
		refresh.setAccessible(true);
		refresh.invoke(area, g);
		g.dispose();
	}

	private void setBreakpoint() {
		int line = 0;
		while (!BreakpointManager.set(cls, line)) {
			line++;
			assertThat(line).isLessThan(100);
		}
		assertThat(BreakpointManager.getPositions(cls)).hasSize(1);
	}

	private int methodPos(String shortId) {
		int pos = DbgUtils.getSmaliCode(cls.getCls().getClassNode()).indexOf(shortId);
		assertThat(pos).isPositive();
		return pos;
	}

	private void openBytecodeArea() throws Exception {
		MainWindow mainWindow = buildMainWindow();
		ContentPanel contentPanel = new ContentPanel(null, cls) {
			private static final long serialVersionUID = 1L;

			@Override
			public void loadSettings() {
			}

			@Override
			public MainWindow getMainWindow() {
				return mainWindow;
			}
		};
		area = new SmaliArea(contentPanel, cls, true);
		scrollPane = new RTextScrollPane(area); // breakpoints need a gutter
	}

	private void runNextLoad() throws Exception {
		IBackgroundTask task = loadTasks.remove();
		ITaskExecutor executor = task.scheduleTasks();
		executor.execute();
		executor.awaitTermination();
		SwingUtilities.invokeAndWait(() -> task.onFinish(null));
		TestMainWindowShim.waitForUiThread();
	}

	private void cancelNextLoad() throws Exception {
		IBackgroundTask task = loadTasks.remove();
		task.cancel();
		SwingUtilities.invokeAndWait(() -> task.onFinish(null));
		TestMainWindowShim.waitForUiThread();
	}

	private MainWindow buildMainWindow() throws Exception {
		MainWindow mainWindow = TestMainWindowShim.build();
		EditorThemeManager themeManager = new EditorThemeManager(mainWindow.getSettings());
		themeManager.setTheme("RSTA:default");
		setField(mainWindow, "editorThemeManager", themeManager);
		setField(mainWindow, "backgroundExecutor",
				new BackgroundExecutor(mainWindow.getSettings(), new ProgressPanel(mainWindow, false)) {
					@Override
					public void execute(IBackgroundTask task) {
						loadTasks.add(task);
					}
				});
		return mainWindow;
	}

	private static void setField(MainWindow mainWindow, String name, Object value) throws Exception {
		Field field = MainWindow.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(mainWindow, value);
	}
}
