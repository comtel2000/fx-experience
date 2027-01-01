/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.model;

import java.util.List;

/**
 * Immutable keyboard layout model parsed from an XML layout file.
 *
 * @param keyWidth default key width
 * @param keyHeight default key height
 * @param horizontalGap horizontal gap between keys
 * @param verticalGap vertical gap between rows
 * @param rows ordered rows of keys
 */
public record KeyboardLayout(
    double keyWidth,
    double keyHeight,
    double horizontalGap,
    double verticalGap,
    List<KeyboardRow> rows) {

  public KeyboardLayout {
    rows = rows == null ? List.of() : List.copyOf(rows);
  }
}
