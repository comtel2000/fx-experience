/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.swing.control;

import java.awt.BorderLayout;
import java.awt.Dialog;
import java.util.Objects;
import javax.swing.JWindow;

/**
 * Pure Swing window wrapper class for {@link SwingKeyboardPane}.
 *
 * @author comtel
 */
public class KeyBoardWindow extends JWindow {

  private static final long serialVersionUID = 1564988010984549166L;
  private final SwingKeyboardPane keyboardPane;

  protected KeyBoardWindow(SwingKeyboardPane keyboardPane) {
    super();
    this.keyboardPane = Objects.requireNonNull(keyboardPane);
    setModalExclusionType(Dialog.ModalExclusionType.APPLICATION_EXCLUDE);
    setFocusable(false);
    setFocusableWindowState(false);
    setAlwaysOnTop(true);
    setBackground(new java.awt.Color(0, 0, 0, 0));
    getContentPane().setLayout(new BorderLayout());
    getContentPane().add(this.keyboardPane, BorderLayout.CENTER);
    this.keyboardPane.setOnKeyboardCloseButton(() -> setVisible(false));
    pack();
  }

  public SwingKeyboardPane getKeyboardPane() {
    return keyboardPane;
  }
}
