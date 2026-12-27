package jadx.api.gui;

import java.util.List;

import jadx.api.JavaClass;

/**
 * Read-only access to jadx-gui settings.
 */
public interface IJadxSettings {

	/**
	 * Returns an immutable snapshot of the "Excluded packages" entries in the order entered.
	 * An empty list means that all classes are included.
	 */
	List<String> getExcludedPackagesList();

	/**
	 * Applies the same package filter as search and Decompile All.
	 * An entry excludes a class if {@link JavaClass#getFullName()} equals the entry or starts with
	 * the entry followed by a dot. The full name reflects class and package renames.
	 */
	boolean isClassIncluded(JavaClass cls);
}
