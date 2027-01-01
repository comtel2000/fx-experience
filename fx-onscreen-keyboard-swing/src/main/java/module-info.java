module fx.onscreen.keyboard.swing {
  requires transitive fx.onscreen.keyboard.core;
  requires transitive java.desktop;
  requires org.slf4j;

  exports org.comtel2000.swing.ui;
  exports org.comtel2000.swing.control;
  exports org.comtel2000.swing.robot;

  provides org.comtel2000.keyboard.core.IRobot with
      org.comtel2000.swing.robot.NativeAsciiRobotHandler;

  uses org.comtel2000.keyboard.core.InputMethodEngine;
}
