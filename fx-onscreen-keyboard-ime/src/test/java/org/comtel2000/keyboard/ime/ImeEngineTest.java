/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.ime;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URL;
import java.util.Locale;
import java.util.Map;
import org.comtel2000.keyboard.core.CompositionResult;
import org.comtel2000.keyboard.core.DefaultLayer;
import org.comtel2000.keyboard.core.KeyboardLocaleManager;
import org.comtel2000.keyboard.core.KeyboardType;
import org.comtel2000.keyboard.model.KeyboardLayout;
import org.comtel2000.keyboard.xml.KeyboardLayoutParser;
import org.junit.jupiter.api.Test;

class ImeEngineTest {

  @Test
  void koreanHangulCompositionAndSyllableSplit() {
    KoreanHangulEngine engine = new KoreanHangulEngine();
    assertTrue(engine.supports(Locale.KOREAN));
    assertTrue(engine.supports(Locale.KOREA));

    assertEquals("ㅎ", engine.processKey('ㅎ').composing());
    assertEquals("하", engine.processKey('ㅏ').composing());
    assertEquals("한", engine.processKey('ㄴ').composing());

    // Syllable split on next vowel: 한 + ㅏ -> commits 하, composes 나
    CompositionResult vowelSplit = engine.processKey('ㅏ');
    assertEquals("하", vowelSplit.committed());
    assertEquals("나", vowelSplit.composing());

    // Next consonant that cannot combine: 나 + ㄱ -> commits 나, composes ㄱ (or 한글)
    engine.reset();
    engine.processKey('ㅎ');
    engine.processKey('ㅏ');
    engine.processKey('ㄴ');
    CompositionResult split1 = engine.processKey('ㄱ');
    assertEquals("한", split1.committed());
    assertEquals("ㄱ", split1.composing());
    assertEquals("그", engine.processKey('ㅡ').composing());
    assertEquals("글", engine.processKey('ㄹ').composing());

    // Backspace decomposes 글 -> 그 -> ㄱ -> ""
    assertEquals("그", engine.backspace().composing());
    assertEquals("ㄱ", engine.backspace().composing());
    assertEquals("", engine.backspace().composing());
    assertFalse(engine.backspace().consumed());

    assertFalse(engine.resolveLayouts(DefaultLayer.DEFAULT).isEmpty());
    assertFalse(engine.resolveLayouts(DefaultLayer.NUMBLOCK).isEmpty());
  }

  @Test
  void japaneseKanaRomajiConversion() {
    JapaneseKanaEngine engine = new JapaneseKanaEngine();
    assertTrue(engine.supports(Locale.JAPANESE));

    assertEquals("k", engine.processKey('k').composing());
    CompositionResult ka = engine.processKey('a');
    assertEquals("か", ka.composing());
    assertTrue(ka.candidates().contains("か"));
    assertTrue(ka.candidates().contains("カ"));

    // Geminate consonant (っ) + nn (ん)
    engine.reset();
    engine.processKey('k');
    engine.processKey('i');
    engine.processKey('t');
    engine.processKey('t');
    CompositionResult kitte = engine.processKey('e');
    assertEquals("きって", kitte.composing());
    assertTrue(kitte.candidates().contains("キッテ"));

    engine.reset();
    engine.processKey('n');
    CompositionResult nn = engine.processKey('n');
    assertEquals("ん", nn.composing());
    assertEquals("ん", engine.commitAll());
    assertFalse(engine.backspace().consumed());

    // Trailing 'n' produces 'ん'/'ン' in candidates while keeping editable buffer for 'na' -> 'な'
    engine.reset();
    engine.processKey('k');
    engine.processKey('a');
    CompositionResult kan = engine.processKey('n');
    assertEquals("かn", kan.composing());
    assertEquals(java.util.List.of("かん", "カン"), kan.candidates());
    CompositionResult kana = engine.processKey('a');
    assertEquals("かな", kana.composing());
    assertEquals(java.util.List.of("かな", "カナ"), kana.candidates());
  }

  @Test
  void chinesePinyinLookupPrefixAndCommit() {
    ChinesePinyinEngine engine = new ChinesePinyinEngine();
    assertTrue(engine.supports(Locale.CHINESE));

    engine.processKey('n');
    CompositionResult ni = engine.processKey('i');
    assertEquals("ni", ni.composing());
    assertTrue(ni.candidates().contains("你"));

    // Backspace to "n" still yields prefix matches, then empty
    assertEquals("n", engine.backspace().composing());
    assertEquals("", engine.backspace().composing());
    assertFalse(engine.backspace().consumed());

    // Prefix matching & commitAll
    engine.processKey('z');
    engine.processKey('h');
    CompositionResult zho = engine.processKey('o');
    assertEquals("zho", zho.composing());
    assertFalse(zho.candidates().isEmpty());
    assertFalse(engine.commitAll().isEmpty());
  }

  @Test
  void localeManagerDiscoversImeLocales() throws Exception {
    KeyboardLocaleManager manager = new KeyboardLocaleManager();
    Map<Locale, String> locales = manager.getAvailableLocales();
    assertTrue(locales.containsKey(Locale.KOREAN));
    assertTrue(locales.containsKey(Locale.JAPANESE));
    assertTrue(locales.containsKey(Locale.CHINESE));

    Map<KeyboardType, URL> koLayouts = manager.resolveLayouts(Locale.KOREAN);
    assertTrue(koLayouts.containsKey(KeyboardType.TEXT));
    Map<KeyboardType, URL> jaLayouts = manager.resolveLayouts(Locale.JAPANESE);
    assertTrue(jaLayouts.containsKey(KeyboardType.TEXT));
    Map<KeyboardType, URL> zhLayouts = manager.resolveLayouts(Locale.CHINESE);
    assertTrue(zhLayouts.containsKey(KeyboardType.TEXT));
  }

  @Test
  void parsesAllKoreanLayoutsAcrossDefaultAndNumblockLayers() throws Exception {
    KoreanHangulEngine engine = new KoreanHangulEngine();
    KeyboardLayoutParser parser = new KeyboardLayoutParser();
    for (DefaultLayer layer : DefaultLayer.values()) {
      Map<KeyboardType, URL> layouts = engine.resolveLayouts(layer);
      assertFalse(layouts.isEmpty(), "Expected Korean XML layouts for layer " + layer);
      for (Map.Entry<KeyboardType, URL> entry : layouts.entrySet()) {
        KeyboardLayout parsed = parser.parse(entry.getValue());
        assertNotNull(parsed);
        assertFalse(parsed.rows().isEmpty(), "Empty rows in " + entry.getKey() + " / " + layer);
      }
    }
  }
}
