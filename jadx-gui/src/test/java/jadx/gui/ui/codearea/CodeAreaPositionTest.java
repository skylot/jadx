package jadx.gui.ui.codearea;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import jadx.api.ICodeInfo;
import jadx.gui.jobs.IBackgroundTask;
import jadx.gui.plugins.context.TestMainWindowShim;
import jadx.gui.treemodel.TextNode;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.panel.ContentPanel;
import jadx.gui.ui.tab.NavigationController;
import jadx.gui.ui.tab.TabBlueprint;
import jadx.gui.ui.tab.TabsController;
import jadx.gui.utils.JumpManager;
import jadx.gui.utils.JumpPosition;

import static org.assertj.core.api.Assertions.assertThat;

class CodeAreaPositionTest {
	@Test
	void jumpBackToStartOfDocument() throws Exception {
		MainWindow window = TestMainWindowShim.build();
		SwingUtilities.invokeAndWait(() -> {
			TextNode node = new TextNode("source");
			ContentPanel panel = new ContentPanel(null, node) {
				@Override
				public MainWindow getMainWindow() {
					return window;
				}

				@Override
				public void loadSettings() {
				}
			};
			AbstractCodeArea area = new AbstractCodeArea(panel, node) {
				@Override
				public void loadSettings() {
				}

				@Override
				public ICodeInfo getCodeInfo() {
					return ICodeInfo.EMPTY;
				}

				@Override
				public IBackgroundTask getLoadTask() {
					throw new UnsupportedOperationException();
				}

				@Override
				public void refresh() {
				}
			};
			try {
				assertThat(area.getCurrentPosition()).isNull();
				area.setText("test");
				area.setCaretPosition(0);
				area.setLoaded();
				JumpManager history = new JumpManager();
				history.addPosition(area.getCurrentPosition());
				history.addPosition(new JumpPosition(new TextNode("target"), 3));
				assertThat(history.getPrev()).isEqualTo(new JumpPosition(node, 0));
			} finally {
				area.dispose();
			}
			assertThat(area.getCurrentPosition()).isNull();
		});
	}

	@Test
	void skipNestedEditorWithoutItsOwnTab() throws Exception {
		MainWindow window = TestMainWindowShim.build();
		List<JumpPosition> visited = new ArrayList<>();
		Field field = MainWindow.class.getDeclaredField("tabsController");
		field.setAccessible(true);
		field.set(window, new TabsController(window) {
			@Override
			public void codeJump(JumpPosition pos) {
				visited.add(pos);
			}
		});
		NavigationController nav = new NavigationController(window);
		TextNode tab = new TextNode("source") {
			@Override
			public boolean hasContent() {
				return true;
			}
		};
		TabBlueprint blueprint = new TabBlueprint(tab);
		JumpPosition start = new JumpPosition(tab, 0);
		JumpPosition middle = new JumpPosition(tab, 3);
		JumpPosition nested = new JumpPosition(new TextNode("nested"), 0);
		nav.onTabCodeJump(blueprint, start, middle);
		nav.onTabCodeJump(blueprint, nested, new JumpPosition(tab, 7));
		nav.navBack();
		nav.navBack();
		assertThat(visited).containsExactly(middle, start);
	}
}
