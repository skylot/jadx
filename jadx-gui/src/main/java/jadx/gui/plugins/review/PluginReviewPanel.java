package jadx.gui.plugins.review;

import java.awt.Component;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

import jadx.gui.ui.MainWindow;
import jadx.gui.utils.NLS;
import jadx.gui.utils.UiUtils;

/**
 * Shown while plugin opened for review, allows to continue plugin install
 */
public class PluginReviewPanel extends JPanel {
	private static final long serialVersionUID = -3326317315312860417L;

	private final MainWindow mainWindow;
	private final JLabel label;

	public PluginReviewPanel(MainWindow mainWindow) {
		this.mainWindow = mainWindow;
		this.label = new JLabel();
		label.setIcon(UiUtils.openSvgIcon("ui/warning"));
		label.setAlignmentX(Component.LEFT_ALIGNMENT);

		JButton installBtn = new JButton(NLS.str("plugin_review.install"));
		installBtn.addActionListener(e -> install());
		JButton cancelBtn = new JButton(NLS.str("preferences.cancel"));
		cancelBtn.addActionListener(e -> close());

		JPanel buttons = new JPanel();
		buttons.setLayout(new BoxLayout(buttons, BoxLayout.LINE_AXIS));
		buttons.setAlignmentX(Component.LEFT_ALIGNMENT);
		buttons.add(installBtn);
		buttons.add(Box.createHorizontalStrut(5));
		buttons.add(cancelBtn);

		setLayout(new BoxLayout(this, BoxLayout.PAGE_AXIS));
		setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
		add(label);
		add(Box.createVerticalStrut(5));
		add(buttons);
		setVisible(false);
	}

	public void update() {
		PluginReview review = mainWindow.getProject().getPluginReview();
		if (review == null) {
			setVisible(false);
			return;
		}
		label.setText(NLS.str("plugin_review.label", review.getTitle()));
		label.setToolTipText(review.getLocationId());
		setVisible(true);
	}

	private void install() {
		PluginReview review = mainWindow.getProject().getPluginReview();
		if (review == null) {
			return;
		}
		new PluginInstaller(mainWindow).install(review, () -> {
			close();
			JOptionPane.showMessageDialog(mainWindow,
					NLS.str("plugin_review.installed", review.getTitle()),
					NLS.str("plugin_review.install"),
					JOptionPane.INFORMATION_MESSAGE);
		});
	}

	private void close() {
		mainWindow.getProject().setPluginReview(null);
		update();
	}
}
