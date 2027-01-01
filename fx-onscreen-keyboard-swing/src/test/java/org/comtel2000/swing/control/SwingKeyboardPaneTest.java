/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.swing.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.AWTException;
import java.awt.Component;
import java.awt.Container;
import java.awt.Insets;
import java.awt.Robot;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import org.comtel2000.keyboard.core.DefaultLayer;
import org.comtel2000.keyboard.core.KeyboardTheme;
import org.comtel2000.keyboard.core.KeyboardType;
import org.comtel2000.keyboard.core.StandardKeyCode;
import org.comtel2000.swing.robot.NativeAsciiRobotHandler;
import org.junit.jupiter.api.Test;

class SwingKeyboardPaneTest {

  @Test
  void buildsPureSwingKeyboardPaneWithoutJavaFx() {
    for (DefaultLayer layer : DefaultLayer.values()) {
      SwingKeyboardPane pane =
          KeyBoardWindowBuilder.create().initLocale(Locale.ENGLISH).layer(layer).buildPane();

      assertNotNull(pane);
      assertEquals(1, pane.getComponentCount());

      for (KeyboardType type : KeyboardType.values()) {
        pane.setKeyboardType(type);
        assertEquals(1, pane.getComponentCount());
        verifyButtonsHaveCompactMargins(pane);
      }

      pane.switchLocale(Locale.GERMAN);
      assertEquals(1, pane.getComponentCount());
      SwingKeyButton localeBtn = findButtonByKeyCode(pane, StandardKeyCode.LOCALE_SWITCH);
      assertNotNull(localeBtn);
      localeBtn.doClick();
      assertEquals(1, pane.getComponentCount());

      double initialScale = pane.getScale();
      int initialWidth = pane.getPreferredSize().width;
      pane.sendToComponent((char) 0x2B, true);
      assertTrue(pane.getScale() > initialScale);
      assertTrue(pane.getPreferredSize().width > initialWidth);
      pane.sendToComponent((char) java.awt.event.KeyEvent.VK_MINUS, true);
      assertEquals(initialScale, pane.getScale(), 0.001);

      DockedKeyboard docked = new DockedKeyboard(pane);
      assertTrue(docked.isPopupFallback());
      docked.setPopupFallback(false);
      assertFalse(docked.isPopupFallback());

      assertEquals(KeyboardTheme.DARK, pane.getTheme());
      pane.setTheme(KeyboardTheme.LIGHT);
      assertEquals(KeyboardTheme.LIGHT, pane.getTheme());
      pane.setTheme(KeyboardTheme.DARK);
      assertEquals(KeyboardTheme.DARK, pane.getTheme());
    }
  }

  @Test
  void nativeAsciiRobotHandlerReusesRobotAndBatchesUnsupportedText() throws Exception {
    AtomicInteger robotCreations = new AtomicInteger();
    List<String> clipboardBatches = new ArrayList<>();
    Robot dummyRobot = java.awt.GraphicsEnvironment.isHeadless() ? null : new Robot();

    NativeAsciiRobotHandler handler =
        new NativeAsciiRobotHandler() {
          @Override
          protected synchronized Robot getOrCreateRobot() throws AWTException {
            robotCreations.incrementAndGet();
            return dummyRobot;
          }

          @Override
          protected void clipboardTransfer(Robot robot, String text) {
            assertSame(dummyRobot, robot);
            clipboardBatches.add(text);
          }
        };

    // Send multiple unsupported characters in one text batch -> single clipboardTransfer
    String unsupported = "\u2603\u2764\u2605";
    handler.sendTextToComponent(this, unsupported, false);
    assertEquals(1, clipboardBatches.size());
    assertEquals(unsupported, clipboardBatches.get(0));

    if (!java.awt.GraphicsEnvironment.isHeadless()) {
      handler.sendTextToComponent(this, "ab", false);
    }
    assertTrue(robotCreations.get() >= 1);
  }

  private static SwingKeyButton findButtonByKeyCode(Container container, int keyCode) {
    for (Component comp : container.getComponents()) {
      if (comp instanceof SwingKeyButton btn && btn.getKeyCode() == keyCode) {
        return btn;
      }
      if (comp instanceof Container child) {
        SwingKeyButton found = findButtonByKeyCode(child, keyCode);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }

  private static void verifyButtonsHaveCompactMargins(Container container) {
    for (Component comp : container.getComponents()) {
      if (comp instanceof SwingKeyButton btn) {
        assertFalse(btn.isFocusable(), "Key button must not steal focus");
        assertEquals(new Insets(0, 2, 0, 2), btn.getMargin());
      } else if (comp instanceof Container child) {
        verifyButtonsHaveCompactMargins(child);
      }
    }
  }
}
