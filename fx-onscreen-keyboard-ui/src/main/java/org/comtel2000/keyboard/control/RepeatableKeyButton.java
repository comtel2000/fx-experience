/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.control;

import javafx.animation.Animation.Status;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.slf4j.LoggerFactory;

class RepeatableKeyButton extends KeyButton {

  private static final org.slf4j.Logger logger = LoggerFactory.getLogger(RepeatableKeyButton.class);
  private static final double DRAG_THRESHOLD_PX = 3.0;

  private boolean dragged;
  private double pressScreenX;
  private double pressScreenY;

  RepeatableKeyButton() {
    super();
    getStyleClass().add("repeatable-button");
  }

  @Override
  public boolean isRepeatable() {
    return true;
  }

  @Override
  protected void initEventListener(Timelines timelines) {

    setOnDragDetected(e -> {
      logger.trace("{} drag detected", getKeyCode());
      if (isMovable()) {
        dragged = true;
      }
      timelines.stop();
      e.consume();
    });

    addEventHandler(
        MouseEvent.MOUSE_DRAGGED,
        e -> {
          if (isMovable() && !dragged) {
            double dx = Math.abs(e.getScreenX() - pressScreenX);
            double dy = Math.abs(e.getScreenY() - pressScreenY);
            if (dx >= DRAG_THRESHOLD_PX || dy >= DRAG_THRESHOLD_PX) {
              dragged = true;
              timelines.stop();
            }
          }
        });

    setOnMousePressed(e -> {
      logger.trace("{} pressed", getKeyCode());
      dragged = false;
      pressScreenX = e.getScreenX();
      pressScreenY = e.getScreenY();
      if (e.getButton().equals(MouseButton.PRIMARY)) {
        if (!isMovable()) {
          fireShortPressed();
        }
        longPressDelayTimeline(timelines).playFromStart();
      }
      e.consume();
    });

    setOnMouseReleased(e -> {
      logger.trace("{} released", getKeyCode());
      var delayTimeLine = longPressDelayTimeline(timelines);
      if (isMovable() && !dragged && delayTimeLine.getStatus() == Status.RUNNING) {
        fireShortPressed();
      }
      delayTimeLine.stop();
      timelines.stopRepeatableButtonTimeline();
      setFocused(false);
      e.consume();
    });
  }

  ButtonTimeline longPressDelayTimeline(Timelines timelines) {
    return timelines.longPressDelayTimeline(this, evt -> onLongPressedEvent(timelines));
  }

  void onLongPressedEvent(Timelines timelines) {
    if (isMovable() && dragged) {
      return;
    }
    fireShortPressed();
    timelines.repeatableButtonTimeline(this, evt -> fireShortPressed()).playFromStart();
  }
}
