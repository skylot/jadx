package jadx.gui.plugins.context;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.swing.KeyStroke;

import org.jetbrains.annotations.Nullable;

import jadx.api.metadata.ICodeNodeRef;
import jadx.gui.treemodel.JNode;
import jadx.gui.ui.action.JNodeAction;
import jadx.gui.ui.codearea.CodeArea;
import jadx.gui.ui.codearea.JNodePopupBuilder;

public class CodePopupAction {
	private final String name;
	private final Function<ICodeNodeRef, Boolean> enabledCheck;
	private final String keyBinding;
	private final Consumer<ICodeNodeRef> action;

	/**
	 * Actions added to open code areas, changed only in UI thread
	 */
	private final Set<NodeAction> addedActions = Collections.newSetFromMap(new WeakHashMap<>());

	public CodePopupAction(String name, Function<ICodeNodeRef, Boolean> enabled, String keyBinding, Consumer<ICodeNodeRef> action) {
		this.name = name;
		this.enabledCheck = enabled;
		this.keyBinding = keyBinding;
		this.action = action;
	}

	public void addTo(CodeArea codeArea, JNodePopupBuilder popup) {
		NodeAction nodeAction = new NodeAction(this, codeArea, popup);
		popup.add(nodeAction);
		addedActions.add(nodeAction);
	}

	/**
	 * Remove this action from already open code areas
	 */
	void removeFromPopups() {
		addedActions.forEach(NodeAction::remove);
		addedActions.clear();
	}

	private static class NodeAction extends JNodeAction {
		private final CodePopupAction data;
		private final JNodePopupBuilder popup;

		public NodeAction(CodePopupAction data, CodeArea codeArea, JNodePopupBuilder popup) {
			super(data.name, codeArea);
			setName(data.name);
			setShortcutComponent(codeArea);
			if (data.keyBinding != null) {
				KeyStroke key = KeyStroke.getKeyStroke(data.keyBinding);
				if (key == null) {
					throw new IllegalArgumentException("Failed to parse key stroke: " + data.keyBinding);
				}
				setKeyBinding(key);
			}
			this.data = data;
			this.popup = popup;
		}

		private void remove() {
			setKeyBinding(null);
			popup.remove(this);
		}

		@Override
		public boolean isActionEnabled(@Nullable JNode node) {
			if (node == null) {
				return false;
			}
			ICodeNodeRef codeNode = node.getCodeNodeRef();
			if (codeNode == null) {
				return false;
			}
			return data.enabledCheck.apply(codeNode);
		}

		@Override
		public void runAction(JNode node) {
			Runnable r = () -> data.action.accept(node.getCodeNodeRef());
			getCodeArea().getMainWindow().getBackgroundExecutor().execute(data.name, r);
		}
	}
}
