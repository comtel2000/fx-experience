/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.xml;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Minimal zero-dependency pull XML reader for keyboard layout files (no {@code java.xml} module
 * required).
 */
final class MinimalXmlReader implements Closeable {

  static final int START_DOCUMENT = 0;
  static final int START_ELEMENT = 1;
  static final int END_ELEMENT = 2;
  static final int END_DOCUMENT = 3;

  private final Reader reader;
  private final Deque<String> openTags = new ArrayDeque<>();
  private final Map<String, String> attributes = new LinkedHashMap<>();

  private int pushedChar = -2;
  private int line = 1;
  private int eventType = START_DOCUMENT;
  private String localName;
  private boolean pendingSelfClose;

  MinimalXmlReader(InputStream stream) {
    this.reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
  }

  int getEventType() {
    return eventType;
  }

  boolean isStartElement() {
    return eventType == START_ELEMENT;
  }

  String getLocalName() {
    return localName;
  }

  String getAttributeValue(String name) {
    return name == null ? null : attributes.get(name);
  }

  int getLineNumber() {
    return line;
  }

  boolean hasNext() {
    return eventType != END_DOCUMENT;
  }

  int next() throws IOException {
    if (pendingSelfClose) {
      pendingSelfClose = false;
      attributes.clear();
      localName = openTags.pop();
      eventType = END_ELEMENT;
      return eventType;
    }

    while (true) {
      int ch = readChar();
      if (ch == -1) {
        if (!openTags.isEmpty()) {
          throw new IOException("Unexpected EOF; unclosed element <" + openTags.peek() + ">");
        }
        attributes.clear();
        localName = null;
        eventType = END_DOCUMENT;
        return eventType;
      }
      if (ch == '\uFEFF' || Character.isWhitespace(ch)) {
        continue;
      }
      if (ch != '<') {
        // Skip text content between tags
        while (ch != -1 && ch != '<') {
          ch = readChar();
        }
        if (ch == '<') {
          unreadChar(ch);
        }
        continue;
      }

      int next = readChar();
      if (next == -1) {
        throw new IOException("Unexpected EOF after '<' at line " + line);
      }
      if (next == '?') {
        skipProcessingInstruction();
        continue;
      }
      if (next == '!') {
        skipBangConstruct();
        continue;
      }
      if (next == '/') {
        readEndElement();
        return eventType;
      }

      unreadChar(next);
      readStartElement();
      return eventType;
    }
  }

  private void readStartElement() throws IOException {
    attributes.clear();
    String tagName = readName();
    if (tagName.isEmpty()) {
      throw new IOException("Empty element name at line " + line);
    }

    while (true) {
      int ch = skipWhitespace();
      if (ch == -1) {
        throw new IOException("Unexpected EOF in start tag <" + tagName + "> at line " + line);
      }
      if (ch == '>') {
        openTags.push(tagName);
        localName = tagName;
        eventType = START_ELEMENT;
        return;
      }
      if (ch == '/') {
        int close = readChar();
        if (close != '>') {
          throw new IOException("Expected '>' after '/' in <" + tagName + "> at line " + line);
        }
        openTags.push(tagName);
        pendingSelfClose = true;
        localName = tagName;
        eventType = START_ELEMENT;
        return;
      }

      unreadChar(ch);
      String attrName = readName();
      if (attrName.isEmpty()) {
        throw new IOException("Invalid attribute in <" + tagName + "> at line " + line);
      }
      int eq = skipWhitespace();
      if (eq != '=') {
        throw new IOException("Expected '=' after attribute '" + attrName + "' at line " + line);
      }
      int quote = skipWhitespace();
      if (quote != '"' && quote != '\'') {
        throw new IOException("Expected quote for attribute '" + attrName + "' at line " + line);
      }
      String value = readQuotedValue(quote);
      attributes.put(attrName, value);
    }
  }

  private void readEndElement() throws IOException {
    attributes.clear();
    String tagName = readName();
    int ch = skipWhitespace();
    if (ch != '>') {
      throw new IOException("Expected '>' in closing tag </" + tagName + "> at line " + line);
    }
    if (openTags.isEmpty()) {
      throw new IOException("Unexpected closing tag </" + tagName + "> at line " + line);
    }
    String expected = openTags.pop();
    if (!expected.equals(tagName)) {
      throw new IOException(
          "Mismatched closing tag </"
              + tagName
              + ">; expected </"
              + expected
              + "> at line "
              + line);
    }
    localName = tagName;
    eventType = END_ELEMENT;
  }

  private String readName() throws IOException {
    StringBuilder sb = new StringBuilder();
    int ch = readChar();
    while (ch != -1 && !Character.isWhitespace(ch) && ch != '=' && ch != '>' && ch != '/') {
      sb.append((char) ch);
      ch = readChar();
    }
    if (ch != -1) {
      unreadChar(ch);
    }
    return sb.toString();
  }

  private String readQuotedValue(int quote) throws IOException {
    StringBuilder sb = new StringBuilder();
    while (true) {
      int ch = readChar();
      if (ch == -1) {
        throw new IOException("Unterminated attribute value at line " + line);
      }
      if (ch == quote) {
        return sb.toString();
      }
      if (ch == '&') {
        sb.append(readEntity());
      } else {
        sb.append((char) ch);
      }
    }
  }

  private String readEntity() throws IOException {
    StringBuilder entity = new StringBuilder();
    int ch = readChar();
    while (ch != -1 && ch != ';') {
      entity.append((char) ch);
      if (entity.length() > 16) {
        throw new IOException("Invalid XML entity at line " + line);
      }
      ch = readChar();
    }
    if (ch == -1) {
      throw new IOException("Unterminated XML entity at line " + line);
    }
    String name = entity.toString();
    return switch (name) {
      case "amp" -> "&";
      case "lt" -> "<";
      case "gt" -> ">";
      case "quot" -> "\"";
      case "apos" -> "'";
      default -> {
        if (name.startsWith("#x") || name.startsWith("#X")) {
          yield Character.toString(Integer.parseInt(name.substring(2), 16));
        }
        if (name.startsWith("#")) {
          yield Character.toString(Integer.parseInt(name.substring(1)));
        }
        throw new IOException("Unknown XML entity '&" + name + ";' at line " + line);
      }
    };
  }

  private void skipProcessingInstruction() throws IOException {
    int prev = -1;
    while (true) {
      int ch = readChar();
      if (ch == -1) {
        throw new IOException("Unterminated processing instruction at line " + line);
      }
      if (prev == '?' && ch == '>') {
        return;
      }
      prev = ch;
    }
  }

  private void skipBangConstruct() throws IOException {
    int ch1 = readChar();
    int ch2 = readChar();
    if (ch1 == '-' && ch2 == '-') {
      int a = -1;
      int b = -1;
      while (true) {
        int ch = readChar();
        if (ch == -1) {
          throw new IOException("Unterminated XML comment at line " + line);
        }
        if (a == '-' && b == '-' && ch == '>') {
          return;
        }
        a = b;
        b = ch;
      }
    }
    if (ch1 != -1) {
      unreadChar(ch1);
    }
    if (ch2 != -1) {
      unreadChar(ch2);
    }
    while (true) {
      int ch = readChar();
      if (ch == -1) {
        throw new IOException("Unterminated declaration at line " + line);
      }
      if (ch == '>') {
        return;
      }
    }
  }

  private int skipWhitespace() throws IOException {
    int ch = readChar();
    while (ch != -1 && Character.isWhitespace(ch)) {
      ch = readChar();
    }
    return ch;
  }

  private int readChar() throws IOException {
    int ch;
    if (pushedChar != -2) {
      ch = pushedChar;
      pushedChar = -2;
    } else {
      ch = reader.read();
    }
    if (ch == '\n') {
      line++;
    }
    return ch;
  }

  private void unreadChar(int ch) {
    if (ch == '\n') {
      line--;
    }
    pushedChar = ch;
  }

  @Override
  public void close() throws IOException {
    reader.close();
  }
}
