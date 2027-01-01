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
import org.comtel2000.keyboard.core.CompositionResult;
import org.comtel2000.keyboard.core.DefaultLayer;
import org.comtel2000.keyboard.core.IRobot;
import org.comtel2000.keyboard.core.InputMethodEngine;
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
      assertEquals(2, pane.getComponentCount());

      for (KeyboardType type : KeyboardType.values()) {
        pane.setKeyboardType(type);
        assertEquals(2, pane.getComponentCount());
        verifyButtonsHaveCompactMargins(pane);
      }

      pane.switchLocale(Locale.GERMAN);
      assertEquals(2, pane.getComponentCount());
      SwingKeyButton localeBtn = findButtonByKeyCode(pane, StandardKeyCode.LOCALE_SWITCH);
      assertNotNull(localeBtn);
      localeBtn.doClick();
      assertEquals(2, pane.getComponentCount());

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
  void localeSwitchUpdatesButtonLabelPreservesLocaleAcrossLayersAndCommitsIme() {
    SwingKeyboardPane pane =
        KeyBoardWindowBuilder.create()
            .initLocale(Locale.ENGLISH)
            .layer(DefaultLayer.DEFAULT)
            .buildPane();

    List<String> sent = new ArrayList<>();
    pane.addRobotHandler(
        new IRobot() {
          @Override
          public void sendToComponent(Object kb, char ch, boolean ctrl) {
            sent.add(String.valueOf(ch));
          }

          @Override
          public void sendTextToComponent(Object kb, String text, boolean ctrl) {
            sent.add(text);
          }
        });

    SwingKeyButton enLocaleBtn = findButtonByKeyCode(pane, StandardKeyCode.LOCALE_SWITCH);
    assertNotNull(enLocaleBtn);
    assertEquals("EN", enLocaleBtn.getText());

    pane.switchLocale(Locale.GERMAN);
    SwingKeyButton deLocaleBtn = findButtonByKeyCode(pane, StandardKeyCode.LOCALE_SWITCH);
    assertNotNull(deLocaleBtn);
    assertEquals("DE", deLocaleBtn.getText());

    // Switching layer should preserve active locale (DE) instead of resetting to EN
    pane.switchLayer(DefaultLayer.NUMBLOCK);
    SwingKeyButton afterLayerLocaleBtn = findButtonByKeyCode(pane, StandardKeyCode.LOCALE_SWITCH);
    assertNotNull(afterLayerLocaleBtn);
    assertEquals("DE", afterLayerLocaleBtn.getText());

    // Register a custom IME for a brand-new locale ("vi") and verify it can be selected
    Locale customLocale = Locale.forLanguageTag("vi");
    StringBuilder buf = new StringBuilder();
    pane.addInputMethodEngine(
        new InputMethodEngine() {
          @Override
          public Locale getLocale() {
            return customLocale;
          }

          @Override
          public CompositionResult processKey(int codePoint) {
            buf.append((char) codePoint);
            return new CompositionResult(buf.toString(), List.of("[" + buf + "]"), "", true);
          }

          @Override
          public CompositionResult backspace() {
            if (buf.isEmpty()) {
              return CompositionResult.UNHANDLED;
            }
            buf.deleteCharAt(buf.length() - 1);
            return buf.isEmpty()
                ? CompositionResult.EMPTY
                : new CompositionResult(buf.toString(), List.of("[" + buf + "]"), "", true);
          }

          @Override
          public String commitAll() {
            String out = buf.toString();
            buf.setLength(0);
            return out;
          }

          @Override
          public void reset() {
            buf.setLength(0);
          }
        });

    // Newly added locale must immediately appear in the active LOCALE_SWITCH popup
    SwingKeyButton localeBtnBeforeSwitch = findButtonByKeyCode(pane, StandardKeyCode.LOCALE_SWITCH);
    assertNotNull(localeBtnBeforeSwitch);
    assertTrue(localeBtnBeforeSwitch.getExtKeyCodes().containsKey("VI"));

    pane.switchLocale(customLocale);
    assertEquals("VI", findButtonByKeyCode(pane, StandardKeyCode.LOCALE_SWITCH).getText());

    pane.sendToComponent('a', false);
    pane.sendToComponent('b', false);
    assertTrue(sent.isEmpty(), "Composing keys should be held by IME until committed");

    // Pressing TAB commits composition BEFORE dispatching TAB so text doesn't leak to next field
    pane.sendToComponent((char) java.awt.event.KeyEvent.VK_TAB, true);
    assertEquals(List.of("ab", "\t"), sent);

    // Leaving TEXT for SYMBOL should commit active composition
    pane.sendToComponent('x', false);
    pane.setKeyboardType(KeyboardType.SYMBOL);
    assertEquals(List.of("ab", "\t", "x"), sent);

    // Switching locale should reset composition without committing
    pane.setKeyboardType(KeyboardType.TEXT);
    pane.sendToComponent('c', false);
    pane.switchLocale(Locale.ENGLISH);
    assertEquals(List.of("ab", "\t", "x"), sent);
    assertEquals("EN", findButtonByKeyCode(pane, StandardKeyCode.LOCALE_SWITCH).getText());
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
