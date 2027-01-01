/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.swing.control;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsConfiguration;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.beans.PropertyChangeListener;
import java.util.Locale;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.text.JTextComponent;
import org.comtel2000.keyboard.core.IRobot;
import org.comtel2000.keyboard.core.KeyboardTheme;
import org.comtel2000.keyboard.core.KeyboardType;
import org.comtel2000.keyboard.core.VkProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Integrates a {@link SwingKeyboardPane} into a Swing {@link RootPaneContainer} (such as {@code
 * JFrame} or {@code JDialog}) as a centered bottom-docked panel that never covers input fields and
 * automatically scrolls the focused control into view.
 */
public class DockedKeyboard {

  private static final Logger logger = LoggerFactory.getLogger(DockedKeyboard.class);
  private static final int SCROLL_MARGIN = 12;
  private static final int POPUP_OFFSET = 4;
  private static final Color BAR_BG = new Color(0x56, 0x57, 0x59);
  private static final Color BAR_TOP_BORDER = new Color(0x46, 0x47, 0x49);
  private static final Color LIGHT_BAR_BG = new Color(0xE5, 0xE7, 0xEB);
  private static final Color LIGHT_BAR_TOP_BORDER = new Color(0xCB, 0xD5, 0xE1);

  private final SwingKeyboardPane keyboard;
  private final JPanel bottomBar;
  private final JPanel wrapper;
  private JScrollPane scrollPane;
  private RootPaneContainer container;
  private Container originalContent;
  private boolean popupFallback = true;
  private KeyBoardWindow fallbackWindow;
  private JComboBox<?> activeComboBox;
  private JTextComponent activeComboEditor;

  private final PopupMenuListener comboPopupListener =
      new PopupMenuListener() {
        @Override
        public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
          hide();
          hideFallbackWindow();
        }

        @Override
        public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
          recoverIfFocused();
        }

        @Override
        public void popupMenuCanceled(PopupMenuEvent e) {
          recoverIfFocused();
        }

        private void recoverIfFocused() {
          SwingUtilities.invokeLater(() -> {
            if (activeComboBox != null
                && activeComboBox.isEditable()
                && !activeComboBox.isPopupVisible()
                && activeComboEditor != null
                && activeComboEditor.isFocusOwner()) {
              if (isInsideContent(activeComboEditor)) {
                hideFallbackWindow();
                showFor(activeComboEditor);
              } else if (popupFallback && !isInsideFallback(activeComboEditor)) {
                hide();
                showFallbackFor(activeComboEditor);
              }
            }
          });
        }
      };

  private void bindComboBox(JComboBox<?> combo, JTextComponent editor) {
    activeComboEditor = combo != null ? editor : null;
    if (activeComboBox == combo) {
      return;
    }
    if (activeComboBox != null) {
      activeComboBox.removePopupMenuListener(comboPopupListener);
    }
    activeComboBox = combo;
    if (activeComboBox != null) {
      activeComboBox.addPopupMenuListener(comboPopupListener);
    }
  }

  private final PropertyChangeListener focusOwnerListener =
      evt -> {
        if (!"permanentFocusOwner".equals(evt.getPropertyName())) {
          return;
        }
        if (evt.getOldValue() != evt.getNewValue()) {
          getKeyboard().resetComposition();
          if (fallbackWindow != null) {
            fallbackWindow.getKeyboardPane().resetComposition();
          }
        }
        Object newValue = evt.getNewValue();
        if (newValue instanceof JTextComponent textComp) {
          JComboBox<?> combo = textComp.getParent() instanceof JComboBox<?> cb ? cb : null;
          bindComboBox(combo, textComp);
          if (combo != null && combo.isPopupVisible()) {
            hide();
            hideFallbackWindow();
            return;
          }
          if (isInsideContent(textComp)) {
            hideFallbackWindow();
            showFor(textComp);
          } else if (popupFallback && !isInsideFallback(textComp)) {
            hide();
            showFallbackFor(textComp);
          }
        } else if (newValue instanceof Component comp) {
          bindComboBox(null, null);
          if (isInsideContent(comp)) {
            hideFallbackWindow();
            hide();
          } else if (!isInsideFallback(comp)) {
            hideFallbackWindow();
          }
        }
      };

  public DockedKeyboard(SwingKeyboardPane keyboard) {
    this.keyboard = Objects.requireNonNull(keyboard);
    this.keyboard.setOnKeyboardCloseButton(this::hide);

    this.bottomBar = new JPanel(new GridBagLayout());
    updateBottomBarTheme(this.keyboard.getTheme());
    this.bottomBar.add(this.keyboard);
    this.bottomBar.setVisible(false);

    this.wrapper = new JPanel(new BorderLayout());
    this.wrapper.add(this.bottomBar, BorderLayout.SOUTH);

    this.keyboard.addPropertyChangeListener(
        "theme",
        evt -> {
          KeyboardTheme nextTheme = (KeyboardTheme) evt.getNewValue();
          updateBottomBarTheme(nextTheme);
          if (fallbackWindow != null) {
            fallbackWindow.getKeyboardPane().setTheme(nextTheme);
          }
        });

    this.keyboard.setOnLayoutChanged(() -> {
      if (this.bottomBar.isVisible()) {
        this.bottomBar.revalidate();
        this.wrapper.revalidate();
        this.wrapper.repaint();
      }
    });
  }

  public static DockedKeyboard attach(RootPaneContainer container, SwingKeyboardPane keyboard) {
    return attach(container, keyboard, true);
  }

  public static DockedKeyboard attach(
      RootPaneContainer container, SwingKeyboardPane keyboard, boolean popupFallback) {
    DockedKeyboard docked = new DockedKeyboard(keyboard);
    docked.setPopupFallback(popupFallback);
    docked.attachTo(container);
    return docked;
  }

  public void attachTo(RootPaneContainer container) {
    Objects.requireNonNull(container);
    if (this.container == container) {
      return;
    }
    detach();
    this.container = container;

    Container currentContent = container.getContentPane();
    if (currentContent != wrapper) {
      this.originalContent = currentContent;
      if (currentContent instanceof JScrollPane existingScroll) {
        this.scrollPane = existingScroll;
      } else {
        this.scrollPane = new JScrollPane(currentContent);
        this.scrollPane.setBorder(null);
        this.scrollPane.setVerticalScrollBarPolicy(
            javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        this.scrollPane.setHorizontalScrollBarPolicy(
            javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
      }
      this.wrapper.add(this.scrollPane, BorderLayout.CENTER);
      container.setContentPane(this.wrapper);
      this.wrapper.revalidate();
    }

    KeyboardFocusManager.getCurrentKeyboardFocusManager()
        .addPropertyChangeListener("permanentFocusOwner", focusOwnerListener);
  }

  public void detach() {
    if (container == null) {
      return;
    }
    bindComboBox(null, null);
    hideFallbackWindow();
    KeyboardFocusManager.getCurrentKeyboardFocusManager()
        .removePropertyChangeListener("permanentFocusOwner", focusOwnerListener);
    if (originalContent != null && container.getContentPane() == wrapper) {
      wrapper.remove(scrollPane);
      container.setContentPane(originalContent);
    }
    container = null;
    originalContent = null;
    scrollPane = null;
  }

  public SwingKeyboardPane getKeyboard() {
    return keyboard;
  }

  public boolean isPopupFallback() {
    return popupFallback;
  }

  public void setPopupFallback(boolean popupFallback) {
    this.popupFallback = popupFallback;
    if (!popupFallback) {
      hideFallbackWindow();
    }
  }

  public KeyBoardWindow getFallbackWindow() {
    return fallbackWindow;
  }

  public void setFallbackWindow(KeyBoardWindow fallbackWindow) {
    if (this.fallbackWindow != null && this.fallbackWindow != fallbackWindow) {
      this.fallbackWindow.setVisible(false);
    }
    this.fallbackWindow = fallbackWindow;
  }

  public boolean isVisible() {
    return bottomBar.isVisible();
  }

  public void showFor(JTextComponent textComp) {
    if (textComp != null && !applyVkProperties(keyboard, textComp)) {
      hide();
      return;
    }

    if (!bottomBar.isVisible()) {
      bottomBar.setVisible(true);
      wrapper.revalidate();
      wrapper.repaint();
    }

    if (textComp != null) {
      SwingUtilities.invokeLater(() -> ensureVisible(textComp));
    }
  }

  public void hide() {
    if (!bottomBar.isVisible()) {
      return;
    }
    bottomBar.setVisible(false);
    wrapper.revalidate();
    wrapper.repaint();
  }

  private void showFallbackFor(JTextComponent textComp) {
    SwingUtilities.invokeLater(() -> {
      if (!popupFallback || textComp == null || !textComp.isShowing()) {
        return;
      }
      KeyBoardWindow window = getOrCreateFallbackWindow();
      if (!applyVkProperties(window.getKeyboardPane(), textComp)) {
        hideFallbackWindow();
        return;
      }
      window.pack();
      positionWindowForComponent(window, textComp);
      window.setVisible(true);
    });
  }

  private void updateBottomBarTheme(KeyboardTheme theme) {
    boolean light = theme == KeyboardTheme.LIGHT;
    bottomBar.setBackground(light ? LIGHT_BAR_BG : BAR_BG);
    bottomBar.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(
                1, 0, 0, 0, light ? LIGHT_BAR_TOP_BORDER : BAR_TOP_BORDER),
            new EmptyBorder(6, 8, 6, 8)));
    bottomBar.repaint();
  }

  private void hideFallbackWindow() {
    if (fallbackWindow != null && fallbackWindow.isVisible()) {
      fallbackWindow.setVisible(false);
    }
  }

  private KeyBoardWindow getOrCreateFallbackWindow() {
    if (fallbackWindow == null) {
      SwingKeyboardPane pane = new SwingKeyboardPane();
      pane.setLayer(keyboard.getLayer());
      pane.setLayerPath(keyboard.getLayerPath());
      pane.setLocaleSetting(keyboard.getLocaleSetting());
      pane.setTheme(keyboard.getTheme());
      pane.setScale(keyboard.getScale());
      pane.setSpaceKeyMove(keyboard.isSpaceKeyMove());
      pane.setCapsLock(keyboard.isCapsLock());
      for (IRobot robot : keyboard.getRobotHandler()) {
        pane.addRobotHandler(robot);
      }
      try {
        pane.load();
      } catch (Exception e) {
        logger.error("Failed to load fallback popup keyboard", e);
      }
      fallbackWindow = new KeyBoardWindow(pane);
    }
    return fallbackWindow;
  }

  private static boolean applyVkProperties(SwingKeyboardPane targetPane, JTextComponent textComp) {
    Object state = textComp.getDocument().getProperty(VkProperties.VK_STATE);
    if (VkProperties.VK_STATE_DISABLED.equals(state)) {
      return false;
    }
    Object type = textComp.getDocument().getProperty(VkProperties.VK_TYPE);
    targetPane.setKeyboardType(type != null ? String.valueOf(type) : KeyboardType.TEXT.name());
    Object locale = textComp.getDocument().getProperty(VkProperties.VK_LOCALE);
    if (locale != null) {
      targetPane.switchLocale(Locale.forLanguageTag(String.valueOf(locale)));
    }
    return true;
  }

  private static void positionWindowForComponent(KeyBoardWindow window, Component comp) {
    Point loc = comp.getLocationOnScreen();
    GraphicsConfiguration gc = comp.getGraphicsConfiguration();
    Rectangle screenBounds =
        gc != null ? gc.getBounds() : new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
    if (gc != null) {
      Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(gc);
      screenBounds =
          new Rectangle(
              screenBounds.x + insets.left,
              screenBounds.y + insets.top,
              screenBounds.width - insets.left - insets.right,
              screenBounds.height - insets.top - insets.bottom);
    }

    int x = Math.min(loc.x, screenBounds.x + screenBounds.width - window.getWidth());
    x = Math.max(screenBounds.x, x);
    int y = loc.y + comp.getHeight() + POPUP_OFFSET;
    if (y + window.getHeight() > screenBounds.y + screenBounds.height) {
      y = Math.max(screenBounds.y, loc.y - window.getHeight() - POPUP_OFFSET);
    }
    window.setLocation(x, y);
  }

  private void ensureVisible(JTextComponent textComp) {
    if (scrollPane == null || !textComp.isShowing()) {
      return;
    }
    Component view = scrollPane.getViewport().getView();
    if (!(view instanceof JComponent viewComp)) {
      return;
    }
    Rectangle rect =
        SwingUtilities.convertRectangle(textComp.getParent(), textComp.getBounds(), viewComp);
    rect.y = Math.max(0, rect.y - SCROLL_MARGIN);
    rect.height += SCROLL_MARGIN * 2;
    viewComp.scrollRectToVisible(rect);
  }

  private boolean isInsideContent(Component comp) {
    if (scrollPane == null || comp == null) {
      return false;
    }
    Component view = scrollPane.getViewport().getView();
    return view != null && SwingUtilities.isDescendingFrom(comp, view);
  }

  private boolean isInsideFallback(Component comp) {
    return fallbackWindow != null
        && comp != null
        && SwingUtilities.isDescendingFrom(comp, fallbackWindow);
  }
}
