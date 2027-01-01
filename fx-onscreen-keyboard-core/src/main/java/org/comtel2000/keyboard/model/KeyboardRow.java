/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.model;

import java.util.List;

/**
 * Immutable definition of a keyboard row parsed from an XML keyboard layout.
 *
 * @param rowEdgeFlags optional vertical alignment flag
 * @param keys ordered keys in this row
 */
public record KeyboardRow(String rowEdgeFlags, List<KeyDefinition> keys) {

  public KeyboardRow {
    keys = keys == null ? List.of() : List.copyOf(keys);
  }
}
