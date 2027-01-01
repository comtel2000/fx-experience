/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.control;

import java.net.URL;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import javafx.scene.layout.Region;
import org.comtel2000.keyboard.core.KeyboardLocaleManager;
import org.comtel2000.keyboard.core.KeyboardType;
import org.comtel2000.keyboard.model.KeyboardLayout;
import org.comtel2000.keyboard.xml.KeyboardLayoutParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class LayoutLocaleSwitcher {

  private static final Logger logger = LoggerFactory.getLogger(LayoutLocaleSwitcher.class);

  private final Map<KeyboardType, Region> typeRegionMap = new EnumMap<>(KeyboardType.class);
  private final Map<KeyboardType, URL> typeUrlMap = new EnumMap<>(KeyboardType.class);
  private final Map<URL, KeyboardLayout> parsedLayoutCache = new ConcurrentHashMap<>();

  private final KeyboardPane keyboard;
  private final KeyboardLocaleManager localeManager;

  LayoutLocaleSwitcher(KeyboardPane keyboard, KeyboardLocaleManager localeManager) {
    this.keyboard = keyboard;
    this.localeManager = localeManager;
  }

  void setLayout(final Locale local) throws Exception {
    logger.debug("try to set keyboard local: {}->{}", keyboard.getActiveLocale(), local);

    localeManager.setLayer(keyboard.getLayer());
    localeManager.setLayerPath(keyboard.getLayerPath());
    localeManager.setActiveLocale(keyboard.getActiveLocale());

    Map<KeyboardType, URL> urls = localeManager.resolveLayouts(local);
    if (localeManager.getLayerPath() != null && keyboard.getLayerPath() == null) {
      keyboard.setLayerPath(localeManager.getLayerPath());
    }
    if (urls.isEmpty()) {
      return;
    }
    keyboard.setActiveLocale(localeManager.getActiveLocale());
    typeRegionMap.clear();
    typeUrlMap.clear();
    typeUrlMap.putAll(urls);

    // Pre-parse remaining layout XMLs off the JavaFX Application Thread
    final Map<KeyboardType, URL> snapshot = new EnumMap<>(urls);
    Thread.ofVirtual()
        .name("fxok-layout-preparer")
        .start(() -> {
          KeyboardLayoutParser parser = new KeyboardLayoutParser();
          for (URL url : snapshot.values()) {
            parsedLayoutCache.computeIfAbsent(
                url,
                u -> {
                  try {
                    return parser.parse(u);
                  } catch (Exception e) {
                    logger.warn("Failed to pre-parse layout: {}", u, e);
                    return null;
                  }
                });
          }
        });
  }

  void clearRegionCache() {
    typeRegionMap.clear();
  }

  private Region getRegion(KeyboardType type) {
    Region cached = typeRegionMap.get(type);
    if (cached != null) {
      return cached;
    }
    URL url = typeUrlMap.get(type);
    if (url == null) {
      return null;
    }
    KeyboardLayout preParsed = parsedLayoutCache.get(url);
    Region region = keyboard.getKeyboardPane(url, preParsed);
    typeRegionMap.put(type, region);
    return region;
  }

  private Region getRegionOrDefault(KeyboardType type, KeyboardType defaultRegion) {
    Region region = getRegion(type);
    return region != null ? region : getRegion(defaultRegion);
  }

  void switchKeyboardTypeRegion(KeyboardType type, Consumer<Region> consumer) {
    logger.debug("try to set type: {}->{}", keyboard.getActiveType(), type);
    if (type.equals(keyboard.getActiveType())) {
      return;
    }
    keyboard.setActiveType(type);
    Region pane;
    switch (type) {
      case NUMERIC:
        keyboard.setControl(false);
        keyboard.setShift(false);
        keyboard.setSymbol(false);
        pane = getRegionOrDefault(type, KeyboardType.SYMBOL);
        break;
      case SYMBOL:
        keyboard.setControl(false);
        keyboard.setShift(false);
        keyboard.setSymbol(true);
        pane = getRegion(type);
        break;
      case SYMBOL_SHIFT:
        keyboard.setControl(false);
        keyboard.setShift(true);
        keyboard.setSymbol(true);
        pane = getRegion(type);
        break;
      case CTRL:
        keyboard.setControl(true);
        keyboard.setShift(false);
        keyboard.setSymbol(false);
        pane = getRegion(type);
        break;
      case TEXT_SHIFT:
        keyboard.setControl(false);
        keyboard.setShift(true);
        keyboard.setSymbol(false);
        pane = getRegion(type);
        break;
      case EMAIL, URL:
      default:
        keyboard.setControl(false);
        keyboard.setShift(false);
        keyboard.setSymbol(false);
        pane = getRegion(type);
        break;
    }
    if (pane == null) {
      pane = getRegion(KeyboardType.TEXT);
    }
    consumer.accept(pane);
  }
}
