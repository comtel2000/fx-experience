# fx-onscreen-keyboard

[![CI](https://github.com/comtel2000/fx-experience/actions/workflows/ci.yml/badge.svg)](https://github.com/comtel2000/fx-experience/actions/workflows/ci.yml)
[![Maven Central Version](https://img.shields.io/maven-central/v/org.comtel2000/fx-parent)](https://central.sonatype.com/artifact/org.comtel2000/fx-parent)
[![License](https://img.shields.io/badge/license-BSD--3--Clause-blue.svg)](http://opensource.org/licenses/BSD-3-Clause)

Lightweight, high-performance **Java 21** virtual on-screen keyboard library with [XML layout configuration](XML_LAYOUT_GUIDE.md), decoupled **OpenJFX 21** and **pure Java Swing** UI integrations, supporting both default **floating** popup/window mode and in-window **docked** mode.

## Highlights in 21.x

- **Modular Java 21 Architecture (JPMS)**:
  - `fx-onscreen-keyboard-core`: Pure Java 21 layout model, zero-dependency XML parser ([XML Layout Guide](XML_LAYOUT_GUIDE.md)), locale/layer discovery, `InputMethodEngine` SPI, and `IRobot` contract (**zero UI/XML module dependencies**).
  - `fx-onscreen-keyboard-ime`: Optional CJK IME module (**Korean** 2-Bulsik Hangul, **Japanese** Romaji → Hiragana/Katakana, **Chinese** Pinyin → Hanzi) discovered automatically via `ServiceLoader`, with a theme-aware Candidate Bar in both JavaFX and Swing.
  - `fx-onscreen-keyboard-ui`: OpenJFX 21 controls, floating `KeyBoardPopup`, in-window `DockedKeyboard`, text input skins, and CSS themes.
  - `fx-onscreen-keyboard-swing`: Pure Java Swing (`java.desktop`) `SwingKeyboardPane`, floating `KeyBoardWindow`, in-window `DockedKeyboard`, and AWT/Robot handlers (**zero JavaFX dependencies**).
  - `fx-onscreen-keyboard-bom`: Flattened Maven Bill of Materials (`pom`) managing all `org.comtel2000` keyboard artifacts.
- **Multi-Language & Optional CJK IME Support**:
  - Built-in layouts for `en`, `de`, `es`, `fr`, `it`, `pl`, `pt`, `sv`, and `tr` across both `DEFAULT` and `NUMBLOCK` layers, plus optional `ko`, `ja`, and `zh` via `fx-onscreen-keyboard-ime`.
- **Floating (Default) & In-Window Docked Mode (`DockedKeyboard`)**:
  - **Floating (Default)**: Detached top-level `KeyBoardPopup` (JavaFX) / `KeyBoardWindow` (Swing) positioned near the focused control and freely draggable via the spacebar.
  - **Docked**: `DockedKeyboard` embeds centered at the bottom of a JavaFX `Scene` or Swing `RootPaneContainer` inside a scrollable viewport that never covers input fields, automatically scrolls focused controls into view, and supports an optional floating popup fallback for dialogs and secondary windows.
- **Touch-Screen Optimized**:
  - Touch-friendly `48x44` keycaps (`6px` gaps) with pinch/scroll scaling (`0.7x`–`5.0x`), `DARK` / `LIGHT` themes, long-press extended character popups, hold-to-repeat keys, `TAB` key access, and drag-to-move spacebar without unintended space input.

## Sample Themes & Layouts

**Dark Theme (`KeyboardTheme.DARK`):**

![Dark Theme](doc/theme_dark.png)

**Light Theme (`KeyboardTheme.LIGHT`):**

![Light Theme](doc/theme_light.png)

**Control Layer (`KeyboardType.CTRL`):**

![Control Layer](doc/num_block_ctrl.png)

## Modules

| Module | Description |
|---|---|
| `fx-onscreen-keyboard-bom` | Maven BOM for `fx-onscreen-keyboard-*` artifacts |
| `fx-onscreen-keyboard-core` | Pure Java 21 XML layout parser, model, locales, key codes, `InputMethodEngine` SPI, and `IRobot` |
| `fx-onscreen-keyboard-ime` | Optional CJK IME module (`ko` Hangul, `ja` Romaji/Kana, `zh` Pinyin) loaded via `ServiceLoader` |
| `fx-onscreen-keyboard-ui` | OpenJFX 21 keyboard controls, floating popup, and `DockedKeyboard` |
| `fx-onscreen-keyboard-swing` | Pure Java Swing keyboard panel, floating `KeyBoardWindow`, and `DockedKeyboard` |
| `fx-onscreen-keyboard-samples` | Demo applications ([JavaFX samples](fx-onscreen-keyboard-samples/src/main/java/org/comtel2000/samples/fx) & [Swing samples](fx-onscreen-keyboard-samples/src/main/java/org/comtel2000/samples/swing)) |

## Build & Run Demos

- **JavaFX Samples** ([`samples/fx`](fx-onscreen-keyboard-samples/src/main/java/org/comtel2000/samples/fx)):
  - [`MainDemo.java`](fx-onscreen-keyboard-samples/src/main/java/org/comtel2000/samples/fx/MainDemo.java) (`mise run run` — floating default)
  - [`DockedDemo.java`](fx-onscreen-keyboard-samples/src/main/java/org/comtel2000/samples/fx/DockedDemo.java) (`mise run run-docked`)
  - [`StandAloneApp.java`](fx-onscreen-keyboard-samples/src/main/java/org/comtel2000/samples/fx/StandAloneApp.java)
- **Swing Samples** ([`samples/swing`](fx-onscreen-keyboard-samples/src/main/java/org/comtel2000/samples/swing)):
  - [`SwingDemo.java`](fx-onscreen-keyboard-samples/src/main/java/org/comtel2000/samples/swing/SwingDemo.java) (`mise run run-swing` — floating default)
  - [`SwingDockedDemo.java`](fx-onscreen-keyboard-samples/src/main/java/org/comtel2000/samples/swing/SwingDockedDemo.java) (`mise run run-swing-docked`)
  - [`StandAloneApp.java`](fx-onscreen-keyboard-samples/src/main/java/org/comtel2000/samples/swing/StandAloneApp.java)

Toolchain versions (Java 21 & Maven 3.9) are managed via [`mise.toml`](mise.toml):

```shell
mise trust                 # Trust mise.toml once
mise run verify            # Clean, test, format-check, and package all modules
mise run run               # Launch JavaFX floating keyboard demo (MainDemo)
mise run run-docked        # Launch JavaFX in-window docked keyboard demo
mise run run-swing         # Launch pure Swing floating keyboard demo (SwingDemo)
mise run run-swing-docked  # Launch pure Swing in-window docked keyboard demo
```

Or directly with Maven (requires JDK 21 and Maven 3.9+):

```shell
mvn clean verify
```

## Maven Dependency

Import the BOM and add either the JavaFX or pure Swing UI module:

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.comtel2000</groupId>
      <artifactId>fx-onscreen-keyboard-bom</artifactId>
      <version>21.0.0-SNAPSHOT</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<!-- JavaFX UI -->
<dependency>
  <groupId>org.comtel2000</groupId>
  <artifactId>fx-onscreen-keyboard-ui</artifactId>
</dependency>

<!-- OR Pure Swing UI (no JavaFX) -->
<dependency>
  <groupId>org.comtel2000</groupId>
  <artifactId>fx-onscreen-keyboard-swing</artifactId>
</dependency>

<!-- Optional: CJK Input Method Engines (ko, ja, zh) auto-discovered via ServiceLoader -->
<dependency>
  <groupId>org.comtel2000</groupId>
  <artifactId>fx-onscreen-keyboard-ime</artifactId>
</dependency>
```

## In-Window Docked Keyboard Usage

**JavaFX:**

```java
KeyboardPane keyboard = KeyBoardBuilder.create()
    .initLocale(Locale.ENGLISH)
    .layer(DefaultLayer.NUMBLOCK)
    .build();
DockedKeyboard.attach(scene, keyboard);
```

**Pure Swing:**

```java
SwingKeyboardPane keyboard = KeyBoardWindowBuilder.create()
    .initLocale(Locale.ENGLISH)
    .layer(DefaultLayer.NUMBLOCK)
    .buildPane();
DockedKeyboard.attach(frame, keyboard);
```

## License

[BSD 3-Clause License](LICENSE.txt)
