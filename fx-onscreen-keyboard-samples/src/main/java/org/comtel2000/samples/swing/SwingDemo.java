/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.samples.swing;

import static org.comtel2000.keyboard.core.VkProperties.VK_LOCALE;
import static org.comtel2000.keyboard.core.VkProperties.VK_LOCALE_DE;
import static org.comtel2000.keyboard.core.VkProperties.VK_STATE;
import static org.comtel2000.keyboard.core.VkProperties.VK_STATE_DISABLED;
import static org.comtel2000.keyboard.core.VkProperties.VK_TYPE;
import static org.comtel2000.keyboard.core.VkProperties.VK_TYPE_EMAIL;
import static org.comtel2000.keyboard.core.VkProperties.VK_TYPE_NUMERIC;
import static org.comtel2000.keyboard.core.VkProperties.VK_TYPE_URL;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.Locale;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import org.comtel2000.keyboard.core.DefaultLayer;
import org.comtel2000.keyboard.core.KeyboardTheme;
import org.comtel2000.swing.control.KeyBoardWindow;
import org.comtel2000.swing.control.KeyBoardWindowBuilder;
import org.comtel2000.swing.control.SwingKeyboardPane;
import org.comtel2000.swing.robot.AWTRobotHandler;
import org.comtel2000.swing.ui.KeyboardUIManagerTool;

public class SwingDemo extends JFrame {

  private static final long serialVersionUID = 1L;

  public static void main(String[] args) {
    SwingUtilities.invokeLater(() -> {
      JFrame frame = new JFrame("Swing OnScreen Keyboard");
      frame.setResizable(true);
      frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);

      SwingDemo kb = new SwingDemo();
      kb.init();
      frame.setContentPane(kb.getContentPane());
      frame.pack();
      frame.setLocationRelativeTo(null);
      frame.setVisible(true);
    });
  }

  public void init() {
    KeyBoardWindow window =
        KeyBoardWindowBuilder.create()
            .initLocale(Locale.ENGLISH)
            .addIRobot(new AWTRobotHandler())
            .layer(DefaultLayer.NUMBLOCK)
            .build();
    KeyboardUIManagerTool.installKeyboardDefaults(window);

    SwingKeyboardPane keyboard = window.getKeyboardPane();
    JToolBar toolBar = createOptionToolBar(this, keyboard, true);

    JPanel panel = createInputPanel();
    setLayout(new BorderLayout());
    add(toolBar, BorderLayout.NORTH);
    add(panel, BorderLayout.CENTER);
  }

  static JToolBar createOptionToolBar(
      JFrame owner, SwingKeyboardPane keyboard, boolean initialNumblock) {
    JToolBar toolBar = new JToolBar();
    toolBar.setFloatable(false);

    JButton okButton = new JButton("Ok");
    JButton cancelButton = new JButton("Cancel");
    JButton popupButton = new JButton("Popup");
    popupButton.addActionListener(e ->
        JOptionPane.showInputDialog(
            SwingUtilities.getWindowAncestor(toolBar),
            "Please enter your name:",
            "Text Input Dialog",
            JOptionPane.PLAIN_MESSAGE));

    JCheckBox spaceKeyMove = new JCheckBox("Movable", keyboard.isSpaceKeyMove());
    spaceKeyMove.addActionListener(e -> keyboard.setSpaceKeyMove(spaceKeyMove.isSelected()));

    JCheckBox capsLock = new JCheckBox("CapsLock", keyboard.isCapsLock());
    capsLock.addActionListener(e -> keyboard.setCapsLock(capsLock.isSelected()));

    JCheckBox numblock = new JCheckBox("NumBlock", initialNumblock);
    numblock.addActionListener(e ->
        keyboard.switchLayer(numblock.isSelected() ? DefaultLayer.NUMBLOCK : DefaultLayer.DEFAULT));

    JComboBox<KeyboardTheme> themeSelector = new JComboBox<>(KeyboardTheme.values());
    themeSelector.setSelectedItem(keyboard.getTheme());
    themeSelector.addActionListener(
        e -> keyboard.setTheme((KeyboardTheme) themeSelector.getSelectedItem()));

    toolBar.add(okButton);
    toolBar.add(cancelButton);
    toolBar.add(popupButton);
    toolBar.addSeparator();
    toolBar.add(spaceKeyMove);
    toolBar.add(capsLock);
    toolBar.add(numblock);
    toolBar.addSeparator();
    toolBar.add(new JLabel("Theme: "));
    toolBar.add(themeSelector);
    return toolBar;
  }

  static JPanel createInputPanel() {
    JPanel panel = new JPanel();
    panel.setPreferredSize(new Dimension(920, 620));
    panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

    panel.add(labeledRow("Text0", new JTextField(60)));

    JTextField numbers = new JTextField("0-9", 60);
    numbers.getDocument().putProperty(VK_TYPE, VK_TYPE_NUMERIC);
    panel.add(labeledRow("Text1 (numeric)", numbers));

    JTextField deField = new JTextField(60);
    deField.getDocument().putProperty(VK_LOCALE, VK_LOCALE_DE);
    panel.add(labeledRow("Text2 (locale 'de')", deField));

    JTextField emailField = new JTextField(60);
    emailField.getDocument().putProperty(VK_TYPE, VK_TYPE_EMAIL);
    panel.add(labeledRow("Text3 (email)", emailField));

    JTextField urlField = new JTextField(60);
    urlField.getDocument().putProperty(VK_TYPE, VK_TYPE_URL);
    panel.add(labeledRow("Text4 (url)", urlField));

    JTextField disabledField = new JTextField("no keyboard", 60);
    disabledField.getDocument().putProperty(VK_STATE, VK_STATE_DISABLED);
    panel.add(labeledRow("Text5 (no keyboard)", disabledField));

    JComboBox<String> combo = new JComboBox<>(new String[] {"100", "200", "300"});
    combo.setEditable(true);
    if (combo.getEditor().getEditorComponent() instanceof JTextField editor) {
      editor.getDocument().putProperty(VK_TYPE, VK_TYPE_NUMERIC);
    }
    panel.add(labeledRow("Combo (numeric)", combo));

    panel.add(labeledRow("TextArea", new JTextArea(3, 60)));
    panel.add(labeledRow("Password", new JPasswordField(60)));
    panel.add(labeledRow("Editor", new JEditorPane()));
    panel.add(new JSeparator());
    return panel;
  }

  private static JPanel labeledRow(String label, java.awt.Component comp) {
    JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
    JLabel lbl = new JLabel(label);
    lbl.setPreferredSize(new Dimension(140, 24));
    row.add(lbl);
    row.add(comp);
    return row;
  }
}
