/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.samples.swing;

import java.nio.file.Paths;
import java.text.ParseException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import org.comtel2000.keyboard.core.DefaultLayer;
import org.comtel2000.keyboard.core.KeyboardType;
import org.comtel2000.swing.control.KeyBoardWindow;
import org.comtel2000.swing.control.KeyBoardWindowBuilder;
import org.comtel2000.swing.control.SwingKeyboardPane;
import org.comtel2000.swing.robot.NativeAsciiRobotHandler;

/** Pure Swing standalone on-screen keyboard application (no JavaFX dependency). */
public class StandAloneApp extends JFrame {

  private static final long serialVersionUID = 1L;
  private static String[] arguments = new String[0];
  private int posX;
  private int posY;

  public StandAloneApp() {}

  public static void main(String[] args) {
    arguments = args != null ? args : new String[0];
    SwingUtilities.invokeLater(() -> new StandAloneApp().init());
  }

  public static Map<String, String> getParameters() {
    if (arguments.length == 0) {
      return Collections.emptyMap();
    }
    Map<String, String> parameters = new HashMap<>();
    for (String arg : arguments) {
      String[] data = arg.split("=");
      if (data.length == 2) {
        parameters.put(data[0].replace("--", "").trim(), data[1].trim());
      }
    }
    return parameters;
  }

  public void init() {
    KeyBoardWindowBuilder builder =
        KeyBoardWindowBuilder.create()
            .layer(DefaultLayer.DEFAULT)
            .addIRobot(new NativeAsciiRobotHandler());

    Map<String, String> params = getParameters();
    if (params.isEmpty() && arguments.length != 0) {
      showHelp();
    }
    try {
      if (params.containsKey("help")) {
        showHelp();
      }
      if (params.containsKey("scale")) {
        builder.initScale(Double.parseDouble(params.get("scale")));
      }
      if (params.containsKey("locale")) {
        builder.initLocale(parseLocale(params.get("locale")));
      }
      if (params.containsKey("pos")) {
        parsePosition(params.get("pos"));
      }
      if (params.containsKey("layout")) {
        builder.layerPath(Paths.get(StandAloneApp.class.getResource(params.get("layout")).toURI()));
      }

      KeyBoardWindow window = builder.build();
      SwingKeyboardPane kb = window.getKeyboardPane();
      kb.setOnKeyboardCloseButton(() -> System.exit(0));
      if (params.containsKey("type")) {
        kb.setKeyboardType(KeyboardType.valueOf(params.get("type").toUpperCase(Locale.ENGLISH)));
      }
      window.setLocation(posX, posY);
      window.setVisible(true);
    } catch (Exception e) {
      System.out.println(e.getMessage());
      showHelp();
    }
  }

  private void showHelp() {
    System.out.println();
    System.out.println("\t--scale=<double>\tset the initial scale");
    System.out.println("\t--locale=<locale>\tsetting keyboard language (en,de,ru,..)");
    System.out.println("\t--layout=<path>\t\tpath to custom layout xml");
    System.out.println("\t--pos=<x,y>\t\tinitial keyboard position");
    System.out.println("\t--type=<type>\t\tvkType like numeric, email, url, text(default)");
    System.out.println("\t--help\t\t\tthis help screen");
    System.exit(0);
  }

  private Locale parseLocale(String l) throws Exception {
    if (l == null || l.isEmpty()) {
      throw new ParseException("invalid locale", 0);
    }
    String[] lang = l.split("_");
    if (lang.length == 2) {
      return Locale.of(lang[0], lang[1]);
    }
    return Locale.forLanguageTag(l);
  }

  private void parsePosition(String p) throws Exception {
    if (p == null || p.isEmpty()) {
      throw new Exception("invalid position: " + p);
    }
    String[] pos = p.split(",");
    if (pos.length == 2) {
      posX = Integer.parseInt(pos[0]);
      posY = Integer.parseInt(pos[1]);
    }
  }
}
