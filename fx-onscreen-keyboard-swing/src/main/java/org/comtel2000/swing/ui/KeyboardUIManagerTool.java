/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.swing.ui;

import java.awt.Component;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.Locale;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.text.JTextComponent;
import org.comtel2000.keyboard.core.KeyboardType;
import org.comtel2000.keyboard.core.VkProperties;
import org.comtel2000.swing.control.KeyBoardWindow;
import org.comtel2000.swing.control.SwingKeyboardPane;

public class KeyboardUIManagerTool {

  private KeyboardUIManagerTool() {}

  private static void installKeyboardDefaults(FocusListener fl, MouseListener ml) {
    UIManager.put("TextFieldUI", KeyboardTextFieldUI.class.getName());
    UIManager.put("PasswordFieldUI", KeyboardPasswordFieldUI.class.getName());
    UIManager.put("TextAreaUI", KeyboardTextAreaUI.class.getName());
    UIManager.put("EditorPaneUI", KeyboardEditorPaneUI.class.getName());

    KeyboardTextFieldUI.setFocusListener(fl);
    KeyboardTextFieldUI.setMouseListener(ml);

    KeyboardPasswordFieldUI.setFocusListener(fl);
    KeyboardPasswordFieldUI.setMouseListener(ml);

    KeyboardTextAreaUI.setFocusListener(fl);
    KeyboardTextAreaUI.setMouseListener(ml);

    KeyboardEditorPaneUI.setFocusListener(fl);
    KeyboardEditorPaneUI.setMouseListener(ml);
  }

  public static void installKeyboardDefaults(EventCallback callback) {
    installKeyboardDefaults(
        createFocusListener(callback), createMouseDoubleClickListener(callback));
  }

  public static void installKeyboardDefaults(final KeyBoardWindow window) {
    SwingCallback callback = new SwingCallback(window);
    installKeyboardDefaults(
        createFocusListener(callback), createMouseDoubleClickListener(callback));
  }

  private static FocusListener createFocusListener(EventCallback c) {
    return new FocusListener() {
      @Override
      public void focusLost(FocusEvent e) {
        c.call(null, false);
      }

      @Override
      public void focusGained(FocusEvent e) {
        c.call(e.getComponent(), true);
      }
    };
  }

  private static MouseListener createMouseDoubleClickListener(EventCallback c) {
    return new MouseAdapter() {
      @Override
      public void mouseClicked(MouseEvent e) {
        if (e.getClickCount() == 2) {
          c.call(e.getComponent(), true);
        }
      }
    };
  }

  static class SwingCallback implements EventCallback {

    private final KeyBoardWindow window;
    private Component lastFocusOwner;
    private JComboBox<?> activeComboBox;
    private Component activeComboEditor;
    private final PopupMenuListener comboPopupListener =
        new PopupMenuListener() {
          @Override
          public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
            window.setVisible(false);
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
                callUI(activeComboEditor, true);
              }
            });
          }
        };

    SwingCallback(KeyBoardWindow window) {
      this.window = window;
    }

    @Override
    public void call(final Component comp, final boolean show) {
      SwingUtilities.invokeLater(() -> callUI(comp, show));
    }

    private void bindComboBox(JComboBox<?> combo, Component editor) {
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

    private void callUI(Component location, boolean show) {
      SwingKeyboardPane pane = window.getKeyboardPane();
      if (!show || location != lastFocusOwner) {
        pane.resetComposition();
        lastFocusOwner = show ? location : null;
      }
      if (show && location != null && location.isShowing()) {
        JComboBox<?> combo = location.getParent() instanceof JComboBox<?> cb ? cb : null;
        bindComboBox(combo, location);
        if (combo != null && combo.isPopupVisible()) {
          window.setVisible(false);
          return;
        }
        if (location instanceof JTextComponent textComponent) {
          Object state = textComponent.getDocument().getProperty(VkProperties.VK_STATE);
          if (VkProperties.VK_STATE_DISABLED.equals(state)) {
            window.setVisible(false);
            return;
          }
          Object type = textComponent.getDocument().getProperty(VkProperties.VK_TYPE);
          if (type != null) {
            pane.setKeyboardType(String.valueOf(type));
          } else {
            pane.setKeyboardType(KeyboardType.TEXT);
          }
          Object locale = textComponent.getDocument().getProperty(VkProperties.VK_LOCALE);
          if (locale != null) {
            pane.switchLocale(Locale.forLanguageTag(String.valueOf(locale)));
          }
        }
        window.pack();
        var loc = location.getLocationOnScreen();
        window.setLocation(loc.x, loc.y + location.getHeight());
        window.setVisible(true);
      } else if (!show) {
        bindComboBox(null, null);
        window.setVisible(false);
      }
    }
  }
}
