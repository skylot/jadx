package jadx.api;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jadx.core.dex.nodes.PackageNode;
import jadx.core.dex.nodes.RootNode;
import jadx.core.utils.android.AppAttribute;
import jadx.core.utils.android.ApplicationParams;
import jadx.core.xmlgen.ResContainer;
import jadx.plugins.input.dex.DexInputPlugin;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class JadxDecompilerTest {

	@TempDir
	File testDir;

	@Test
	public void testExampleUsage() {
		File sampleApk = getFileFromSampleDir("app-with-fake-dex.apk");

		// test simple apk loading
		JadxArgs args = new JadxArgs();
		args.getInputFiles().add(sampleApk);
		args.setOutDir(testDir);

		try (JadxDecompiler jadx = new JadxDecompiler(args)) {
			jadx.load();
			jadx.save();
			jadx.printErrorsReport();

			// test class print
			for (JavaClass cls : jadx.getClasses()) {
				System.out.println(cls.getCode());
			}

			assertThat(jadx.getClasses()).hasSize(3);
			assertThat(jadx.getErrorsCount()).isEqualTo(0);
		}
	}

	@Test
	public void testDirectDexInput() throws IOException {
		try (JadxDecompiler jadx = new JadxDecompiler();
				InputStream in = new FileInputStream(getFileFromSampleDir("hello.dex"))) {
			jadx.addCustomCodeLoader(new DexInputPlugin().loadDexFromInputStream(in, "input"));
			jadx.load();
			for (JavaClass cls : jadx.getClasses()) {
				System.out.println(cls.getCode());
			}
			assertThat(jadx.getClasses()).hasSize(1);
			assertThat(jadx.getErrorsCount()).isEqualTo(0);
		}
	}

	@Test
	public void testResourcesLoad() {
		File sampleApk = getFileFromSampleDir("app-with-fake-dex.apk");

		JadxArgs args = new JadxArgs();
		args.getInputFiles().add(sampleApk);
		args.setOutDir(testDir);
		args.setSkipSources(true);
		try (JadxDecompiler jadx = new JadxDecompiler(args)) {
			jadx.load();
			List<ResourceFile> resources = jadx.getResources();
			assertThat(resources).hasSize(8);
			ResourceFile arsc = resources.stream()
					.filter(r -> r.getType() == ResourceType.ARSC)
					.findFirst().orElseThrow();
			ResContainer resContainer = arsc.loadContent();
			ResContainer xmlRes = resContainer.getSubFiles().stream()
					.filter(r -> r.getName().equals("res/values/colors.xml"))
					.findFirst().orElseThrow();
			assertThat(xmlRes.getText())
					.code()
					.containsOne("<color name=\"colorPrimary\">#008577</color>");
		}
	}

	private static final String TEST_SAMPLES_DIR = "test-samples/";

	public static File getFileFromSampleDir(String fileName) {
		URL resource = JadxDecompilerTest.class.getClassLoader().getResource(TEST_SAMPLES_DIR + fileName);
		assertThat(resource).isNotNull();
		String pathStr = resource.getFile();
		return new File(pathStr);
	}

	// TODO add more tests

	@Test
	public void testConvertPackageHierarchy() {
		JadxDecompiler jadx = new JadxDecompiler();
		RootNode root = new RootNode(jadx);
		PackageNode leafPkgNode = PackageNode.getOrBuild(root, "com.example.app");
		PackageNode rootPkgNode = leafPkgNode.getParentPkg().getParentPkg();

		JavaPackage rootPkg = jadx.convertPackageNode(rootPkgNode);

		assertThat(rootPkg.getFullName()).isEqualTo("com");
		assertThat(rootPkg.isRoot()).isTrue();
		assertThat(rootPkg.isLeaf()).isFalse();
		assertThat(rootPkg.getSubPackages())
				.extracting(JavaPackage::getFullName)
				.containsExactly("com.example");
		JavaPackage middlePkg = rootPkg.getSubPackages().get(0);
		assertThat(middlePkg.getFullName()).isEqualTo("com.example");
		assertThat(middlePkg.getSubPackages())
				.extracting(JavaPackage::getFullName)
				.containsExactly("com.example.app");
		JavaPackage leafPkg = middlePkg.getSubPackages().get(0);
		assertThat(leafPkg.getFullName()).isEqualTo("com.example.app");
		assertThat(leafPkg.isLeaf()).isTrue();
	}

	@Test
	public void testGetJavaNodeByRefReusesConvertedPackage() {
		JadxDecompiler jadx = new JadxDecompiler();
		RootNode root = new RootNode(jadx);
		PackageNode pkgNode = PackageNode.getOrBuild(root, "com.example");

		JavaNode javaNode = jadx.getJavaNodeByRef(pkgNode);

		assertThat(javaNode).isNotNull();
		assertThat(javaNode.getCodeNodeRef()).isSameAs(pkgNode);
		assertThat(jadx.getJavaNodeByRef(pkgNode)).isSameAs(javaNode);
		assertThat(jadx.convertPackageNode(pkgNode)).isSameAs(javaNode);
	}

	@Test
	public void testClassAndMemberApiMethods() {
		File sampleApk = getFileFromSampleDir("app-with-fake-dex.apk");
		JadxArgs args = new JadxArgs();
		args.getInputFiles().add(sampleApk);

		try (JadxDecompiler jadx = new JadxDecompiler(args)) {
			jadx.load();
			JavaClass mainActivity = jadx.searchJavaClassByOrigFullName("com.github.skylot.simple.MainActivity");
			assertThat(mainActivity).isNotNull();
			assertThat(mainActivity.getSuperClass()).isNotNull();
			assertThat(mainActivity.getSuperClass().getObject()).isEqualTo("android.app.Activity");
			assertThat(mainActivity.getInterfaces()).isEmpty();

			ICodeInfo fallbackCode = mainActivity.decompileWithMode(DecompilationMode.FALLBACK);
			assertThat(fallbackCode.getCodeStr()).isNotEmpty();

			JavaMethod onCreate = mainActivity.getMethods().stream()
					.filter(m -> m.getRawName().equals("onCreate"))
					.findFirst()
					.orElseThrow();
			assertThat(onCreate.getShortId()).startsWith("onCreate(");
			assertThat(mainActivity.searchMethodByShortId(onCreate.getShortId())).isEqualTo(onCreate);

			JavaClass rClass = jadx.searchJavaClassByOrigFullName("com.github.skylot.simple.R");
			assertThat(rClass).isNotNull();
			JavaClass rIdClass = rClass.getInnerClasses().stream()
					.filter(c -> c.getRawName().endsWith("$id") || c.getName().equals("id"))
					.findFirst()
					.orElse(null);
			if (rIdClass != null && !rIdClass.getFields().isEmpty()) {
				JavaField field = rIdClass.getFields().get(0);
				assertThat(field.getShortId()).isNotEmpty();
				assertThat(rIdClass.searchFieldByShortId(field.getShortId())).isEqualTo(field);
			}
		}
	}

	@Test
	public void testApplicationParams() {
		JadxArgs args = new JadxArgs();
		args.getInputFiles().add(getFileFromSampleDir("app-with-fake-dex.apk"));

		try (JadxDecompiler jadx = new JadxDecompiler(args)) {
			jadx.load();
			ApplicationParams appParams = jadx.getApplicationParams(EnumSet.allOf(AppAttribute.class));
			assertThat(appParams).isNotNull();
			assertThat(appParams.getApplicationLabel()).isEqualTo("Simple");
			assertThat(appParams.getVersionCode()).isEqualTo(1);
			assertThat(appParams.getVersionName()).isEqualTo("1.0");
			assertThat(appParams.getMinSdkVersion()).isEqualTo(15);
			assertThat(appParams.getTargetSdkVersion()).isEqualTo(29);
			assertThat(appParams.getCompileSdkVersion()).isEqualTo(29);
			assertThat(appParams.getMainActivity()).isEqualTo("com.github.skylot.simple.MainActivity");
			assertThat(appParams.getMainActivityJavaClass(jadx)).isNotNull();
			assertThat(appParams.getApplication()).isNull();

			ApplicationParams mainActivityOnly = jadx.getApplicationParams(EnumSet.of(AppAttribute.MAIN_ACTIVITY));
			assertThat(mainActivityOnly).isNotNull();
			assertThat(mainActivityOnly.getMainActivity()).isEqualTo("com.github.skylot.simple.MainActivity");
			assertThat(mainActivityOnly.getApplicationLabel()).isNull();
			assertThat(mainActivityOnly.getVersionCode()).isNull();
		}
	}

	@Test
	public void testApplicationParamsWithoutManifest() {
		JadxArgs args = new JadxArgs();
		args.getInputFiles().add(getFileFromSampleDir("hello.dex"));

		try (JadxDecompiler jadx = new JadxDecompiler(args)) {
			jadx.load();
			assertThat(jadx.getApplicationParams(EnumSet.allOf(AppAttribute.class))).isNull();
		}
	}
}
