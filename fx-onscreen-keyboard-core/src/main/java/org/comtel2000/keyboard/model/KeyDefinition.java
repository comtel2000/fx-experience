/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.model;

import java.util.Arrays;
import org.comtel2000.keyboard.core.StandardKeyCode;

/**
 * Immutable definition of a single key parsed from an XML keyboard layout.
 *
 * @param codes key codes (empty array if placeholder)
 * @param keyLabel display label text
 * @param keyLabelStyle optional CSS/style class for the label
 * @param keyIconStyle optional CSS/style class for the icon
 * @param keyOutputText optional multi-character output text
 * @param keyWidth preferred key width
 * @param keyEdgeFlags optional edge alignment flag ("left" or "right")
 * @param movable whether dragging this key moves the keyboard
 * @param repeatable whether holding this key repeats the action
 * @param sticky whether this modifier key stays toggled
 */
public record KeyDefinition(
    int[] codes,
    String keyLabel,
    String keyLabelStyle,
    String keyIconStyle,
    String keyOutputText,
    double keyWidth,
    String keyEdgeFlags,
    boolean movable,
    boolean repeatable,
    boolean sticky) {

  public KeyDefinition {
    codes = codes == null ? new int[0] : Arrays.copyOf(codes, codes.length);
  }

  @Override
  public int[] codes() {
    return Arrays.copyOf(codes, codes.length);
  }

  public boolean isPlaceholder() {
    return codes.length == 0;
  }

  public int primaryCode() {
    return codes.length > 0 ? codes[0] : 0;
  }

  public boolean isMultiKey() {
    return codes.length > 1 || (codes.length == 1 && codes[0] == StandardKeyCode.LOCALE_SWITCH);
  }
}
