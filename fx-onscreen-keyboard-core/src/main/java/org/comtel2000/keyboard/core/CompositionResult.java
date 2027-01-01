/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.core;

import java.util.List;

/**
 * Result of processing a key or backspace in an {@link InputMethodEngine}.
 *
 * @param composing current pre-edit buffer shown in the candidate bar
 * @param candidates ordered candidate strings for selection
 * @param committed text ready to be committed to the target input control (empty if none)
 * @param consumed whether the engine handled the key (if false, normal dispatch should occur)
 */
public record CompositionResult(
    String composing, List<String> candidates, String committed, boolean consumed) {

  public static final CompositionResult UNHANDLED = new CompositionResult("", List.of(), "", false);

  public static final CompositionResult EMPTY = new CompositionResult("", List.of(), "", true);
}
