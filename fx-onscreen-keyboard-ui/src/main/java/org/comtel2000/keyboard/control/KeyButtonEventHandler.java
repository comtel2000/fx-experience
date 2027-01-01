/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.control;

import static org.comtel2000.keyboard.core.StandardKeyCode.ARROW_DOWN;
import static org.comtel2000.keyboard.core.StandardKeyCode.ARROW_LEFT;
import static org.comtel2000.keyboard.core.StandardKeyCode.ARROW_RIGHT;
import static org.comtel2000.keyboard.core.StandardKeyCode.ARROW_UP;
import static org.comtel2000.keyboard.core.StandardKeyCode.BACK_SPACE;
import static org.comtel2000.keyboard.core.StandardKeyCode.CAPS_LOCK;
import static org.comtel2000.keyboard.core.StandardKeyCode.CLOSE;
import static org.comtel2000.keyboard.core.StandardKeyCode.CTRL_DOWN;
import static org.comtel2000.keyboard.core.StandardKeyCode.DELETE;
import static org.comtel2000.keyboard.core.StandardKeyCode.EMAIL_TYPE;
import static org.comtel2000.keyboard.core.StandardKeyCode.END;
import static org.comtel2000.keyboard.core.StandardKeyCode.ENTER;
import static org.comtel2000.keyboard.core.StandardKeyCode.F1;
import static org.comtel2000.keyboard.core.StandardKeyCode.F10;
import static org.comtel2000.keyboard.core.StandardKeyCode.F11;
import static org.comtel2000.keyboard.core.StandardKeyCode.F12;
import static org.comtel2000.keyboard.core.StandardKeyCode.F2;
import static org.comtel2000.keyboard.core.StandardKeyCode.F3;
import static org.comtel2000.keyboard.core.StandardKeyCode.F4;
import static org.comtel2000.keyboard.core.StandardKeyCode.F5;
import static org.comtel2000.keyboard.core.StandardKeyCode.F6;
import static org.comtel2000.keyboard.core.StandardKeyCode.F7;
import static org.comtel2000.keyboard.core.StandardKeyCode.F8;
import static org.comtel2000.keyboard.core.StandardKeyCode.F9;
import static org.comtel2000.keyboard.core.StandardKeyCode.HELP;
import static org.comtel2000.keyboard.core.StandardKeyCode.HOME;
import static org.comtel2000.keyboard.core.StandardKeyCode.LOCALE_SWITCH;
import static org.comtel2000.keyboard.core.StandardKeyCode.NUMERIC_TYPE;
import static org.comtel2000.keyboard.core.StandardKeyCode.PAGE_DOWN;
import static org.comtel2000.keyboard.core.StandardKeyCode.PAGE_UP;
import static org.comtel2000.keyboard.core.StandardKeyCode.PRINTSCREEN;
import static org.comtel2000.keyboard.core.StandardKeyCode.REDO;
import static org.comtel2000.keyboard.core.StandardKeyCode.SHIFT_DOWN;
import static org.comtel2000.keyboard.core.StandardKeyCode.SYMBOL_DOWN;
import static org.comtel2000.keyboard.core.StandardKeyCode.TAB;
import static org.comtel2000.keyboard.core.StandardKeyCode.UNDO;
import static org.comtel2000.keyboard.core.StandardKeyCode.URL_TYPE;

import java.util.Locale;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.event.EventHandler;
import javafx.util.Duration;
import org.comtel2000.keyboard.core.KeyboardType;
import org.comtel2000.keyboard.event.KeyButtonEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class KeyButtonEventHandler implements EventHandler<KeyButtonEvent> {

  private static final Logger logger = LoggerFactory.getLogger(KeyButtonEventHandler.class);
  private final KeyboardPane keyboard;

  KeyButtonEventHandler(KeyboardPane keyboard) {
    this.keyboard = keyboard;
  }

  @Override
  public void handle(KeyButtonEvent event) {
    if (!event.getEventType().equals(KeyButtonEvent.SHORT_PRESSED)) {
      logger.warn("ignore non short pressed events");
      keyboard.timelines().stop();
      return;
    }
    event.consume();
    KeyButton kb = (KeyButton) event.getSource();
    switch (kb.getKeyCode()) {
      case SHIFT_DOWN:
        // switch shifted
        keyboard.setKeyboardType(keyboard.isControl(), !keyboard.isShift(), keyboard.isSymbol());
        break;
      case SYMBOL_DOWN:
        // switch sym / qwerty
        keyboard.setKeyboardType(keyboard.isControl(), keyboard.isShift(), !keyboard.isSymbol());
        break;
      case CLOSE:
        keyboard.fireCloseEvent(event);
        break;
      case TAB:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_TAB, true);
        break;
      case BACK_SPACE:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_BACK_SPACE, true);
        break;
      case DELETE:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_DELETE, true);
        break;
      case CTRL_DOWN:
        // switch ctrl
        keyboard.setControl(!keyboard.isControl());
        keyboard.setKeyboardType(keyboard.isControl(), keyboard.isShift(), keyboard.isSymbol());
        break;
      case LOCALE_SWITCH:
        if (kb instanceof MultiKeyButton) {
          keyboard.nextLocale();
        } else {
          keyboard.switchLocale(Locale.forLanguageTag(kb.getText()));
        }
        break;
      case ENTER:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_ENTER, true);
        break;
      case ARROW_UP:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_UP, true);
        break;
      case ARROW_DOWN:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_DOWN, true);
        break;
      case ARROW_LEFT:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_LEFT, true);
        break;
      case ARROW_RIGHT:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_RIGHT, true);
        break;
      case UNDO:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_Z, true);
        break;
      case REDO:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_Y, true);
        break;
      case HOME:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_HOME, true);
        break;
      case END:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_END, true);
        break;
      case PAGE_UP:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_PAGE_UP, true);
        break;
      case PAGE_DOWN:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_PAGE_DOWN, true);
        break;
      case HELP:
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_HELP, true);
        break;
      case NUMERIC_TYPE:
        keyboard.setKeyboardType(KeyboardType.NUMERIC);
        break;
      case EMAIL_TYPE:
        keyboard.setKeyboardType(KeyboardType.EMAIL);
        break;
      case URL_TYPE:
        keyboard.setKeyboardType(KeyboardType.URL);
        break;
      case CAPS_LOCK:
        keyboard.setCapsLock(!keyboard.isCapsLock());
        break;
      case PRINTSCREEN:
        double opacity = keyboard.getScene().getWindow().getOpacity();
        keyboard.getScene().getWindow().setOpacity(0.0);
        keyboard.sendToComponent((char) java.awt.event.KeyEvent.VK_PRINTSCREEN, true);
        Timeline timeline = new Timeline();
        timeline.setDelay(Duration.millis(1000));
        timeline
            .getKeyFrames()
            .add(
                new KeyFrame(
                    Duration.millis(500),
                    new KeyValue(keyboard.getScene().getWindow().opacityProperty(), opacity)));
        timeline.play();
        break;
      case F1, F2, F3, F4, F5, F6, F7, F8, F9, F10, F11, F12:
        keyboard.sendToComponent((char) Math.abs(kb.getKeyCode()), true);
        break;
      default:
        if (kb.getKeyText() != null) {
          keyboard.sendTextToComponent(kb.getKeyText(), keyboard.isControl());
        } else if (kb.getKeyCode() > -1) {
          keyboard.sendToComponent((char) kb.getKeyCode(), keyboard.isControl());
        } else {
          logger.debug("unknown key code: {}", kb.getKeyCode());
          keyboard.sendToComponent((char) kb.getKeyCode(), true);
        }
        if (!keyboard.isCapsLock() && keyboard.isShift()) {
          keyboard.setKeyboardType(keyboard.isControl(), !keyboard.isShift(), keyboard.isSymbol());
        }
        break;
    }
  }
}
