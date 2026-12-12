package jadx.gui.ui.dialog;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.nio.file.Path;
import java.nio.file.Paths;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import kotlin.Unit;

import jadx.commons.app.JadxSystemInfo;
import jadx.gui.ui.MainWindow;
import jadx.gui.update.JadxMsiUpdater;
import jadx.gui.update.JadxUpdate;
import jadx.gui.update.Release;
import jadx.gui.update.ReleaseAsset;
import jadx.gui.utils.Link;
import jadx.gui.utils.NLS;
import jadx.gui.utils.UiUtils;

public class UpdateReleaseDialog extends JDialog {
	private static final long serialVersionUID = 819273645182736451L;
	private static final Logger LOG = LoggerFactory.getLogger(UpdateReleaseDialog.class);

	private final MainWindow mainWindow;
	private final Release release;
	private JProgressBar progressBar;
	private JLabel statusLabel;
	private JButton installBtn;

	public UpdateReleaseDialog(MainWindow mainWindow, Release release) {
		super(mainWindow, NLS.str("update_dialog.title"), ModalityType.APPLICATION_MODAL);
		this.mainWindow = mainWindow;
		this.release = release;
		initUI();
	}

	private void initUI() {
		JPanel root = new JPanel(new BorderLayout(10, 10));
		root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

		JPanel header = new JPanel(new BorderLayout(6, 4));
		header.add(new JLabel(NLS.str("menu.update_label", release.getName())), BorderLayout.NORTH);
		String releaseUrl = release.getHtmlUrl().isBlank() ? JadxUpdate.JADX_RELEASES_URL : release.getHtmlUrl();
		header.add(new Link(releaseUrl, releaseUrl), BorderLayout.SOUTH);
		root.add(header, BorderLayout.NORTH);

		JTextArea notesArea = new JTextArea(release.getBody());
		notesArea.setEditable(false);
		notesArea.setLineWrap(true);
		notesArea.setWrapStyleWord(true);
		JScrollPane notesScroll = new JScrollPane(notesArea);
		notesScroll.setPreferredSize(new Dimension(560, 260));
		root.add(notesScroll, BorderLayout.CENTER);

		JPanel south = new JPanel(new BorderLayout(6, 6));
		progressBar = new JProgressBar(0, 100);
		progressBar.setStringPainted(true);
		progressBar.setVisible(false);
		statusLabel = new JLabel(" ");
		statusLabel.setVisible(false);

		JPanel progressPanel = new JPanel(new BorderLayout(4, 4));
		progressPanel.add(statusLabel, BorderLayout.NORTH);
		progressPanel.add(progressBar, BorderLayout.SOUTH);
		south.add(progressPanel, BorderLayout.NORTH);

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		ReleaseAsset msiAsset = JadxSystemInfo.IS_WINDOWS ? release.findWindowsMsiAsset() : null;
		if (msiAsset != null) {
			installBtn = new JButton(NLS.str("update_dialog.download_install"));
			installBtn.addActionListener(e -> startMsiDownload(msiAsset));
			buttons.add(installBtn);
		}
		JButton closeBtn = new JButton(NLS.str("common_dialog.close"));
		closeBtn.addActionListener(e -> dispose());
		buttons.add(closeBtn);
		south.add(buttons, BorderLayout.SOUTH);

		root.add(south, BorderLayout.SOUTH);

		setContentPane(root);
		setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		UiUtils.addEscapeShortCutToDispose(this);
		pack();
		setLocationRelativeTo(mainWindow);
	}

	private void startMsiDownload(ReleaseAsset msiAsset) {
		installBtn.setEnabled(false);
		statusLabel.setText(NLS.str("update_dialog.downloading", msiAsset.getName()));
		statusLabel.setVisible(true);
		progressBar.setIndeterminate(msiAsset.getSize() <= 0);
		progressBar.setValue(0);
		progressBar.setVisible(true);
		pack();

		Thread thread = new Thread(() -> {
			try {
				Path downloadDir = Paths.get(System.getProperty("java.io.tmpdir"), "jadx-updates");
				Path msiFile = JadxMsiUpdater.downloadAndVerify(msiAsset, downloadDir, (read, total) -> {
					if (total > 0) {
						int pct = (int) Math.min(100L, (read * 100L) / total);
						SwingUtilities.invokeLater(() -> {
							progressBar.setIndeterminate(false);
							progressBar.setValue(pct);
						});
					}
					return Unit.INSTANCE;
				});
				SwingUtilities.invokeLater(() -> confirmAndLaunchInstaller(msiFile));
			} catch (Exception e) {
				LOG.warn("Failed to download update installer", e);
				SwingUtilities.invokeLater(() -> {
					progressBar.setVisible(false);
					statusLabel.setText(NLS.str("update_dialog.download_failed", e.getMessage()));
					installBtn.setEnabled(true);
				});
			}
		}, "Jadx MSI download thread");
		thread.start();
	}

	private void confirmAndLaunchInstaller(Path msiFile) {
		progressBar.setValue(100);
		statusLabel.setText(NLS.str("update_dialog.download_ready"));
		int choice = JOptionPane.showConfirmDialog(
				this,
				NLS.str("update_dialog.confirm_install"),
				NLS.str("update_dialog.title"),
				JOptionPane.YES_NO_OPTION,
				JOptionPane.QUESTION_MESSAGE);
		if (choice == JOptionPane.YES_OPTION) {
			// launch the installer only after the application exits,
			// otherwise the running application may lock files required by the upgrade
			if (mainWindow.closeWindow(() -> launchInstallerQuietly(msiFile))) {
				dispose();
			} else {
				// close aborted, e.g. user cancelled the project save prompt
				installBtn.setEnabled(true);
			}
		} else {
			installBtn.setEnabled(true);
		}
	}

	private void launchInstallerQuietly(Path msiFile) {
		try {
			JadxMsiUpdater.launchInstaller(msiFile);
		} catch (Exception e) {
			LOG.error("Failed to launch MSI installer: {}", msiFile, e);
		}
	}
}
