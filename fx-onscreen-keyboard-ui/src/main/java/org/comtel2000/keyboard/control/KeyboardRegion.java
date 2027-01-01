/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.control;

import static org.comtel2000.keyboard.xml.XmlHelper.FLAG_LEFT;
import static org.comtel2000.keyboard.xml.XmlHelper.FLAG_RIGHT;

import java.io.InputStream;
import java.net.URL;
import java.util.Locale;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.RowConstraints;
import org.comtel2000.keyboard.core.StandardKeyCode;
import org.comtel2000.keyboard.model.KeyDefinition;
import org.comtel2000.keyboard.model.KeyboardLayout;
import org.comtel2000.keyboard.model.KeyboardRow;
import org.comtel2000.keyboard.xml.KeyboardLayoutParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class KeyboardRegion extends GridPane {

  private static final Logger logger = LoggerFactory.getLogger(KeyboardRegion.class);
  private final KeyboardPane keyboard;

  KeyboardRegion(KeyboardPane keyboard, URL layoutUrl) {
    this.keyboard = keyboard;
    try {
      build(new KeyboardLayoutParser().parse(layoutUrl));
    } catch (Exception e) {
      logger.error(e.getMessage(), e);
    }
  }

  KeyboardRegion(KeyboardPane keyboard, KeyboardLayout layout) {
    this.keyboard = keyboard;
    build(layout);
  }

  private void build(KeyboardLayout layout) {
    setAlignment(Pos.CENTER);
    getStyleClass().add("key-background-row");

    try {
      setVgap(layout.verticalGap());

      for (int rowIndex = 0; rowIndex < layout.rows().size(); rowIndex++) {
        KeyboardRow row = layout.rows().get(rowIndex);
        GridPane colPane = new GridPane();
        colPane.setHgap(layout.horizontalGap());
        colPane.getStyleClass().add("key-background-column");
        add(colPane, 0, rowIndex);

        RowConstraints rc = new RowConstraints();
        rc.setPrefHeight(layout.keyHeight());
        if (row.rowEdgeFlags() != null && !row.rowEdgeFlags().isEmpty()) {
          rc.setValignment(VPos.valueOf(row.rowEdgeFlags().toUpperCase(Locale.ENGLISH)));
        }
        colPane.getRowConstraints().add(rc);

        int pushIndex = -1;
        for (int c = 1; c < row.keys().size(); c++) {
          if (row.keys().get(c).isPlaceholder()) {
            pushIndex = c;
          }
        }

        for (int colIndex = 0; colIndex < row.keys().size(); colIndex++) {
          KeyDefinition keyDef = row.keys().get(colIndex);
          ColumnConstraints cc = new ColumnConstraints();
          cc.setHgrow(colIndex == pushIndex ? Priority.ALWAYS : Priority.SOMETIMES);
          cc.setFillWidth(true);
          if (colIndex == pushIndex) {
            cc.setMinWidth(keyDef.keyWidth());
          }
          cc.setPrefWidth(keyDef.keyWidth());

          if (keyDef.isPlaceholder()) {
            Pane placeholder = new Pane();
            colPane.add(placeholder, colIndex, 0);
            colPane.getColumnConstraints().add(cc);
            continue;
          }

          KeyButton button = createButton(layout, keyDef);
          configureEdgeFlags(keyDef, cc, button);
          colPane.add(button, colIndex, 0);
          colPane.getColumnConstraints().add(cc);
        }
      }
    } catch (Exception e) {
      logger.error(e.getMessage(), e);
    }
  }

  private KeyButton createButton(KeyboardLayout layout, KeyDefinition keyDef) {
    final KeyButton button;
    if (keyDef.isMultiKey()) {
      button = new MultiKeyButton(this, keyboard.getStylesheets());
    } else if (keyDef.repeatable()) {
      button = new RepeatableKeyButton();
    } else {
      button = new ShortPressKeyButton();
    }

    button.setTimelines(keyboard.timelines());
    button.setFocusTraversable(false);
    button.setPickOnBounds(true);
    button.setOnShortPressed(keyboard);

    button.setMinHeight(1);
    button.setPrefHeight(layout.keyHeight());
    button.setPrefWidth(layout.keyWidth());
    button.setMaxWidth(Double.MAX_VALUE);

    button.setMovable(keyDef.movable());
    if (button.isMovable()) {
      keyboard.installMoveHandler(button);
      button.getStyleClass().add("movable-style");
    }

    button.setSticky(keyDef.sticky());
    if (button.isSticky()) {
      button.getStyleClass().add("sticky-style");
    }

    if (keyDef.keyLabelStyle() != null && !keyDef.keyLabelStyle().isEmpty()) {
      String s = keyDef.keyLabelStyle();
      if (s.charAt(0) == '.') {
        for (var style : s.split(";")) {
          button.getStyleClass().add(style.substring(1));
        }
      }
    }

    int[] codes = keyDef.codes();
    if (codes.length > 0) {
      button.setKeyCode(codes[0]);
      if (codes[0] < 0) {
        button.getStyleClass().add("function-key");
      }
    }
    if (codes.length > 1) {
      for (int i = 1; i < codes.length; i++) {
        int keyCode = codes[i];
        button.addExtKeyCode(keyboard.timelines(), keyCode, Character.toString((char) keyCode));
      }
    }

    if (button.getKeyCode() == StandardKeyCode.LOCALE_SWITCH) {
      for (var l : keyboard.getAvailableLocales().keySet()) {
        button.addExtKeyCode(
            keyboard.timelines(),
            StandardKeyCode.LOCALE_SWITCH,
            l.getLanguage().toUpperCase(Locale.ENGLISH));
      }
    }

    applyIconStyle(button, keyDef.keyIconStyle());

    String label = keyDef.keyLabel();
    if (button.getKeyCode() == StandardKeyCode.LOCALE_SWITCH) {
      Locale activeLocale =
          keyboard.getActiveLocale() != null ? keyboard.getActiveLocale() : keyboard.getLocale();
      if (activeLocale != null && !activeLocale.getLanguage().isEmpty()) {
        label = activeLocale.getLanguage().toUpperCase(Locale.ENGLISH);
      }
    }
    button.setText(label != null ? label : Character.toString((char) button.getKeyCode()));
    if (keyDef.keyOutputText() != null) {
      button.setKeyText(keyDef.keyOutputText());
    }

    switch (button.getKeyCode()) {
      case java.awt.event.KeyEvent.VK_SPACE:
        keyboard.installMoveHandler(button);
        break;
      case StandardKeyCode.BACK_SPACE, StandardKeyCode.DELETE:
        if (!button.isRepeatable()) {
          button.setOnLongPressed(e -> {
            keyboard.sendToComponent((char) 97, true);
            keyboard.sendToComponent(
                (char) java.awt.event.KeyEvent.VK_DELETE, keyboard.isControl());
          });
        }
        break;
      default:
        break;
    }

    return button;
  }

  private void applyIconStyle(KeyButton button, String s) {
    if (s == null || s.isEmpty()) {
      return;
    }
    if (s.charAt(0) == '.') {
      logger.trace("Load css style: {}", s);
      var icon = new Label();
      for (var style : s.split(";")) {
        icon.getStyleClass().add(style.substring(1));
      }
      icon.setMaxSize(40, 40);
      button.setContentDisplay(ContentDisplay.CENTER);
      icon.setMouseTransparent(true);
      button.setGraphic(icon);
    } else if (s.charAt(0) == '@') {
      try (InputStream is = KeyboardPane.class.getResourceAsStream(s.replace('@', '/') + ".png")) {
        if (is == null) {
          logger.error("Image: {} not found", s);
          return;
        }
        Image image = new Image(is);
        if (!image.isError()) {
          var imageView = new ImageView(image);
          imageView.setMouseTransparent(true);
          button.setGraphic(imageView);
        } else {
          logger.error("Image: {} not found", s);
        }
      } catch (Exception e) {
        logger.error(e.getMessage(), e);
      }
    }
  }

  private void configureEdgeFlags(KeyDefinition keyDef, ColumnConstraints cc, KeyButton button) {
    cc.setHalignment(HPos.CENTER);
    button.setAlignment(Pos.BASELINE_CENTER);
    String flag = keyDef.keyEdgeFlags();
    if (flag == null || flag.isEmpty()) {
      return;
    }
    switch (flag) {
      case FLAG_RIGHT:
        cc.setHalignment(HPos.RIGHT);
        button.setAlignment(Pos.BASELINE_RIGHT);
        break;
      case FLAG_LEFT:
        cc.setHalignment(HPos.LEFT);
        button.setAlignment(Pos.BASELINE_LEFT);
        break;
      default:
        cc.setHalignment(HPos.CENTER);
        break;
    }
  }
}
