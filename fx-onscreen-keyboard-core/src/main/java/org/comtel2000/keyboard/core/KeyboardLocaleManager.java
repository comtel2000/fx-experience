/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.keyboard.core;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.ServiceLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Discovers available keyboard layout locales and resolves layout XML URLs for each {@link
 * KeyboardType} without any UI toolkit dependency.
 */
public class KeyboardLocaleManager {

  private static final Logger logger = LoggerFactory.getLogger(KeyboardLocaleManager.class);

  private static final String DEFAULT_XML_PATH = "layer";
  private static final String FONT_RESOURCE = "FontKeyboardFX.ttf";
  private static final String IME_MARKER = "ime:";

  private final Map<Locale, String> availableLocales = new LinkedHashMap<>();
  private final List<InputMethodEngine> registeredImeEngines = new ArrayList<>();
  private DefaultLayer layer = DefaultLayer.DEFAULT;
  private Path layerPath;
  private Locale activeLocale;

  public DefaultLayer getLayer() {
    return layer;
  }

  public void setLayer(DefaultLayer layer) {
    this.layer = Objects.requireNonNull(layer);
  }

  public Path getLayerPath() {
    return layerPath;
  }

  public void setLayerPath(Path layerPath) {
    this.layerPath = layerPath;
  }

  public Locale getActiveLocale() {
    return activeLocale;
  }

  public void setActiveLocale(Locale activeLocale) {
    this.activeLocale = activeLocale;
  }

  public void reset() {
    availableLocales.clear();
    activeLocale = null;
  }

  public static URL getDefaultFontUrl() {
    return KeyboardLocaleManager.class.getResource(FONT_RESOURCE);
  }

  public Map<Locale, String> getAvailableLocales() {
    if (!availableLocales.isEmpty()) {
      return Collections.unmodifiableMap(availableLocales);
    }
    if (layerPath == null) {
      String l = String.valueOf(layer).toLowerCase(Locale.ENGLISH);
      String path = String.format("%s/%s", DEFAULT_XML_PATH, l);
      URL url = Objects.requireNonNull(KeyboardLocaleManager.class.getResource(path));
      logger.debug("use embedded layer path: {}", url);
      if (url.toExternalForm().contains("!")) {
        availableLocales.put(Locale.ENGLISH, path);
        readJarLocales(url);
        registerImeLocales();
        return Collections.unmodifiableMap(availableLocales);
      }

      try {
        layerPath = Paths.get(url.toURI());
      } catch (URISyntaxException e) {
        logger.error(e.getMessage(), e);
      }
    }
    if (layerPath != null) {
      availableLocales.put(Locale.ENGLISH, layerPath.toString());
      try (var stream = Files.newDirectoryStream(layerPath)) {
        for (var p : stream) {
          if (Files.isDirectory(p)) {
            var locale = Locale.forLanguageTag(p.getFileName().toString());
            availableLocales.put(locale, p.toString());
          }
        }
      } catch (IOException e) {
        logger.error(e.getMessage(), e);
      }
    }
    registerImeLocales();
    logger.debug("locales: {}", availableLocales.keySet());
    return Collections.unmodifiableMap(availableLocales);
  }

  public void registerInputMethodEngine(InputMethodEngine engine) {
    if (engine != null && !registeredImeEngines.contains(engine)) {
      registeredImeEngines.add(engine);
      if (!availableLocales.isEmpty()) {
        Locale imeLocale = Locale.forLanguageTag(engine.getLocale().getLanguage());
        availableLocales.putIfAbsent(imeLocale, IME_MARKER + imeLocale.getLanguage());
      }
    }
  }

  private void registerImeLocales() {
    for (InputMethodEngine engine : registeredImeEngines) {
      Locale imeLocale = Locale.forLanguageTag(engine.getLocale().getLanguage());
      availableLocales.putIfAbsent(imeLocale, IME_MARKER + imeLocale.getLanguage());
    }
    for (InputMethodEngine engine : ServiceLoader.load(InputMethodEngine.class)) {
      Locale imeLocale = Locale.forLanguageTag(engine.getLocale().getLanguage());
      availableLocales.putIfAbsent(imeLocale, IME_MARKER + imeLocale.getLanguage());
    }
  }

  private void readJarLocales(URL url) {
    var array = url.toExternalForm().split("!");
    try (var fs = FileSystems.newFileSystem(URI.create(array[0]), Collections.emptyMap())) {
      final var path = fs.getPath(array[1]);
      String base =
          array[1].endsWith("/") ? array[1].substring(0, array[1].length() - 1) : array[1];
      try (var stream = Files.newDirectoryStream(path)) {
        for (var p : stream) {
          if (Files.isDirectory(p)) {
            var lang = p.getFileName().toString().replace("/", "");
            availableLocales.put(Locale.forLanguageTag(lang), base + "/" + lang);
          }
        }
      }
    } catch (Exception e) {
      logger.error(e.getMessage(), e);
    }
  }

  /**
   * Resolves the best matching locale from {@link #getAvailableLocales()} and returns the layout
   * XML {@link URL}s for all {@link KeyboardType}s, or an empty map if the resolved locale is
   * already active.
   */
  public Map<KeyboardType, URL> resolveLayouts(final Locale requestedLocale) throws Exception {
    var localeMap = getAvailableLocales();
    Locale target;
    if (localeMap.containsKey(requestedLocale)) {
      target = requestedLocale;
    } else if (localeMap.containsKey(Locale.forLanguageTag(requestedLocale.getLanguage()))) {
      target = Locale.forLanguageTag(requestedLocale.getLanguage());
    } else {
      target = Locale.ENGLISH;
    }

    if (target.equals(activeLocale)) {
      logger.debug("locale already active: {}", target);
      return Collections.emptyMap();
    }
    activeLocale = target;
    logger.debug("use keyboard local: {}", activeLocale);
    String root = localeMap.get(activeLocale);

    Map<KeyboardType, URL> result = new EnumMap<>(KeyboardType.class);
    if (root != null && root.startsWith(IME_MARKER)) {
      boolean matched = false;
      for (InputMethodEngine engine : registeredImeEngines) {
        if (engine.supports(activeLocale)) {
          result.putAll(engine.resolveLayouts(layer));
          matched = true;
          break;
        }
      }
      if (!matched) {
        for (InputMethodEngine engine : ServiceLoader.load(InputMethodEngine.class)) {
          if (engine.supports(activeLocale)) {
            result.putAll(engine.resolveLayouts(layer));
            break;
          }
        }
      }
      String fallbackRoot = localeMap.get(Locale.ENGLISH);
      putMissingFallbackUrl(result, KeyboardType.TEXT, fallbackRoot, "kb-layout.xml");
      putMissingFallbackUrl(result, KeyboardType.TEXT_SHIFT, fallbackRoot, "kb-layout-shift.xml");
      putMissingFallbackUrl(result, KeyboardType.SYMBOL, fallbackRoot, "kb-layout-sym.xml");
      putMissingFallbackUrl(
          result, KeyboardType.SYMBOL_SHIFT, fallbackRoot, "kb-layout-sym-shift.xml");
      putMissingFallbackUrl(result, KeyboardType.CTRL, fallbackRoot, "kb-layout-ctrl.xml");
      putMissingFallbackUrl(result, KeyboardType.NUMERIC, fallbackRoot, "kb-layout-numeric.xml");
      putMissingFallbackUrl(result, KeyboardType.EMAIL, fallbackRoot, "kb-layout-email.xml");
      putMissingFallbackUrl(result, KeyboardType.URL, fallbackRoot, "kb-layout-url.xml");
      return result;
    }

    putLayoutUrl(result, KeyboardType.TEXT, root, "kb-layout.xml");
    putLayoutUrl(result, KeyboardType.TEXT_SHIFT, root, "kb-layout-shift.xml");
    putLayoutUrl(result, KeyboardType.SYMBOL, root, "kb-layout-sym.xml");
    putLayoutUrl(result, KeyboardType.SYMBOL_SHIFT, root, "kb-layout-sym-shift.xml");
    putLayoutUrl(result, KeyboardType.CTRL, root, "kb-layout-ctrl.xml");
    putLayoutUrl(result, KeyboardType.NUMERIC, root, "kb-layout-numeric.xml");
    putLayoutUrl(result, KeyboardType.EMAIL, root, "kb-layout-email.xml");
    putLayoutUrl(result, KeyboardType.URL, root, "kb-layout-url.xml");
    return result;
  }

  private void putLayoutUrl(Map<KeyboardType, URL> map, KeyboardType type, String root, String file)
      throws Exception {
    URL url = resolveResourceOrFile(root, file);
    if (url != null) {
      map.put(type, url);
      return;
    }
    String defaultRoot = getAvailableLocales().get(Locale.ENGLISH);
    if (defaultRoot == null) {
      logger.error("layout: {} / {} not found - no default available", root, file);
      return;
    }
    URL defaultUrl = resolveResourceOrFile(defaultRoot, file);
    if (defaultUrl != null) {
      map.put(type, defaultUrl);
    }
  }

  private void putMissingFallbackUrl(
      Map<KeyboardType, URL> map, KeyboardType type, String fallbackRoot, String file)
      throws Exception {
    if (map.containsKey(type)) {
      return;
    }
    URL url = resolveResourceOrFile(fallbackRoot, file);
    if (url != null) {
      map.put(type, url);
    }
  }

  private URL resolveResourceOrFile(String root, String file) throws Exception {
    if (root == null) {
      return null;
    }
    String normalizedRoot = root.endsWith("/") ? root.substring(0, root.length() - 1) : root;
    URL url = KeyboardLocaleManager.class.getResource(normalizedRoot + "/" + file);
    if (url == null && Files.exists(Paths.get(normalizedRoot, file))) {
      url = Paths.get(normalizedRoot, file).toUri().toURL();
    }
    return url;
  }
}
