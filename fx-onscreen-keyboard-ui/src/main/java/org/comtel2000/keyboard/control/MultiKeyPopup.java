/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.control;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Menu;
import javafx.scene.layout.TilePane;
import javafx.stage.Popup;
import org.comtel2000.keyboard.event.KeyButtonEvent;

class MultiKeyPopup extends Popup {

  public static final String DEFAULT_STYLE_CLASS = "key-context-background";
  private final TilePane buttonPane;
  private ObjectProperty<EventHandler<ActionEvent>> onAction;

  MultiKeyPopup() {
    buttonPane = new TilePane();
    buttonPane.getStyleClass().add(DEFAULT_STYLE_CLASS);

    buttonPane.setFocusTraversable(false);

    buttonPane
        .getChildren()
        .addListener(
            (ListChangeListener<Node>)
                c -> {
                  while (c.next()) {
                    if (c.wasPermutated() || !c.wasAdded()) {
                      continue;
                    }
                    c.getAddedSubList()
                        .forEach(node -> {
                          node.setFocusTraversable(false);
                          if (node instanceof KeyButton kb) {
                            kb.addEventHandler(KeyButtonEvent.SHORT_PRESSED, event -> hide());
                          }
                          if (node instanceof ButtonBase) {
                            ((ButtonBase) node).setOnAction(event -> hide());
                          }
                        });
                  }
                });

    getContent().add(buttonPane);
    setAutoFix(true);
    setAutoHide(true);
  }

  public void addButton(Button button) {
    buttonPane.getChildren().add(button);
    if (buttonPane.getChildren().size() < 6) {
      buttonPane.setPrefColumns(buttonPane.getChildren().size());
      buttonPane.setPrefRows(1);
    } else if (buttonPane.getChildren().size() == 6) {
      buttonPane.setPrefColumns(3);
      buttonPane.setPrefRows(2);
    } else if (buttonPane.getChildren().size() < 9) {
      buttonPane.setPrefColumns(4);
      buttonPane.setPrefRows(2);
    } else {
      buttonPane.setPrefColumns(5);
    }
  }

  public ObservableList<String> getStylesheets() {
    return buttonPane.getStylesheets();
  }

  public void setPaneStyle(String value) {
    buttonPane.setStyle(value);
  }

  public void show(Node node, double scale) {
    if (node == null) {
      return;
    }

    Event.fireEvent(this, new Event(Menu.ON_SHOWING));
    if (!buttonPane.getChildren().isEmpty()) {
      if (buttonPane.getScaleX() != scale) {
        buttonPane.setScaleX(scale);
        buttonPane.setScaleY(scale);
      }

      Bounds bounds = node.localToScreen(node.getBoundsInLocal());
      if (bounds == null) {
        return;
      }
      super.show(node, bounds.getMinX(), bounds.getMinY());
      sizeToScene();

      double popupW = getWidth();
      double popupH = getHeight();
      setX(bounds.getMinX() + (bounds.getWidth() - popupW) / 2.0);
      setY(bounds.getMinY() - popupH - 4.0);
    }
  }

  public final EventHandler<ActionEvent> getOnAction() {
    return onActionProperty().get();
  }

  public final void setOnAction(EventHandler<ActionEvent> eventhandler) {
    onActionProperty().set(eventhandler);
  }

  public final ObjectProperty<EventHandler<ActionEvent>> onActionProperty() {
    if (onAction == null) {
      onAction =
          new SimpleObjectProperty<>() {
            @Override
            protected void invalidated() {
              setEventHandler(ActionEvent.ACTION, get());
            }
          };
    }
    return onAction;
  }

  @Override
  public void hide() {
    if (isShowing()) {
      Event.fireEvent(this, new Event(Menu.ON_HIDING));
      super.hide();
      Event.fireEvent(this, new Event(Menu.ON_HIDDEN));
    }
  }
}
