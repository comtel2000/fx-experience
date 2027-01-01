module fx.onscreen.keyboard {
  requires transitive fx.onscreen.keyboard.core;
  requires transitive javafx.base;
  requires transitive javafx.graphics;
  requires transitive javafx.controls;
  requires org.slf4j;
  requires java.desktop;

  exports org.comtel2000.keyboard.robot;
  exports org.comtel2000.keyboard.control;
  exports org.comtel2000.keyboard.event;

  provides org.comtel2000.keyboard.core.IRobot with
      org.comtel2000.keyboard.robot.FXRobotHandler;

  uses org.comtel2000.keyboard.core.InputMethodEngine;
}
