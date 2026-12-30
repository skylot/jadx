package jadx.gui.treemodel;

import java.util.List;
import java.util.Set;

import javax.swing.Icon;

import jadx.api.JavaNode;
import jadx.api.data.ICodeRename;
import jadx.gui.ui.MainWindow;

public interface JRenameNode {

	JavaNode getJavaNode();

	String getTitle();

	String getName();

	Icon getIcon();

	boolean canRename();

	default JRenameNode replace() {
		return this;
	}

	ICodeRename buildCodeRename(String newName, Set<ICodeRename> renames);

	default void applyRename(String newName, boolean reset, Set<ICodeRename> renames) {
		ICodeRename rename = buildCodeRename(newName, renames);
		renames.remove(rename);
		if (reset || newName.isEmpty()) {
			removeAlias();
		} else {
			renames.add(rename);
		}
	}

	boolean isValidName(String newName);

	void removeAlias();

	void addUpdateNodes(List<JavaNode> toUpdate);

	void reload(MainWindow mainWindow);
}
