package jadx.gui.plugins.review;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.WindowConstants;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jadx.core.utils.Utils;
import jadx.gui.ui.MainWindow;
import jadx.gui.utils.NLS;
import jadx.gui.utils.UiUtils;
import jadx.plugins.tools.JadxPluginsTools;
import jadx.plugins.tools.data.JadxPluginMetadata;
import jadx.plugins.tools.resolvers.IJadxPluginResolver;
import jadx.plugins.tools.resolvers.ResolversRegistry;

/**
 * Warn about plugin danger before install and allow plugin code review
 */
public class InstallWarningDialog extends JDialog {
	private static final long serialVersionUID = 2875307658541343924L;
	private static final Logger LOG = LoggerFactory.getLogger(InstallWarningDialog.class);

	private static final int VERSIONS_LIMIT = 10;

	private final MainWindow mainWindow;
	private final String locationId;
	private final @Nullable String name;
	private final boolean selectVersion;

	private JComboBox<VersionItem> versionsCombo;
	private JButton reviewBtn;
	private List<JadxPluginMetadata> versions = List.of();

	public InstallWarningDialog(MainWindow mainWindow, String locationId, @Nullable String name) {
		super(mainWindow, NLS.str("plugin_install.title"), ModalityType.APPLICATION_MODAL);
		this.mainWindow = mainWindow;
		this.locationId = locationId;
		this.name = name;
		IJadxPluginResolver resolver = ResolversRegistry.getResolver(locationId);
		this.selectVersion = resolver.isUpdateSupported() && !resolver.hasVersion(locationId);
		initUI();
		loadVersions();
	}

	private void initUI() {
		JLabel warningLbl = new JLabel("<html><body style='width: 400px'>" + NLS.str("plugin_install.warning") + "</body></html>");
		warningLbl.setIcon(UiUtils.openSvgIcon("ui/warning"));

		JPanel infoPanel = new JPanel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.anchor = GridBagConstraints.LINE_START;
		c.insets = new Insets(2, 0, 2, 10);
		c.gridy = 0;
		if (name != null) {
			addRow(infoPanel, c, NLS.str("plugin_install.name"), new JLabel(name));
		}
		addRow(infoPanel, c, NLS.str("plugin_install.location"), new JLabel(locationId));
		versionsCombo = new JComboBox<>();
		versionsCombo.addItem(new VersionItem(null));
		if (selectVersion) {
			addRow(infoPanel, c, NLS.str("plugin_install.version"), versionsCombo);
		}

		reviewBtn = new JButton(NLS.str("plugin_install.review"));
		reviewBtn.setEnabled(false);
		reviewBtn.addActionListener(e -> review());
		JButton installBtn = new JButton(NLS.str("preferences.plugins.install_btn"));
		installBtn.addActionListener(e -> install());
		JButton cancelBtn = new JButton(NLS.str("preferences.cancel"));
		cancelBtn.addActionListener(e -> dispose());

		JPanel buttons = new JPanel();
		buttons.setLayout(new BoxLayout(buttons, BoxLayout.LINE_AXIS));
		buttons.add(Box.createHorizontalGlue());
		buttons.add(reviewBtn);
		buttons.add(Box.createRigidArea(new Dimension(10, 0)));
		buttons.add(installBtn);
		buttons.add(Box.createRigidArea(new Dimension(10, 0)));
		buttons.add(cancelBtn);

		JPanel content = new JPanel(new BorderLayout(10, 10));
		content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		content.add(warningLbl, BorderLayout.PAGE_START);
		content.add(infoPanel, BorderLayout.CENTER);
		content.add(buttons, BorderLayout.PAGE_END);
		getContentPane().add(content);
		getRootPane().setDefaultButton(cancelBtn);

		pack();
		setLocationRelativeTo(null);
		setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		UiUtils.addEscapeShortCutToDispose(this);
	}

	private static void addRow(JPanel panel, GridBagConstraints c, String title, Component comp) {
		c.gridx = 0;
		panel.add(new JLabel(title), c);
		c.gridx = 1;
		panel.add(comp, c);
		c.gridy++;
	}

	/**
	 * Versions list doesn't require plugin download and load
	 */
	private void loadVersions() {
		UiUtils.bgRun(() -> {
			try {
				List<JadxPluginMetadata> list = JadxPluginsTools.getInstance().fetchVersions(locationId, 1, VERSIONS_LIMIT);
				UiUtils.uiRun(() -> applyVersions(list));
			} catch (Exception e) {
				LOG.warn("Failed to fetch plugin versions: {}", locationId, e);
			}
		});
	}

	private void applyVersions(List<JadxPluginMetadata> list) {
		versions = list;
		if (selectVersion) {
			for (JadxPluginMetadata version : list) {
				versionsCombo.addItem(new VersionItem(version));
			}
			pack();
		}
		reviewBtn.setEnabled(!list.isEmpty());
	}

	private @Nullable JadxPluginMetadata getSelectedVersion() {
		VersionItem item = (VersionItem) versionsCombo.getSelectedItem();
		return item != null ? item.getVersion() : null;
	}

	private void install() {
		JadxPluginMetadata version = getSelectedVersion();
		dispose();
		PluginInstaller installer = new PluginInstaller(mainWindow);
		if (version == null) {
			installer.install(locationId);
		} else {
			installer.install(version);
		}
	}

	private void review() {
		JadxPluginMetadata version = getSelectedVersion();
		if (version == null) {
			// latest
			version = versions.get(0);
		}
		String title = Utils.getOrElse(name, locationId);
		if (version.getVersion() != null) {
			title += ' ' + version.getVersion();
		}
		JadxPluginMetadata reviewVersion = version;
		String reviewTitle = title;
		dispose();
		UiUtils.uiRun(() -> new PluginInstaller(mainWindow).review(reviewVersion, reviewTitle));
	}

	private static final class VersionItem {
		private final @Nullable JadxPluginMetadata version;

		private VersionItem(@Nullable JadxPluginMetadata version) {
			this.version = version;
		}

		public @Nullable JadxPluginMetadata getVersion() {
			return version;
		}

		@Override
		public String toString() {
			if (version == null) {
				return NLS.str("plugin_install.version_latest");
			}
			return Utils.getOrElse(version.getVersion(), "?");
		}
	}
}
