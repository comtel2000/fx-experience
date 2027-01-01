/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.ime;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.comtel2000.keyboard.core.CompositionResult;
import org.comtel2000.keyboard.core.InputMethodEngine;

/**
 * Pure-Java Japanese Romaji-to-Hiragana/Katakana input engine offering both Hiragana and Katakana
 * candidates in the composition bar.
 */
public class JapaneseKanaEngine implements InputMethodEngine {

  private static final Map<String, String> ROMAJI_TO_HIRAGANA = new LinkedHashMap<>();

  static {
    String[][] table = {
      {"kya", "きゃ"},
      {"kyu", "きゅ"},
      {"kyo", "きょ"},
      {"sha", "しゃ"},
      {"shu", "しゅ"},
      {"sho", "しょ"},
      {"sya", "しゃ"},
      {"syu", "しゅ"},
      {"syo", "しょ"},
      {"cha", "ちゃ"},
      {"chu", "ちゅ"},
      {"cho", "ちょ"},
      {"tya", "ちゃ"},
      {"tyu", "ちゅ"},
      {"tyo", "ちょ"},
      {"nya", "にゃ"},
      {"nyu", "にゅ"},
      {"nyo", "にょ"},
      {"hya", "ひゃ"},
      {"hyu", "ひゅ"},
      {"hyo", "ひょ"},
      {"mya", "みゃ"},
      {"myu", "みゅ"},
      {"myo", "みょ"},
      {"rya", "りゃ"},
      {"ryu", "りゅ"},
      {"ryo", "りょ"},
      {"gya", "ぎゃ"},
      {"gyu", "ぎゅ"},
      {"gyo", "ぎょ"},
      {"ja", "じゃ"},
      {"ju", "じゅ"},
      {"jo", "じょ"},
      {"jya", "じゃ"},
      {"jyu", "じゅ"},
      {"jyo", "じょ"},
      {"bya", "びゃ"},
      {"byu", "びゅ"},
      {"byo", "びょ"},
      {"pya", "ぴゃ"},
      {"pyu", "ぴゅ"},
      {"pyo", "ぴょ"},
      {"shi", "し"},
      {"chi", "ち"},
      {"tsu", "つ"},
      {"fu", "ふ"},
      {"ka", "か"},
      {"ki", "き"},
      {"ku", "く"},
      {"ke", "け"},
      {"ko", "こ"},
      {"sa", "さ"},
      {"si", "し"},
      {"su", "す"},
      {"se", "せ"},
      {"so", "そ"},
      {"ta", "た"},
      {"ti", "ち"},
      {"tu", "つ"},
      {"te", "て"},
      {"to", "と"},
      {"na", "な"},
      {"ni", "に"},
      {"nu", "ぬ"},
      {"ne", "ね"},
      {"no", "の"},
      {"ha", "は"},
      {"hi", "ひ"},
      {"hu", "ふ"},
      {"he", "へ"},
      {"ho", "ほ"},
      {"ma", "ま"},
      {"mi", "み"},
      {"mu", "む"},
      {"me", "め"},
      {"mo", "も"},
      {"ya", "や"},
      {"yu", "ゆ"},
      {"yo", "よ"},
      {"ra", "ら"},
      {"ri", "り"},
      {"ru", "る"},
      {"re", "れ"},
      {"ro", "ろ"},
      {"wa", "わ"},
      {"wi", "うぃ"},
      {"we", "うぇ"},
      {"wo", "を"},
      {"ga", "が"},
      {"gi", "ぎ"},
      {"gu", "ぐ"},
      {"ge", "げ"},
      {"go", "ご"},
      {"za", "ざ"},
      {"zi", "じ"},
      {"ji", "じ"},
      {"zu", "ず"},
      {"ze", "ぜ"},
      {"zo", "ぞ"},
      {"da", "だ"},
      {"di", "ぢ"},
      {"du", "づ"},
      {"de", "で"},
      {"do", "ど"},
      {"ba", "ば"},
      {"bi", "び"},
      {"bu", "ぶ"},
      {"be", "べ"},
      {"bo", "ぼ"},
      {"pa", "ぱ"},
      {"pi", "ぴ"},
      {"pu", "ぷ"},
      {"pe", "ぺ"},
      {"po", "ぽ"},
      {"nn", "ん"},
      {"a", "あ"},
      {"i", "い"},
      {"u", "う"},
      {"e", "え"},
      {"o", "お"}
    };
    for (String[] row : table) {
      ROMAJI_TO_HIRAGANA.put(row[0], row[1]);
    }
  }

  private final StringBuilder kanaBuffer = new StringBuilder();
  private final StringBuilder romajiBuffer = new StringBuilder();

  @Override
  public Locale getLocale() {
    return Locale.JAPANESE;
  }

  @Override
  public CompositionResult processKey(int codePoint) {
    char ch = Character.toLowerCase((char) codePoint);
    if (ch < 'a' || ch > 'z') {
      if (ch == '-' && (kanaBuffer.length() > 0 || romajiBuffer.length() > 0)) {
        flushPendingN();
        kanaBuffer.append('ー');
        return currentState();
      }
      String committed = commitAll();
      if (!committed.isEmpty()) {
        return new CompositionResult("", List.of(), committed + (char) codePoint, true);
      }
      return CompositionResult.UNHANDLED;
    }

    romajiBuffer.append(ch);
    convertRomaji();
    return currentState();
  }

  @Override
  public CompositionResult backspace() {
    if (romajiBuffer.length() > 0) {
      romajiBuffer.deleteCharAt(romajiBuffer.length() - 1);
      return currentState();
    }
    if (kanaBuffer.length() > 0) {
      kanaBuffer.deleteCharAt(kanaBuffer.length() - 1);
      return currentState();
    }
    return CompositionResult.UNHANDLED;
  }

  @Override
  public String commitAll() {
    flushPendingN();
    String result = kanaBuffer.toString() + romajiBuffer;
    reset();
    return result;
  }

  @Override
  public void reset() {
    kanaBuffer.setLength(0);
    romajiBuffer.setLength(0);
  }

  private void flushPendingN() {
    if ("n".contentEquals(romajiBuffer)) {
      kanaBuffer.append('ん');
      romajiBuffer.setLength(0);
    }
  }

  private void convertRomaji() {
    while (romajiBuffer.length() > 0) {
      String r = romajiBuffer.toString();
      String exact = ROMAJI_TO_HIRAGANA.get(r);
      if (exact != null) {
        kanaBuffer.append(exact);
        romajiBuffer.setLength(0);
        return;
      }
      if (r.length() == 2 && r.charAt(0) == 'n' && r.charAt(1) != 'y' && !isVowel(r.charAt(1))) {
        kanaBuffer.append('ん');
        romajiBuffer.deleteCharAt(0);
        continue;
      }
      if (r.length() >= 2 && r.charAt(0) == r.charAt(1) && r.charAt(0) != 'n') {
        kanaBuffer.append('っ');
        romajiBuffer.deleteCharAt(0);
        continue;
      }
      if (isPrefixOfAny(r)) {
        return;
      }
      kanaBuffer.append(romajiBuffer.charAt(0));
      romajiBuffer.deleteCharAt(0);
    }
  }

  private CompositionResult currentState() {
    String composing = kanaBuffer.toString() + romajiBuffer;
    if (composing.isEmpty()) {
      return CompositionResult.EMPTY;
    }
    String trailingHira = "n".contentEquals(romajiBuffer) ? "ん" : romajiBuffer.toString();
    String trailingKata = "n".contentEquals(romajiBuffer) ? "ン" : romajiBuffer.toString();
    String hira = kanaBuffer.toString() + trailingHira;
    String kata = toKatakana(kanaBuffer.toString()) + trailingKata;
    List<String> candidates = kata.equals(hira) ? List.of(hira) : List.of(hira, kata);
    return new CompositionResult(composing, candidates, "", true);
  }

  private static boolean isPrefixOfAny(String s) {
    for (String key : ROMAJI_TO_HIRAGANA.keySet()) {
      if (key.startsWith(s)) {
        return true;
      }
    }
    return false;
  }

  private static boolean isVowel(char c) {
    return c == 'a' || c == 'i' || c == 'u' || c == 'e' || c == 'o';
  }

  private static String toKatakana(String hiragana) {
    StringBuilder sb = new StringBuilder(hiragana.length());
    for (int i = 0; i < hiragana.length(); i++) {
      char c = hiragana.charAt(i);
      if (c >= '\u3041' && c <= '\u3096') {
        sb.append((char) (c + 0x60));
      } else {
        sb.append(c);
      }
    }
    return sb.toString();
  }
}
