/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.xml;

import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_CODES;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_H_GAP;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_KEY_EDGE_FLAGS;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_KEY_HEIGHT;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_KEY_ICON_STYLE;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_KEY_LABEL;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_KEY_LABEL_STYLE;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_KEY_OUTPUT_TEXT;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_KEY_WIDTH;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_MOVABLE;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_REPEATABLE;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_ROW_EDGE_FLAGS;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_STICKY;
import static org.comtel2000.keyboard.xml.XmlHelper.ATTR_V_GAP;
import static org.comtel2000.keyboard.xml.XmlHelper.FLAG_BOTTOM;
import static org.comtel2000.keyboard.xml.XmlHelper.FLAG_LEFT;
import static org.comtel2000.keyboard.xml.XmlHelper.FLAG_RIGHT;
import static org.comtel2000.keyboard.xml.XmlHelper.FLAG_TOP;
import static org.comtel2000.keyboard.xml.XmlHelper.KEY;
import static org.comtel2000.keyboard.xml.XmlHelper.KEYBOARD;
import static org.comtel2000.keyboard.xml.XmlHelper.ROW;
import static org.comtel2000.keyboard.xml.XmlHelper.parseInt;
import static org.comtel2000.keyboard.xml.XmlHelper.readBooleanAttribute;
import static org.comtel2000.keyboard.xml.XmlHelper.readDoubleAttribute;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import org.comtel2000.keyboard.model.KeyDefinition;
import org.comtel2000.keyboard.model.KeyboardLayout;
import org.comtel2000.keyboard.model.KeyboardRow;

/**
 * Parses XML keyboard layout files into a UI-agnostic {@link KeyboardLayout} model without relying
 * on {@code java.xml}.
 */
public class KeyboardLayoutParser {

  public KeyboardLayout parse(URL layoutUrl) throws IOException {
    try (InputStream stream = layoutUrl.openStream()) {
      return parse(stream);
    }
  }

  public KeyboardLayout parse(InputStream stream) throws IOException {
    double keyWidth = 10;
    double keyHeight = 35;
    double horizontalGap = 5;
    double verticalGap = 5;

    List<KeyboardRow> rows = new ArrayList<>();
    boolean inKeyboard = false;
    String currentRowEdgeFlags = null;
    List<KeyDefinition> currentRowKeys = null;

    try (MinimalXmlReader reader = new MinimalXmlReader(stream)) {
      while (reader.hasNext()) {
        reader.next();
        switch (reader.getEventType()) {
          case MinimalXmlReader.START_ELEMENT:
            String name = reader.getLocalName();
            switch (name) {
              case KEYBOARD:
                if (inKeyboard) {
                  throw new IOException("Nested <Keyboard> at line " + reader.getLineNumber());
                }
                inKeyboard = true;
                verticalGap = readDoubleAttribute(reader, ATTR_V_GAP, verticalGap);
                horizontalGap = readDoubleAttribute(reader, ATTR_H_GAP, horizontalGap);
                keyWidth = readDoubleAttribute(reader, ATTR_KEY_WIDTH, keyWidth);
                keyHeight = readDoubleAttribute(reader, ATTR_KEY_HEIGHT, keyHeight);
                break;
              case ROW:
                if (!inKeyboard || currentRowKeys != null) {
                  throw new IOException("Unexpected <Row> at line " + reader.getLineNumber());
                }
                currentRowEdgeFlags = reader.getAttributeValue(ATTR_ROW_EDGE_FLAGS);
                if (currentRowEdgeFlags != null
                    && !FLAG_TOP.equals(currentRowEdgeFlags)
                    && !FLAG_BOTTOM.equals(currentRowEdgeFlags)) {
                  throw new IOException(
                      "Invalid rowEdgeFlags '"
                          + currentRowEdgeFlags
                          + "' at line "
                          + reader.getLineNumber());
                }
                currentRowKeys = new ArrayList<>();
                break;
              case KEY:
                if (currentRowKeys == null) {
                  throw new IOException("<Key> outside <Row> at line " + reader.getLineNumber());
                }
                currentRowKeys.add(parseKey(reader, keyWidth));
                break;
              default:
                throw new IOException(
                    "Unknown element <" + name + "> at line " + reader.getLineNumber());
            }
            break;
          case MinimalXmlReader.END_ELEMENT:
            if (ROW.equals(reader.getLocalName()) && currentRowKeys != null) {
              rows.add(new KeyboardRow(currentRowEdgeFlags, currentRowKeys));
              currentRowKeys = null;
              currentRowEdgeFlags = null;
            } else if (KEYBOARD.equals(reader.getLocalName())) {
              inKeyboard = false;
            }
            break;
          default:
            break;
        }
      }
    }

    if (rows.isEmpty()) {
      throw new IOException("Missing <Keyboard> or <Row> elements");
    }

    return new KeyboardLayout(keyWidth, keyHeight, horizontalGap, verticalGap, rows);
  }

  private KeyDefinition parseKey(MinimalXmlReader reader, double defaultKeyWidth)
      throws IOException {
    double width = readDoubleAttribute(reader, ATTR_KEY_WIDTH, defaultKeyWidth);
    String codeAttr = reader.getAttributeValue(ATTR_CODES);
    if (codeAttr == null) {
      throw new IOException(
          "Missing required 'codes' attribute on <Key> at line " + reader.getLineNumber());
    }
    int[] codes;
    if (codeAttr.isEmpty()) {
      codes = new int[0];
    } else {
      String[] parts = codeAttr.split(",");
      codes = new int[parts.length];
      for (int i = 0; i < parts.length; i++) {
        codes[i] = parseInt(parts[i].trim());
      }
    }
    String keyEdgeFlags = reader.getAttributeValue(ATTR_KEY_EDGE_FLAGS);
    if (keyEdgeFlags != null
        && !FLAG_LEFT.equals(keyEdgeFlags)
        && !FLAG_RIGHT.equals(keyEdgeFlags)) {
      throw new IOException(
          "Invalid keyEdgeFlags '" + keyEdgeFlags + "' at line " + reader.getLineNumber());
    }
    return new KeyDefinition(
        codes,
        reader.getAttributeValue(ATTR_KEY_LABEL),
        reader.getAttributeValue(ATTR_KEY_LABEL_STYLE),
        reader.getAttributeValue(ATTR_KEY_ICON_STYLE),
        reader.getAttributeValue(ATTR_KEY_OUTPUT_TEXT),
        width,
        keyEdgeFlags,
        readBooleanAttribute(reader, ATTR_MOVABLE, false),
        readBooleanAttribute(reader, ATTR_REPEATABLE, false),
        readBooleanAttribute(reader, ATTR_STICKY, false));
  }
}
