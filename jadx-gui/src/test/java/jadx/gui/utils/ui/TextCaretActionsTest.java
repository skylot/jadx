package jadx.gui.utils.ui;

import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;

import javax.swing.Action;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPasswordField;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.LookAndFeel;
import javax.swing.SpinnerNumberModel;
import javax.swing.UIManager;
import javax.swing.text.JTextComponent;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import jadx.gui.settings.JadxSettings;
import jadx.gui.utils.LafManager;
import jadx.gui.utils.NLS;

import static org.assertj.core.api.Assertions.assertThat;

class TextCaretActionsTest {
	private static LookAndFeel initialLaf;

	@BeforeAll
	static void setLaf() {
		NLS.setLocale(NLS.defaultLocale());
		initialLaf = UIManager.getLookAndFeel();
		setLaf(FlatLightLaf.NAME);
	}

	@AfterAll
	static void restoreLaf() throws Exception {
		UIManager.setLookAndFeel(initialLaf);
	}

	@Test
	void leftMovesToSelectionStart() {
		JTextField field = painted(new JTextField("Mover"));
		field.selectAll();
		press(field, KeyEvent.VK_LEFT, 0);
		assertThat(field.getCaretPosition()).isEqualTo(0);
		assertThat(field.getSelectedText()).isNull();
	}

	@Test
	void rightMovesToSelectionEnd() {
		JTextField field = painted(new JTextField("Mover"));
		field.setCaretPosition(3);
		field.moveCaretPosition(1);
		press(field, KeyEvent.VK_RIGHT, 0);
		assertThat(field.getCaretPosition()).isEqualTo(3);
		assertThat(field.getSelectedText()).isNull();
	}

	@Test
	void keypadArrows() {
		JTextField field = painted(new JTextField("Mover"));
		field.selectAll();
		press(field, KeyEvent.VK_KP_LEFT, 0);
		assertThat(field.getCaretPosition()).isEqualTo(0);
	}

	@Test
	void moveOneCharWithoutSelection() {
		JTextField field = painted(new JTextField("Mover"));
		field.setCaretPosition(3);
		press(field, KeyEvent.VK_LEFT, 0);
		assertThat(field.getCaretPosition()).isEqualTo(2);
		press(field, KeyEvent.VK_RIGHT, 0);
		assertThat(field.getCaretPosition()).isEqualTo(3);
	}

	@Test
	void shiftArrowKeepsSelecting() {
		JTextField field = painted(new JTextField("Mover"));
		field.selectAll();
		press(field, KeyEvent.VK_LEFT, InputEvent.SHIFT_DOWN_MASK);
		assertThat(field.getSelectedText()).isEqualTo("Move");
	}

	@Test
	void textArea() {
		JTextArea area = painted(new JTextArea("first line\nsecond line"));
		area.setCaretPosition(14);
		area.moveCaretPosition(6);
		press(area, KeyEvent.VK_LEFT, 0);
		assertThat(area.getCaretPosition()).isEqualTo(6);
		assertThat(area.getSelectedText()).isNull();
	}

	@Test
	void passwordField() {
		checkBothSides(new JPasswordField("12345"));
	}

	@Test
	void spinner() {
		JSpinner spinner = new JSpinner(new SpinnerNumberModel(12345, 0, 99999, 1));
		spinner.setEditor(new JSpinner.NumberEditor(spinner, "#"));
		checkBothSides(((JSpinner.DefaultEditor) spinner.getEditor()).getTextField());
	}

	@Test
	void comboBox() {
		JComboBox<String> comboBox = new JComboBox<>(new String[] { "Mover" });
		comboBox.setEditable(true);
		checkBothSides((JTextComponent) comboBox.getEditor().getEditorComponent());
	}

	@Test
	void keepAfterLafChange() {
		JTextField field = new JTextField("Mover");
		try {
			setLaf(FlatDarkLaf.NAME);
			field.updateUI();
			checkBothSides(field);
			checkBothSides(new JTextField("Mover"));
		} finally {
			setLaf(FlatLightLaf.NAME);
		}
	}

	private static void setLaf(String name) {
		JadxSettings settings = new JadxSettings(JadxSettings.buildConfigAdapter());
		settings.loadSettingsFromJsonString("{}");
		settings.setLafTheme(name);
		assertThat(LafManager.updateLaf(settings)).isTrue();
		assertThat(UIManager.getLookAndFeel().getName()).isEqualTo(name);
	}

	private static void checkBothSides(JTextComponent textCmp) {
		painted(textCmp);
		textCmp.setCaretPosition(1);
		textCmp.moveCaretPosition(4);
		press(textCmp, KeyEvent.VK_LEFT, 0);
		assertThat(textCmp.getCaretPosition()).isEqualTo(1);
		textCmp.setCaretPosition(4);
		textCmp.moveCaretPosition(1);
		press(textCmp, KeyEvent.VK_RIGHT, 0);
		assertThat(textCmp.getCaretPosition()).isEqualTo(4);
	}

	// default caret moves need a painted text component
	private static <T extends JTextComponent> T painted(T textCmp) {
		textCmp.setSize(300, 50);
		BufferedImage img = new BufferedImage(300, 50, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		textCmp.paint(g);
		g.dispose();
		return textCmp;
	}

	private static void press(JTextComponent textCmp, int keyCode, int modifiers) {
		Object actionName = textCmp.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(keyCode, modifiers));
		assertThat(actionName).isNotNull();
		Action action = textCmp.getActionMap().get(actionName);
		action.actionPerformed(new ActionEvent(textCmp, ActionEvent.ACTION_PERFORMED, actionName.toString()));
	}
}
