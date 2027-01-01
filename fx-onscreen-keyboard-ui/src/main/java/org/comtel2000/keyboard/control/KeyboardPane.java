/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.control;

import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.ServiceLoader;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.WindowEvent;
import javafx.util.Duration;
import org.comtel2000.keyboard.core.CompositionResult;
import org.comtel2000.keyboard.core.DefaultLayer;
import org.comtel2000.keyboard.core.IRobot;
import org.comtel2000.keyboard.core.InputMethodEngine;
import org.comtel2000.keyboard.core.KeyboardLocaleManager;
import org.comtel2000.keyboard.core.KeyboardTheme;
import org.comtel2000.keyboard.core.KeyboardType;
import org.comtel2000.keyboard.event.KeyButtonEvent;
import org.comtel2000.keyboard.robot.FXRobotHandler;
import org.slf4j.LoggerFactory;

public class KeyboardPane extends Region implements EventHandler<KeyButtonEvent> {

  private static final org.slf4j.Logger logger = LoggerFactory.getLogger(KeyboardPane.class);

  private static final String DEFAULT_CSS = "KeyboardButtonStyle.css";
  private static final String LIGHT_CSS = "KeyboardButtonLightStyle.css";

  private record LayoutCacheKey(Locale locale, URL url) {}

  private final List<IRobot> robots = new ArrayList<>();
  private final List<InputMethodEngine> imeEngines = new ArrayList<>();
  private final Map<LayoutCacheKey, Region> layoutCache = new HashMap<>();

  private final HBox candidateBar = new HBox(6);
  private final StackPane keyboardSlot = new StackPane();
  private final VBox rootBox = new VBox(4);
  private InputMethodEngine activeIme;
  private int candidatePage;
  private CompositionResult lastComposition = CompositionResult.EMPTY;

  private KeyboardTheme _theme = KeyboardTheme.DARK;
  private ObjectProperty<KeyboardTheme> theme;
  private String _keyBoardStyle;
  private StringProperty keyBoardStyle;
  private boolean _cacheLayout = true;
  private BooleanProperty cacheLayout;
  private boolean _symbol;
  private BooleanProperty symbol;
  private boolean _shift;
  private BooleanProperty shift;
  private boolean _control;
  private BooleanProperty control;
  private boolean _spaceKeyMove = true;
  private BooleanProperty spaceKeyMove;
  private boolean _capsLock = true;
  private BooleanProperty capsLock;
  private double _scaleOffset = 0.2d;
  private DoubleProperty scaleOffset;
  private double _scale = 1.0d;
  private DoubleProperty scale;
  private double _minScale = 0.7d;
  private DoubleProperty minScale;
  private double _maxScale = 5.0d;
  private DoubleProperty maxScale;
  private DefaultLayer _layer = DefaultLayer.DEFAULT;
  private ObjectProperty<DefaultLayer> layer;
  private Path _layerPath;
  private ObjectProperty<Path> layerPath;
  private Locale _locale = Locale.getDefault();
  private ObjectProperty<Locale> locale;
  private Locale _activeLocale;
  private ObjectProperty<Locale> activeLocale;
  private KeyboardType _activeType;
  private ObjectProperty<KeyboardType> activeType;
  private EventHandler<? super Event> closeEventHandler;

  private double mousePressedX;

  private double mousePressedY;

  private EventHandler<MouseEvent> movedHandler;

  private EventHandler<MouseEvent> draggedHandler;

  private final KeyButtonEventHandler keyButtonEventHandler;
  private final KeyboardLocaleManager localeManager;
  private final LayoutLocaleSwitcher layoutLocaleSwitcher;

  private final KeyboardLocales keyboardLocalesSupplier;

  private final Timelines timelines;
  private java.util.function.BiConsumer<Double, Double> dragDeltaConsumer;

  public KeyboardPane() {
    getStyleClass().add("key-background");
    setFocusTraversable(false);
    keyButtonEventHandler = new KeyButtonEventHandler(this);
    localeManager = new KeyboardLocaleManager();
    layoutLocaleSwitcher = new LayoutLocaleSwitcher(this, localeManager);
    keyboardLocalesSupplier = new KeyboardLocales(localeManager);
    timelines = new Timelines();
    for (InputMethodEngine engine : ServiceLoader.load(InputMethodEngine.class)) {
      imeEngines.add(engine);
    }
    candidateBar.setAlignment(Pos.CENTER_LEFT);
    candidateBar.setPadding(new Insets(4, 8, 2, 8));
    candidateBar.setFocusTraversable(false);
    candidateBar.setVisible(false);
    candidateBar.setManaged(false);
    keyboardSlot.setFocusTraversable(false);
    rootBox.setFocusTraversable(false);
    rootBox.getChildren().setAll(candidateBar, keyboardSlot);
    getChildren().setAll(rootBox);
  }

  @Override
  public String getUserAgentStylesheet() {
    return getKeyBoardStyle();
  }

  public void load() throws Exception {
    if (robots.isEmpty()) {
      logger.debug("load default fx robot handler");
      robots.add(new FXRobotHandler());
    }
    String style = getKeyBoardStyle();
    if (!getStylesheets().contains(style)) {
      getStylesheets().add(style);
    }

    resetComposition();
    layoutLocaleSwitcher.setLayout(getLocale());
    updateActiveIme(getActiveLocale());
    setKeyboardType(KeyboardType.TEXT);

    if (getScale() != 1.0d) {
      setScaleX(getScale());
      setScaleY(getScale());
    }

    setOnZoom(e -> {
      double s = getScale() * e.getTotalZoomFactor();
      if (s >= getMinScale() && s <= getMaxScale()) {
        setScale(s);
        e.consume();
      }
    });

    setOnScroll(e -> {
      double s = getScale() + (e.getDeltaY() > 0.0d ? getScaleOffset() : -getScaleOffset());
      if (s >= getMinScale() && s <= getMaxScale()) {
        setScale(s);
        e.consume();
      }
    });
  }

  void setKeyboardType(boolean ctrl, boolean shift, boolean symbol) {
    if (ctrl) {
      setKeyboardType(KeyboardType.CTRL);
      return;
    }
    if (symbol) {
      setKeyboardType(shift ? KeyboardType.SYMBOL_SHIFT : KeyboardType.SYMBOL);
      return;
    }
    setKeyboardType(shift ? KeyboardType.TEXT_SHIFT : KeyboardType.TEXT);
  }

  public void resetLocale() {
    switchLocale(getLocale());
  }

  public void switchLocale(final Locale local) {
    try {
      if (local == null || local.equals(getActiveLocale())) {
        return;
      }
      resetComposition();
      layoutLocaleSwitcher.setLayout(local);
      updateActiveIme(getActiveLocale());
      setActiveType(null);
      setKeyboardType(KeyboardType.TEXT);
    } catch (Exception e) {
      logger.error(e.getMessage(), e);
    }
  }

  public void nextLocale() {
    var locales = new ArrayList<>(getAvailableLocales().keySet());
    if (locales.size() <= 1) {
      return;
    }
    Locale current = getActiveLocale();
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
    Locale next = locales.get((idx + 1) % locales.size());
    switchLocale(next);
  }

  public void switchLayer(final DefaultLayer layer) {
    if (layer.equals(getLayer())) {
      logger.warn("layer already selected");
      return;
    }
    try {
      Locale current = getActiveLocale() != null ? getActiveLocale() : getLocale();
      resetComposition();
      setLayerPath(null);
      setLayer(layer);
      keyboardLocalesSupplier.reset();

      setActiveLocale(null);
      layoutLocaleSwitcher.setLayout(current);
      updateActiveIme(getActiveLocale());
      setActiveType(null);
      setKeyboardType(KeyboardType.TEXT);
    } catch (Exception e) {
      logger.error(e.getMessage(), e);
    }
  }

  Map<Locale, String> getAvailableLocales() {
    return keyboardLocalesSupplier.get();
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
    if (type != KeyboardType.TEXT && type != KeyboardType.TEXT_SHIFT) {
      commitComposition();
    }
    layoutLocaleSwitcher.switchKeyboardTypeRegion(type, keyboardSlot.getChildren()::setAll);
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

  Region getKeyboardPane(URL layout) {
    if (isCacheLayout()) {
      LayoutCacheKey key = new LayoutCacheKey(getActiveLocale(), layout);
      return layoutCache.computeIfAbsent(key, k -> createKeyboardPane(k.url()));
    }
    return createKeyboardPane(layout);
  }

  Region getKeyboardPane(URL layoutUrl, org.comtel2000.keyboard.model.KeyboardLayout parsedLayout) {
    if (isCacheLayout()) {
      LayoutCacheKey key = new LayoutCacheKey(getActiveLocale(), layoutUrl);
      return layoutCache.computeIfAbsent(
          key,
          k ->
              parsedLayout != null
                  ? new KeyboardRegion(this, parsedLayout)
                  : createKeyboardPane(k.url()));
    }
    return parsedLayout != null
        ? new KeyboardRegion(this, parsedLayout)
        : createKeyboardPane(layoutUrl);
  }

  private Region createKeyboardPane(URL layout) {
    return new KeyboardRegion(this, layout);
  }

  void fireCloseEvent(Event event) {
    if (closeEventHandler == null) {
      new Timeline(
              new KeyFrame(
                  Duration.millis(50),
                  ev ->
                      fireEvent(
                          new WindowEvent(
                              getScene().getWindow(), WindowEvent.WINDOW_CLOSE_REQUEST))))
          .playFromStart();
    } else {
      new Timeline(new KeyFrame(Duration.millis(50), ev -> closeEventHandler.handle(event)))
          .playFromStart();
    }
  }

  void sendTextToComponent(String text, boolean ctrl) {
    if (text == null || text.isEmpty()) {
      return;
    }
    if (robots.isEmpty()) {
      logger.error("no robot handler available");
      return;
    }
    for (IRobot robot : robots) {
      robot.sendTextToComponent(this, text, ctrl);
    }
  }

  /**
   * send keyEvent to iRobot implementation
   *
   * @param ch
   * @param ctrl
   */
  void sendToComponent(char ch, boolean ctrl) {

    logger.trace("send ({}) ctrl={}", ch, ctrl);

    if (activeIme != null && !isControl() && !isSymbol()) {
      if (ch == java.awt.event.KeyEvent.VK_BACK_SPACE) {
        CompositionResult res = activeIme.backspace();
        if (res.consumed()) {
          updateCandidateBar(res);
          return;
        }
      } else if (!ctrl
          && (ch == java.awt.event.KeyEvent.VK_SPACE || ch == java.awt.event.KeyEvent.VK_ENTER)
          && (!lastComposition.composing().isEmpty() || !lastComposition.candidates().isEmpty())) {
        String committed =
            !lastComposition.candidates().isEmpty()
                ? lastComposition.candidates().get(0)
                : activeIme.commitAll();
        activeIme.reset();
        updateCandidateBar(CompositionResult.EMPTY);
        sendTextToComponent(committed, false);
        return;
      } else if (ctrl
          && ch == java.awt.event.KeyEvent.VK_ENTER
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
        case java.awt.event.KeyEvent.VK_MINUS:
          if (getScale() - getScaleOffset() >= getMinScale()) {
            setScale(getScale() - getScaleOffset());
          }
          return;
        case 0x2B:
          if (getScale() + getScaleOffset() <= getMaxScale()) {
            setScale(getScale() + getScaleOffset());
          }
          return;

        default:
          break;
      }
    }

    if (robots.isEmpty()) {
      logger.error("no robot handler available");
      return;
    }
    for (IRobot robot : robots) {
      robot.sendToComponent(this, ch, ctrl);
    }
  }

  public void addRobotHandler(IRobot robot) {
    robots.add(robot);
  }

  public List<IRobot> getRobotHandler() {
    return Collections.unmodifiableList(robots);
  }

  public void removeRobotHandler(IRobot robot) {
    robots.remove(robot);
  }

  public void addInputMethodEngine(InputMethodEngine engine) {
    Objects.requireNonNull(engine);
    if (!imeEngines.contains(engine)) {
      imeEngines.add(engine);
    }
    localeManager.registerInputMethodEngine(engine);
    layoutCache.clear();
    layoutLocaleSwitcher.clearRegionCache();
    updateActiveIme(getActiveLocale());
    KeyboardType current = getActiveType();
    if (current != null) {
      setActiveType(null);
      setKeyboardType(current);
    }
  }

  private void updateActiveIme(Locale locale) {
    activeIme = null;
    if (locale == null) {
      return;
    }
    for (InputMethodEngine engine : imeEngines) {
      if (engine.supports(locale)) {
        activeIme = engine;
        return;
      }
    }
  }

  public void resetComposition() {
    if (activeIme != null) {
      activeIme.reset();
    }
    candidatePage = 0;
    updateCandidateBar(CompositionResult.EMPTY);
  }

  private void updateCandidateBar(CompositionResult result) {
    lastComposition = result != null ? result : CompositionResult.EMPTY;
    candidatePage = 0;
    renderCandidateBar();
  }

  private void renderCandidateBar() {
    candidateBar.getChildren().clear();
    String composing = lastComposition.composing();
    List<String> candidates = lastComposition.candidates();
    if (composing.isEmpty() && candidates.isEmpty()) {
      candidateBar.setVisible(false);
      candidateBar.setManaged(false);
      return;
    }
    if (!composing.isEmpty()) {
      Label compLabel = new Label(composing);
      compLabel.getStyleClass().add("small-style");
      String textColor = getTheme() == KeyboardTheme.LIGHT ? "#3C4043" : "#FFFFFF";
      compLabel.setStyle(
          "-fx-font-weight: bold; -fx-padding: 0 6 0 2; -fx-text-fill: " + textColor + ";");
      compLabel.setFocusTraversable(false);
      candidateBar.getChildren().add(compLabel);
    }
    int pageSize = 6;
    int start = Math.min(candidatePage * pageSize, candidates.size());
    int end = Math.min(start + pageSize, candidates.size());
    if (candidatePage > 0) {
      Button prev = createCandidateButton("◄", false);
      prev.setOnAction(e -> {
        candidatePage--;
        renderCandidateBar();
      });
      candidateBar.getChildren().add(prev);
    }
    for (int i = start; i < end; i++) {
      String cand = candidates.get(i);
      Button candBtn = createCandidateButton(cand, true);
      candBtn.setOnAction(e -> {
        if (activeIme != null) {
          activeIme.reset();
        }
        updateCandidateBar(CompositionResult.EMPTY);
        sendTextToComponent(cand, false);
      });
      candidateBar.getChildren().add(candBtn);
    }
    if (end < candidates.size()) {
      Button next = createCandidateButton("►", false);
      next.setOnAction(e -> {
        candidatePage++;
        renderCandidateBar();
      });
      candidateBar.getChildren().add(next);
    }
    candidateBar.setVisible(true);
    candidateBar.setManaged(true);
  }

  private Button createCandidateButton(String text, boolean primary) {
    Button btn = new Button(text);
    btn.getStyleClass().add("key-button");
    if (!primary) {
      btn.getStyleClass().add("function-key");
    }
    btn.setFocusTraversable(false);
    btn.setMinHeight(28);
    btn.setPrefHeight(28);
    btn.setStyle("-fx-padding: 2 10 2 10;");
    return btn;
  }

  public void setOnKeyboardCloseButton(EventHandler<? super Event> value) {
    closeEventHandler = value;
  }

  public final KeyboardTheme getTheme() {
    return theme == null ? _theme : theme.get();
  }

  public final void setTheme(KeyboardTheme value) {
    KeyboardTheme resolved = value != null ? value : KeyboardTheme.DARK;
    if (theme == null) {
      _theme = resolved;
    } else {
      theme.set(resolved);
    }
    applyThemeStylesheet(resolved);
    if (candidateBar.isVisible()) {
      renderCandidateBar();
    }
  }

  public final ObjectProperty<KeyboardTheme> themeProperty() {
    if (theme == null) {
      theme = new SimpleObjectProperty<>(this, "theme", _theme);
      theme.addListener((obs, oldVal, newVal) ->
          applyThemeStylesheet(newVal != null ? newVal : KeyboardTheme.DARK));
    }
    return theme;
  }

  private void applyThemeStylesheet(KeyboardTheme resolved) {
    if (keyBoardStyle != null || _keyBoardStyle != null) {
      return;
    }
    String darkStyle = getStyleForTheme(KeyboardTheme.DARK);
    String lightStyle = getStyleForTheme(KeyboardTheme.LIGHT);
    if (!getStylesheets().contains(darkStyle) && !getStylesheets().contains(lightStyle)) {
      return;
    }
    String targetStyle = getStyleForTheme(resolved);
    getStylesheets().removeAll(darkStyle, lightStyle);
    if (!getStylesheets().contains(targetStyle)) {
      getStylesheets().add(targetStyle);
    }
  }

  private static String getStyleForTheme(KeyboardTheme theme) {
    String css = theme == KeyboardTheme.LIGHT ? LIGHT_CSS : DEFAULT_CSS;
    return Objects.requireNonNull(KeyboardPane.class.getResource(css)).toString();
  }

  public final String getKeyBoardStyle() {
    if (keyBoardStyle != null) {
      return keyBoardStyle.get();
    }
    if (_keyBoardStyle == null) {
      return getStyleForTheme(getTheme());
    }
    return _keyBoardStyle;
  }

  public final void setKeyBoardStyle(String style) {
    if (keyBoardStyle == null) {
      _keyBoardStyle = style;
    } else {
      keyBoardStyle.set(style);
    }
  }

  public final StringProperty keyBoardStyleProperty() {
    if (keyBoardStyle == null) {
      keyBoardStyle = new SimpleStringProperty(this, "keyBoardStyle", _keyBoardStyle);
    }
    return keyBoardStyle;
  }

  public final boolean isCacheLayout() {
    return cacheLayout == null ? _cacheLayout : cacheLayout.get();
  }

  public final void setCacheLayout(boolean s) {
    if (cacheLayout == null) {
      _cacheLayout = s;
    } else {
      cacheLayout.set(s);
    }
  }

  public final BooleanProperty cacheLayoutProperty() {
    if (cacheLayout == null) {
      cacheLayout = new SimpleBooleanProperty(this, "cacheLayout", _cacheLayout);
    }
    return cacheLayout;
  }

  public final boolean isSymbol() {
    return symbol == null ? _symbol : symbol.get();
  }

  public final void setSymbol(boolean s) {
    if (symbol == null) {
      _symbol = s;
    } else {
      symbol.set(s);
    }
  }

  public final BooleanProperty symbolProperty() {
    if (symbol == null) {
      symbol = new SimpleBooleanProperty(this, "symbol", _symbol);
    }
    return symbol;
  }

  public final boolean isShift() {
    return shift == null ? _shift : shift.get();
  }

  public final void setShift(boolean s) {
    if (shift == null) {
      _shift = s;
    } else {
      shift.set(s);
    }
  }

  public final BooleanProperty shiftProperty() {
    if (shift == null) {
      shift = new SimpleBooleanProperty(this, "shift", _shift);
    }
    return shift;
  }

  public final boolean isControl() {
    return control == null ? _control : control.get();
  }

  public final void setControl(boolean s) {
    if (control == null) {
      _control = s;
    } else {
      control.set(s);
    }
  }

  public final BooleanProperty controlProperty() {
    if (control == null) {
      control = new SimpleBooleanProperty(this, "control", _control);
    }
    return control;
  }

  public final boolean isSpaceKeyMove() {
    return spaceKeyMove == null ? _spaceKeyMove : spaceKeyMove.get();
  }

  public final void setSpaceKeyMove(boolean s) {
    if (spaceKeyMove == null) {
      _spaceKeyMove = s;
    } else {
      spaceKeyMove.set(s);
    }
  }

  public final BooleanProperty spaceKeyMoveProperty() {
    if (spaceKeyMove == null) {
      spaceKeyMove = new SimpleBooleanProperty(this, "spaceKeyMove", _spaceKeyMove);
    }
    return spaceKeyMove;
  }

  public final boolean isCapsLock() {
    return capsLock == null ? _capsLock : capsLock.get();
  }

  public final void setCapsLock(boolean s) {
    if (capsLock == null) {
      _capsLock = s;
    } else {
      capsLock.set(s);
    }
  }

  public final BooleanProperty capsLockProperty() {
    if (capsLock == null) {
      capsLock = new SimpleBooleanProperty(this, "capsLock", _capsLock);
    }
    return capsLock;
  }

  public final double getScaleOffset() {
    return scaleOffset == null ? _scaleOffset : scaleOffset.get();
  }

  public final void setScaleOffset(double s) {
    if (scaleOffset == null) {
      _scaleOffset = s;
    } else {
      scaleOffset.set(s);
    }
  }

  public final DoubleProperty scaleOffsetProperty() {
    if (scaleOffset == null) {
      scaleOffset = new SimpleDoubleProperty(this, "scaleOffset", _scaleOffset);
    }
    return scaleOffset;
  }

  public final double getScale() {
    return scale == null ? _scale : scale.get();
  }

  public final void setScale(double s) {
    if (scale == null) {
      _scale = s;
      setScaleX(_scale);
      setScaleY(_scale);
    } else {
      scale.set(s);
    }
  }

  public final DoubleProperty scaleProperty() {
    if (scale == null) {
      scale = new SimpleDoubleProperty(this, "scale", _scale);
      scale.addListener((l, o, s) -> {
        if (!Objects.equals(o, s)) {
          setScaleX(s.doubleValue());
          setScaleY(s.doubleValue());
        }
      });
    }
    return scale;
  }

  public final double getMinScale() {
    return minScale == null ? _minScale : minScale.get();
  }

  public final void setMinScale(double s) {
    if (minScale == null) {
      _minScale = s;
    } else {
      minScale.set(s);
    }
  }

  public final DoubleProperty minScaleProperty() {
    if (minScale == null) {
      minScale = new SimpleDoubleProperty(this, "minScale", _minScale);
    }
    return minScale;
  }

  public final double getMaxScale() {
    return maxScale == null ? _maxScale : maxScale.get();
  }

  public final void setMaxScale(double s) {
    if (maxScale == null) {
      _maxScale = s;
    } else {
      maxScale.set(s);
    }
  }

  public final DoubleProperty maxScaleProperty() {
    if (maxScale == null) {
      maxScale = new SimpleDoubleProperty(this, "maxScale", _maxScale);
    }
    return maxScale;
  }

  public final DefaultLayer getLayer() {
    return layer == null ? _layer : layer.get();
  }

  public final void setLayer(DefaultLayer l) {
    if (layer == null) {
      _layer = l;
    } else {
      layer.set(l);
    }
  }

  public final ObjectProperty<DefaultLayer> layerProperty() {
    if (layer == null) {
      layer = new SimpleObjectProperty<>(this, "layer", _layer);
    }
    return layer;
  }

  public final Path getLayerPath() {
    return layerPath == null ? _layerPath : layerPath.get();
  }

  public final void setLayerPath(Path l) {
    if (layerPath == null) {
      _layerPath = l;
    } else {
      layerPath.set(l);
    }
  }

  public final ObjectProperty<Path> layerPathProperty() {
    if (layerPath == null) {
      layerPath = new SimpleObjectProperty<>(this, "layerPath", _layerPath);
    }
    return layerPath;
  }

  public final Locale getLocale() {
    return locale == null ? _locale : locale.get();
  }

  public final void setLocale(Locale l) {
    if (locale == null) {
      _locale = l;
    } else {
      locale.set(l);
    }
  }

  public final ObjectProperty<Locale> localeProperty() {
    if (locale == null) {
      locale = new SimpleObjectProperty<>(this, "locale", _locale);
    }
    return locale;
  }

  public final Locale getActiveLocale() {
    return activeLocale == null ? _activeLocale : activeLocale.get();
  }

  public final void setActiveLocale(Locale l) {
    if (activeLocale == null) {
      _activeLocale = l;
    } else {
      activeLocale.set(l);
    }
  }

  public final ObjectProperty<Locale> activeLocaleProperty() {
    if (activeLocale == null) {
      activeLocale = new SimpleObjectProperty<>(this, "activeLocale", _activeLocale);
    }
    return activeLocale;
  }

  public final KeyboardType getActiveType() {
    return activeType == null ? _activeType : activeType.get();
  }

  public final void setActiveType(KeyboardType l) {
    if (activeType == null) {
      _activeType = l;
    } else {
      activeType.set(l);
    }
  }

  public final ObjectProperty<KeyboardType> activeTypeProperty() {
    if (activeType == null) {
      activeType = new SimpleObjectProperty<>(this, "activeType", _activeType);
    }
    return activeType;
  }

  /**
   * Sets a custom drag delta consumer (dx, dy) for moving the keyboard when embedded inside a
   * window instead of moving the top-level window.
   */
  public void setOnDragDelta(java.util.function.BiConsumer<Double, Double> dragDeltaConsumer) {
    this.dragDeltaConsumer = dragDeltaConsumer;
  }

  void installMoveHandler(Node node) {
    if (movedHandler == null) {
      movedHandler =
          e -> {
            if (isSpaceKeyMove()) {
              if (dragDeltaConsumer != null) {
                mousePressedX = e.getScreenX();
                mousePressedY = e.getScreenY();
              } else {
                mousePressedX = getScene().getWindow().getX() - e.getScreenX();
                mousePressedY = getScene().getWindow().getY() - e.getScreenY();
              }
            }
          };
    }
    if (draggedHandler == null) {
      draggedHandler =
          e -> {
            if (isSpaceKeyMove()) {
              if (dragDeltaConsumer != null) {
                double dx = e.getScreenX() - mousePressedX;
                double dy = e.getScreenY() - mousePressedY;
                mousePressedX = e.getScreenX();
                mousePressedY = e.getScreenY();
                dragDeltaConsumer.accept(dx, dy);
              } else {
                getScene().getWindow().setX(e.getScreenX() + mousePressedX);
                getScene().getWindow().setY(e.getScreenY() + mousePressedY);
              }
            }
          };
    }
    node.setOnMouseMoved(movedHandler);
    node.setOnMouseDragged(draggedHandler);
  }

  @Override
  public void handle(KeyButtonEvent event) {
    keyButtonEventHandler.handle(event);
  }

  Timelines timelines() {
    return timelines;
  }
}
