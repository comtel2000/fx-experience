/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.xml;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import org.comtel2000.keyboard.core.DefaultLayer;
import org.comtel2000.keyboard.core.KeyboardLocaleManager;
import org.comtel2000.keyboard.core.KeyboardType;
import org.comtel2000.keyboard.core.StandardKeyCode;
import org.comtel2000.keyboard.model.KeyDefinition;
import org.comtel2000.keyboard.model.KeyboardLayout;
import org.comtel2000.keyboard.model.KeyboardRow;
import org.junit.jupiter.api.Test;

class KeyboardLayoutParserTest {

  @Test
  void parsesDefaultTeslaLayout() throws Exception {
    KeyboardLocaleManager manager = new KeyboardLocaleManager();
    manager.setLayer(DefaultLayer.DEFAULT);
    Map<KeyboardType, URL> layouts = manager.resolveLayouts(Locale.ENGLISH);

    URL textUrl = layouts.get(KeyboardType.TEXT);
    assertNotNull(textUrl);

    KeyboardLayout layout = new KeyboardLayoutParser().parse(textUrl);
    assertEquals(48.0, layout.keyWidth());
    assertEquals(44.0, layout.keyHeight());
    assertEquals(6.0, layout.horizontalGap());
    assertEquals(6.0, layout.verticalGap());
    assertEquals(4, layout.rows().size());

    var bottomRow = layout.rows().get(3);
    assertEquals("bottom", bottomRow.rowEdgeFlags());
    assertEquals(5, bottomRow.keys().size());
    KeyDefinition symKey = bottomRow.keys().get(0);
    assertEquals("123", symKey.keyLabel());
    assertEquals(StandardKeyCode.SYMBOL_DOWN, symKey.primaryCode());

    KeyDefinition spaceKey = bottomRow.keys().get(2);
    assertEquals(32, spaceKey.primaryCode());
    assertTrue(spaceKey.movable());
    assertTrue(spaceKey.repeatable());
  }

  @Test
  void parsesAllEmbeddedLayoutsAcrossLayersAndLocales() throws Exception {
    KeyboardLayoutParser parser = new KeyboardLayoutParser();
    for (DefaultLayer layer : DefaultLayer.values()) {
      KeyboardLocaleManager manager = new KeyboardLocaleManager();
      manager.setLayer(layer);
      Map<Locale, String> locales = manager.getAvailableLocales();
      assertFalse(locales.isEmpty(), "Expected locales for layer " + layer);

      for (Locale locale : locales.keySet()) {
        manager.setActiveLocale(null);
        Map<KeyboardType, URL> urls = manager.resolveLayouts(locale);
        assertFalse(urls.isEmpty(), "Expected layouts for " + layer + "/" + locale);
        for (Map.Entry<KeyboardType, URL> entry : urls.entrySet()) {
          KeyboardLayout layout = parser.parse(entry.getValue());
          assertEquals(48.0, layout.keyWidth(), "harmonized keyWidth for " + entry.getValue());
          assertEquals(44.0, layout.keyHeight(), "harmonized keyHeight for " + entry.getValue());
          assertEquals(6.0, layout.horizontalGap(), "harmonized hgap for " + entry.getValue());
          assertEquals(6.0, layout.verticalGap(), "harmonized vgap for " + entry.getValue());
          assertFalse(layout.rows().isEmpty(), "rows non-empty for " + entry.getValue());
          if (entry.getKey() == KeyboardType.TEXT
              || entry.getKey() == KeyboardType.TEXT_SHIFT
              || entry.getKey() == KeyboardType.SYMBOL
              || entry.getKey() == KeyboardType.SYMBOL_SHIFT) {
            long shiftCount =
                layout.rows().stream()
                    .flatMap(r -> r.keys().stream())
                    .filter(k -> k.primaryCode() == StandardKeyCode.SHIFT_DOWN)
                    .count();
            long tabCount =
                layout.rows().stream()
                    .flatMap(r -> r.keys().stream())
                    .filter(k -> k.primaryCode() == StandardKeyCode.TAB)
                    .count();
            assertTrue(shiftCount <= 1, "Expected at most 1 SHIFT key in " + entry.getValue());
            assertTrue(tabCount >= 1, "Expected TAB key in " + entry.getValue());
          }
          double expectedRowWidth = -1;
          for (KeyboardRow row : layout.rows()) {
            assertFalse(row.keys().isEmpty(), "row keys non-empty for " + entry.getValue());
            double rowWidth = (row.keys().size() - 1) * layout.horizontalGap();
            for (KeyDefinition key : row.keys()) {
              assertTrue(
                  key.isPlaceholder() ? key.keyWidth() >= 0 : key.keyWidth() > 0,
                  "invalid key width in " + entry.getValue());
              rowWidth += key.keyWidth();
            }
            if (expectedRowWidth < 0) {
              expectedRowWidth = rowWidth;
            } else {
              assertEquals(
                  expectedRowWidth, rowWidth, 0.001, "row width mismatch in " + entry.getValue());
            }
          }
        }
      }
    }
  }

  @Test
  void resolvesLocaleSpecificLayoutsWithoutDoubleSlashes() throws Exception {
    for (DefaultLayer layer : DefaultLayer.values()) {
      KeyboardLocaleManager manager = new KeyboardLocaleManager();
      manager.setLayer(layer);
      Map<Locale, String> locales = manager.getAvailableLocales();
      assertTrue(locales.containsKey(Locale.GERMAN));
      for (String path : locales.values()) {
        assertFalse(path.contains("//"), "Unexpected double slash in path: " + path);
      }

      for (String lang : new String[] {"de", "es", "fr", "pt", "it", "sv", "pl", "tr"}) {
        manager.setActiveLocale(null);
        Map<KeyboardType, URL> urls = manager.resolveLayouts(Locale.forLanguageTag(lang));
        URL textUrl = urls.get(KeyboardType.TEXT);
        assertNotNull(textUrl);
        String ext = textUrl.toExternalForm();
        assertTrue(
            ext.contains("/" + lang + "/kb-layout.xml"),
            "Expected locale-specific layout for " + lang + " but got " + ext);
        assertFalse(ext.contains("//" + lang), "Unexpected double slash in resolved URL: " + ext);
      }

      // Verify French AZERTY text and shift layouts include a/A, z/Z, q/Q, w/W
      manager.setActiveLocale(null);
      Map<KeyboardType, URL> frUrls = manager.resolveLayouts(Locale.FRENCH);
      KeyboardLayoutParser parser = new KeyboardLayoutParser();
      KeyboardLayout frText = parser.parse(frUrls.get(KeyboardType.TEXT));
      String frLowerLabels =
          frText.rows().stream()
              .flatMap(r -> r.keys().stream())
              .map(KeyDefinition::keyLabel)
              .filter(l -> l != null && l.length() == 1)
              .reduce("", String::concat);
      for (char c : new char[] {'a', 'z', 'q', 'w'}) {
        assertTrue(frLowerLabels.indexOf(c) >= 0, "Missing '" + c + "' in French TEXT " + layer);
      }
      KeyboardLayout frShift = parser.parse(frUrls.get(KeyboardType.TEXT_SHIFT));
      String frUpperLabels =
          frShift.rows().stream()
              .flatMap(r -> r.keys().stream())
              .map(KeyDefinition::keyLabel)
              .filter(l -> l != null && l.length() == 1)
              .reduce("", String::concat);
      for (char c : new char[] {'A', 'Z', 'Q', 'W'}) {
        assertTrue(
            frUpperLabels.indexOf(c) >= 0, "Missing '" + c + "' in French TEXT_SHIFT " + layer);
      }
    }
  }

  @Test
  void parsesHexCodesMultiKeysOutputTextAndPlaceholders() throws Exception {
    String xml =
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <Keyboard keyWidth="50" keyHeight="42" horizontalGap="4" verticalGap="6">
          <Row rowEdgeFlags="top">
            <Key codes="" keyWidth="15" />
            <Key codes="0x41,0xC4,0xC5" keyLabel="A" keyEdgeFlags="left" />
            <Key codes="64" keyOutputText="@gmail.com" movable="true" repeatable="true" sticky="true" />
          </Row>
        </Keyboard>
        """;

    KeyboardLayout layout =
        new KeyboardLayoutParser()
            .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));

    assertEquals(50.0, layout.keyWidth());
    assertEquals(42.0, layout.keyHeight());
    assertEquals(4.0, layout.horizontalGap());
    assertEquals(6.0, layout.verticalGap());
    assertEquals(1, layout.rows().size());

    KeyboardRow row = layout.rows().get(0);
    assertEquals("top", row.rowEdgeFlags());
    assertEquals(3, row.keys().size());

    KeyDefinition placeholder = row.keys().get(0);
    assertTrue(placeholder.isPlaceholder());
    assertEquals(15.0, placeholder.keyWidth());

    KeyDefinition multi = row.keys().get(1);
    assertFalse(multi.isPlaceholder());
    assertTrue(multi.isMultiKey());
    assertArrayEquals(new int[] {0x41, 0xC4, 0xC5}, multi.codes());
    assertEquals("left", multi.keyEdgeFlags());

    KeyDefinition outputKey = row.keys().get(2);
    assertEquals("@gmail.com", outputKey.keyOutputText());
    assertTrue(outputKey.movable());
    assertTrue(outputKey.repeatable());
    assertTrue(outputKey.sticky());
  }

  @Test
  void throwsOnMalformedXml() {
    String invalidXml = "<Keyboard><Row><Key codes=\"65\"></Keyboard>";
    assertThrows(
        IOException.class,
        () ->
            new KeyboardLayoutParser()
                .parse(new ByteArrayInputStream(invalidXml.getBytes(StandardCharsets.UTF_8))));

    String unknownTag = "<Keyboard><Row><Unknown codes=\"65\" /></Row></Keyboard>";
    assertThrows(
        IOException.class,
        () ->
            new KeyboardLayoutParser()
                .parse(new ByteArrayInputStream(unknownTag.getBytes(StandardCharsets.UTF_8))));
  }

  @Test
  void validatesAllEmbeddedLayoutsAgainstXsd() throws Exception {
    URL xsdUrl =
        KeyboardLocaleManager.class.getResource(
            "/org/comtel2000/keyboard/core/layer/kb-layout.xsd");
    assertNotNull(xsdUrl);
    SchemaFactory schemaFactory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
    Schema schema = schemaFactory.newSchema(xsdUrl);
    Validator validator = schema.newValidator();

    for (DefaultLayer layer : DefaultLayer.values()) {
      KeyboardLocaleManager manager = new KeyboardLocaleManager();
      manager.setLayer(layer);
      for (Locale locale : manager.getAvailableLocales().keySet()) {
        manager.setActiveLocale(null);
        for (URL xmlUrl : manager.resolveLayouts(locale).values()) {
          try (var stream = xmlUrl.openStream()) {
            validator.validate(new StreamSource(stream, xmlUrl.toExternalForm()));
          }
        }
      }
    }
  }

  @Test
  void resolvesMultipleLocalesWithoutJavaFx() throws Exception {
    KeyboardLocaleManager manager = new KeyboardLocaleManager();
    manager.setLayer(DefaultLayer.DEFAULT);
    var locales = manager.getAvailableLocales();
    assertFalse(locales.isEmpty());
    assertTrue(locales.containsKey(Locale.ENGLISH));
    assertTrue(locales.containsKey(Locale.GERMAN));
  }
}
