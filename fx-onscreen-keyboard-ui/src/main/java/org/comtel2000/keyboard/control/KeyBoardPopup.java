/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.control;

import static org.comtel2000.keyboard.core.VkProperties.*;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.ListChangeListener;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.MouseEvent;
import javafx.stage.*;
import javafx.util.Duration;
import org.comtel2000.keyboard.FXOK;
import org.comtel2000.keyboard.core.KeyboardType;

/**
 * Helper class to create a {@link KeyboardPane}
 *
 * @author comtel
 */
public class KeyBoardPopup extends Popup {

  public enum Visibility {
    /** Set position and visible true */
    SHOW,

    /** Set visible false */
    HIDE,

    /** Set positioning only if visible true */
    POS
  }

  public static final EventHandler<? super Event> DEFAULT_CLOSE_HANDLER =
      event -> {
        if (event.getSource() instanceof Node) {
          ((Node) event.getSource())
              .fireEvent(new WindowEvent(null, WindowEvent.WINDOW_CLOSE_REQUEST));
        }
      };
  private static final String STYLE_CSS = "KeyboardTextInputSkin.css";
  private final KeyboardPane keyboard;

  private boolean doNotOpenHiddenKeyboard = false;

  private ComboBoxBase<?> activeComboBox;
  private TextInputControl activeComboEditor;

  private final ChangeListener<Boolean> comboShowingListener =
      (obs, wasShowing, isShowing) -> {
        if (Boolean.TRUE.equals(isShowing)) {
          setVisible(Visibility.HIDE);
        } else {
          ComboBoxBase<?> combo = activeComboBox;
          TextInputControl editor = activeComboEditor;
          Platform.runLater(() -> {
            if (combo instanceof ComboBox<?> cb
                && cb.isEditable()
                && !cb.isShowing()
                && editor != null
                && (cb.isFocused() || editor.isFocused())) {
              setVisible(doNotOpenHiddenKeyboard ? Visibility.POS : Visibility.SHOW, editor);
            }
          });
        }
      };

  private final ChangeListener<? super Node> focusChangeListener =
      (value, n1, n2) -> {
        if (n1 != n2) {
          getKeyBoard().resetComposition();
        }
        if (n2 instanceof TextInputControl tic) {
          ComboBoxBase<?> combo = tic.getParent() instanceof ComboBoxBase<?> cb ? cb : null;
          bindComboBox(combo, tic);
          if (combo != null && combo.isShowing()) {
            setVisible(Visibility.HIDE);
            return;
          }
          setVisible(doNotOpenHiddenKeyboard ? Visibility.POS : Visibility.SHOW, tic);
          return;
        }
        if (n2 instanceof Parent parent) {
          TextInputControl control = findTextInputControl(parent);
          if (control != null) {
            ComboBoxBase<?> combo =
                parent instanceof ComboBoxBase<?> cb
                    ? cb
                    : (control.getParent() instanceof ComboBoxBase<?> cb ? cb : null);
            bindComboBox(combo, control);
            if (combo != null && combo.isShowing()) {
              setVisible(Visibility.HIDE);
              return;
            }
            setVisible(doNotOpenHiddenKeyboard ? Visibility.POS : Visibility.SHOW, control);
            return;
          }
        }
        if (activeComboBox == null || !activeComboBox.isShowing()) {
          bindComboBox(null, null);
        }
        setVisible(Visibility.HIDE);
      };

  private void bindComboBox(ComboBoxBase<?> combo, TextInputControl editor) {
    activeComboEditor = combo != null ? editor : null;
    if (activeComboBox == combo) {
      return;
    }
    if (activeComboBox != null) {
      activeComboBox.showingProperty().removeListener(comboShowingListener);
    }
    activeComboBox = combo;
    if (activeComboBox != null) {
      activeComboBox.showingProperty().addListener(comboShowingListener);
    }
  }

  private final EventHandler<? super MouseEvent> doubleClickEventFilter =
      event -> {
        if (event.getClickCount() == 2 && event.getSource() instanceof Stage) {
          Node node = ((Stage) event.getSource()).getScene().getFocusOwner();
          if (node instanceof TextInputControl) {
            setVisible(Visibility.SHOW, (TextInputControl) node);
          }
        }
      };

  private Scene owner;

  private double offsetValue = 5d;

  /** default vertical keyboard to text component offset */
  private DoubleProperty offset;

  private FadeTransition animation;

  public KeyBoardPopup(final KeyboardPane panel) {
    keyboard = Objects.requireNonNull(panel);
    getContent().add(keyboard);
  }

  public static String getUserAgentStyleSheet() {
    return KeyBoardPopup.class.getResource(STYLE_CSS).toExternalForm();
  }

  /**
   * search for nested input controls like {@code FakeFocusTextField}
   *
   * @param parent
   * @return embedded TextInputControl or null
   * @see ComboBox#isEditable()
   */
  private static TextInputControl findTextInputControl(Parent parent) {
    for (Node child : parent.getChildrenUnmodifiable()) {
      if (child instanceof TextInputControl) {
        return (TextInputControl) child;
      }
    }
    return null;
  }

  public final KeyboardPane getKeyBoard() {
    return keyboard;
  }

  public boolean isVisible() {
    return isShowing();
  }

  public void setVisible(boolean visible) {
    setVisible(visible ? Visibility.SHOW : Visibility.HIDE);
  }

  void setVisible(Visibility visible) {
    setVisible(visible, null);
  }

  public Scene getRegisteredScene() {
    return owner;
  }

  public void registerScene(final Scene scene) {
    owner = Objects.requireNonNull(scene);
  }

  /**
   * Adds a FocusListener to Scene and open keyboard on {@link TextInputControl}
   *
   * @param scene {@link Scene} to connect with the keyboard
   * @see #addGlobalFocusListener()
   */
  public void addFocusListener(final Scene scene) {
    addFocusListener(scene, false);
  }

  /**
   * Adds a FocusListener to Scene and open keyboard on {@link TextInputControl}
   *
   * @param scene {@link Scene} to connect with the keyboard
   * @param doNotOpen on hidden keyboard do nothing and on showing keyboard move to current
   *     component
   * @see #addGlobalFocusListener()
   */
  public void addFocusListener(final Scene scene, boolean doNotOpen) {
    doNotOpenHiddenKeyboard = doNotOpen;
    registerScene(scene);
    scene.focusOwnerProperty().addListener(focusChangeListener);
  }

  /**
   * Add keyboard popup listener to all open dialogs, stages, etc.
   *
   * @see #addFocusListener(Scene)
   */
  public void addGlobalFocusListener() {
    addGlobalFocusListener(doNotOpenHiddenKeyboard);
  }

  /**
   * Add keyboard popup listener to all open dialogs, stages, etc.
   *
   * @param doNotOpen on hidden keyboard do nothing and on showing keyboard move to current
   *     component
   */
  public void addGlobalFocusListener(boolean doNotOpen) {
    doNotOpenHiddenKeyboard = doNotOpen;
    Window.getWindows()
        .addListener((ListChangeListener.Change<? extends Window> c) -> {
          while (c.next()) {
            if (!c.wasPermutated()) {
              c.getAddedSubList()
                  .forEach(
                      win -> win.getScene().focusOwnerProperty().addListener(focusChangeListener));
              c.getRemoved()
                  .forEach(win ->
                      win.getScene().focusOwnerProperty().removeListener(focusChangeListener));
            }
          }
        });
  }

  /**
   * Adds a mouse listener to the Stage and open the keyboards on 'double' click a {@link
   * TextInputControl}
   *
   * @param stage {@link Stage} to connect with the keyboard
   * @see #addGlobalDoubleClickEventFilter()
   */
  public void addDoubleClickEventFilter(final Stage stage) {
    stage.addEventFilter(MouseEvent.MOUSE_CLICKED, doubleClickEventFilter);
  }

  /**
   * Adds a mouse listener to all Stage and open the keyboards on 'double' click a {@link
   * TextInputControl}
   *
   * @see #addDoubleClickEventFilter(Stage)
   */
  public void addGlobalDoubleClickEventFilter() {
    Window.getWindows()
        .addListener((ListChangeListener.Change<? extends Window> c) -> {
          while (c.next()) {
            if (!c.wasPermutated()) {
              c.getAddedSubList()
                  .forEach(
                      win -> win.addEventFilter(MouseEvent.MOUSE_CLICKED, doubleClickEventFilter));
              c.getRemoved()
                  .forEach(win ->
                      win.removeEventFilter(MouseEvent.MOUSE_CLICKED, doubleClickEventFilter));
            }
          }
        });
  }

  public void setOnKeyboardCloseButton(EventHandler<? super Event> value) {
    getKeyBoard().setOnKeyboardCloseButton(value);
  }

  public void setVisible(final Visibility visible, final TextInputControl textNode) {
    keyboard.timelines().stop();
    if ((visible == Visibility.POS || visible == Visibility.SHOW) && textNode != null) {
      Map<String, String> vkProps = FXOK.getVkProperties(textNode);
      if (vkProps.isEmpty()) {
        getKeyBoard().setKeyboardType(KeyboardType.TEXT);
      } else {
        if (VK_STATE_DISABLED.equals(vkProps.get(VK_STATE))) {
          startFade(Visibility.HIDE, textNode);
          return;
        }
        getKeyBoard().setKeyboardType(vkProps.getOrDefault(VK_TYPE, VK_TYPE_TEXT));
        if (vkProps.containsKey(VK_LOCALE)) {
          getKeyBoard().switchLocale(Locale.forLanguageTag(vkProps.get(VK_LOCALE)));
        }
      }

      Bounds textNodeBounds = textNode.localToScreen(textNode.getBoundsInLocal());
      // Find the screen that contains the text input control
      Rectangle2D screenBounds =
          Screen.getScreensForRectangle(
                  textNodeBounds.getMinX(),
                  textNodeBounds.getMinY(),
                  textNodeBounds.getWidth(),
                  textNodeBounds.getHeight())
              .stream()
              .map(Screen::getVisualBounds)
              .findFirst()
              .orElse(Screen.getPrimary().getVisualBounds());
      if (textNodeBounds.getMinX() + getWidth() > screenBounds.getMaxX()) {
        setX(screenBounds.getMaxX() - getWidth());
      } else {
        setX(textNodeBounds.getMinX());
      }
      if (textNodeBounds.getMaxY() + getHeight() > screenBounds.getMaxY()) {
        setY(textNodeBounds.getMinY() - getHeight() - getOffset());
      } else {
        setY(textNodeBounds.getMaxY() + getOffset());
      }
    }
    startFade(visible, textNode);
  }

  private void startFade(final Visibility visible, final TextInputControl textNode) {
    if (visible == Visibility.POS || visible == Visibility.HIDE && !isShowing()) {
      return;
    }
    if (animation != null) {
      animation.stop();
    } else {
      animation = new FadeTransition(Duration.millis(100), getKeyBoard());
      animation.setOnFinished(e -> {
        if (animation.toValueProperty().get() == 0.0) {
          KeyBoardPopup.this.hide();
        }
      });
    }
    animation.setFromValue(visible == Visibility.SHOW ? 0.0 : 1.0);
    animation.setToValue(visible == Visibility.SHOW ? 1.0 : 0.0);

    if (visible == Visibility.SHOW) {
      // initial start
      Window win;
      if (textNode != null && textNode.getScene() != null) {
        win = textNode.getScene().getWindow();
      } else if (owner != null) {
        win = owner.getWindow();
      } else {
        win = getOwnerWindow();
      }
      if (isShowing() && getOwnerWindow() != win) {
        hide();
      }
      show(win);
    }
    animation.playFromStart();
  }

  /**
   * The vertical keyboard to text component offset
   *
   * @return offset
   */
  public final double getOffset() {
    return offset == null ? offsetValue : offset.get();
  }

  /**
   * Set the vertical keyboard to text component offset
   *
   * @param value offset
   */
  public final void setOffset(double value) {
    if (offset == null) {
      offsetValue = value;
    } else {
      offset.set(value);
    }
  }

  /**
   * The vertical keyboard to text component offset
   *
   * @return offset
   */
  public final DoubleProperty offsetProperty() {
    if (offset == null) {
      offset = new SimpleDoubleProperty(this, "offset", offsetValue);
    }
    return offset;
  }

  public ChangeListener<? super Node> getFocusChangeListener() {
    return focusChangeListener;
  }

  public EventHandler<? super MouseEvent> getDoubleClickEventFilter() {
    return doubleClickEventFilter;
  }
}
