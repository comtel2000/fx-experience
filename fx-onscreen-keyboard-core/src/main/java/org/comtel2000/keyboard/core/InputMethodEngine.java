/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.core;

import java.net.URL;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;

/**
 * Optional SPI for CJK and other compositional input method engines (loaded via {@link
 * java.util.ServiceLoader} from {@code fx-onscreen-keyboard-ime} or custom modules).
 */
public interface InputMethodEngine {

  /** Locale handled by this engine (e.g. {@code ko}, {@code ja}, {@code zh}). */
  Locale getLocale();

  /** Short label shown in locale switchers (e.g. {@code KO}, {@code JA}, {@code ZH}). */
  default String getDisplayLabel() {
    return getLocale().getLanguage().toUpperCase(Locale.ENGLISH);
  }

  /** Returns {@code true} if this engine handles the given locale. */
  default boolean supports(Locale locale) {
    return locale != null && getLocale().getLanguage().equalsIgnoreCase(locale.getLanguage());
  }

  /** Processes a character/code-point input and returns the updated composition state. */
  CompositionResult processKey(int codePoint);

  /** Handles backspace within the current composition buffer. */
  CompositionResult backspace();

  /** Commits and clears any active composition buffer, returning the committed text. */
  String commitAll();

  /** Clears any active composition without committing. */
  void reset();

  /**
   * Optional layout XML URLs provided by this IME module for the given {@link DefaultLayer}.
   * Returning an empty map falls back to the default English QWERTY layout.
   */
  default Map<KeyboardType, URL> resolveLayouts(DefaultLayer layer) {
    return Collections.emptyMap();
  }
}
