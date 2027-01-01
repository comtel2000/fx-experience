/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.swing.robot;

import static java.awt.event.KeyEvent.*;

import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import org.comtel2000.keyboard.core.IRobot;
import org.slf4j.LoggerFactory;

/**
 * Native OS robot handler.
 *
 * <p>Reuses a single {@link Robot} instance and batches consecutive unsupported characters into a
 * single clipboard transfer.
 *
 * @author comtel
 */
public class NativeAsciiRobotHandler implements IRobot {

  private static final org.slf4j.Logger logger =
      LoggerFactory.getLogger(NativeAsciiRobotHandler.class);

  private final int controlKeyEvent;
  private Robot cachedRobot;

  public NativeAsciiRobotHandler() {
    String osName = System.getProperty("os.name");
    if (osName.startsWith("Mac")) {
      controlKeyEvent = VK_META;
    } else {
      controlKeyEvent = VK_CONTROL;
    }
  }

  protected synchronized Robot getOrCreateRobot() throws AWTException {
    if (cachedRobot == null) {
      cachedRobot = new Robot();
    }
    return cachedRobot;
  }

  @Override
  public void sendToComponent(Object kb, char ch, boolean ctrl) {
    logger.trace("fire: {} ctrl:{}", ch, ctrl);
    send(ch, ctrl);
  }

  @Override
  public void sendTextToComponent(Object kb, String text, boolean ctrl) {
    if (text == null || text.isEmpty()) {
      return;
    }
    if (ctrl) {
      for (int i = 0; i < text.length(); i++) {
        send(text.charAt(i), true);
      }
      return;
    }
    Robot robot;
    try {
      robot = getOrCreateRobot();
    } catch (AWTException e) {
      logger.error(e.getMessage(), e);
      return;
    }

    StringBuilder unsupportedBatch = new StringBuilder();
    for (int i = 0; i < text.length(); i++) {
      char ch = text.charAt(i);
      if (canSendViaKeyCode(ch)) {
        if (!unsupportedBatch.isEmpty()) {
          clipboardTransfer(robot, unsupportedBatch.toString());
          unsupportedBatch.setLength(0);
        }
        sendWithRobot(robot, ch, false);
      } else {
        unsupportedBatch.append(ch);
      }
    }
    if (!unsupportedBatch.isEmpty()) {
      clipboardTransfer(robot, unsupportedBatch.toString());
    }
  }

  private static boolean canSendViaKeyCode(char ch) {
    if (Character.isWhitespace(ch)) {
      return true;
    }
    int keyCode = getExtendedKeyCodeForChar(ch);
    return keyCode != VK_UNDEFINED && keyCode <= 10000;
  }

  private void send(char ch, boolean ctrl) {
    Robot robot;
    try {
      robot = getOrCreateRobot();
    } catch (AWTException e) {
      logger.error(e.getMessage(), e);
      return;
    }
    sendWithRobot(robot, ch, ctrl);
  }

  private void sendWithRobot(Robot robot, char ch, boolean ctrl) {
    if (ctrl) {
      switch (ch) {
        case VK_ENTER,
        VK_BACK_SPACE,
        VK_DELETE,
        VK_ESCAPE,
        VK_SPACE,
        VK_TAB,
        VK_UP,
        VK_DOWN,
        VK_LEFT,
        VK_RIGHT,
        VK_UNDO,
        VK_AGAIN,
        VK_HOME,
        VK_END,
        VK_PAGE_UP,
        VK_PAGE_DOWN,
        VK_HELP,
        VK_PRINTSCREEN,
        VK_F1,
        VK_F2,
        VK_F3,
        VK_F4,
        VK_F5,
        VK_F6,
        VK_F7,
        VK_F8,
        VK_F9,
        VK_F10,
        VK_F11,
        VK_F12:
          robot.keyPress(ch);
          robot.keyRelease(ch);
          return;
        default:
          break;
      }

      int upperCase = Character.toUpperCase(ch);
      switch (upperCase) {
        case VK_A, VK_X, VK_C, VK_V, VK_Z, VK_Y:
          robot.keyPress(controlKeyEvent);
          robot.keyPress(upperCase);
          robot.keyRelease(upperCase);
          robot.keyRelease(controlKeyEvent);
          return;
        default:
          break;
      }
    }

    int keyCode = getExtendedKeyCodeForChar(ch);
    if (Character.isWhitespace(ch)) {
      robot.keyPress(keyCode);
      robot.keyRelease(keyCode);
      return;
    }
    if (VK_UNDEFINED == keyCode || keyCode > 10000) {
      clipboardTransfer(robot, Character.toString(ch));
      return;
    }

    boolean isUpperCase = Character.isUpperCase(ch);

    if (isUpperCase) {
      robot.keyPress(VK_SHIFT);
    }
    try {
      robot.keyPress(keyCode);
      robot.keyRelease(keyCode);
    } catch (IllegalArgumentException e) {
      logger.warn("{} - {} ({}-{})", e.getMessage(), keyCode, ch, (int) ch);

      if (isUpperCase) {
        robot.keyRelease(VK_SHIFT);
      }
      clipboardTransfer(robot, Character.toString(ch));
      return;
    }
    if (isUpperCase) {
      robot.keyRelease(VK_SHIFT);
    }
  }

  protected void clipboardTransfer(Robot robot, String text) {
    try {
      StringSelection stringSelection = new StringSelection(text);
      java.awt.datatransfer.Clipboard clpbrd = Toolkit.getDefaultToolkit().getSystemClipboard();
      Object recover =
          clpbrd.isDataFlavorAvailable(DataFlavor.stringFlavor)
              ? clpbrd.getData(DataFlavor.stringFlavor)
              : null;
      clpbrd.setContents(stringSelection, null);

      robot.keyPress(controlKeyEvent);
      robot.keyPress(VK_V);
      robot.keyRelease(VK_V);
      robot.keyRelease(controlKeyEvent);
      robot.delay(50);

      StringSelection recoverSelection =
          new StringSelection(recover != null ? recover.toString() : "");
      clpbrd.setContents(recoverSelection, null);
    } catch (Exception e) {
      logger.error(e.getMessage(), e);
    }
  }
}
