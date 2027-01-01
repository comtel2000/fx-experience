/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.swing.control;

import static org.comtel2000.keyboard.core.StandardKeyCode.*;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import org.comtel2000.keyboard.core.CompositionResult;
import org.comtel2000.keyboard.core.DefaultLayer;
import org.comtel2000.keyboard.core.IRobot;
import org.comtel2000.keyboard.core.InputMethodEngine;
import org.comtel2000.keyboard.core.KeyboardLocaleManager;
import org.comtel2000.keyboard.core.KeyboardTheme;
import org.comtel2000.keyboard.core.KeyboardType;
import org.comtel2000.keyboard.core.StandardKeyCode;
import org.comtel2000.keyboard.model.KeyDefinition;
import org.comtel2000.keyboard.model.KeyboardLayout;
import org.comtel2000.keyboard.model.KeyboardRow;
import org.comtel2000.keyboard.xml.KeyboardLayoutParser;
import org.comtel2000.swing.robot.AWTRobotHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Pure Swing on-screen keyboard panel (no JavaFX dependency) backed by {@link KeyboardLayoutParser}
 * and {@link KeyboardLocaleManager}.
 */
public class SwingKeyboardPane extends JPanel {

  private static final long serialVersionUID = 1L;
  private static final Logger logger = LoggerFactory.getLogger(SwingKeyboardPane.class);

  private static final Color PANEL_BG = new Color(0x56, 0x57, 0x59);
  private static final Color PANEL_BORDER = new Color(0x46, 0x47, 0x49);
  private static final Color LIGHT_PANEL_BG = new Color(0xE5, 0xE7, 0xEB);
  private static final Color LIGHT_PANEL_BORDER = new Color(0xCB, 0xD5, 0xE1);

  private static final int CANDIDATE_PAGE_SIZE = 7;

  private final transient KeyboardLocaleManager localeManager = new KeyboardLocaleManager();
  private final transient KeyboardLayoutParser layoutParser = new KeyboardLayoutParser();
  private final transient List<IRobot> robots = new ArrayList<>();
  private final transient List<InputMethodEngine> imeEngines = new ArrayList<>();
  private final JPanel candidateBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
  private transient InputMethodEngine activeIme;
  private int candidatePage;
  private transient CompositionResult lastComposition = CompositionResult.EMPTY;
  private final Map<KeyboardType, JPanel> typePanelMap = new EnumMap<>(KeyboardType.class);
  private final Map<KeyboardType, URL> typeUrlMap = new EnumMap<>(KeyboardType.class);

  private DefaultLayer layer = DefaultLayer.DEFAULT;
  private Path layerPath;
  private Locale locale = Locale.getDefault();
  private KeyboardTheme theme = KeyboardTheme.DARK;
  private KeyboardType activeType;
  private double scale = 1.0d;
  private double minScale = 0.7d;
  private double maxScale = 5.0d;
  private double scaleOffset = 0.2d;
  private boolean symbol;
  private boolean shift;
  private boolean control;
  private boolean capsLock = true;
  private boolean spaceKeyMove = true;

  private Font baseFont = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
  private Font iconFont;

  private static final String PROP_DRAGGED = "fxok.dragged";
  private static final String PROP_PRESS_SCREEN = "fxok.pressScreen";
  private static final String PROP_REPEAT_TIMER = "fxok.repeatTimer";
  private static final int DRAG_THRESHOLD_PX = 3;

  private transient Runnable closeHandler;
  private transient Runnable layoutChangeListener;
  private transient BiConsumer<Integer, Integer> dragDeltaConsumer;
  private Point dragStartScreen;

  public SwingKeyboardPane() {
    setLayout(new BorderLayout());
    setFocusable(false);
    setOpaque(false);
    setBorder(new EmptyBorder(8, 8, 8, 8));
    loadIconFont();
    for (InputMethodEngine engine : ServiceLoader.load(InputMethodEngine.class)) {
      imeEngines.add(engine);
    }
    candidateBar.setOpaque(false);
    candidateBar.setVisible(false);
    addMouseWheelListener(e -> {
      double next = scale + (e.getWheelRotation() < 0 ? scaleOffset : -scaleOffset);
      if (next >= minScale && next <= maxScale) {
        setScale(next);
        e.consume();
      }
    });
  }

  @Override
  protected void paintComponent(java.awt.Graphics g) {
    java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
    try {
      g2.setRenderingHint(
          java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
      int arc = 20;
      boolean light = theme == KeyboardTheme.LIGHT;
      g2.setColor(light ? LIGHT_PANEL_BG : PANEL_BG);
      g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
      g2.setColor(light ? LIGHT_PANEL_BORDER : PANEL_BORDER);
      g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
    } finally {
      g2.dispose();
    }
    super.paintComponent(g);
  }

  private void loadIconFont() {
    URL fontUrl = KeyboardLocaleManager.getDefaultFontUrl();
    if (fontUrl == null) {
      return;
    }
    try (InputStream is = fontUrl.openStream()) {
      iconFont = Font.createFont(Font.TRUETYPE_FONT, is);
    } catch (Exception e) {
      logger.warn("Failed to load FontKeyboardFX.ttf", e);
    }
  }

  public void load() throws Exception {
    if (robots.isEmpty()) {
      robots.add(new AWTRobotHandler());
    }
    resetComposition();
    localeManager.setLayer(layer);
    localeManager.setLayerPath(layerPath);
    Map<KeyboardType, URL> urls = localeManager.resolveLayouts(locale);
    updateActiveIme(localeManager.getActiveLocale());
    typePanelMap.clear();
    typeUrlMap.clear();
    typeUrlMap.putAll(urls);
    activeType = null;
    setKeyboardType(KeyboardType.TEXT);
  }

  public void nextLocale() {
    List<Locale> locales = new ArrayList<>(localeManager.getAvailableLocales().keySet());
    if (locales.size() <= 1) {
      return;
    }
    Locale current = localeManager.getActiveLocale();
    int idx = locales.indexOf(current);
    if (idx < 0 && current != null) {
      String lang = current.getLanguage();
      for (int i = 0; i < locales.size(); i++) {
        if (locales.get(i).getLanguage().equals(lang)) {
          idx = i;
          break;
        }
      }
    }
    switchLocale(locales.get((idx + 1) % locales.size()));
  }

  public void switchLocale(Locale newLocale) {
    try {
      if (newLocale == null || newLocale.equals(localeManager.getActiveLocale())) {
        return;
      }
      resetComposition();
      localeManager.setLayer(layer);
      localeManager.setLayerPath(layerPath);
      Map<KeyboardType, URL> urls = localeManager.resolveLayouts(newLocale);
      if (urls.isEmpty()) {
        return;
      }
      updateActiveIme(localeManager.getActiveLocale());
      typePanelMap.clear();
      typeUrlMap.clear();
      typeUrlMap.putAll(urls);
      activeType = null;
      setKeyboardType(KeyboardType.TEXT);
    } catch (Exception e) {
      logger.error(e.getMessage(), e);
    }
  }

  public void switchLayer(DefaultLayer newLayer) {
    if (newLayer == null || newLayer.equals(layer)) {
      return;
    }
    try {
      Locale current =
          localeManager.getActiveLocale() != null ? localeManager.getActiveLocale() : locale;
      this.layer = newLayer;
      this.layerPath = null;
      localeManager.reset();
      resetComposition();
      localeManager.setLayer(layer);
      Map<KeyboardType, URL> urls = localeManager.resolveLayouts(current);
      updateActiveIme(localeManager.getActiveLocale());
      typePanelMap.clear();
      typeUrlMap.clear();
      typeUrlMap.putAll(urls);
      activeType = null;
      setKeyboardType(KeyboardType.TEXT);
    } catch (Exception e) {
      logger.error(e.getMessage(), e);
    }
  }

  public void setKeyboardType(String type) {
    try {
      setKeyboardType(
          type == null || type.isEmpty()
              ? KeyboardType.TEXT
              : KeyboardType.valueOf(type.toUpperCase(Locale.ENGLISH)));
    } catch (Exception e) {
      logger.error("unknown type: {}", type);
      setKeyboardType(KeyboardType.TEXT);
    }
  }

  public void setKeyboardType(KeyboardType type) {
    if (type == null || type.equals(activeType)) {
      return;
    }
    if (type != KeyboardType.TEXT && type != KeyboardType.TEXT_SHIFT) {
      commitComposition();
    }
    activeType = type;
    JPanel panel;
    switch (type) {
      case NUMERIC -> {
        control = false;
        shift = false;
        symbol = false;
        panel = getOrBuildPanel(type);
        if (panel == null) {
          panel = getOrBuildPanel(KeyboardType.SYMBOL);
        }
      }
      case SYMBOL -> {
        control = false;
        shift = false;
        symbol = true;
        panel = getOrBuildPanel(type);
      }
      case SYMBOL_SHIFT -> {
        control = false;
        shift = true;
        symbol = true;
        panel = getOrBuildPanel(type);
      }
      case CTRL -> {
        control = true;
        shift = false;
        symbol = false;
        panel = getOrBuildPanel(type);
      }
      case TEXT_SHIFT -> {
        control = false;
        shift = true;
        symbol = false;
        panel = getOrBuildPanel(type);
      }
      default -> {
        control = false;
        shift = false;
        symbol = false;
        panel = getOrBuildPanel(type);
      }
    }
    if (panel == null) {
      panel = getOrBuildPanel(KeyboardType.TEXT);
    }
    if (panel != null) {
      removeAll();
      add(candidateBar, BorderLayout.NORTH);
      JPanel wrapper = new JPanel(new GridBagLayout());
      wrapper.setOpaque(false);
      wrapper.add(panel);
      add(wrapper, BorderLayout.CENTER);
      revalidate();
      repaint();
      Window win = SwingUtilities.getWindowAncestor(this);
      if (win instanceof KeyBoardWindow && win.isVisible()) {
        win.pack();
        win.repaint();
      }
      if (layoutChangeListener != null) {
        layoutChangeListener.run();
      }
    }
  }

  private JPanel getOrBuildPanel(KeyboardType type) {
    JPanel cached = typePanelMap.get(type);
    if (cached != null) {
      return cached;
    }
    URL url = typeUrlMap.get(type);
    if (url == null) {
      return null;
    }
    try {
      KeyboardLayout layout = layoutParser.parse(url);
      JPanel built = buildLayoutPanel(layout);
      typePanelMap.put(type, built);
      return built;
    } catch (Exception e) {
      logger.error("Failed to build layout panel for {}: {}", type, url, e);
      return null;
    }
  }

  private void setKeyboardType(boolean ctrl, boolean sh, boolean sym) {
    if (ctrl) {
      setKeyboardType(KeyboardType.CTRL);
    } else if (sym) {
      setKeyboardType(sh ? KeyboardType.SYMBOL_SHIFT : KeyboardType.SYMBOL);
    } else {
      setKeyboardType(sh ? KeyboardType.TEXT_SHIFT : KeyboardType.TEXT);
    }
  }

  private JPanel buildLayoutPanel(KeyboardLayout layout) {
    JPanel container = new JPanel();
    container.setLayout(new javax.swing.BoxLayout(container, javax.swing.BoxLayout.Y_AXIS));
    container.setOpaque(false);
    int vgap = (int) Math.round(layout.verticalGap() * scale);
    int hgap = (int) Math.round(layout.horizontalGap() * scale);
    int keyHeight = (int) Math.round(layout.keyHeight() * scale);

    for (int r = 0; r < layout.rows().size(); r++) {
      KeyboardRow row = layout.rows().get(r);
      JPanel rowPanel = new JPanel();
      rowPanel.setLayout(new javax.swing.BoxLayout(rowPanel, javax.swing.BoxLayout.X_AXIS));
      rowPanel.setOpaque(false);
      rowPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, keyHeight));

      int pushIndex = -1;
      for (int c = 1; c < row.keys().size(); c++) {
        if (row.keys().get(c).isPlaceholder()) {
          pushIndex = c;
        }
      }

      for (int c = 0; c < row.keys().size(); c++) {
        if (c > 0) {
          rowPanel.add(javax.swing.Box.createHorizontalStrut(hgap));
        }
        KeyDefinition def = row.keys().get(c);
        int keyW = (int) Math.round(def.keyWidth() * scale);
        Dimension fixed = new Dimension(keyW, keyHeight);

        if (def.isPlaceholder()) {
          JPanel spacer = new JPanel();
          spacer.setOpaque(false);
          spacer.setPreferredSize(fixed);
          spacer.setMinimumSize(fixed);
          spacer.setMaximumSize(fixed);
          rowPanel.add(spacer);
          if (c == pushIndex) {
            rowPanel.add(javax.swing.Box.createHorizontalGlue());
          }
          continue;
        }

        SwingKeyButton button = createKeyButton(def, keyW, keyHeight);
        rowPanel.add(button);
      }

      if (r > 0) {
        container.add(javax.swing.Box.createVerticalStrut(vgap));
      }
      rowPanel.setAlignmentX(CENTER_ALIGNMENT);
      container.add(rowPanel);
    }
    return container;
  }

  private SwingKeyButton createKeyButton(KeyDefinition def, int width, int height) {
    SwingKeyButton button = new SwingKeyButton(def, baseFont, iconFont, scale);
    button.setTheme(theme);
    Dimension fixed = new Dimension(width, height);
    button.setPreferredSize(fixed);
    button.setMinimumSize(fixed);
    button.setMaximumSize(fixed);

    int[] codes = def.codes();
    if (codes.length > 1) {
      for (int i = 1; i < codes.length; i++) {
        button.addExtKeyCode(codes[i], Character.toString((char) codes[i]));
      }
    }
    if (button.getKeyCode() == LOCALE_SWITCH) {
      Locale active =
          localeManager.getActiveLocale() != null ? localeManager.getActiveLocale() : locale;
      if (active != null && !active.getLanguage().isEmpty()) {
        button.setText(active.getLanguage().toUpperCase(Locale.ENGLISH));
      }
      for (Locale l : localeManager.getAvailableLocales().keySet()) {
        button.addExtKeyCode(LOCALE_SWITCH, l.getLanguage().toUpperCase(Locale.ENGLISH));
      }
    }

    if (button.isMovable() || button.getKeyCode() == KeyEvent.VK_SPACE) {
      installMoveHandler(button);
    }

    installButtonBehavior(button);
    return button;
  }

  private void installButtonBehavior(SwingKeyButton button) {
    final Timer repeatTimer =
        button.isRepeatable()
            ? new Timer(
                70,
                e -> {
                  if (!Boolean.TRUE.equals(button.getClientProperty(PROP_DRAGGED))) {
                    handleKeyPress(button);
                  }
                })
            : null;
    if (repeatTimer != null) {
      button.putClientProperty(PROP_REPEAT_TIMER, repeatTimer);
    }
    final Timer longPressTimer =
        !button.getExtKeyCodes().isEmpty() ? new Timer(450, e -> showMultiKeyPopup(button)) : null;
    if (longPressTimer != null) {
      longPressTimer.setRepeats(false);
    }

    button.addMouseListener(
        new MouseAdapter() {
          private boolean longPressTriggered;

          @Override
          public void mousePressed(MouseEvent e) {
            longPressTriggered = false;
            button.putClientProperty(PROP_DRAGGED, Boolean.FALSE);
            button.putClientProperty(PROP_PRESS_SCREEN, e.getLocationOnScreen());
            if (repeatTimer != null) {
              repeatTimer.setInitialDelay(400);
              repeatTimer.start();
            }
            if (longPressTimer != null) {
              longPressTimer.start();
            }
          }

          @Override
          public void mouseReleased(MouseEvent e) {
            boolean wasDragged = Boolean.TRUE.equals(button.getClientProperty(PROP_DRAGGED));
            if (repeatTimer != null) {
              repeatTimer.stop();
            }
            if (longPressTimer != null) {
              if (!longPressTimer.isRunning() && !button.getExtKeyCodes().isEmpty()) {
                longPressTriggered = true;
              }
              longPressTimer.stop();
            }
            if (!wasDragged && !longPressTriggered && button.contains(e.getPoint())) {
              handleKeyPress(button);
            }
          }
        });
  }

  private void showMultiKeyPopup(SwingKeyButton button) {
    Map<String, Integer> ext = button.getExtKeyCodes();
    if (ext.isEmpty()) {
      return;
    }
    int count = ext.size();
    int cols;
    if (count < 6) {
      cols = count;
    } else if (count == 6) {
      cols = 3;
    } else if (count < 9) {
      cols = 4;
    } else {
      cols = 5;
    }
    int rows = (int) Math.ceil((double) count / cols);

    boolean light = theme == KeyboardTheme.LIGHT;
    JPopupMenu menu = new JPopupMenu();
    menu.setFocusable(false);
    menu.setBackground(light ? LIGHT_PANEL_BG : PANEL_BG);
    menu.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(light ? LIGHT_PANEL_BORDER : PANEL_BORDER, 1),
            new EmptyBorder(6, 6, 6, 6)));
    menu.setLayout(new java.awt.GridLayout(rows, cols, 6, 6));

    int keyW = Math.max(38, (int) Math.round(42 * scale));
    int keyH = Math.max(34, (int) Math.round(38 * scale));

    for (Map.Entry<String, Integer> entry : ext.entrySet()) {
      KeyDefinition extDef =
          new KeyDefinition(
              new int[] {entry.getValue()},
              entry.getKey(),
              null,
              null,
              null,
              keyW,
              null,
              false,
              false,
              false);
      SwingKeyButton extBtn = new SwingKeyButton(extDef, baseFont, iconFont, scale);
      extBtn.setTheme(theme);
      extBtn.setPreferredSize(new Dimension(keyW, keyH));
      extBtn.addActionListener(e -> {
        menu.setVisible(false);
        if (entry.getValue() == LOCALE_SWITCH) {
          switchLocale(Locale.forLanguageTag(entry.getKey().toLowerCase(Locale.ENGLISH)));
        } else {
          sendToComponent((char) entry.getValue().intValue(), false);
        }
      });
      menu.add(extBtn);
    }

    Dimension pref = menu.getPreferredSize();
    int x = (button.getWidth() - pref.width) / 2;
    int y = -pref.height - 4;
    menu.show(button, x, y);
  }

  private void handleKeyPress(SwingKeyButton kb) {
    switch (kb.getKeyCode()) {
      case SHIFT_DOWN -> setKeyboardType(control, !shift, symbol);
      case SYMBOL_DOWN -> setKeyboardType(control, shift, !symbol);
      case CLOSE -> {
        if (closeHandler != null) {
          closeHandler.run();
        } else {
          Window win = SwingUtilities.getWindowAncestor(this);
          if (win != null) {
            win.setVisible(false);
          }
        }
      }
      case TAB -> sendToComponent((char) KeyEvent.VK_TAB, true);
      case BACK_SPACE -> sendToComponent((char) KeyEvent.VK_BACK_SPACE, true);
      case DELETE -> sendToComponent((char) KeyEvent.VK_DELETE, true);
      case CTRL_DOWN -> {
        control = !control;
        setKeyboardType(control, shift, symbol);
      }
      case LOCALE_SWITCH -> {
        if (!kb.getExtKeyCodes().isEmpty()) {
          nextLocale();
        } else {
          switchLocale(Locale.forLanguageTag(kb.getText()));
        }
      }
      case ENTER -> sendToComponent((char) KeyEvent.VK_ENTER, true);
      case ARROW_UP -> sendToComponent((char) KeyEvent.VK_UP, true);
      case ARROW_DOWN -> sendToComponent((char) KeyEvent.VK_DOWN, true);
      case ARROW_LEFT -> sendToComponent((char) KeyEvent.VK_LEFT, true);
      case ARROW_RIGHT -> sendToComponent((char) KeyEvent.VK_RIGHT, true);
      case UNDO -> sendToComponent((char) KeyEvent.VK_Z, true);
      case REDO -> sendToComponent((char) KeyEvent.VK_Y, true);
      case HOME -> sendToComponent((char) KeyEvent.VK_HOME, true);
      case END -> sendToComponent((char) KeyEvent.VK_END, true);
      case PAGE_UP -> sendToComponent((char) KeyEvent.VK_PAGE_UP, true);
      case PAGE_DOWN -> sendToComponent((char) KeyEvent.VK_PAGE_DOWN, true);
      case HELP -> sendToComponent((char) KeyEvent.VK_HELP, true);
      case NUMERIC_TYPE -> setKeyboardType(KeyboardType.NUMERIC);
      case EMAIL_TYPE -> setKeyboardType(KeyboardType.EMAIL);
      case URL_TYPE -> setKeyboardType(KeyboardType.URL);
      case CAPS_LOCK -> capsLock = !capsLock;
      case StandardKeyCode.PRINTSCREEN -> sendToComponent((char) KeyEvent.VK_PRINTSCREEN, true);
      case F1 -> sendToComponent((char) KeyEvent.VK_F1, true);
      case F2 -> sendToComponent((char) KeyEvent.VK_F2, true);
      case F3 -> sendToComponent((char) KeyEvent.VK_F3, true);
      case F4 -> sendToComponent((char) KeyEvent.VK_F4, true);
      case F5 -> sendToComponent((char) KeyEvent.VK_F5, true);
      case F6 -> sendToComponent((char) KeyEvent.VK_F6, true);
      case F7 -> sendToComponent((char) KeyEvent.VK_F7, true);
      case F8 -> sendToComponent((char) KeyEvent.VK_F8, true);
      case F9 -> sendToComponent((char) KeyEvent.VK_F9, true);
      case F10 -> sendToComponent((char) KeyEvent.VK_F10, true);
      case F11 -> sendToComponent((char) KeyEvent.VK_F11, true);
      case F12 -> sendToComponent((char) KeyEvent.VK_F12, true);
      default -> {
        if (kb.getKeyText() != null && !kb.getKeyText().isEmpty()) {
          sendTextToComponent(kb.getKeyText(), control);
        } else if (kb.getKeyCode() > 0) {
          sendToComponent((char) kb.getKeyCode(), control);
        }
        if (shift && !capsLock) {
          setKeyboardType(control, false, symbol);
        }
      }
    }
  }

  public void sendToComponent(char ch, boolean ctrl) {
    if (activeIme != null && !control && !symbol) {
      if (ch == KeyEvent.VK_BACK_SPACE) {
        CompositionResult res = activeIme.backspace();
        if (res.consumed()) {
          updateCandidateBar(res);
          return;
        }
      } else if ((ch == KeyEvent.VK_SPACE || ch == KeyEvent.VK_ENTER)
          && (!lastComposition.composing().isEmpty() || !lastComposition.candidates().isEmpty())) {
        String committed =
            !lastComposition.candidates().isEmpty()
                ? lastComposition.candidates().get(0)
                : activeIme.commitAll();
        activeIme.reset();
        updateCandidateBar(CompositionResult.EMPTY);
        sendTextToComponent(committed, false);
        return;
      } else if (ctrl) {
        commitComposition();
      } else {
        CompositionResult res = activeIme.processKey(ch);
        if (res.consumed()) {
          if (!res.committed().isEmpty()) {
            sendTextToComponent(res.committed(), false);
          }
          updateCandidateBar(res);
          return;
        }
      }
    }
    if (ctrl) {
      switch (Character.toUpperCase(ch)) {
        case KeyEvent.VK_MINUS -> {
          if (scale - scaleOffset >= minScale) {
            setScale(scale - scaleOffset);
          }
          return;
        }
        case 0x2B -> {
          if (scale + scaleOffset <= maxScale) {
            setScale(scale + scaleOffset);
          }
          return;
        }
        default -> {}
      }
    }
    for (IRobot robot : robots) {
      robot.sendToComponent(this, ch, ctrl);
    }
  }

  public void sendTextToComponent(String text, boolean ctrl) {
    if (text == null || text.isEmpty()) {
      return;
    }
    for (IRobot robot : robots) {
      robot.sendTextToComponent(this, text, ctrl);
    }
  }

  private void installMoveHandler(SwingKeyButton button) {
    button.addMouseListener(
        new MouseAdapter() {
          @Override
          public void mousePressed(MouseEvent e) {
            if (spaceKeyMove) {
              dragStartScreen = e.getLocationOnScreen();
            }
          }
        });
    button.addMouseMotionListener(
        new MouseMotionAdapter() {
          @Override
          public void mouseDragged(MouseEvent e) {
            if (!spaceKeyMove || dragStartScreen == null) {
              return;
            }
            Point current = e.getLocationOnScreen();
            Point pressScreen = (Point) button.getClientProperty(PROP_PRESS_SCREEN);
            if (pressScreen != null
                && (Math.abs(current.x - pressScreen.x) >= DRAG_THRESHOLD_PX
                    || Math.abs(current.y - pressScreen.y) >= DRAG_THRESHOLD_PX)) {
              button.putClientProperty(PROP_DRAGGED, Boolean.TRUE);
              Object timerObj = button.getClientProperty(PROP_REPEAT_TIMER);
              if (timerObj instanceof Timer t) {
                t.stop();
              }
            }
            int dx = current.x - dragStartScreen.x;
            int dy = current.y - dragStartScreen.y;
            dragStartScreen = current;
            if (dragDeltaConsumer != null) {
              dragDeltaConsumer.accept(dx, dy);
            } else {
              Window win = SwingUtilities.getWindowAncestor(SwingKeyboardPane.this);
              if (win != null) {
                win.setLocation(win.getX() + dx, win.getY() + dy);
              }
            }
          }
        });
  }

  public void addRobotHandler(IRobot robot) {
    robots.add(robot);
  }

  public List<IRobot> getRobotHandler() {
    return Collections.unmodifiableList(robots);
  }

  public void setOnKeyboardCloseButton(Runnable closeHandler) {
    this.closeHandler = closeHandler;
  }

  public void setOnLayoutChanged(Runnable layoutChangeListener) {
    this.layoutChangeListener = layoutChangeListener;
  }

  public void setOnDragDelta(BiConsumer<Integer, Integer> dragDeltaConsumer) {
    this.dragDeltaConsumer = dragDeltaConsumer;
  }

  public DefaultLayer getLayer() {
    return layer;
  }

  public void setLayer(DefaultLayer layer) {
    this.layer = layer;
  }

  public Path getLayerPath() {
    return layerPath;
  }

  public void setLayerPath(Path layerPath) {
    this.layerPath = layerPath;
  }

  public Locale getLocaleSetting() {
    return locale;
  }

  public void setLocaleSetting(Locale locale) {
    this.locale = locale;
  }

  public double getScale() {
    return scale;
  }

  public void setScale(double scale) {
    double clamped = Math.min(maxScale, Math.max(minScale, scale));
    if (Double.compare(this.scale, clamped) == 0) {
      return;
    }
    this.scale = clamped;
    if (!typeUrlMap.isEmpty()) {
      KeyboardType current = activeType != null ? activeType : KeyboardType.TEXT;
      typePanelMap.clear();
      activeType = null;
      setKeyboardType(current);
    }
  }

  public KeyboardTheme getTheme() {
    return theme;
  }

  public void setTheme(KeyboardTheme theme) {
    KeyboardTheme oldTheme = this.theme;
    this.theme = theme != null ? theme : KeyboardTheme.DARK;
    for (JPanel panel : typePanelMap.values()) {
      applyThemeToContainer(panel, this.theme);
    }
    if (candidateBar.isVisible()) {
      renderCandidateBar();
    }
    firePropertyChange("theme", oldTheme, this.theme);
    repaint();
  }

  public void addInputMethodEngine(InputMethodEngine engine) {
    if (engine != null && !imeEngines.contains(engine)) {
      imeEngines.add(engine);
      localeManager.registerInputMethodEngine(engine);
      typePanelMap.clear();
      Locale active =
          localeManager.getActiveLocale() != null ? localeManager.getActiveLocale() : locale;
      updateActiveIme(active);
      KeyboardType current = activeType;
      if (current != null && !typeUrlMap.isEmpty()) {
        activeType = null;
        setKeyboardType(current);
      }
    }
  }

  private void updateActiveIme(Locale targetLocale) {
    InputMethodEngine matched = null;
    if (targetLocale != null) {
      for (InputMethodEngine engine : imeEngines) {
        if (engine.supports(targetLocale)) {
          matched = engine;
          break;
        }
      }
    }
    if (activeIme != matched) {
      resetComposition();
      activeIme = matched;
    }
  }

  public void resetComposition() {
    if (activeIme != null) {
      activeIme.reset();
    }
    candidatePage = 0;
    lastComposition = CompositionResult.EMPTY;
    candidateBar.removeAll();
    candidateBar.setVisible(false);
    revalidate();
    repaint();
    if (layoutChangeListener != null) {
      layoutChangeListener.run();
    }
  }

  private void commitComposition() {
    if (activeIme != null
        && (!lastComposition.composing().isEmpty() || !lastComposition.candidates().isEmpty())) {
      String committed = activeIme.commitAll();
      updateCandidateBar(CompositionResult.EMPTY);
      if (!committed.isEmpty()) {
        sendTextToComponent(committed, false);
      }
    }
  }

  private void updateCandidateBar(CompositionResult result) {
    lastComposition = result != null ? result : CompositionResult.EMPTY;
    candidatePage = 0;
    renderCandidateBar();
  }

  private void renderCandidateBar() {
    candidateBar.removeAll();
    String composing = lastComposition.composing();
    List<String> candidates = lastComposition.candidates();
    boolean hasContent =
        (composing != null && !composing.isEmpty())
            || (candidates != null && !candidates.isEmpty());
    if (!hasContent) {
      candidateBar.setVisible(false);
      revalidate();
      repaint();
      if (layoutChangeListener != null) {
        layoutChangeListener.run();
      }
      return;
    }

    boolean light = theme == KeyboardTheme.LIGHT;
    Color textColor = light ? new Color(0x3C, 0x40, 0x43) : Color.WHITE;
    Color btnBg = light ? Color.WHITE : new Color(0x7E, 0x80, 0x83);
    Color btnBorder = light ? new Color(0xCB, 0xD5, 0xE1) : new Color(0x46, 0x47, 0x49);

    if (composing != null && !composing.isEmpty()) {
      JLabel composingLabel = new JLabel(composing);
      composingLabel.setForeground(textColor);
      composingLabel.setFont(baseFont.deriveFont(Font.BOLD));
      composingLabel.setBorder(new EmptyBorder(2, 6, 2, 6));
      candidateBar.add(composingLabel);
    }

    if (candidates != null && !candidates.isEmpty()) {
      int total = candidates.size();
      int from = candidatePage * CANDIDATE_PAGE_SIZE;
      if (from >= total) {
        candidatePage = 0;
        from = 0;
      }
      int to = Math.min(total, from + CANDIDATE_PAGE_SIZE);

      if (candidatePage > 0) {
        JButton prevBtn = createCandidateButton("◄", btnBg, textColor, btnBorder);
        prevBtn.addActionListener(e -> {
          candidatePage--;
          renderCandidateBar();
        });
        candidateBar.add(prevBtn);
      }

      for (int i = from; i < to; i++) {
        String candidate = candidates.get(i);
        JButton candBtn = createCandidateButton(candidate, btnBg, textColor, btnBorder);
        candBtn.addActionListener(e -> {
          sendTextToComponent(candidate, false);
          resetComposition();
        });
        candidateBar.add(candBtn);
      }

      if (to < total) {
        JButton nextBtn = createCandidateButton("►", btnBg, textColor, btnBorder);
        nextBtn.addActionListener(e -> {
          candidatePage++;
          renderCandidateBar();
        });
        candidateBar.add(nextBtn);
      }
    }

    candidateBar.setVisible(true);
    revalidate();
    repaint();
    if (layoutChangeListener != null) {
      layoutChangeListener.run();
    }
  }

  private JButton createCandidateButton(String text, Color bg, Color fg, Color border) {
    JButton button = new JButton(text);
    button.setFocusable(false);
    button.setRequestFocusEnabled(false);
    button.setFocusPainted(false);
    button.setFont(baseFont);
    button.setBackground(bg);
    button.setForeground(fg);
    button.setOpaque(true);
    button.setMargin(new Insets(2, 8, 2, 8));
    button.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(border), new EmptyBorder(2, 8, 2, 8)));
    return button;
  }

  private static void applyThemeToContainer(java.awt.Container container, KeyboardTheme theme) {
    for (java.awt.Component comp : container.getComponents()) {
      if (comp instanceof SwingKeyButton btn) {
        btn.setTheme(theme);
      } else if (comp instanceof java.awt.Container child) {
        applyThemeToContainer(child, theme);
      }
    }
  }

  public boolean isSpaceKeyMove() {
    return spaceKeyMove;
  }

  public void setSpaceKeyMove(boolean spaceKeyMove) {
    this.spaceKeyMove = spaceKeyMove;
  }

  public boolean isCapsLock() {
    return capsLock;
  }

  public void setCapsLock(boolean capsLock) {
    this.capsLock = capsLock;
  }
}
