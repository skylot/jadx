package jadx.gui.plugins;

import java.awt.Component;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.api.JadxArgs;
import jadx.api.JadxDecompiler;
import jadx.api.gui.plugins.JadxGlobalGuiPlugin;
import jadx.api.gui.plugins.JadxGuiContextExt;
import jadx.api.gui.plugins.JadxGuiPlugin;
import jadx.api.impl.InMemoryCodeCache;
import jadx.api.plugins.JadxPlugin;
import jadx.api.plugins.JadxPluginContext;
import jadx.api.plugins.JadxPluginInfo;
import jadx.api.plugins.JadxPluginInfoBuilder;
import jadx.api.plugins.pass.JadxPassInfo;
import jadx.api.plugins.pass.impl.SimpleJadxPassInfo;
import jadx.api.plugins.pass.types.JadxPreparePass;
import jadx.core.dex.nodes.RootNode;
import jadx.core.plugins.JadxPluginManager;
import jadx.core.plugins.PluginRuntime;
import jadx.gui.JadxWrapper;
import jadx.gui.plugins.context.GuiPluginContext;
import jadx.gui.plugins.context.ITreeInputCategory;
import jadx.gui.plugins.context.TestMainWindowShim;
import jadx.gui.treemodel.JNode;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.codearea.JNodePopupBuilder;
import jadx.gui.utils.UiUtils;

import static org.assertj.core.api.Assertions.assertThat;

public class ProjectPluginUnloadTest {
	private final List<String> unloaded = new ArrayList<>();
	private MainWindow mainWindow;
	private GuiPluginsManager manager;
	private JadxDecompiler decompiler;

	@BeforeEach
	public void setup() {
		mainWindow = TestMainWindowShim.build();
		manager = new GuiPluginsManager(mainWindow);
		TestMainWindowShim.setPluginsManager(mainWindow, manager);
		manager.initGuiPluginsContextForGlobalScope();
		decompiler = new JadxDecompiler();
	}

	@AfterEach
	public void close() {
		decompiler.close();
	}

	@Test
	public void unloadGuiPlugin() {
		loadProject(new TestPlugin("removed"), new TestPlugin("kept"));
		assertThat(getMenuItems()).contains("removed action", "kept action");
		JPopupMenu openedPopup = new JPopupMenu();
		manager.getPluginsContext().appendPopupMenus(null,
				new JNodePopupBuilder(null, openedPopup, mainWindow.getShortcutsController()));
		assertThat(getItems(openedPopup.getComponents())).containsExactly("kept popup", "removed popup");

		assertThat(manager.unloadFromProject(decompiler, "removed")).isTrue();

		assertThat(unloaded).containsExactly("removed");
		assertThat(projectPlugins()).containsExactly("kept");
		assertThat(getMenuItems()).contains("kept action").doesNotContain("removed action");
		assertThat(getItems(openedPopup.getComponents())).containsExactly("kept popup");

		assertThat(manager.unloadFromProject(decompiler, "kept")).isTrue();
		assertThat(openedPopup.getComponents()).isEmpty();
		assertThat(manager.getPluginsContext().getCodePopupActionList()).isEmpty();
	}

	@Test
	public void codeHashNotChanged() {
		loadProject(new TestPlugin("removed"), new TestPlugin("code", ProjectPluginUnloadTest::addPass));
		String hash = decompiler.getArgs().makeCodeArgsHash(decompiler);
		assertThat(manager.unloadFromProject(decompiler, "removed")).isTrue();
		assertThat(decompiler.getArgs().makeCodeArgsHash(decompiler)).isEqualTo(hash);
	}

	@Test
	public void keepPluginWithCodeChanges() {
		loadProject(new TestPlugin("code", ProjectPluginUnloadTest::addPass));
		assertNotUnloaded("code", "code");
	}

	@Test
	public void keepFailedPlugin() {
		loadProject(new TestPlugin("failed", context -> {
			throw new IllegalStateException("test");
		}));
		assertNotUnloaded("failed", "failed");
	}

	@Test
	public void keepPluginWithInputNodes() {
		loadProject(new TestPlugin("inputs",
				context -> ((GuiPluginContext) context.getGuiContext()).registerTreeInputCategory(new TestInputCategory())));
		assertNotUnloaded("inputs", "inputs");
	}

	@Test
	public void unloadDependentPluginsFirst() {
		TestPlugin dependent = new TestPlugin("a-dependent");
		dependent.info.dependencyPlugin("base");
		TestPlugin lastDependent = new TestPlugin("last");
		lastDependent.info.dependencyPlugin("a-dependent");
		loadProject(new TestPlugin("base"), dependent, lastDependent, new TestPlugin("other"));

		assertThat(manager.unloadFromProject(decompiler, "base")).isTrue();
		assertThat(unloaded).containsExactly("last", "a-dependent", "base");
		assertThat(projectPlugins()).containsExactly("other");
	}

	@Test
	public void keepPluginRequiredForCodeChanges() {
		TestPlugin dependent = new TestPlugin("dependent", ProjectPluginUnloadTest::addPass);
		dependent.info.dependencyPlugin("base");
		loadProject(new TestPlugin("base"), dependent);
		assertNotUnloaded("base", "base", "dependent");
	}

	@Test
	public void keepPluginWhichUsesCodePlugin() {
		TestPlugin child = new TestPlugin("child");
		child.info.parentPlugin("base");
		loadProject(new TestPlugin("base", ProjectPluginUnloadTest::addPass), child);
		assertNotUnloaded("child", "base", "child");
	}

	@Test
	public void keepPluginWithReplacement() {
		TestPlugin first = new TestPlugin("first");
		first.info.provides("same");
		TestPlugin second = new TestPlugin("second");
		second.info.provides("same");
		loadProject(first, second);
		assertThat(projectPlugins()).hasSize(1);

		String used = projectPlugins().get(0);
		assertNotUnloaded(used, used);
		// other one is not started
		String notUsed = used.equals("first") ? "second" : "first";
		assertThat(manager.unloadFromProject(decompiler, notUsed)).isTrue();
		assertThat(projectPlugins()).containsExactly(used);
	}

	@Test
	public void keepPluginsIfCodeCacheReplaced() throws Exception {
		loadProject(new TestPlugin("plugin"));
		setWrapperField("decompiler", decompiler);
		setWrapperField("codeCache", decompiler.getArgs().getCodeCache());
		decompiler.getArgs().setCodeCache(new InMemoryCodeCache());
		assertNotUnloaded("plugin", "plugin");

		// nothing to unload
		assertThat(manager.unloadFromProject(decompiler, "unknown")).isTrue();

		setWrapperField("codeCache", decompiler.getArgs().getCodeCache());
		assertThat(manager.unloadFromProject(decompiler, "plugin")).isTrue();
	}

	@Test
	public void unloadGlobalPlugin() {
		TestGlobalPlugin globalPlugin = new TestGlobalPlugin();
		assertThat(manager.getGlobalPluginManager().register(globalPlugin)).isNotNull();
		manager.runGlobalInit(manager.getGlobalPlugins());
		loadProject(new TestPlugin("kept"));
		assertThat(projectPlugins()).containsExactly("global", "kept");

		assertThat(manager.unloadFromProject(decompiler, "global")).isTrue();
		assertThat(unloaded).containsExactly("global", "global scope");
		assertThat(projectPlugins()).containsExactly("kept");
		assertThat(manager.getGlobalPlugins()).isEmpty();
		assertThat(getMenuItems()).contains("kept action").doesNotContain("global action");
	}

	@Test
	public void removedGlobalPluginNotStartedOnPassesReload(@TempDir Path tempDir) throws Exception {
		assertThat(manager.getGlobalPluginManager().register(new TestGlobalPlugin())).isNotNull();
		manager.runGlobalInit(manager.getGlobalPlugins());
		JadxArgs args = decompiler.getArgs();
		args.setInputFile(Files.writeString(tempDir.resolve("test.txt"), "test").toFile());
		args.setPluginLoader(new GuiPluginsLoader(manager.getGlobalPlugins(), new TestPluginLoader(new TestPlugin("kept"))));
		manager.initGuiPluginsContext(decompiler.getPluginManager(), args, false);
		decompiler.load();
		assertThat(projectPlugins()).containsExactly("global", "kept");
		assertThat(manager.unloadFromProject(decompiler, "global")).isTrue();

		manager.resetProjectScope();
		decompiler.reloadPasses();
		assertThat(projectPlugins()).containsExactly("kept");
	}

	@Test
	public void pendingPluginsClearedOnReload() {
		loadProject(new TestPlugin("removed"));
		manager.addPendingPlugins(List.of("removed", "installed"));
		assertThat(manager.unloadFromProject(decompiler, "removed")).isTrue();
		assertThat(manager.getPendingPlugins()).containsExactly("installed");

		manager.runScheduledGlobalChanges();
		assertThat(manager.getPendingPlugins()).isEmpty();
	}

	@Test
	public void otherScheduledChangesNotApplied() {
		TestGlobalPlugin globalPlugin = new TestGlobalPlugin();
		assertThat(manager.getGlobalPluginManager().register(globalPlugin)).isNotNull();
		loadProject(new TestPlugin("removed"));
		manager.scheduleGlobalUnload("global");

		assertThat(manager.unloadFromProject(decompiler, "removed")).isTrue();
		assertThat(manager.getGlobalPlugins()).hasSize(1);
		manager.runScheduledGlobalChanges();
		assertThat(manager.getGlobalPlugins()).isEmpty();
	}

	private void loadProject(JadxPlugin... plugins) {
		JadxPluginManager pluginManager = decompiler.getPluginManager();
		manager.initGuiPluginsContext(pluginManager, decompiler.getArgs(), false);
		pluginManager.load(new GuiPluginsLoader(manager.getGlobalPlugins(), new TestPluginLoader(plugins)));
		pluginManager.initResolved(decompiler);
	}

	private void assertNotUnloaded(String pluginId, String... expectedPlugins) {
		List<String> menuItems = getMenuItems();
		assertThat(manager.unloadFromProject(decompiler, pluginId)).isFalse();
		assertThat(unloaded).isEmpty();
		assertThat(projectPlugins()).containsExactly(expectedPlugins);
		assertThat(getMenuItems()).isEqualTo(menuItems);
	}

	private List<String> projectPlugins() {
		List<String> list = new ArrayList<>();
		for (PluginRuntime plugin : decompiler.getPluginManager().getResolvedPlugins()) {
			list.add(plugin.getPluginId());
		}
		return list;
	}

	private List<String> getMenuItems() {
		TestMainWindowShim.waitForUiThread();
		return getItems(mainWindow.getPluginsMenu().getMenuComponents());
	}

	private static List<String> getItems(Component[] components) {
		List<String> items = new ArrayList<>();
		for (Component component : components) {
			if (component instanceof JMenuItem) {
				items.add(((JMenuItem) component).getText());
			}
		}
		return items;
	}

	private void setWrapperField(String name, Object value) throws Exception {
		Field field = JadxWrapper.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(mainWindow.getWrapper(), value);
	}

	private static void addPass(JadxPluginContext context) {
		context.addPass(new JadxPreparePass() {
			@Override
			public JadxPassInfo getInfo() {
				return new SimpleJadxPassInfo("TestPass");
			}

			@Override
			public void init(RootNode root) {
			}
		});
	}

	private final class TestPlugin extends JadxGuiPlugin {
		private final String pluginId;
		private final JadxPluginInfoBuilder info;
		private final Consumer<JadxPluginContext> init;

		private TestPlugin(String pluginId) {
			this(pluginId, context -> {
			});
		}

		private TestPlugin(String pluginId, Consumer<JadxPluginContext> init) {
			this.pluginId = pluginId;
			this.info = JadxPluginInfoBuilder.pluginId(pluginId).name(pluginId).description("test");
			this.init = init;
		}

		@Override
		public JadxPluginInfo getPluginInfo() {
			return info.build();
		}

		@Override
		public void init(JadxPluginContext context, @NotNull JadxGuiContextExt guiContext) {
			guiContext.addMenuAction(pluginId + " action", UiUtils.EMPTY_RUNNABLE);
			guiContext.addPopupMenuAction(pluginId + " popup", null, null, ref -> {
			});
			init.accept(context);
		}

		@Override
		public void unload() {
			unloaded.add(pluginId);
		}
	}

	private final class TestGlobalPlugin extends JadxGlobalGuiPlugin {
		@Override
		public JadxPluginInfo getPluginInfo() {
			return JadxPluginInfoBuilder.pluginId("global").name("global").description("test").build();
		}

		@Override
		public void pluginGlobalInit(@NotNull JadxGuiContextExt guiContext) {
			guiContext.addMenuAction("global action", UiUtils.EMPTY_RUNNABLE);
		}

		@Override
		public void unload() {
			unloaded.add("global");
		}

		@Override
		public void globalUnload() {
			unloaded.add("global scope");
		}
	}

	private static final class TestInputCategory implements ITreeInputCategory {
		@Override
		public boolean filesFilter(Path file) {
			return false;
		}

		@Override
		public JNode buildInputNode(List<Path> files) {
			return null;
		}
	}
}
