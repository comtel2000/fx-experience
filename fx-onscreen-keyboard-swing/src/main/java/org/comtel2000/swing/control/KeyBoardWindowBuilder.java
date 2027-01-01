/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.swing.control;

import java.nio.file.Path;
import java.util.Locale;
import org.comtel2000.keyboard.core.DefaultLayer;
import org.comtel2000.keyboard.core.IRobot;
import org.comtel2000.keyboard.core.KeyboardTheme;
import org.comtel2000.swing.robot.AWTRobotHandler;

/**
 * Pure Swing {@link KeyBoardWindow} builder.
 *
 * @author comtel
 */
public class KeyBoardWindowBuilder {

  private final SwingKeyboardPane keyboardPane;

  KeyBoardWindowBuilder() {
    keyboardPane = new SwingKeyboardPane();
  }

  public static KeyBoardWindowBuilder create() {
    return new KeyBoardWindowBuilder();
  }

  public KeyBoardWindowBuilder layerPath(Path path) {
    keyboardPane.setLayerPath(path);
    return this;
  }

  public KeyBoardWindowBuilder initLocale(Locale locale) {
    keyboardPane.setLocaleSetting(locale);
    return this;
  }

  public KeyBoardWindowBuilder initScale(double scale) {
    keyboardPane.setScale(scale);
    return this;
  }

  public KeyBoardWindowBuilder addIRobot(IRobot robot) {
    keyboardPane.addRobotHandler(robot);
    return this;
  }

  public KeyBoardWindowBuilder layer(DefaultLayer layer) {
    keyboardPane.setLayer(layer);
    return this;
  }

  public KeyBoardWindowBuilder theme(KeyboardTheme theme) {
    keyboardPane.setTheme(theme);
    return this;
  }

  public SwingKeyboardPane buildPane() {
    if (keyboardPane.getRobotHandler().isEmpty()) {
      keyboardPane.addRobotHandler(new AWTRobotHandler());
    }
    try {
      keyboardPane.load();
    } catch (Exception e) {
      throw new IllegalStateException("Failed to load SwingKeyboardPane", e);
    }
    return keyboardPane;
  }

  public KeyBoardWindow build() {
    return new KeyBoardWindow(buildPane());
  }
}
