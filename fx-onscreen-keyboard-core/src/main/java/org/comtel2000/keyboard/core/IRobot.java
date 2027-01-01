/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.core;

public interface IRobot {

  void sendToComponent(Object source, char ch, boolean ctrl);

  /**
   * Sends a string of text to the target component. Implementations should batch UI-thread dispatch
   * where possible to avoid per-character queue overhead.
   */
  default void sendTextToComponent(Object source, String text, boolean ctrl) {
    if (text == null || text.isEmpty()) {
      return;
    }
    for (int i = 0; i < text.length(); i++) {
      sendToComponent(source, text.charAt(i), ctrl);
    }
  }
}
