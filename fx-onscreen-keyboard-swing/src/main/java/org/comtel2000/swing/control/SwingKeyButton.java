/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.swing.control;

import static org.comtel2000.keyboard.xml.XmlHelper.FLAG_LEFT;
import static org.comtel2000.keyboard.xml.XmlHelper.FLAG_RIGHT;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.SwingConstants;
import org.comtel2000.keyboard.core.KeyboardTheme;
import org.comtel2000.keyboard.core.StandardKeyCode;
import org.comtel2000.keyboard.model.KeyDefinition;

/** Pure Swing key button styled to match the JavaFX {@code KeyboardButtonStyle.css} theme. */
public class SwingKeyButton extends JButton {

  private static final long serialVersionUID = 1L;

  private static final Color KEY_BG = new Color(0x7E, 0x80, 0x83);
  private static final Color KEY_HOVER_BG = new Color(0x8E, 0x90, 0x93);
  private static final Color KEY_PRESSED_BG = new Color(0x6D, 0x6F, 0x72);
  private static final Color FUNC_KEY_BG = new Color(0x65, 0x67, 0x6A);
  private static final Color FUNC_KEY_HOVER_BG = new Color(0x74, 0x76, 0x79);
  private static final Color FUNC_KEY_PRESSED_BG = new Color(0x58, 0x5A, 0x5D);
  private static final Color KEY_SHADOW = new Color(0x3A, 0x3B, 0x3D);
  private static final Color KEY_ACTIVE_BG = new Color(0x3E, 0x6A, 0xE1);
  private static final Color KEY_FG = new Color(0xFF, 0xFF, 0xFF);
  private static final Color SPACE_FG = new Color(0xB8, 0xBA, 0xBD);

  private static final Color LIGHT_KEY_BG = new Color(0xFF, 0xFF, 0xFF);
  private static final Color LIGHT_KEY_HOVER_BG = new Color(0xF8, 0xFA, 0xFC);
  private static final Color LIGHT_KEY_PRESSED_BG = new Color(0xE2, 0xE8, 0xF0);
  private static final Color LIGHT_FUNC_KEY_BG = new Color(0xD1, 0xD5, 0xDB);
  private static final Color LIGHT_FUNC_KEY_HOVER_BG = new Color(0xDC, 0xDF, 0xE4);
  private static final Color LIGHT_FUNC_KEY_PRESSED_BG = new Color(0xBF, 0xC5, 0xCD);
  private static final Color LIGHT_KEY_SHADOW = new Color(0xB8, 0xBE, 0xC7);
  private static final Color LIGHT_KEY_FG = new Color(0x3C, 0x40, 0x43);
  private static final Color LIGHT_SPACE_FG = new Color(0x80, 0x86, 0x8B);

  private enum IconKind {
    NONE,
    BACK_SPACE,
    SHIFT,
    SHIFT_ACTIVE,
    CLOSE,
    SPACE_MOVE,
    ZOOM_IN,
    ZOOM_OUT,
    ARROW_UP,
    ARROW_DOWN,
    ARROW_LEFT,
    ARROW_RIGHT
  }

  private int keyCode;
  private String keyText;
  private boolean movable;
  private boolean repeatable;
  private boolean sticky;
  private boolean stickyActive;
  private KeyboardTheme theme = KeyboardTheme.DARK;
  private final boolean functionKey;
  private final IconKind iconKind;
  private final double scale;
  private final Map<String, Integer> extKeyCodes = new LinkedHashMap<>();

  public SwingKeyButton(KeyDefinition def, Font baseFont, Font iconFont, double scale) {
    this.scale = scale;
    setFocusable(false);
    setRequestFocusEnabled(false);
    setBorderPainted(false);
    setContentAreaFilled(false);
    setFocusPainted(false);
    setOpaque(false);
    setMargin(new Insets(0, 2, 0, 2));
    setForeground(KEY_FG);
    setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

    this.movable = def.movable();
    this.repeatable = def.repeatable();
    this.sticky = def.sticky();
    this.keyCode = def.primaryCode();
    this.keyText = def.keyOutputText();
    this.functionKey = keyCode < 0;

    if (FLAG_LEFT.equals(def.keyEdgeFlags())) {
      setHorizontalAlignment(SwingConstants.LEFT);
    } else if (FLAG_RIGHT.equals(def.keyEdgeFlags())) {
      setHorizontalAlignment(SwingConstants.RIGHT);
    } else {
      setHorizontalAlignment(SwingConstants.CENTER);
    }

    String style = def.keyLabelStyle();
    String label = def.keyLabel();
    boolean isIconStyle = style != null && style.contains("font-fxkeyboard");
    this.iconKind =
        isIconStyle
            ? resolveIconKind(keyCode, label, movable)
            : resolveArrowIconKind(keyCode, label);

    if (iconKind != IconKind.NONE) {
      setText("");
    } else {
      if (label == null && keyCode > 0) {
        label = Character.toString((char) keyCode);
      }
      setText(label != null ? label : "");
      if (isIconStyle
          && iconFont != null
          && !getText().isEmpty()
          && iconFont.canDisplay(getText().charAt(0))) {
        setFont(iconFont.deriveFont((float) (15f * scale)));
      } else if (style != null && style.contains("small-style")) {
        Font f = baseFont.deriveFont(Font.BOLD, (float) (10.5f * scale));
        int availW = (int) Math.round(def.keyWidth() * scale) - 6;
        if (availW > 0 && !getText().isEmpty()) {
          float size = (float) (10.5f * scale);
          while (size > (float) (8.0 * scale)
              && getFontMetrics(f).stringWidth(getText()) > availW) {
            size -= 0.5f;
            f = baseFont.deriveFont(Font.BOLD, size);
          }
        }
        setFont(f);
      } else {
        setFont(baseFont.deriveFont(Font.PLAIN, (float) (14.5f * scale)));
      }
    }
  }

  private static IconKind resolveArrowIconKind(int code, String label) {
    if (label == null || label.length() != 1) {
      return IconKind.NONE;
    }
    return switch (code) {
      case StandardKeyCode.ARROW_UP -> IconKind.ARROW_UP;
      case StandardKeyCode.ARROW_DOWN -> IconKind.ARROW_DOWN;
      case StandardKeyCode.ARROW_LEFT -> IconKind.ARROW_LEFT;
      case StandardKeyCode.ARROW_RIGHT -> IconKind.ARROW_RIGHT;
      default -> IconKind.NONE;
    };
  }

  private static IconKind resolveIconKind(int code, String label, boolean movable) {
    return switch (code) {
      case StandardKeyCode.BACK_SPACE -> IconKind.BACK_SPACE;
      case StandardKeyCode.SHIFT_DOWN -> "J".equals(label) ? IconKind.SHIFT_ACTIVE : IconKind.SHIFT;
      case StandardKeyCode.CLOSE -> IconKind.CLOSE;
      case KeyEvent.VK_SPACE -> IconKind.SPACE_MOVE;
      case 0 -> movable ? IconKind.SPACE_MOVE : IconKind.NONE;
      case 43 -> IconKind.ZOOM_IN;
      case 45 -> IconKind.ZOOM_OUT;
      default -> IconKind.NONE;
    };
  }

  public int getKeyCode() {
    return keyCode;
  }

  public void setKeyCode(int keyCode) {
    this.keyCode = keyCode;
  }

  public String getKeyText() {
    return keyText;
  }

  public void setKeyText(String keyText) {
    this.keyText = keyText;
  }

  public boolean isMovable() {
    return movable;
  }

  public boolean isRepeatable() {
    return repeatable;
  }

  public boolean isSticky() {
    return sticky;
  }

  public boolean isStickyActive() {
    return stickyActive;
  }

  public void setStickyActive(boolean stickyActive) {
    this.stickyActive = stickyActive;
    updateForeground();
    repaint();
  }

  public KeyboardTheme getTheme() {
    return theme;
  }

  public void setTheme(KeyboardTheme theme) {
    this.theme = theme != null ? theme : KeyboardTheme.DARK;
    updateForeground();
    repaint();
  }

  private void updateForeground() {
    if (stickyActive || theme == KeyboardTheme.DARK) {
      setForeground(KEY_FG);
    } else {
      setForeground(LIGHT_KEY_FG);
    }
  }

  public void addExtKeyCode(int code, String label) {
    extKeyCodes.put(label, code);
  }

  public Map<String, Integer> getExtKeyCodes() {
    return extKeyCodes;
  }

  @Override
  protected void paintComponent(Graphics g) {
    Graphics2D g2 = (Graphics2D) g.create();
    try {
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      boolean light = theme == KeyboardTheme.LIGHT;
      Color bg;
      if (stickyActive) {
        bg = KEY_ACTIVE_BG;
      } else if (getModel().isPressed()) {
        if (light) {
          bg = functionKey ? LIGHT_FUNC_KEY_PRESSED_BG : LIGHT_KEY_PRESSED_BG;
        } else {
          bg = functionKey ? FUNC_KEY_PRESSED_BG : KEY_PRESSED_BG;
        }
      } else if (getModel().isRollover()) {
        if (light) {
          bg = functionKey ? LIGHT_FUNC_KEY_HOVER_BG : LIGHT_KEY_HOVER_BG;
        } else {
          bg = functionKey ? FUNC_KEY_HOVER_BG : KEY_HOVER_BG;
        }
      } else {
        if (light) {
          bg = functionKey ? LIGHT_FUNC_KEY_BG : LIGHT_KEY_BG;
        } else {
          bg = functionKey ? FUNC_KEY_BG : KEY_BG;
        }
      }
      int arc = (int) Math.round(12 * scale);
      int h = getHeight();
      g2.setColor(light ? LIGHT_KEY_SHADOW : KEY_SHADOW);
      g2.fillRoundRect(0, 1, getWidth(), Math.max(1, h - 1), arc, arc);
      g2.setColor(bg);
      g2.fillRoundRect(0, 0, getWidth(), Math.max(1, h - 1), arc, arc);

      if (iconKind != IconKind.NONE) {
        paintVectorIcon(g2);
      }
    } finally {
      g2.dispose();
    }
    super.paintComponent(g);
  }

  private void paintVectorIcon(Graphics2D g2) {
    int w = getWidth();
    int h = getHeight();
    int cx = w / 2;
    int cy = h / 2;
    boolean light = theme == KeyboardTheme.LIGHT;
    if (iconKind == IconKind.SPACE_MOVE) {
      g2.setColor(light ? LIGHT_SPACE_FG : SPACE_FG);
    } else {
      g2.setColor(stickyActive || !light ? KEY_FG : LIGHT_KEY_FG);
    }
    float strokeW = (float) Math.max(1.3, 1.6 * scale);
    g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

    switch (iconKind) {
      case BACK_SPACE -> {
        int bw = Math.min((int) Math.round(20 * scale), Math.max(10, w / 2));
        int bh = Math.min((int) Math.round(13 * scale), Math.max(8, h / 2));
        int tipW = Math.max(4, (int) Math.round(5 * scale));
        int left = cx - bw / 2;
        int right = cx + bw / 2;
        int top = cy - bh / 2;
        int bot = cy + bh / 2;
        Path2D box = new Path2D.Float();
        box.moveTo(left + tipW, top);
        box.lineTo(right, top);
        box.lineTo(right, bot);
        box.lineTo(left + tipW, bot);
        box.lineTo(left, cy);
        box.closePath();
        g2.draw(box);
        int xOff = Math.max(2, bh / 4);
        int xShift = Math.max(1, (int) Math.round(2 * scale));
        g2.drawLine(cx - xOff + xShift, cy - xOff, cx + xOff + xShift, cy + xOff);
        g2.drawLine(cx + xOff + xShift, cy - xOff, cx - xOff + xShift, cy + xOff);
      }
      case SHIFT, SHIFT_ACTIVE -> {
        int s = Math.min((int) Math.round(8 * scale), Math.max(5, h / 3));
        int stemTrim = Math.max(1, (int) Math.round(2 * scale));
        int baseGap = Math.max(1, (int) Math.round(1 * scale));
        Path2D arrow = new Path2D.Float();
        arrow.moveTo(cx, cy - s);
        arrow.lineTo(cx + s, cy);
        arrow.lineTo(cx + s / 2.0, cy);
        arrow.lineTo(cx + s / 2.0, cy + s - stemTrim);
        arrow.lineTo(cx - s / 2.0, cy + s - stemTrim);
        arrow.lineTo(cx - s / 2.0, cy);
        arrow.lineTo(cx - s, cy);
        arrow.closePath();
        if (iconKind == IconKind.SHIFT_ACTIVE) {
          g2.fill(arrow);
        } else {
          g2.draw(arrow);
        }
        g2.drawLine(cx - s / 2, cy + s + baseGap, cx + s / 2, cy + s + baseGap);
      }
      case CLOSE -> {
        int r = Math.min((int) Math.round(7 * scale), Math.max(5, h / 3));
        int yOff = Math.max(1, (int) Math.round(1 * scale));
        g2.draw(new Arc2D.Double(cx - r, cy - r + yOff, r * 2.0, r * 2.0, 130, 280, Arc2D.OPEN));
        g2.drawLine(cx, cy - r - yOff, cx, cy + yOff);
      }
      case SPACE_MOVE -> {
        int s = Math.min((int) Math.round(7 * scale), Math.max(5, Math.min(w, h) / 3));
        g2.drawLine(cx - s, cy, cx + s, cy);
        g2.drawLine(cx, cy - s, cx, cy + s);
        int tip = Math.max(2, s / 3);
        g2.drawLine(cx - s, cy, cx - s + tip, cy - tip);
        g2.drawLine(cx - s, cy, cx - s + tip, cy + tip);
        g2.drawLine(cx + s, cy, cx + s - tip, cy - tip);
        g2.drawLine(cx + s, cy, cx + s - tip, cy + tip);
        g2.drawLine(cx, cy - s, cx - tip, cy - s + tip);
        g2.drawLine(cx, cy - s, cx + tip, cy - s + tip);
        g2.drawLine(cx, cy + s, cx - tip, cy + s - tip);
        g2.drawLine(cx, cy + s, cx + tip, cy + s - tip);
      }
      case ZOOM_IN, ZOOM_OUT -> {
        int r = Math.min((int) Math.round(7 * scale), Math.max(4, Math.min(w, h) / 3));
        int shift = Math.max(1, (int) Math.round(2 * scale));
        int handle = Math.max(3, (int) Math.round(4 * scale));
        int plus = Math.max(2, (int) Math.round(3 * scale));
        int gx = cx - shift;
        int gy = cy - shift;
        g2.drawOval(gx - r, gy - r, r * 2, r * 2);
        g2.drawLine(gx + r - 1, gy + r - 1, gx + r + handle, gy + r + handle);
        g2.drawLine(gx - plus, gy, gx + plus, gy);
        if (iconKind == IconKind.ZOOM_IN) {
          g2.drawLine(gx, gy - plus, gx, gy + plus);
        }
      }
      case ARROW_UP, ARROW_DOWN, ARROW_LEFT, ARROW_RIGHT -> {
        int s = Math.min((int) Math.round(6 * scale), Math.max(4, Math.min(w, h) / 3));
        Path2D tri = new Path2D.Float();
        switch (iconKind) {
          case ARROW_UP -> {
            tri.moveTo(cx, cy - s);
            tri.lineTo(cx + s, cy + s - 1);
            tri.lineTo(cx - s, cy + s - 1);
          }
          case ARROW_DOWN -> {
            tri.moveTo(cx, cy + s);
            tri.lineTo(cx + s, cy - s + 1);
            tri.lineTo(cx - s, cy - s + 1);
          }
          case ARROW_LEFT -> {
            tri.moveTo(cx - s, cy);
            tri.lineTo(cx + s - 1, cy - s);
            tri.lineTo(cx + s - 1, cy + s);
          }
          case ARROW_RIGHT -> {
            tri.moveTo(cx + s, cy);
            tri.lineTo(cx - s + 1, cy - s);
            tri.lineTo(cx - s + 1, cy + s);
          }
          default -> {}
        }
        tri.closePath();
        g2.fill(tri);
      }
      case NONE -> {}
    }
  }
}
