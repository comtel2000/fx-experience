/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.ime;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.comtel2000.keyboard.core.CompositionResult;
import org.comtel2000.keyboard.core.InputMethodEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Pure-Java Chinese Pinyin-to-Hanzi input engine backed by an embedded frequency-ordered Pinyin
 * dictionary resource ({@code pinyin.txt}).
 */
public class ChinesePinyinEngine implements InputMethodEngine {

  private static final Logger logger = LoggerFactory.getLogger(ChinesePinyinEngine.class);
  private static final String DICT_RESOURCE = "/org/comtel2000/keyboard/ime/pinyin.txt";
  private static final Map<String, List<String>> PINYIN_MAP = loadDictionary();

  private final StringBuilder pinyinBuffer = new StringBuilder();

  @Override
  public Locale getLocale() {
    return Locale.CHINESE;
  }

  @Override
  public CompositionResult processKey(int codePoint) {
    char ch = Character.toLowerCase((char) codePoint);
    if (ch < 'a' || ch > 'z') {
      String committed = commitAll();
      if (!committed.isEmpty()) {
        return new CompositionResult("", List.of(), committed + (char) codePoint, true);
      }
      return CompositionResult.UNHANDLED;
    }
    pinyinBuffer.append(ch);
    return currentState();
  }

  @Override
  public CompositionResult backspace() {
    if (pinyinBuffer.length() == 0) {
      return CompositionResult.UNHANDLED;
    }
    pinyinBuffer.deleteCharAt(pinyinBuffer.length() - 1);
    return currentState();
  }

  @Override
  public String commitAll() {
    if (pinyinBuffer.length() == 0) {
      return "";
    }
    List<String> candidates = lookupCandidates(pinyinBuffer.toString());
    String committed = candidates.isEmpty() ? pinyinBuffer.toString() : candidates.get(0);
    reset();
    return committed;
  }

  @Override
  public void reset() {
    pinyinBuffer.setLength(0);
  }

  private CompositionResult currentState() {
    String py = pinyinBuffer.toString();
    if (py.isEmpty()) {
      return CompositionResult.EMPTY;
    }
    return new CompositionResult(py, lookupCandidates(py), "", true);
  }

  private static List<String> lookupCandidates(String pinyin) {
    List<String> exact = PINYIN_MAP.get(pinyin);
    if (exact != null) {
      return exact;
    }
    List<String> prefixMatches = new ArrayList<>();
    for (Map.Entry<String, List<String>> entry : PINYIN_MAP.entrySet()) {
      if (entry.getKey().startsWith(pinyin)) {
        for (String hanzi : entry.getValue()) {
          if (!prefixMatches.contains(hanzi)) {
            prefixMatches.add(hanzi);
          }
          if (prefixMatches.size() >= 12) {
            return prefixMatches;
          }
        }
      }
    }
    return prefixMatches;
  }

  private static Map<String, List<String>> loadDictionary() {
    Map<String, List<String>> map = new LinkedHashMap<>();
    try (InputStream stream = ChinesePinyinEngine.class.getResourceAsStream(DICT_RESOURCE)) {
      if (stream == null) {
        logger.warn("Missing Pinyin dictionary resource: {}", DICT_RESOURCE);
        return Collections.emptyMap();
      }
      try (BufferedReader reader =
          new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
        String line;
        while ((line = reader.readLine()) != null) {
          String trimmed = line.trim();
          if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            continue;
          }
          int eq = trimmed.indexOf('=');
          if (eq <= 0 || eq >= trimmed.length() - 1) {
            continue;
          }
          String py = trimmed.substring(0, eq).trim();
          String chars = trimmed.substring(eq + 1).trim();
          List<String> list = new ArrayList<>(chars.length());
          for (int i = 0; i < chars.length(); i++) {
            list.add(String.valueOf(chars.charAt(i)));
          }
          map.put(py, Collections.unmodifiableList(list));
        }
      }
    } catch (IOException e) {
      logger.error("Failed to load Pinyin dictionary", e);
    }
    return Collections.unmodifiableMap(map);
  }
}
