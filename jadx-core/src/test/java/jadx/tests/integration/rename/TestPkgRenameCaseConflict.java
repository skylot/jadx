package jadx.tests.integration.rename;

import java.util.List;

import org.junit.jupiter.api.Test;

import jadx.api.data.impl.JadxCodeRename;
import jadx.api.data.impl.JadxNodeRef;
import jadx.core.dex.nodes.ClassNode;
import jadx.tests.api.SmaliTest;

import static jadx.tests.api.utils.assertj.JadxAssertions.assertThat;

public class TestPkgRenameCaseConflict extends SmaliTest {
	/*
	 * Package com.Foo already exists, so com.foo needs another name on case-insensitive FS.
	 */

	@Test
	public void testMovePkg() {
		addPkgRename("z.b", "com.foo");
		List<ClassNode> classes = load();
		assertThat(searchCls(classes, "z.b.Second")).code().containsOne("package com.p000foo;");
		checkAfterReload(classes, "z.b.Second", "com.p000foo");
		checkAfterReload(classes, "z.b.sub.Sub", "com.p000foo.sub");
		checkAfterReload(classes, "com.Foo.First", "com.Foo");
	}

	@Test
	public void testMoveSeveralPkgsToSameName() {
		addPkgRename("z.b", "com.foo");
		addPkgRename("z.c", "com.foo");
		List<ClassNode> classes = load();
		checkAfterReload(classes, "z.b.Second", "com.p000foo");
		checkAfterReload(classes, "z.c.Third", "com.p000foo");
	}

	@Test
	public void testNewNameConflict() {
		addPkgRename("z.b", "com.foo");
		addPkgRename("z.c", "com.FOO");
		List<ClassNode> classes = load();
		checkAfterReload(classes, "z.b.Second", "com.p000foo");
		checkAfterReload(classes, "z.c.Third", "com.p001FOO");
	}

	@Test
	public void testRenamePkg() {
		addPkgRename("com.bar", "foo");
		List<ClassNode> classes = load();
		checkAfterReload(classes, "com.bar.Fourth", "com.p000foo");
	}

	@Test
	public void testMoveToRootPkg() {
		addPkgRename("z.b", ".COM");
		List<ClassNode> classes = load();
		checkAfterReload(classes, "z.b.Second", "p000COM");
	}

	@Test
	public void testMoveClass() {
		addClsRename("z.c.Third", "com.foo.Third");
		List<ClassNode> classes = load();
		checkAfterReload(classes, "z.c.Third", "com.p000foo");
	}

	@Test
	public void testExistingPkgKeepsName() {
		// moved package is sorted before the existing one
		addPkgRename("a.b", "com.foo");
		List<ClassNode> classes = load();
		checkAfterReload(classes, "a.b.Fifth", "com.p000foo");
		checkAfterReload(classes, "com.Foo.First", "com.Foo");
	}

	@Test
	public void testMoveClassToNewPkg() {
		// new packages COM and COM.sub are sorted before the existing com
		addClsRename("z.c.Third", "COM.sub.Third");
		List<ClassNode> classes = load();
		checkAfterReload(classes, "z.c.Third", "p000COM.sub");
		checkAfterReload(classes, "com.Foo.First", "com.Foo");
	}

	@Test
	public void testMoveSeveralClassesToNewPkg() {
		addClsRename("z.c.Third", "com.foo.Third");
		addClsRename("a.b.Fifth", "com.foo.Fifth");
		List<ClassNode> classes = load();
		checkAfterReload(classes, "z.c.Third", "com.p000foo");
		checkAfterReload(classes, "a.b.Fifth", "com.p000foo");
	}

	@Test
	public void testMoveClassToNumberedPkg() {
		// x.Bar and x.bar are both original packages
		addClsRename("z.c.Third", "x.bar.Third");
		List<ClassNode> classes = load();
		checkAfterReload(classes, "z.c.Third", "x.p000bar");
		checkAfterReload(classes, "x.bar.Seventh", "x.p000bar");
	}

	@Test
	public void testThirdNameVariant() {
		// x.Bar and x.bar are both original packages
		addPkgRename("a.b", "x.BAR");
		List<ClassNode> classes = load();
		checkAfterReload(classes, "a.b.Fifth", "x.p001BAR");
		checkAfterReload(classes, "x.bar.Seventh", "x.p000bar");
	}

	@Test
	public void testLongName() {
		args.setDeobfuscationMaxLength(10);
		addPkgRename("com.bar", "veryLongName");
		addPkgRename("z.b", "com.VeryLongName");
		List<ClassNode> classes = load();
		checkAfterReload(classes, "com.bar.Fourth", "com.veryLongName");
		checkAfterReload(classes, "z.b.Second", "com.p000x" + Integer.toHexString("VeryLongName".hashCode()));
	}

	@Test
	public void testCaseSensitiveFS() {
		addPkgRename("z.b", "com.foo");
		args.setFsCaseSensitive(true);
		List<ClassNode> classes = loadFromSmaliFiles();
		checkAfterReload(classes, "z.b.Second", "com.foo");
	}

	private List<ClassNode> load() {
		args.setFsCaseSensitive(false);
		return loadFromSmaliFiles();
	}

	private void checkAfterReload(List<ClassNode> classes, String clsName, String expectedPkg) {
		ClassNode cls = searchCls(classes, clsName);
		assertThat(cls.getClassInfo().getAliasPkg()).isEqualTo(expectedPkg);
		jadxDecompiler.reloadCodeData();
		assertThat(cls.getClassInfo().getAliasPkg()).isEqualTo(expectedPkg);
	}

	private void addPkgRename(String pkg, String newName) {
		getCodeData().getRenames().add(new JadxCodeRename(JadxNodeRef.forPkg(pkg), newName));
	}
}
