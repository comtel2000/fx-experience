/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.samples.swing;

import java.awt.BorderLayout;
import java.util.Locale;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import org.comtel2000.keyboard.core.DefaultLayer;
import org.comtel2000.swing.control.DockedKeyboard;
import org.comtel2000.swing.control.KeyBoardWindowBuilder;
import org.comtel2000.swing.control.SwingKeyboardPane;
import org.comtel2000.swing.robot.AWTRobotHandler;

/**
 * Pure Swing demo showcasing the in-window {@link DockedKeyboard} integration (no JavaFX
 * dependency).
 */
public class SwingDockedDemo extends JFrame {

  private static final long serialVersionUID = 1L;

  public static void main(String[] args) {
    SwingUtilities.invokeLater(() -> {
      SwingDockedDemo frame = new SwingDockedDemo();
      frame.setTitle("Swing Docked Keyboard Demo");
      frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
      frame.init();
      frame.pack();
      frame.setLocationRelativeTo(null);
      frame.setVisible(true);
    });
  }

  public void init() {
    SwingKeyboardPane keyboardPane =
        KeyBoardWindowBuilder.create()
            .initLocale(Locale.ENGLISH)
            .addIRobot(new AWTRobotHandler())
            .layer(DefaultLayer.NUMBLOCK)
            .buildPane();

    JToolBar toolBar = SwingDemo.createOptionToolBar(this, keyboardPane, true);
    JPanel panel = SwingDemo.createInputPanel();

    setLayout(new BorderLayout());
    add(toolBar, BorderLayout.NORTH);
    add(panel, BorderLayout.CENTER);
    setPreferredSize(new java.awt.Dimension(960, 560));

    DockedKeyboard docked = DockedKeyboard.attach(this, keyboardPane);
    JCheckBox popupFallback = new JCheckBox("Popup Fallback", docked.isPopupFallback());
    popupFallback.addActionListener(e -> docked.setPopupFallback(popupFallback.isSelected()));
    toolBar.add(popupFallback);
  }
}
