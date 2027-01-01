/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import org.comtel2000.keyboard.core.IRobot;
import org.comtel2000.keyboard.core.KeyboardTheme;
import org.comtel2000.keyboard.core.KeyboardType;
import org.comtel2000.keyboard.core.StandardKeyCode;
import org.comtel2000.keyboard.event.KeyButtonEvent;
import org.junit.jupiter.api.AssertionFailureBuilder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class KeyboardPaneLayoutTest {

  @BeforeAll
  static void initToolkit() throws Exception {
    KeyButtonTest.initToolkit();
  }

  @Test
  @Timeout(value = 20, unit = TimeUnit.SECONDS)
  void loadGuardsDuplicateStylesheetAndSupportsLazyTypeAndLocaleSwitching() throws Exception {
    var latch = new CountDownLatch(1);
    var exception = new AtomicReference<Throwable>();
    Platform.runLater(() -> {
      try {
        KeyboardPane pane = new KeyboardPane();
        pane.setLocale(Locale.ENGLISH);
        pane.load();
        int initialStylesheetCount = pane.getStylesheets().size();
        assertEquals(1, initialStylesheetCount);

        // Calling load() again must not duplicate stylesheets
        pane.load();
        assertEquals(initialStylesheetCount, pane.getStylesheets().size());

        // Lazy-load each KeyboardType
        for (KeyboardType type : KeyboardType.values()) {
          pane.setKeyboardType(type);
          assertFalse(pane.getChildrenUnmodifiable().isEmpty(), "Children empty for " + type);
        }

        // Switch locales
        pane.switchLocale(Locale.GERMAN);
        assertEquals(Locale.GERMAN, pane.getActiveLocale());
        assertFalse(pane.getChildrenUnmodifiable().isEmpty());
        pane.nextLocale();
        assertFalse(Locale.GERMAN.equals(pane.getActiveLocale()));

        // Switch themes without duplicating stylesheets and sync extended keybutton popup
        assertEquals(KeyboardTheme.DARK, pane.getTheme());
        MultiKeyButton multiKey = findMultiKeyButton(pane, StandardKeyCode.LOCALE_SWITCH);
        assertFalse(multiKey == null, "Expected LOCALE_SWITCH MultiKeyButton");

        pane.setTheme(KeyboardTheme.LIGHT);
        assertEquals(KeyboardTheme.LIGHT, pane.getTheme());
        assertEquals(1, pane.getStylesheets().size());
        assertTrue(pane.getStylesheets().get(0).endsWith("KeyboardButtonLightStyle.css"));
        multiKey.fireEvent(new KeyButtonEvent(multiKey, KeyButtonEvent.LONG_PRESSED));
        assertEquals(pane.getStylesheets(), multiKey.getContext().getStylesheets());
        multiKey.getContext().hide();

        pane.setTheme(KeyboardTheme.DARK);
        assertEquals(1, pane.getStylesheets().size());
        assertTrue(pane.getStylesheets().get(0).endsWith("KeyboardButtonStyle.css"));
        multiKey.fireEvent(new KeyButtonEvent(multiKey, KeyButtonEvent.LONG_PRESSED));
        assertEquals(pane.getStylesheets(), multiKey.getContext().getStylesheets());
        multiKey.getContext().hide();

        // Short-pressing LOCALE_SWITCH cycles to next locale
        Locale beforeCycle = pane.getActiveLocale();
        multiKey.fireEvent(new KeyButtonEvent(multiKey, KeyButtonEvent.SHORT_PRESSED));
        assertFalse(beforeCycle.equals(pane.getActiveLocale()));
      } catch (Throwable t) {
        exception.set(t);
      } finally {
        latch.countDown();
      }
    });

    assertTrue(latch.await(10, TimeUnit.SECONDS));
    if (exception.get() != null) {
      AssertionFailureBuilder.assertionFailure().cause(exception.get()).buildAndThrow();
    }
  }

  @Test
  @Timeout(value = 20, unit = TimeUnit.SECONDS)
  void batchesTextInputAndIntegratesDockedKeyboardInScene() throws Exception {
    var latch = new CountDownLatch(1);
    var exception = new AtomicReference<Throwable>();
    Platform.runLater(() -> {
      try {
        List<String> batchedTexts = new ArrayList<>();
        KeyboardPane pane = new KeyboardPane();
        pane.addRobotHandler(
            new IRobot() {
              @Override
              public void sendToComponent(Object source, char ch, boolean ctrl) {}

              @Override
              public void sendTextToComponent(Object source, String text, boolean ctrl) {
                batchedTexts.add(text);
              }
            });
        pane.setLocale(Locale.ENGLISH);
        pane.load();

        pane.sendTextToComponent("@gmail.com", false);
        assertEquals(List.of("@gmail.com"), batchedTexts);

        TextField tf = new TextField();
        VBox root = new VBox(tf);
        Scene scene = new Scene(root, 640, 480);
        DockedKeyboard docked = DockedKeyboard.attach(scene, pane);
        assertTrue(scene.getRoot() instanceof BorderPane);
        assertTrue(((BorderPane) scene.getRoot()).getCenter() instanceof ScrollPane);
        assertTrue(docked.isPopupFallback());
        docked.setPopupFallback(false);
        assertFalse(docked.isPopupFallback());
        docked.setPopupFallback(true);
        docked.showFor(tf);
        assertTrue(docked.isVisible());
        docked.hide();
        docked.detach();
        assertTrue(scene.getRoot() == root);
      } catch (Throwable t) {
        exception.set(t);
      } finally {
        latch.countDown();
      }
    });

    assertTrue(latch.await(10, TimeUnit.SECONDS));
    if (exception.get() != null) {
      AssertionFailureBuilder.assertionFailure().cause(exception.get()).buildAndThrow();
    }
  }

  private static MultiKeyButton findMultiKeyButton(Parent parent, int keyCode) {
    for (Node child : parent.getChildrenUnmodifiable()) {
      if (child instanceof MultiKeyButton mkb && mkb.getKeyCode() == keyCode) {
        return mkb;
      }
      if (child instanceof Parent nested) {
        MultiKeyButton found = findMultiKeyButton(nested, keyCode);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }
}
