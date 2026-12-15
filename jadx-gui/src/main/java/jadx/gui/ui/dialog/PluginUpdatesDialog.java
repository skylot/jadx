package jadx.gui.ui.dialog;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.table.AbstractTableModel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.gui.plugins.review.PluginInstaller;
import jadx.gui.ui.MainWindow;
import jadx.gui.utils.NLS;
import jadx.gui.utils.UiUtils;
import jadx.plugins.tools.JadxPluginsTools;
import jadx.plugins.tools.PluginInstallCanceledException;
import jadx.plugins.tools.data.JadxPluginUpdate;

public class PluginUpdatesDialog extends JDialog {
	private static final long serialVersionUID = -394127893412894121L;
	private static final Logger LOG = LoggerFactory.getLogger(PluginUpdatesDialog.class);

	private final MainWindow mainWindow;
	private final PluginUpdatesTableModel tableModel;
	private final Runnable onUpdatesApplied;

	public PluginUpdatesDialog(MainWindow mainWindow, List<JadxPluginUpdate> updates, Runnable onUpdatesApplied) {
		super(mainWindow, NLS.str("plugin_updates.title"), ModalityType.APPLICATION_MODAL);
		this.mainWindow = mainWindow;
		this.tableModel = new PluginUpdatesTableModel(updates);
		this.onUpdatesApplied = onUpdatesApplied;
		initUI();
	}

	private void initUI() {
		JPanel root = new JPanel(new BorderLayout(10, 10));
		root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

		JLabel warningLabel = new JLabel("<html>" + NLS.str("plugin_updates.warning") + "</html>");
		root.add(warningLabel, BorderLayout.NORTH);

		JTable table = new JTable(tableModel);
		table.setFillsViewportHeight(true);
		table.getColumnModel().getColumn(0).setMaxWidth(45);
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		JScrollPane scrollPane = new JScrollPane(table);
		scrollPane.setPreferredSize(new Dimension(620, 260));
		root.add(scrollPane, BorderLayout.CENTER);

		JButton reviewBtn = new JButton(NLS.str("plugin_updates.review"));
		reviewBtn.setEnabled(false);
		reviewBtn.addActionListener(e -> reviewUpdate(table.getSelectedRow()));
		table.getSelectionModel().addListSelectionListener(e -> reviewBtn.setEnabled(table.getSelectedRow() != -1));

		JButton updateBtn = new JButton(NLS.str("plugin_updates.update_selected"));
		updateBtn.addActionListener(e -> applySelectedUpdates(updateBtn));

		JButton closeBtn = new JButton(NLS.str("common_dialog.close"));
		closeBtn.addActionListener(e -> dispose());

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		buttons.add(reviewBtn);
		buttons.add(updateBtn);
		buttons.add(closeBtn);
		root.add(buttons, BorderLayout.SOUTH);

		setContentPane(root);
		setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		UiUtils.addEscapeShortCutToDispose(this);
		pack();
		setLocationRelativeTo(mainWindow);
	}

	private void reviewUpdate(int row) {
		if (row == -1) {
			return;
		}
		JadxPluginUpdate update = tableModel.getUpdate(row);
		String title = tableModel.getPluginTitle(update) + ' ' + update.getOldVersion() + " -> " + update.getNewVersion();
		dispose();
		UiUtils.uiRun(() -> new PluginInstaller(mainWindow).review(update.getNew(), title));
	}

	private void applySelectedUpdates(JButton updateBtn) {
		List<JadxPluginUpdate> selected = tableModel.getSelectedUpdates();
		if (selected.isEmpty()) {
			return;
		}
		updateBtn.setEnabled(false);
		dispose();
		mainWindow.getBackgroundExecutor().execute(NLS.str("preferences.plugins.task.updating"), () -> {
			JadxPluginsTools tools = JadxPluginsTools.getInstance();
			PluginInstaller installer = new PluginInstaller(mainWindow);
			List<String> updatedIds = new ArrayList<>();
			for (JadxPluginUpdate item : selected) {
				try {
					if (tools.update(item.getPluginId(), installer::confirmDependency).isPresent()) {
						updatedIds.add(item.getPluginId());
					}
				} catch (PluginInstallCanceledException e) {
					LOG.info("Plugin update canceled: {}", e.getMessage());
				} catch (Exception e) {
					LOG.warn("Failed to update plugin: {}", item.getPluginId(), e);
				}
			}
			if (!updatedIds.isEmpty()) {
				for (String id : updatedIds) {
					mainWindow.getGuiPluginsManager().scheduleGlobalUnload(id);
					mainWindow.getGuiPluginsManager().scheduleGlobalLoad(id);
				}
				SwingUtilities.invokeLater(() -> {
					if (onUpdatesApplied != null) {
						onUpdatesApplied.run();
					}
					mainWindow.reopen();
				});
			}
		});
	}

	private static final class PluginUpdatesTableModel extends AbstractTableModel {
		private static final long serialVersionUID = 5823947129384712L;

		private final List<JadxPluginUpdate> updates;
		private final boolean[] selected;

		private PluginUpdatesTableModel(List<JadxPluginUpdate> updates) {
			this.updates = new ArrayList<>(updates);
			this.selected = new boolean[updates.size()];
			for (int i = 0; i < selected.length; i++) {
				selected[i] = true;
			}
		}

		public JadxPluginUpdate getUpdate(int row) {
			return updates.get(row);
		}

		public String getPluginTitle(JadxPluginUpdate item) {
			String name = item.getOld().getName();
			return (name != null && !name.isBlank()) ? name + " (" + item.getPluginId() + ")" : item.getPluginId();
		}

		public List<JadxPluginUpdate> getSelectedUpdates() {
			List<JadxPluginUpdate> result = new ArrayList<>();
			for (int i = 0; i < updates.size(); i++) {
				if (selected[i]) {
					result.add(updates.get(i));
				}
			}
			return result;
		}

		@Override
		public int getRowCount() {
			return updates.size();
		}

		@Override
		public int getColumnCount() {
			return 4;
		}

		@Override
		public String getColumnName(int column) {
			switch (column) {
				case 0:
					return "";
				case 1:
					return NLS.str("plugin_updates.col_plugin");
				case 2:
					return NLS.str("plugin_updates.col_version");
				case 3:
					return NLS.str("plugin_updates.col_location");
				default:
					return "";
			}
		}

		@Override
		public Class<?> getColumnClass(int columnIndex) {
			return columnIndex == 0 ? Boolean.class : String.class;
		}

		@Override
		public boolean isCellEditable(int rowIndex, int columnIndex) {
			return columnIndex == 0;
		}

		@Override
		public Object getValueAt(int rowIndex, int columnIndex) {
			JadxPluginUpdate item = updates.get(rowIndex);
			switch (columnIndex) {
				case 0:
					return selected[rowIndex];
				case 1:
					return getPluginTitle(item);
				case 2:
					return item.getOldVersion() + " -> " + item.getNewVersion();
				case 3:
					return item.getOld().getLocationId();
				default:
					return "";
			}
		}

		@Override
		public void setValueAt(Object aValue, int rowIndex, int columnIndex) {
			if (columnIndex == 0 && aValue instanceof Boolean) {
				selected[rowIndex] = (Boolean) aValue;
				fireTableCellUpdated(rowIndex, columnIndex);
			}
		}
	}
}
