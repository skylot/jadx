package jadx.gui.utils.pkgs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.JavaPackage;
import jadx.core.dex.info.PackageInfo;
import jadx.core.utils.ListUtils;
import jadx.core.utils.Utils;
import jadx.gui.JadxWrapper;
import jadx.gui.treemodel.JClass;
import jadx.gui.treemodel.JPackage;
import jadx.gui.utils.JNodeCache;

public class PackageHelper {
	private static final Logger LOG = LoggerFactory.getLogger(PackageHelper.class);

	private static final Comparator<JClass> CLASS_COMPARATOR = Comparator.comparing(JClass::getName, String.CASE_INSENSITIVE_ORDER);
	private static final Comparator<JPackage> PKG_COMPARATOR = Comparator.comparing(JPackage::getName, String.CASE_INSENSITIVE_ORDER);

	private final JadxWrapper wrapper;
	private final JNodeCache nodeCache;
	private List<String> excludedPackages;

	private final Map<PackageInfo, JPackage> pkgInfoMap = new HashMap<>();

	public PackageHelper(JadxWrapper wrapper, JNodeCache jNodeCache) {
		this.wrapper = wrapper;
		this.nodeCache = jNodeCache;
	}

	public List<JPackage> getRoots(boolean flatPackages) {
		excludedPackages = wrapper.getExcludedPackages();
		pkgInfoMap.clear();
		if (flatPackages) {
			return prepareFlatPackages();
		}
		long start = System.currentTimeMillis();
		List<JPackage> roots = prepareHierarchyPackages();
		if (LOG.isDebugEnabled()) {
			LOG.debug("Prepare hierarchy packages in {} ms", System.currentTimeMillis() - start);
		}
		return roots;
	}

	public List<JRenamePackage> getRenameNodes(JPackage pkg) {
		List<JRenamePackage> list = new ArrayList<>();
		PackageInfo pkgInfo = pkg.getPkg().getPkgNode().getAliasPkgInfo();
		Set<String> added = new HashSet<>();
		do {
			JPackage jPkg = pkgInfoMap.get(pkgInfo);
			if (jPkg != null && !jPkg.isSynthetic()) {
				JavaPackage javaPkg = jPkg.getPkg();
				if (!javaPkg.isDefault()) {
					JRenamePackage renamePkg = new JRenamePackage(javaPkg,
							javaPkg.getRawFullName(), javaPkg.getFullName(), javaPkg.getName());
					if (added.add(javaPkg.getFullName())) {
						list.add(renamePkg);
					}
				}
			}
			pkgInfo = pkgInfo.getParentPkg();
		} while (pkgInfo != null);
		return list;
	}

	private List<JPackage> prepareFlatPackages() {
		List<JPackage> list = new ArrayList<>();
		for (JavaPackage javaPkg : wrapper.getPackages()) {
			if (javaPkg.isLeaf() || !javaPkg.getClasses().isEmpty()) {
				JPackage pkg = buildJPackage(javaPkg, javaPkg.getFullName(), false);
				if (addToSameNamePkg(pkg)) {
					continue;
				}
				pkg.setName(javaPkg.getFullName());
				list.add(pkg);
				pkgInfoMap.put(javaPkg.getPkgNode().getAliasPkgInfo(), pkg);
			}
		}
		list.sort(PKG_COMPARATOR);
		return list;
	}

	private List<JPackage> prepareHierarchyPackages() {
		JPackage root = JPackage.makeTmpRoot();
		List<JavaPackage> packages = wrapper.getPackages();
		List<JPackage> packagesToLink = new ArrayList<>();
		// create nodes for exists packages
		for (JavaPackage javaPkg : packages) {
			PackageInfo aliasPkgInfo = javaPkg.getPkgNode().getAliasPkgInfo();
			JPackage jPkg = buildJPackage(javaPkg, aliasPkgInfo.getFullName(), false);
			if (addToSameNamePkg(jPkg)) {
				jPkg = pkgInfoMap.get(aliasPkgInfo);
			} else {
				jPkg.setName(aliasPkgInfo.getName());
				pkgInfoMap.put(aliasPkgInfo, jPkg);
				if (aliasPkgInfo.isRoot()) {
					root.getSubPackages().add(jPkg);
				}
			}
			if (javaPkg.isLeaf() || !javaPkg.getClasses().isEmpty()) {
				packagesToLink.add(jPkg);
			}
		}
		// link subpackages, create missing packages created by renames
		for (JPackage jPkg : packagesToLink) {
			buildLeafPath(jPkg, root, pkgInfoMap);
		}
		List<JPackage> toMerge = new ArrayList<>();
		traverseMiddlePackages(root, toMerge);
		Utils.treeDfsVisit(root, JPackage::getSubPackages, v -> v.getSubPackages().sort(PKG_COMPARATOR));
		return root.getSubPackages();
	}

	private void buildLeafPath(JPackage jPkg, JPackage root, Map<PackageInfo, JPackage> pkgMap) {
		JPackage currentJPkg = jPkg;
		PackageInfo current = jPkg.getPkg().getPkgNode().getAliasPkgInfo();
		while (true) {
			current = current.getParentPkg();
			if (current == null) {
				break;
			}
			JPackage parentJPkg = pkgMap.get(current);
			if (parentJPkg == null) {
				parentJPkg = buildJPackage(currentJPkg.getPkg(), current.getFullName(), true);
				parentJPkg.setName(current.getName());
				pkgMap.put(current, parentJPkg);
				if (current.isRoot()) {
					root.getSubPackages().add(parentJPkg);
				}
			}
			List<JPackage> subPackages = parentJPkg.getSubPackages();
			String pkgName = currentJPkg.getName();
			if (ListUtils.noneMatch(subPackages, p -> p.getName().equals(pkgName))) {
				subPackages.add(currentJPkg);
			}
			currentJPkg = parentJPkg;
		}
	}

	private static void traverseMiddlePackages(JPackage pkg, List<JPackage> toMerge) {
		List<JPackage> subPackages = pkg.getSubPackages();
		int count = subPackages.size();
		for (int i = 0; i < count; i++) {
			JPackage subPackage = subPackages.get(i);
			JPackage replacePkg = mergeMiddlePackages(subPackage, toMerge);
			if (replacePkg != subPackage) {
				subPackages.set(i, replacePkg);
			}
			traverseMiddlePackages(replacePkg, toMerge);
		}
	}

	private static JPackage mergeMiddlePackages(JPackage jPkg, List<JPackage> merged) {
		List<JPackage> subPackages = jPkg.getSubPackages();
		if (subPackages.size() == 1 && jPkg.getClasses().isEmpty()) {
			merged.add(jPkg);
			JPackage endPkg = mergeMiddlePackages(subPackages.get(0), merged);
			merged.clear();
			return endPkg;
		}
		if (!merged.isEmpty()) {
			merged.add(jPkg);
			jPkg.setName(Utils.listToString(merged, ".", JPackage::getName));
		}
		return jPkg;
	}

	// several packages can have the same alias (like after moving a class into a renamed package)
	private boolean addToSameNamePkg(JPackage jPkg) {
		JPackage samePkg = pkgInfoMap.get(jPkg.getPkg().getPkgNode().getAliasPkgInfo());
		if (samePkg == null) {
			return false;
		}
		samePkg.getClasses().addAll(jPkg.getClasses());
		samePkg.getClasses().sort(CLASS_COMPARATOR);
		return true;
	}

	private JPackage buildJPackage(JavaPackage javaPkg, String fullName, boolean synthetic) {
		boolean pkgEnabled = isPkgEnabled(fullName, excludedPackages);
		List<JClass> classes;
		if (synthetic) {
			classes = Collections.emptyList();
		} else {
			classes = new ArrayList<>(Utils.collectionMap(javaPkg.getClassesNoDup(), nodeCache::makeFrom));
			classes.sort(CLASS_COMPARATOR);
		}
		return nodeCache.newJPackage(javaPkg, fullName, synthetic, pkgEnabled, classes);
	}

	private static boolean isPkgEnabled(String fullPkgName, List<String> excludedPackages) {
		return excludedPackages.isEmpty() || excludedPackages.stream().noneMatch(p -> isPkgMatch(fullPkgName, p));
	}

	private static boolean isPkgMatch(String fullPkgName, String filterPkg) {
		if (fullPkgName.equals(filterPkg)) {
			return true;
		}
		// optimized check, same as `fullPkgName.startsWith(filterPkg + '.')`
		int filterPkgLen = filterPkg.length();
		return fullPkgName.length() > filterPkgLen
				&& fullPkgName.charAt(filterPkgLen) == '.'
				&& fullPkgName.startsWith(filterPkg);
	}
}
