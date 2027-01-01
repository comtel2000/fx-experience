/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.ime;

import java.net.URL;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.comtel2000.keyboard.core.CompositionResult;
import org.comtel2000.keyboard.core.DefaultLayer;
import org.comtel2000.keyboard.core.InputMethodEngine;
import org.comtel2000.keyboard.core.KeyboardType;

/** Pure-Java Korean Hangul 2-Bulsik algorithmic Jamo composer ({@code U+AC00}..{@code U+D7A3}). */
public class KoreanHangulEngine implements InputMethodEngine {

  private static final int HANGUL_BASE = 0xAC00;
  private static final String CHOSEONG = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ";
  private static final String JUNGSEONG = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ";
  private static final String JONGSEONG = "\0ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ";

  private static final Map<Long, Integer> COMPOUND_VOWEL =
      Map.of(
          pair(8, 0), 9, // ㅗ + ㅏ = ㅘ
          pair(8, 1), 10, // ㅗ + ㅐ = ㅙ
          pair(8, 20), 11, // ㅗ + ㅣ = ㅚ
          pair(13, 4), 14, // ㅜ + ㅓ = ㅝ
          pair(13, 5), 15, // ㅜ + ㅔ = ㅞ
          pair(13, 20), 16, // ㅜ + ㅣ = ㅟ
          pair(18, 20), 19 // ㅡ + ㅣ = ㅢ
          );

  private static final Map<Long, Integer> COMPOUND_JONG =
      Map.ofEntries(
          Map.entry(pair(1, 19), 3), // ㄱ + ㅅ = ㄳ
          Map.entry(pair(4, 22), 5), // ㄴ + ㅈ = ㄵ
          Map.entry(pair(4, 27), 6), // ㄴ + ㅎ = ㄶ
          Map.entry(pair(8, 1), 9), // ㄹ + ㄱ = ㄺ
          Map.entry(pair(8, 16), 10), // ㄹ + ㅁ = ㄻ
          Map.entry(pair(8, 17), 11), // ㄹ + ㅂ = ㄼ
          Map.entry(pair(8, 19), 12), // ㄹ + ㅅ = ㄽ
          Map.entry(pair(8, 25), 13), // ㄹ + ㅌ = ㄾ
          Map.entry(pair(8, 26), 14), // ㄹ + ㅍ = ㄿ
          Map.entry(pair(8, 27), 15), // ㄹ + ㅎ = ㅀ
          Map.entry(pair(17, 19), 18) // ㅂ + ㅅ = ㅄ
          );

  private int cho = -1;
  private int jung = -1;
  private int jong = 0;

  @Override
  public Locale getLocale() {
    return Locale.KOREAN;
  }

  @Override
  public CompositionResult processKey(int codePoint) {
    char ch = (char) codePoint;
    int choIdx = CHOSEONG.indexOf(ch);
    int jungIdx = JUNGSEONG.indexOf(ch);
    if (choIdx < 0 && jungIdx < 0) {
      String committed = commitAll();
      if (!committed.isEmpty()) {
        return new CompositionResult("", List.of(), committed + ch, true);
      }
      return CompositionResult.UNHANDLED;
    }

    StringBuilder committed = new StringBuilder();
    if (choIdx >= 0) {
      if (cho < 0) {
        cho = choIdx;
      } else if (jung < 0) {
        committed.append(currentText());
        cho = choIdx;
      } else if (jong == 0) {
        int j = JONGSEONG.indexOf(ch);
        if (j > 0) {
          jong = j;
        } else {
          committed.append(currentText());
          cho = choIdx;
          jung = -1;
          jong = 0;
        }
      } else {
        int j2 = JONGSEONG.indexOf(ch);
        Integer combined = j2 > 0 ? COMPOUND_JONG.get(pair(jong, j2)) : null;
        if (combined != null) {
          jong = combined;
        } else {
          committed.append(currentText());
          cho = choIdx;
          jung = -1;
          jong = 0;
        }
      }
    } else {
      // Vowel (jungIdx)
      if (cho < 0) {
        committed.append(ch);
      } else if (jung < 0) {
        jung = jungIdx;
      } else if (jong == 0) {
        Integer combined = COMPOUND_VOWEL.get(pair(jung, jungIdx));
        if (combined != null) {
          jung = combined;
        } else {
          committed.append(currentText());
          cho = -1;
          jung = -1;
          committed.append(ch);
        }
      } else {
        // Split jongseong into next syllable's choseong
        int[] split = splitJong(jong);
        jong = split[0];
        committed.append(currentText());
        char moved = JONGSEONG.charAt(split[1]);
        cho = CHOSEONG.indexOf(moved);
        jung = jungIdx;
        jong = 0;
      }
    }

    String comp = currentText();
    return new CompositionResult(
        comp, comp.isEmpty() ? List.of() : List.of(comp), committed.toString(), true);
  }

  @Override
  public CompositionResult backspace() {
    if (cho < 0) {
      return CompositionResult.UNHANDLED;
    }
    if (jong > 0) {
      int[] split = splitJong(jong);
      jong = split[0];
    } else if (jung >= 0) {
      int uncombined = uncombineVowel(jung);
      jung = uncombined;
    } else {
      cho = -1;
    }
    String comp = currentText();
    return new CompositionResult(comp, comp.isEmpty() ? List.of() : List.of(comp), "", true);
  }

  @Override
  public String commitAll() {
    String text = currentText();
    reset();
    return text;
  }

  @Override
  public void reset() {
    cho = -1;
    jung = -1;
    jong = 0;
  }

  @Override
  public Map<KeyboardType, URL> resolveLayouts(DefaultLayer layer) {
    String base =
        "/org/comtel2000/keyboard/ime/layer/" + layer.name().toLowerCase(Locale.ENGLISH) + "/ko/";
    Map<KeyboardType, URL> urls = new EnumMap<>(KeyboardType.class);
    putIfPresent(urls, KeyboardType.TEXT, base + "kb-layout.xml");
    putIfPresent(urls, KeyboardType.TEXT_SHIFT, base + "kb-layout-shift.xml");
    putIfPresent(urls, KeyboardType.SYMBOL, base + "kb-layout-sym.xml");
    putIfPresent(urls, KeyboardType.SYMBOL_SHIFT, base + "kb-layout-sym-shift.xml");
    return urls;
  }

  private void putIfPresent(Map<KeyboardType, URL> urls, KeyboardType type, String path) {
    URL url = KoreanHangulEngine.class.getResource(path);
    if (url != null) {
      urls.put(type, url);
    }
  }

  private String currentText() {
    if (cho < 0) {
      return "";
    }
    if (jung < 0) {
      return String.valueOf(CHOSEONG.charAt(cho));
    }
    int code = HANGUL_BASE + (cho * 21 * 28) + (jung * 28) + jong;
    return String.valueOf((char) code);
  }

  private static int[] splitJong(int j) {
    for (Map.Entry<Long, Integer> e : COMPOUND_JONG.entrySet()) {
      if (e.getValue() == j) {
        long k = e.getKey();
        return new int[] {(int) (k >> 16), (int) (k & 0xFFFF)};
      }
    }
    return new int[] {0, j};
  }

  private static int uncombineVowel(int v) {
    for (Map.Entry<Long, Integer> e : COMPOUND_VOWEL.entrySet()) {
      if (e.getValue() == v) {
        return (int) (e.getKey() >> 16);
      }
    }
    return -1;
  }

  private static long pair(int a, int b) {
    return ((long) a << 16) | (b & 0xFFFFL);
  }
}
