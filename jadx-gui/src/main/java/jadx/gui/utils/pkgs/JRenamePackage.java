package jadx.gui.utils.pkgs;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.Icon;

import org.apache.commons.lang3.StringUtils;

import jadx.api.JavaNode;
import jadx.api.JavaPackage;
import jadx.api.data.ICodeRename;
import jadx.api.data.impl.JadxCodeRename;
import jadx.api.data.impl.JadxNodeRef;
import jadx.core.deobf.NameMapper;
import jadx.gui.treemodel.JRenameNode;
import jadx.gui.ui.MainWindow;
import jadx.gui.utils.Icons;

import static jadx.core.deobf.NameMapper.VALID_JAVA_IDENTIFIER;

public class JRenamePackage implements JRenameNode {

	private final JavaPackage refPkg;
	private final String rawFullName;
	private final String fullName;
	private final String name;
	private final List<JavaPackage> affectedPkgs;

	public JRenamePackage(JavaPackage refPkg, String rawFullName, String fullName, String name) {
		this(refPkg, rawFullName, fullName, name, Collections.emptyList());
	}

	public JRenamePackage(JavaPackage refPkg, String rawFullName, String fullName, String name,
			List<JavaPackage> affectedPkgs) {
		this.refPkg = refPkg;
		this.rawFullName = rawFullName;
		this.fullName = fullName;
		this.name = name;
		this.affectedPkgs = affectedPkgs;
	}

	@Override
	public JavaNode getJavaNode() {
		return refPkg;
	}

	@Override
	public String getTitle() {
		return fullName;
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public Icon getIcon() {
		return Icons.PACKAGE;
	}

	@Override
	public boolean canRename() {
		return true;
	}

	@Override
	public ICodeRename buildCodeRename(String newName, Set<ICodeRename> renames) {
		return new JadxCodeRename(JadxNodeRef.forPkg(rawFullName), newName);
	}

	@Override
	public void applyRename(String newName, boolean reset, Set<ICodeRename> renames) {
		if (affectedPkgs.isEmpty()) {
			JRenameNode.super.applyRename(newName, reset, renames);
			return;
		}
		if (reset || newName.isEmpty()) {
			for (JavaPackage pkg : affectedPkgs) {
				renames.remove(new JadxCodeRename(JadxNodeRef.forPkg(pkg.getRawFullName()), ""));
				pkg.removeAlias();
			}
			return;
		}
		String targetFullName = resolveSyntheticTargetName(fullName, newName);
		for (JavaPackage pkg : affectedPkgs) {
			String updatedFullName = replacePackagePrefix(pkg.getFullName(), fullName, targetFullName);
			ICodeRename rename = new JadxCodeRename(JadxNodeRef.forPkg(pkg.getRawFullName()), updatedFullName);
			renames.remove(rename);
			if (updatedFullName.equals(pkg.getRawFullName())) {
				pkg.removeAlias();
			} else {
				renames.add(rename);
			}
		}
	}

	static String resolveSyntheticTargetName(String currentFullName, String newName) {
		String normalized = newName.replace('/', '.');
		if (normalized.startsWith(".")) {
			return normalized.substring(1);
		}
		if (normalized.indexOf('.') >= 0) {
			return normalized;
		}
		int lastDot = currentFullName.lastIndexOf('.');
		if (lastDot < 0) {
			return normalized;
		}
		return currentFullName.substring(0, lastDot + 1) + normalized;
	}

	static String replacePackagePrefix(String pkgFullName, String oldPrefix, String newPrefix) {
		if (pkgFullName.equals(oldPrefix)) {
			return newPrefix;
		}
		if (pkgFullName.length() > oldPrefix.length()
				&& pkgFullName.charAt(oldPrefix.length()) == '.'
				&& pkgFullName.startsWith(oldPrefix)) {
			return newPrefix + pkgFullName.substring(oldPrefix.length());
		}
		return pkgFullName;
	}

	@Override
	public boolean isValidName(String newName) {
		return isValidPackageName(newName);
	}

	private static final Pattern PACKAGE_RENAME_PATTERN = Pattern.compile(
			"(\\.)?PKG(\\.PKG)*".replace("PKG", VALID_JAVA_IDENTIFIER.pattern()));

	static boolean isValidPackageName(String newName) {
		if (newName == null || newName.isEmpty() || NameMapper.isReserved(newName)) {
			return false;
		}
		Matcher matcher = PACKAGE_RENAME_PATTERN.matcher(newName);
		if (!matcher.matches()) {
			return false;
		}
		for (String part : StringUtils.split(newName, '.')) {
			if (NameMapper.isReserved(part)) {
				return false;
			}
		}
		return true;
	}

	@Override
	public void removeAlias() {
		if (affectedPkgs.isEmpty()) {
			refPkg.removeAlias();
			return;
		}
		for (JavaPackage pkg : affectedPkgs) {
			pkg.removeAlias();
		}
	}

	@Override
	public void addUpdateNodes(List<JavaNode> toUpdate) {
		if (affectedPkgs.isEmpty()) {
			refPkg.addUseIn(toUpdate);
			return;
		}
		for (JavaPackage pkg : affectedPkgs) {
			pkg.addUseIn(toUpdate);
		}
	}

	@Override
	public void reload(MainWindow mainWindow) {
		mainWindow.rebuildPackagesTree();
		mainWindow.reloadTreePreservingState();
	}

	@Override
	public String toString() {
		return refPkg.toString();
	}
}
