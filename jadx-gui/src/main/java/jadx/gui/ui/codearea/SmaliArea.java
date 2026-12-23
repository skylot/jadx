package jadx.gui.ui.codearea;

import java.awt.Color;
import java.awt.Font;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeListener;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.swing.AbstractAction;
import javax.swing.Icon;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.EditorKit;
import javax.swing.text.JTextComponent;

import org.fife.ui.rsyntaxtextarea.FoldingAwareIconRowHeader;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextAreaEditorKit;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextAreaUI;
import org.fife.ui.rsyntaxtextarea.RSyntaxUtilities;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.fife.ui.rtextarea.Gutter;
import org.fife.ui.rtextarea.GutterIconInfo;
import org.fife.ui.rtextarea.IconRowHeader;
import org.fife.ui.rtextarea.RTextArea;
import org.fife.ui.rtextarea.RTextAreaUI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.api.ICodeInfo;
import jadx.api.JadxDecompiler;
import jadx.api.JavaNode;
import jadx.api.impl.SimpleCodeInfo;
import jadx.api.metadata.ICodeAnnotation;
import jadx.commons.app.JadxSystemInfo;
import jadx.gui.device.debugger.BreakpointManager;
import jadx.gui.device.debugger.DbgUtils;
import jadx.gui.jobs.IBackgroundTask;
import jadx.gui.jobs.LoadTask;
import jadx.gui.treemodel.JClass;
import jadx.gui.treemodel.JNode;
import jadx.gui.treemodel.TextNode;
import jadx.gui.ui.MainWindow;
import jadx.gui.ui.codearea.sync.CodeAreaSyncee;
import jadx.gui.ui.codearea.sync.CodeAreaSyncer;
import jadx.gui.ui.codearea.sync.CodeAreaSyncerAbstractFactory;
import jadx.gui.ui.codearea.sync.SmaliSyncer;
import jadx.gui.ui.panel.ContentPanel;
import jadx.gui.utils.UiUtils;

public final class SmaliArea extends AbstractCodeArea implements CodeAreaSyncerAbstractFactory, CodeAreaSyncee {
	private static final Logger LOG = LoggerFactory.getLogger(SmaliArea.class);

	private static final long serialVersionUID = 1334485631870306494L;

	private static final Icon ICON_BREAKPOINT = UiUtils.openSvgIcon("debugger/db_set_breakpoint");
	private static final Icon ICON_BREAKPOINT_DISABLED = UiUtils.openSvgIcon("debugger/db_disabled_breakpoint");
	private static final Color BREAKPOINT_LINE_COLOR = Color.decode("#ad103c");
	private static final Color DEBUG_LINE_COLOR = Color.decode("#9c1138");

	private final JNode textNode;
	private final SmaliModel model;
	private ICodeInfo codeInfo = ICodeInfo.EMPTY;

	SmaliArea(ContentPanel contentPanel, JClass node, boolean showBytecode) {
		super(contentPanel, node);
		setCodeFoldingEnabled(true);
		this.textNode = new TextNode(node.getName());
		this.model = showBytecode ? new DebugModel() : new NormalModel();
		addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (isDisposed() || !SwingUtilities.isLeftMouseButton(e)) {
					return;
				}
				if (isJumpModifierDown(e) || jumpOnDoubleClick(e)) {
					navToDecl(e.getPoint());
				}
			}
		});
		setUnLoaded();
		load();
	}

	private static boolean isJumpModifierDown(MouseEvent e) {
		return e.isControlDown() || (JadxSystemInfo.IS_MAC && e.isMetaDown());
	}

	private boolean jumpOnDoubleClick(MouseEvent e) {
		return e.getClickCount() == 2 && getMainWindow().getSettings().isJumpOnDoubleClick();
	}

	private MainWindow getMainWindow() {
		return contentPanel.getMainWindow();
	}

	private void navToDecl(Point point) {
		if (isDisposed()) {
			return;
		}
		int offs = viewToModel2D(point);
		if (offs < 0) {
			return;
		}
		try {
			JadxDecompiler decompiler = getMainWindow().getWrapper().getCurrentDecompiler().orElse(null);
			if (decompiler == null) {
				return;
			}
			JavaNode target = resolveNodeFromMetadata(decompiler, codeInfo, offs);
			if (target == null && !codeInfo.hasMetadata()) {
				int lineIdx = getLineOfOffset(offs);
				int lineStart = getLineStartOffset(lineIdx);
				int lineEnd = getLineEndOffset(lineIdx);
				String lineText = getText(lineStart, lineEnd - lineStart);
				int column = offs - lineStart;
				target = SmaliReferenceResolver.resolve(decompiler, lineText, column);
			}
			if (target == null) {
				return;
			}
			JNode targetNode = getMainWindow().getCacheObject().getNodeCache().makeFrom(target);
			if (targetNode != null) {
				JClass currentCls = getJClass();
				if (contentPanel instanceof ClassCodeContentPanel
						&& currentCls != null
						&& Objects.equals(targetNode.getRootClass(), currentCls.getRootClass())) {
					ClassCodeContentPanel codePanel = (ClassCodeContentPanel) contentPanel;
					if (codePanel.getCurrentCodeArea() == this) {
						codePanel.switchPanel();
					}
				}
				contentPanel.getTabsController().codeJump(targetNode);
			}
		} catch (BadLocationException e) {
			LOG.debug("Failed to resolve smali reference at offset: {}", offs, e);
		}
	}

	static JavaNode resolveNodeFromMetadata(JadxDecompiler decompiler, ICodeInfo codeInfo, int offset) {
		if (!codeInfo.hasMetadata() || offset < 0) {
			return null;
		}
		String codeStr = codeInfo.getCodeStr();
		if (offset >= codeStr.length()) {
			return null;
		}
		Map.Entry<Integer, ICodeAnnotation> entry = codeInfo.getCodeMetadata().searchUp(offset, Map::entry);
		if (entry == null) {
			return null;
		}
		int pos = entry.getKey();
		ICodeAnnotation ann = entry.getValue();
		switch (ann.getAnnType()) {
			case CLASS: {
				int end = codeStr.indexOf(';', pos);
				if (end == -1 || offset > end) {
					return null;
				}
				break;
			}
			case METHOD: {
				int end = codeStr.indexOf('(', pos);
				if (end == -1 || offset >= end) {
					return null;
				}
				break;
			}
			case FIELD: {
				int end = codeStr.indexOf(':', pos);
				if (end == -1 || offset >= end) {
					return null;
				}
				break;
			}
			default:
				return null;
		}
		return decompiler.getJavaNodeByCodeAnnotation(codeInfo, ann);
	}

	@Override
	public IBackgroundTask getLoadTask() {
		return new LoadTask<>(
				model::loadCode,
				loadedCode -> {
					this.codeInfo = loadedCode;
					model.loadUI(loadedCode.getCodeStr());
					setCaretPosition(0);
					setLoaded();
				});
	}

	@Override
	public ICodeInfo getCodeInfo() {
		return codeInfo;
	}

	@Override
	public void refresh() {
		load();
	}

	@Override
	public JNode getNode() {
		// this area contains only smali without other node attributes
		return textNode;
	}

	public boolean isShowingDalvikBytecode() {
		return model instanceof DebugModel;
	}

	public JClass getJClass() {
		return (JClass) node;
	}

	public void scrollToDebugPos(int pos) {
		model.togglePosHighlight(pos);
	}

	@Override
	public void loadSettings() {
		MainWindow mainWindow = contentPanel.getMainWindow();
		loadCommonSettings(mainWindow, this, mainWindow.getSettings().getSmaliFont());
	}

	private abstract class SmaliModel {
		abstract ICodeInfo loadCode();

		abstract void loadUI(String code);

		abstract void unload();

		void setBreakpoint(int off) {
		}

		void togglePosHighlight(int pos) {
		}
	}

	private class NormalModel extends SmaliModel {
		private NormalModel() {
			setSyntaxEditingStyle(SYNTAX_STYLE_SMALI);
		}

		@Override
		public ICodeInfo loadCode() {
			return getJClass().getSmaliCodeInfo();
		}

		@Override
		public void loadUI(String code) {
			setText(code);
		}

		@Override
		public void unload() {
		}
	}

	private class DebugModel extends SmaliModel {
		private KeyStroke bpShortcut;
		private Gutter gutter;
		private Object runningHighlightTag = null; // running line
		private final SmaliV2Style smaliV2Style = new SmaliV2Style();
		private final Map<Integer, BreakpointLine> bpMap = new HashMap<>();
		private final PropertyChangeListener schemeListener = evt -> {
			if (smaliV2Style.refreshTheme()) {
				setSyntaxScheme(smaliV2Style);
			}
		};

		private DebugModel() {
			loadV2Style();
			setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_ASSEMBLER_6502);
			addPropertyChangeListener(SYNTAX_SCHEME_PROPERTY, schemeListener);
			regBreakpointEvents();
		}

		@Override
		ICodeInfo loadCode() {
			return new SimpleCodeInfo(DbgUtils.getSmaliCode(((JClass) node).getCls().getClassNode()));
		}

		@Override
		void loadUI(String code) {
			if (gutter == null) {
				gutter = RSyntaxUtilities.getGutter(SmaliArea.this);
				gutter.setBookmarkingEnabled(true);
				gutter.setIconRowHeaderInheritsGutterBackground(true);
				Font baseFont = getFont();
				gutter.setLineNumberFont(baseFont.deriveFont(baseFont.getSize2D() - 1.0f));
			}
			setText(code);
			loadV2Style();
			loadBreakpoints();
		}

		@Override
		public void unload() {
			removePropertyChangeListener(schemeListener);
			removeLineHighlight(runningHighlightTag);
			UiUtils.removeKeyBinding(SmaliArea.this, bpShortcut, "set a break point");
			BreakpointManager.removeListener((JClass) node);
			bpMap.forEach((k, v) -> v.remove());
		}

		private void loadV2Style() {
			setSyntaxScheme(smaliV2Style);
		}

		private void regBreakpointEvents() {
			bpShortcut = KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0);
			UiUtils.addKeyBinding(SmaliArea.this, bpShortcut, "set break point", new AbstractAction() {
				private static final long serialVersionUID = -1111111202103170738L;

				@Override
				public void actionPerformed(ActionEvent e) {
					setBreakpoint(getCaretPosition());
				}
			});
			BreakpointManager.addListener((JClass) node, this::setBreakpointDisabled);
		}

		private void loadBreakpoints() {
			List<Integer> posList = BreakpointManager.getPositions((JClass) node);
			for (Integer integer : posList) {
				setBreakpoint(integer);
			}
		}

		@Override
		public void setBreakpoint(int pos) {
			int line;
			try {
				line = getLineOfOffset(pos);
			} catch (BadLocationException e) {
				LOG.error("Failed to get line by offset: {}", pos, e);
				return;
			}
			BreakpointLine bpLine = bpMap.remove(line);
			if (bpLine == null) {
				bpLine = new BreakpointLine(line);
				bpLine.setDisabled(false);
				bpMap.put(line, bpLine);
				if (!BreakpointManager.set((JClass) node, line)) {
					bpLine.setDisabled(true);
				}
			} else {
				BreakpointManager.remove((JClass) node, line);
				bpLine.remove();
			}
		}

		@Override
		public void togglePosHighlight(int pos) {
			if (runningHighlightTag != null) {
				removeLineHighlight(runningHighlightTag);
			}
			try {
				int line = getLineOfOffset(pos);
				runningHighlightTag = addLineHighlight(line, DEBUG_LINE_COLOR);
			} catch (BadLocationException e) {
				LOG.error("Failed to get line by offset: {}", pos, e);
			}
		}

		private void setBreakpointDisabled(int pos) {
			try {
				int line = getLineOfOffset(pos);
				bpMap.computeIfAbsent(line, k -> new BreakpointLine(line)).setDisabled(true);
			} catch (BadLocationException e) {
				LOG.error("Failed to get line by offset: {}", pos, e);
			}
		}

		private class SmaliV2Style extends SyntaxScheme {
			public SmaliV2Style() {
				super(true);
				updateTheme();
			}

			public boolean refreshTheme() {
				boolean refresh = getSyntaxScheme() != this;
				if (refresh) {
					updateTheme();
				}
				return refresh;
			}

			private void updateTheme() {
				Style[] mainStyles = getSyntaxScheme().getStyles();
				Style[] styles = new Style[mainStyles.length];
				for (int i = 0; i < mainStyles.length; i++) {
					Style mainStyle = mainStyles[i];
					if (mainStyle == null) {
						styles[i] = new Style();
					} else {
						// Leave style font null so RSyntaxTextArea falls back to the area font (smaliFont).
						styles[i] = new Style(mainStyle.foreground, mainStyle.background, null);
					}
				}
				setStyles(styles);
			}

			@Override
			public void restoreDefaults(Font baseFont) {
				restoreDefaults(baseFont, true);
			}

			@Override
			public void restoreDefaults(Font baseFont, boolean fontStyles) {
				// Note: it's a hook for continuing using the editor theme, better don't remove it.
			}
		}

		private class BreakpointLine {
			Object highlightTag;
			GutterIconInfo iconInfo;
			boolean disabled;
			final int line;

			BreakpointLine(int line) {
				this.line = line;
				this.disabled = true;
			}

			void remove() {
				safeRemoveTrackingIcon(iconInfo);
				if (!this.disabled) {
					removeLineHighlight(highlightTag);
				}
			}

			void setDisabled(boolean disabled) {
				if (disabled) {
					if (!this.disabled) {
						safeRemoveTrackingIcon(iconInfo);
						removeLineHighlight(highlightTag);
						try {
							iconInfo = gutter.addLineTrackingIcon(line, ICON_BREAKPOINT_DISABLED);
						} catch (BadLocationException e) {
							LOG.error("Failed to add line tracking icon", e);
						}
					}
				} else {
					if (this.disabled) {
						safeRemoveTrackingIcon(this.iconInfo);
						try {
							iconInfo = gutter.addLineTrackingIcon(line, ICON_BREAKPOINT);
							highlightTag = addLineHighlight(line, BREAKPOINT_LINE_COLOR);
						} catch (BadLocationException e) {
							LOG.error("Failed to remove line tracking icon", e);
						}
					}
				}
				this.disabled = disabled;
			}
		}

		private void safeRemoveTrackingIcon(GutterIconInfo iconInfo) {
			if (gutter != null && iconInfo != null) {
				gutter.removeTrackingIcon(iconInfo);
			}
		}

	}

	@Override
	protected RTextAreaUI createRTextAreaUI() {
		// IconRowHeader won't fire an event when people click on it for adding/removing icons,
		// so our poor breakpoints won't be set if we don't hijack IconRowHeader.
		return new RSyntaxTextAreaUI(this) {
			@Override
			public EditorKit getEditorKit(JTextComponent tc) {
				return new RSyntaxTextAreaEditorKit() {
					private static final long serialVersionUID = -1111111202103170740L;

					@Override
					public IconRowHeader createIconRowHeader(RTextArea textArea) {
						return new FoldingAwareIconRowHeader((RSyntaxTextArea) textArea) {
							private static final long serialVersionUID = -1111111202103170739L;

							@Override
							public void mousePressed(MouseEvent e) {
								int offs = textArea.viewToModel2D(e.getPoint());
								if (offs > -1) {
									model.setBreakpoint(offs);
								}
							}
						};
					}
				};
			}
		};
	}

	@Override
	public CodeAreaSyncer createCodeAreaSyncer() {
		return new SmaliSyncer(this);
	}

	@Override
	public boolean sync(CodeAreaSyncer codeAreaSyncer) {
		return codeAreaSyncer.syncTo(this);
	}
}
