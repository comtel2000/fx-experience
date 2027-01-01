/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.control;

import static org.comtel2000.keyboard.core.VkProperties.VK_LOCALE;
import static org.comtel2000.keyboard.core.VkProperties.VK_STATE;
import static org.comtel2000.keyboard.core.VkProperties.VK_STATE_DISABLED;
import static org.comtel2000.keyboard.core.VkProperties.VK_TYPE;
import static org.comtel2000.keyboard.core.VkProperties.VK_TYPE_TEXT;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.ListChangeListener;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.Window;
import javafx.util.Duration;
import org.comtel2000.keyboard.FXOK;
import org.comtel2000.keyboard.core.IRobot;
import org.comtel2000.keyboard.core.KeyboardTheme;
import org.comtel2000.keyboard.core.KeyboardType;
import org.slf4j.LoggerFactory;

/**
 * Integrates a {@link KeyboardPane} into an application {@link Scene} as a centered bottom-docked
 * panel that never covers input fields and automatically scrolls the focused control into view.
 */
public class DockedKeyboard {

  private static final org.slf4j.Logger logger = LoggerFactory.getLogger(DockedKeyboard.class);
  private static final double SCROLL_MARGIN = 12.0;

  private final KeyboardPane keyboard;
  private final HBox bottomBar;
  private final BorderPane rootPane;
  private final BooleanProperty popupFallback =
      new SimpleBooleanProperty(this, "popupFallback", true);
  private final Map<Window, ChangeListener<Scene>> windowSceneListeners = new HashMap<>();
  private final Map<Scene, ChangeListener<? super Node>> externalSceneListeners = new HashMap<>();
  private ScrollPane scrollPane;
  private Scene attachedScene;
  private Parent originalRoot;
  private FadeTransition fadeAnimation;
  private KeyBoardPopup fallbackPopup;
  private ComboBoxBase<?> activeComboBox;
  private TextInputControl activeComboEditor;

  private final ChangeListener<Boolean> comboShowingListener =
      (obs, wasShowing, isShowing) -> {
        if (Boolean.TRUE.equals(isShowing)) {
          hide();
        } else {
          ComboBoxBase<?> combo = activeComboBox;
          TextInputControl editor = activeComboEditor;
          Platform.runLater(() -> {
            if (combo instanceof ComboBox<?> cb
                && cb.isEditable()
                && !cb.isShowing()
                && editor != null
                && (cb.isFocused() || editor.isFocused())) {
              showFor(editor);
            }
          });
        }
      };

  private final ChangeListener<? super Node> focusChangeListener =
      (obs, oldNode, newNode) -> {
        if (oldNode != newNode) {
          getKeyboard().resetComposition();
        }
        hideFallbackPopup();
        if (newNode instanceof TextInputControl textInput) {
          ComboBoxBase<?> combo = textInput.getParent() instanceof ComboBoxBase<?> cb ? cb : null;
          bindComboBox(combo, textInput);
          if (combo != null && combo.isShowing()) {
            hide();
            return;
          }
          showFor(textInput);
          return;
        }
        if (newNode instanceof Parent parent) {
          TextInputControl nested = findTextInputControl(parent);
          if (nested != null) {
            ComboBoxBase<?> combo =
                parent instanceof ComboBoxBase<?> cb
                    ? cb
                    : (nested.getParent() instanceof ComboBoxBase<?> cb ? cb : null);
            bindComboBox(combo, nested);
            if (combo != null && combo.isShowing()) {
              hide();
              return;
            }
            showFor(nested);
            return;
          }
        }
        if (activeComboBox == null || !activeComboBox.isShowing()) {
          bindComboBox(null, null);
        }
        hide();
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

  private final ChangeListener<? super Node> externalFocusListener =
      (obs, oldNode, newNode) -> {
        if (oldNode != newNode) {
          getKeyboard().resetComposition();
          if (fallbackPopup != null) {
            fallbackPopup.getKeyBoard().resetComposition();
          }
        }
        if (!isPopupFallback()) {
          return;
        }
        TextInputControl textInput = null;
        if (newNode instanceof TextInputControl tic) {
          textInput = tic;
        } else if (newNode instanceof Parent parent) {
          textInput = findTextInputControl(parent);
        }
        if (textInput != null
            && textInput.getScene() != attachedScene
            && (fallbackPopup == null || textInput.getScene() != fallbackPopup.getScene())) {
          hide();
          getOrCreateFallbackPopup().setVisible(KeyBoardPopup.Visibility.SHOW, textInput);
        } else {
          hideFallbackPopup();
        }
      };

  private final ListChangeListener<Window> windowListListener =
      c -> {
        while (c.next()) {
          if (!c.wasPermutated()) {
            c.getAddedSubList().forEach(this::trackExternalWindow);
            c.getRemoved().forEach(this::untrackExternalWindow);
          }
        }
      };

  private final EventHandler<MouseEvent> doubleClickFilter =
      event -> {
        if (event.getClickCount() == 2 && attachedScene != null) {
          Node focusOwner = attachedScene.getFocusOwner();
          if (focusOwner instanceof TextInputControl textInput) {
            showFor(textInput);
          }
        }
      };

  public DockedKeyboard(KeyboardPane keyboard) {
    this.keyboard = Objects.requireNonNull(keyboard);
    this.keyboard.setOnKeyboardCloseButton(e -> hide());

    this.bottomBar = new HBox(this.keyboard);
    this.bottomBar.setAlignment(Pos.CENTER);
    updateBottomBarTheme(this.keyboard.getTheme());
    this.bottomBar.setVisible(false);
    this.bottomBar.setManaged(false);
    this.bottomBar.setFocusTraversable(false);

    this.keyboard
        .themeProperty()
        .addListener((obs, oldVal, newVal) -> {
          updateBottomBarTheme(newVal);
          if (fallbackPopup != null) {
            fallbackPopup.getKeyBoard().setTheme(newVal);
          }
        });

    this.rootPane = new BorderPane();
    this.rootPane.setBottom(this.bottomBar);

    this.popupFallback.addListener((obs, oldVal, newVal) -> {
      if (!Boolean.TRUE.equals(newVal)) {
        hideFallbackPopup();
      }
    });
  }

  /**
   * Attaches this floating keyboard to the given {@link Scene} by placing its root in a scrollable
   * center viewport and centering the keyboard at the bottom.
   */
  public static DockedKeyboard attach(Scene scene, KeyboardPane keyboard) {
    return attach(scene, keyboard, true);
  }

  /**
   * Attaches this docked keyboard to the given {@link Scene} with configurable popup fallback for
   * secondary windows and dialogs.
   */
  public static DockedKeyboard attach(Scene scene, KeyboardPane keyboard, boolean popupFallback) {
    DockedKeyboard docked = new DockedKeyboard(keyboard);
    docked.setPopupFallback(popupFallback);
    docked.attachTo(scene);
    return docked;
  }

  public void attachTo(Scene scene) {
    Objects.requireNonNull(scene);
    if (this.attachedScene == scene) {
      return;
    }
    detach();
    this.attachedScene = scene;

    Parent currentRoot = scene.getRoot();
    if (currentRoot != rootPane) {
      this.originalRoot = currentRoot;
      if (currentRoot instanceof ScrollPane existingScroll) {
        this.scrollPane = existingScroll;
      } else {
        this.scrollPane = new ScrollPane(currentRoot);
        this.scrollPane.setFitToWidth(true);
        this.scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        this.scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        this.scrollPane.setFocusTraversable(false);
        this.scrollPane.setStyle("-fx-background-color: transparent;");
      }
      this.rootPane.setCenter(this.scrollPane);
      scene.setRoot(this.rootPane);
    }

    scene.focusOwnerProperty().addListener(focusChangeListener);
    scene.addEventFilter(MouseEvent.MOUSE_CLICKED, doubleClickFilter);

    Window.getWindows().forEach(this::trackExternalWindow);
    Window.getWindows().addListener(windowListListener);
  }

  public void detach() {
    if (attachedScene == null) {
      return;
    }
    bindComboBox(null, null);
    Window.getWindows().removeListener(windowListListener);
    windowSceneListeners.forEach((win, listener) -> win.sceneProperty().removeListener(listener));
    windowSceneListeners.clear();
    externalSceneListeners.forEach(
        (scene, listener) -> scene.focusOwnerProperty().removeListener(listener));
    externalSceneListeners.clear();
    hideFallbackPopup();

    attachedScene.focusOwnerProperty().removeListener(focusChangeListener);
    attachedScene.removeEventFilter(MouseEvent.MOUSE_CLICKED, doubleClickFilter);
    if (originalRoot != null && attachedScene.getRoot() == rootPane) {
      rootPane.setCenter(null);
      if (scrollPane != null && scrollPane.getContent() == originalRoot) {
        scrollPane.setContent(null);
      }
      attachedScene.setRoot(originalRoot);
    }
    attachedScene = null;
    originalRoot = null;
    scrollPane = null;
  }

  public KeyboardPane getKeyboard() {
    return keyboard;
  }

  public boolean isPopupFallback() {
    return popupFallback.get();
  }

  public void setPopupFallback(boolean popupFallback) {
    this.popupFallback.set(popupFallback);
  }

  public BooleanProperty popupFallbackProperty() {
    return popupFallback;
  }

  public KeyBoardPopup getFallbackPopup() {
    return fallbackPopup;
  }

  public void setFallbackPopup(KeyBoardPopup fallbackPopup) {
    if (this.fallbackPopup != null && this.fallbackPopup != fallbackPopup) {
      this.fallbackPopup.setVisible(KeyBoardPopup.Visibility.HIDE);
    }
    this.fallbackPopup = fallbackPopup;
  }

  private KeyBoardPopup getOrCreateFallbackPopup() {
    if (fallbackPopup == null) {
      KeyboardPane popupPane = new KeyboardPane();
      popupPane.setLayer(keyboard.getLayer());
      popupPane.setLayerPath(keyboard.getLayerPath());
      popupPane.setLocale(keyboard.getLocale());
      popupPane.setTheme(keyboard.getTheme());
      popupPane.setScale(keyboard.getScale());
      popupPane.setSpaceKeyMove(keyboard.isSpaceKeyMove());
      popupPane.setCapsLock(keyboard.isCapsLock());
      for (IRobot robot : keyboard.getRobotHandler()) {
        popupPane.addRobotHandler(robot);
      }
      try {
        popupPane.load();
      } catch (Exception e) {
        logger.error("Failed to load fallback popup keyboard", e);
      }
      fallbackPopup = new KeyBoardPopup(popupPane);
      popupPane.setOnKeyboardCloseButton(
          e -> fallbackPopup.setVisible(KeyBoardPopup.Visibility.HIDE));
    }
    return fallbackPopup;
  }

  private void updateBottomBarTheme(KeyboardTheme theme) {
    if (theme == KeyboardTheme.LIGHT) {
      bottomBar.setStyle(
          "-fx-background-color: #e5e7eb; -fx-border-color: #cbd5e1; -fx-border-width: 1 0 0 0;"
              + " -fx-padding: 6 8 6 8;");
    } else {
      bottomBar.setStyle(
          "-fx-background-color: #565759; -fx-border-color: #464749; -fx-border-width: 1 0 0 0;"
              + " -fx-padding: 6 8 6 8;");
    }
  }

  private void hideFallbackPopup() {
    if (fallbackPopup != null && fallbackPopup.isShowing()) {
      fallbackPopup.setVisible(KeyBoardPopup.Visibility.HIDE);
    }
  }

  private void trackExternalWindow(Window win) {
    if (win == null || win == fallbackPopup) {
      return;
    }
    if (win.getScene() != null) {
      trackExternalScene(win.getScene());
    }
    windowSceneListeners.computeIfAbsent(
        win,
        w -> {
          ChangeListener<Scene> listener =
              (obs, oldScene, newScene) -> {
                if (oldScene != null) {
                  untrackExternalScene(oldScene);
                }
                if (newScene != null) {
                  trackExternalScene(newScene);
                }
              };
          w.sceneProperty().addListener(listener);
          return listener;
        });
  }

  private void untrackExternalWindow(Window win) {
    if (win == null) {
      return;
    }
    ChangeListener<Scene> listener = windowSceneListeners.remove(win);
    if (listener != null) {
      win.sceneProperty().removeListener(listener);
    }
    if (win.getScene() != null) {
      untrackExternalScene(win.getScene());
    }
    if (fallbackPopup != null
        && fallbackPopup.isShowing()
        && fallbackPopup.getOwnerWindow() == win) {
      fallbackPopup.setVisible(KeyBoardPopup.Visibility.HIDE);
    }
  }

  private void trackExternalScene(Scene scene) {
    if (scene == null
        || scene == attachedScene
        || (fallbackPopup != null && scene == fallbackPopup.getScene())
        || externalSceneListeners.containsKey(scene)) {
      return;
    }
    scene.focusOwnerProperty().addListener(externalFocusListener);
    externalSceneListeners.put(scene, externalFocusListener);
  }

  private void untrackExternalScene(Scene scene) {
    ChangeListener<? super Node> listener = externalSceneListeners.remove(scene);
    if (listener != null) {
      scene.focusOwnerProperty().removeListener(listener);
    }
  }

  public boolean isVisible() {
    return bottomBar.isVisible();
  }

  public void show() {
    showFor(null);
  }

  public void showFor(TextInputControl textNode) {
    keyboard.timelines().stop();
    if (textNode != null) {
      Map<String, String> vkProps = FXOK.getVkProperties(textNode);
      if (vkProps.isEmpty()) {
        keyboard.setKeyboardType(KeyboardType.TEXT);
      } else {
        if (VK_STATE_DISABLED.equals(vkProps.get(VK_STATE))) {
          hide();
          return;
        }
        keyboard.setKeyboardType(vkProps.getOrDefault(VK_TYPE, VK_TYPE_TEXT));
        if (vkProps.containsKey(VK_LOCALE)) {
          keyboard.switchLocale(Locale.forLanguageTag(vkProps.get(VK_LOCALE)));
        }
      }
    }

    if (!bottomBar.isVisible()) {
      bottomBar.setManaged(true);
      bottomBar.setVisible(true);
      playFade(true);
    }

    if (textNode != null) {
      Platform.runLater(() -> ensureVisible(textNode));
    }
  }

  public void hide() {
    keyboard.timelines().stop();
    if (!bottomBar.isVisible()) {
      return;
    }
    playFade(false);
  }

  private void ensureVisible(Node node) {
    if (scrollPane == null || scrollPane.getContent() == null || node.getScene() == null) {
      return;
    }
    Node content = scrollPane.getContent();
    Bounds viewportBounds = scrollPane.getViewportBounds();
    Bounds contentBounds = content.getBoundsInLocal();
    double viewportH = viewportBounds.getHeight();
    double contentH = contentBounds.getHeight();
    if (viewportH <= 0 || contentH <= viewportH) {
      return;
    }

    Bounds nodeInContent = content.sceneToLocal(node.localToScene(node.getBoundsInLocal()));
    if (nodeInContent == null) {
      return;
    }
    double scrollableH = contentH - viewportH;
    double currentTop = scrollPane.getVvalue() * scrollableH;
    double currentBottom = currentTop + viewportH;

    double targetMinY = Math.max(0, nodeInContent.getMinY() - SCROLL_MARGIN);
    double targetMaxY = Math.min(contentH, nodeInContent.getMaxY() + SCROLL_MARGIN);

    if (targetMinY < currentTop) {
      scrollPane.setVvalue(targetMinY / scrollableH);
    } else if (targetMaxY > currentBottom) {
      scrollPane.setVvalue(Math.min(1.0, (targetMaxY - viewportH) / scrollableH));
    }
  }

  private void playFade(boolean show) {
    if (fadeAnimation != null) {
      fadeAnimation.stop();
    } else {
      fadeAnimation = new FadeTransition(Duration.millis(120), bottomBar);
      fadeAnimation.setOnFinished(e -> {
        if (fadeAnimation.getToValue() == 0.0) {
          bottomBar.setVisible(false);
          bottomBar.setManaged(false);
        }
      });
    }
    fadeAnimation.setFromValue(show ? 0.0 : 1.0);
    fadeAnimation.setToValue(show ? 1.0 : 0.0);
    fadeAnimation.playFromStart();
  }

  private static TextInputControl findTextInputControl(Parent parent) {
    for (Node child : parent.getChildrenUnmodifiable()) {
      if (child instanceof TextInputControl textInput) {
        return textInput;
      }
    }
    return null;
  }
}
