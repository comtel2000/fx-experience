/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.core;

/** Built-in visual themes for the on-screen keyboard. */
public enum KeyboardTheme {
  DARK("Dark"),
  LIGHT("Light");

  private final String displayName;

  KeyboardTheme(String displayName) {
    this.displayName = displayName;
  }

  public String getDisplayName() {
    return displayName;
  }

  @Override
  public String toString() {
    return displayName;
  }
}
