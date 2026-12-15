package jadx.gui.ui.codearea;

import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.DecompilationMode;
import jadx.api.ICodeInfo;
import jadx.api.JadxArgs;
import jadx.api.JadxDecompiler;
import jadx.gui.JadxWrapper;
import jadx.gui.cache.code.disk.CodeMetadataAdapter;
import jadx.gui.plugins.context.TestMainWindowShim;
import jadx.gui.treemodel.JClass;
import jadx.gui.treemodel.JNode;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.codearea.mode.JCodeMode;
import jadx.gui.ui.codearea.theme.EditorThemeManager;
import jadx.gui.ui.panel.ContentPanel;

import static org.assertj.core.api.Assertions.assertThat;

class SimpleCodeNavigationTest {
	private static final Pattern GOTO_LABEL = Pattern.compile("\\bgoto (L\\d+)");

	@Test
	void testClickJumpsToLabelInCurrentMethod(@TempDir Path tempDir) throws Exception {
		Path input = tempDir.resolve("With branches.smali");
		Files.writeString(input, ".class public LBranches;\n"
				+ ".super Ljava/lang/Object;\n"
				+ loopMethod("first") + loopMethod("second") + switchMethod() + voidLoopMethod());

		JadxArgs args = new JadxArgs();
		args.setInputFile(input.toFile());
		args.setDecompilationMode(DecompilationMode.SIMPLE);
		try (JadxDecompiler decompiler = new JadxDecompiler(args)) {
			decompiler.load();
			MainWindow window = TestMainWindowShim.build();
			EditorThemeManager themeManager = new EditorThemeManager(window.getSettings());
			themeManager.setTheme("RSTA:default");
			setField(window, "editorThemeManager", themeManager);
			JadxWrapper wrapper = new JadxWrapper(window);
			setField(wrapper, "decompiler", decompiler);
			setField(window, "wrapper", wrapper);
			ContentPanel panel = new ContentPanel(null, null) {
				@Override
				public MainWindow getMainWindow() {
					return window;
				}

				@Override
				public void loadSettings() {
				}
			};
			JClass cls = new JClass(decompiler.getClasses().get(0), null, null);
			JCodeMode node = new JCodeMode(cls, DecompilationMode.SIMPLE);

			assertNavigation(panel, node);

			ICodeInfo codeInfo = cls.getCodeInfo();
			CodeMetadataAdapter metadataAdapter = new CodeMetadataAdapter(decompiler.getRoot());
			Path metadataFile = tempDir.resolve("code.metadata");
			metadataAdapter.write(metadataFile, codeInfo.getCodeMetadata());
			ICodeInfo cached = metadataAdapter.readAndBuild(metadataFile, codeInfo.getCodeStr());
			assertNavigation(panel, new JClass(cls.getCls(), null, null) {
				@Override
				public ICodeInfo getCodeInfo() {
					return cached;
				}
			});
		}
	}

	private static void assertNavigation(ContentPanel panel, JNode node) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			CodeArea area = new CodeArea(panel, node);
			area.setText(node.getCodeInfo().getCodeStr());
			initFontMetrics(area);
			area.setSize(800, area.getPreferredSize().height);

			String code = area.getText();
			int firstMethod = code.indexOf("first(");
			int secondMethod = code.indexOf("second(");
			assertThat(firstMethod).isNotNegative().isLessThan(secondMethod);
			int switchMethod = code.indexOf("switchTest(");
			assertThat(secondMethod).isLessThan(switchMethod);
			int tickMethod = code.indexOf("void tick(");
			int voidLoop = code.indexOf("voidLoop(");
			assertThat(switchMethod).isLessThan(tickMethod);
			assertThat(tickMethod).isLessThan(voidLoop);
			assertLabelJumps(area, code, firstMethod, secondMethod);
			assertLabelJumps(area, code, secondMethod, switchMethod);
			assertLabelJumps(area, code, switchMethod, tickMethod);
			assertLabelJumps(area, code, voidLoop, code.length());
		});
	}

	private static void initFontMetrics(CodeArea area) {
		BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		try {
			Method refresh = RSyntaxTextArea.class.getDeclaredMethod("refreshFontMetrics", Graphics2D.class);
			refresh.setAccessible(true);
			refresh.invoke(area, graphics);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		} finally {
			graphics.dispose();
		}
	}

	private static void assertLabelJumps(CodeArea area, String code, int start, int end) {
		Matcher uses = GOTO_LABEL.matcher(code).region(start, end);
		int count = 0;
		while (uses.find()) {
			String label = uses.group(1);
			Matcher definition = Pattern.compile("(?m)^\\h+(" + label + "):").matcher(code).region(start, end);
			assertThat(definition.find()).as("definition of %s", label).isTrue();
			int source = uses.start(1) + 1;
			assertThat(area.getLinkGenerator().isLinkAtOffset(area, source)).as("link for %s", label).isNotNull();
			assertThat(area.getLinkGenerator().isLinkAtOffset(area, definition.start(1))).isNull();

			area.setCaretPosition(source);
			Rectangle2D bounds;
			try {
				bounds = area.modelToView2D(source);
			} catch (BadLocationException e) {
				throw new AssertionError(e);
			}
			area.dispatchEvent(new MouseEvent(area, MouseEvent.MOUSE_CLICKED, 0L, 0,
					(int) bounds.getX(), (int) bounds.getCenterY(), 1, false, MouseEvent.BUTTON1));
			assertThat(area.getCaretPosition()).as("click target for %s", label).isEqualTo(definition.start(1));
			count++;
		}
		assertThat(count).isGreaterThanOrEqualTo(2);
	}

	private static String loopMethod(String name) {
		return ".method public static " + name + "(I)I\n"
				+ "    .registers 2\n"
				+ "    const/4 v0, 0x0\n"
				+ "    :loop\n"
				+ "    if-lez p0, :done\n"
				+ "    add-int/2addr v0, p0\n"
				+ "    add-int/lit8 p0, p0, -0x1\n"
				+ "    goto :loop\n"
				+ "    :done\n"
				+ "    return v0\n"
				+ ".end method\n";
	}

	private static String switchMethod() {
		return ".method public static switchTest(I)I\n"
				+ "    .registers 2\n"
				+ "    packed-switch p0, :cases\n"
				+ "    const/4 v0, 0x0\n"
				+ "    return v0\n"
				+ "    :one\n"
				+ "    const/4 v0, 0x1\n"
				+ "    return v0\n"
				+ "    :two\n"
				+ "    const/4 v0, 0x2\n"
				+ "    return v0\n"
				+ "    :cases\n"
				+ "    .packed-switch 0x1\n"
				+ "        :one\n"
				+ "        :two\n"
				+ "    .end packed-switch\n"
				+ ".end method\n";
	}

	private static String voidLoopMethod() {
		return ".method public static voidLoop(I)V\n"
				+ "    .registers 1\n"
				+ "    :loop\n"
				+ "    if-lez p0, :done\n"
				+ "    add-int/lit8 p0, p0, -0x1\n"
				+ "    invoke-static {}, LBranches;->tick()V\n"
				+ "    goto :loop\n"
				+ "    :done\n"
				+ "    return-void\n"
				+ ".end method\n"
				+ ".method public static tick()V\n"
				+ "    .registers 0\n"
				+ "    return-void\n"
				+ ".end method\n";
	}

	private static void setField(Object target, String name, Object value) throws ReflectiveOperationException {
		Field field = target.getClass().getDeclaredField(name);
		field.setAccessible(true);
		field.set(target, value);
	}
}
