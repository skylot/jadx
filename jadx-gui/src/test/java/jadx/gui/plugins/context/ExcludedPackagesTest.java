package jadx.gui.plugins.context;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jadx.api.JadxDecompiler;
import jadx.api.JavaClass;
import jadx.api.gui.IJadxSettings;
import jadx.api.gui.IMainWindow;
import jadx.api.plugins.input.data.impl.EmptyCodeLoader;
import jadx.core.dex.nodes.ClassNode;
import jadx.core.dex.nodes.RootNode;
import jadx.gui.JadxWrapper;
import jadx.gui.settings.JadxSettings;
import jadx.gui.ui.MainWindow;
import jadx.gui.utils.NLS;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExcludedPackagesTest {

	@BeforeAll
	static void init() {
		NLS.setLocale(NLS.defaultLocale());
	}

	@Test
	void testReadOnlySnapshot() {
		JadxSettings settings = TestMainWindowShim.buildSettings();
		settings.loadSettingsFromJsonString("{\"excludedPackages\":\"  com.foo   org.example  \"}");
		List<String> snapshot = settings.getExcludedPackagesList();
		assertThat(snapshot).containsExactly("com.foo", "org.example");
		assertThatThrownBy(() -> snapshot.set(0, "other")).isInstanceOf(UnsupportedOperationException.class);

		settings.setExcludedPackages("   ");
		assertThat(settings.getExcludedPackagesList()).isEmpty();
		assertThat(snapshot).containsExactly("com.foo", "org.example");
	}

	@Test
	void testNullExcludedPackages() {
		JadxSettings settings = TestMainWindowShim.buildSettings();
		settings.setExcludedPackages("com.foo");
		settings.loadSettingsFromJsonString("{\"excludedPackages\":null}");
		assertThat(settings.getExcludedPackagesList()).isEmpty();
	}

	@Test
	void testPackageBoundaries() {
		JadxSettings settings = TestMainWindowShim.buildSettings();
		IJadxSettings api = settings;
		try (JadxDecompiler jadx = new JadxDecompiler()) {
			RootNode root = new RootNode(jadx);
			JavaClass cls = addClass(root, "com.foo.Test");
			JavaClass noPackage = addClass(root, "NoPackage");
			assertThat(api.getExcludedPackagesList()).isEmpty();
			assertThat(api.isClassIncluded(cls)).isTrue();

			settings.setExcludedPackages("org.example com.foo");
			assertThat(api.isClassIncluded(cls)).isFalse();
			assertThat(api.isClassIncluded(addClass(root, "com.foo.sub.Test"))).isFalse();
			assertThat(api.isClassIncluded(addClass(root, "com.foobar.Test"))).isTrue();
			assertThat(api.isClassIncluded(noPackage)).isTrue();

			settings.setExcludedPackages("NoPackage com.foo.Test");
			assertThat(api.isClassIncluded(noPackage)).isFalse();
			assertThat(api.isClassIncluded(cls)).isFalse();
		}
	}

	@Test
	void testRenamedPackageMatchesSearchAndDecompileAll() {
		MainWindow window = TestMainWindowShim.build();
		IMainWindow api = window;
		IJadxSettings settings = api.getSettings();
		window.getSettings().setExcludedPackages("com.foo");
		try (JadxDecompiler jadx = new JadxDecompiler()) {
			jadx.addCustomCodeLoader(EmptyCodeLoader.INSTANCE);
			jadx.load();
			JadxWrapper wrapper = new JadxWrapper(window) {
				@Override
				public JadxDecompiler getDecompiler() {
					return jadx;
				}
			};
			JavaClass cls = addClass(jadx.getRoot(), "com.foo.Test");
			cls.getClassNode().getPackageNode().rename("org.renamed");
			assertThat(cls.getFullName()).isEqualTo("org.renamed.Test");
			assertThat(settings.isClassIncluded(cls)).isTrue();
			assertThat(wrapper.getIncludedClasses()).contains(cls);
			assertThat(wrapper.getIncludedClassesWithInners()).contains(cls);

			window.getSettings().setExcludedPackages("org.renamed");
			assertThat(settings.isClassIncluded(cls)).isFalse();
			assertThat(wrapper.getIncludedClasses()).doesNotContain(cls);
			assertThat(wrapper.getIncludedClassesWithInners()).doesNotContain(cls);
		}
	}

	private static JavaClass addClass(RootNode root, String name) {
		ClassNode cls = ClassNode.addSyntheticClass(root, name, 0);
		return (JavaClass) root.getDecompiler().getJavaNodeByRef(cls);
	}
}
