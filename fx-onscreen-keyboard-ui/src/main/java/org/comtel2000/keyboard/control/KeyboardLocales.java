/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.control;

import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import org.comtel2000.keyboard.core.KeyboardLocaleManager;

class KeyboardLocales implements Supplier<Map<Locale, String>> {

  private final KeyboardLocaleManager localeManager;

  KeyboardLocales(KeyboardLocaleManager localeManager) {
    this.localeManager = localeManager;
  }

  @Override
  public Map<Locale, String> get() {
    return localeManager.getAvailableLocales();
  }

  void reset() {
    localeManager.reset();
  }
}
