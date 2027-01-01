# AGENTS.md

Guidelines and architecture reference for coding agents and contributors working on **fx-experience** (`fx-onscreen-keyboard` `21.x`).

## Project Overview

`fx-experience` is a lightweight, high-performance, customizable Java 21 virtual on-screen keyboard library with XML layout configuration, supporting both **OpenJFX** and **pure Java Swing** integrations.

- **`main`** is the active **21.x** development line (`21.0.0-SNAPSHOT`, `--release 21`).
- **`dev`** is the Java 17 maintenance branch (`17.x`). Do not backport 21.x module-split or breaking changes to `dev` unless explicitly requested.

## Tech Stack & Toolchain

- **Java**: 21 (`--release 21`, JPMS `module-info.java` per module)
- **Build**: Multi-module Apache Maven 3.9+ managed via **`mise`** (`mise.toml`)
- **UI Modules**: OpenJFX `21.0.13.1` (JavaFX 21 LTS) and pure Java Swing (`java.desktop`)
- **Logging**: `org.slf4j:slf4j-api` (`slf4j-simple` in samples only)
- **Testing**: JUnit 6 (`junit-jupiter-engine`)
- **Formatting**: Spotless (`spotless-maven-plugin`) with **Google Java Format** and BSD 3-Clause license header

### Core Design Rules

1. **Minimal Dependencies**:
   Keep external runtime dependencies to an absolute minimum:
   - `fx-onscreen-keyboard-core`: **only** `java.base` (JDK) and `org.slf4j:slf4j-api`. Never add `java.xml`, JavaFX, Swing/AWT, DI, or utility frameworks.
   - `fx-onscreen-keyboard-ime`: **only** `fx-onscreen-keyboard-core` and `org.slf4j:slf4j-api` (zero UI dependencies).
   - `fx-onscreen-keyboard-ui`: **only** `fx-onscreen-keyboard-core`, `org.openjfx:javafx-controls`, and `org.slf4j:slf4j-api`.
   - `fx-onscreen-keyboard-swing`: **only** `fx-onscreen-keyboard-core` and `org.slf4j:slf4j-api` (zero JavaFX dependencies; uses `java.desktop` only).
   - `fx-onscreen-keyboard-samples`: demo applications (`MainDemo`, `DockedDemo`, `SwingDemo`, `SwingDockedDemo`, `StandAloneApp`).
2. **Stability**:
   - Maintain strict JPMS module boundaries with **zero split packages** (`org.comtel2000.keyboard.core` / `model` / `xml` in `core`, `org.comtel2000.keyboard.ime` in `ime`, `org.comtel2000.keyboard.*` in `ui`, `org.comtel2000.swing.*` in `swing`).
   - Keyboard buttons, candidate bar buttons, and windows must **never steal focus** from the target input control (`setFocusTraversable(false)` in FX, `setFocusable(false)` / `setFocusableWindowState(false)` in Swing).
   - Keep all unit tests headless-safe (`java.awt.headless=true` in Surefire) and validate every embedded XML layout across all `DefaultLayer`s, `Locale`s, and `KeyboardType`s.
3. **Performance**:
   - **Reuse `java.awt.Robot`**: `NativeAsciiRobotHandler` must reuse a single `Robot` instance rather than allocating one per keystroke.
   - **Batch text input**: Dispatch multi-character strings via `IRobot.sendTextToComponent` in a single UI-thread task, and batch consecutive unsupported Unicode characters into one clipboard transfer.
   - **Lazy & off-thread layout loading**: Load `KeyboardType` layouts lazily on demand while keeping the region/panel cache, and pre-parse XML layouts off the JavaFX Application Thread.
   - **Idempotent resource loading**: Guard stylesheet registration in `KeyboardPane.load()` to prevent duplicate entries.
4. **Customizability**:
   - Preserve XML-driven layout configuration (`kb-layout*.xml`), custom `layerPath` overrides, `DefaultLayer` (`DEFAULT`, `NUMBLOCK`), `Locale` switching, and per-control `VkProperties` (`vkType`, `vkLocale`, `vkState`).
   - Support both top-level floating windows (`KeyBoardPopup` / `KeyBoardWindow` as default) and in-window docked mode (`DockedKeyboard` in both JavaFX and Swing).
   - Keep `IRobot` pluggable (`FXRobotHandler`, `AWTRobotHandler`, `NativeAsciiRobotHandler`, or custom implementations via `ServiceLoader` / `addRobotHandler`) and `InputMethodEngine` pluggable (`ServiceLoader` / `addInputMethodEngine`, with optional `fx-onscreen-keyboard-ime` providing `ko`, `ja`, `zh`).
   - Support `DARK` and `LIGHT` `KeyboardTheme`s across keyboard panes, `DockedKeyboard` containers, and extended keybutton popups (`KeyboardButtonStyle.css` / `KeyboardButtonLightStyle.css` in FX, `SwingKeyButton` / `SwingKeyboardPane` in Swing).
5. **Touch-Screen Optimization**:
   - Maintain touch-friendly `48x44` default keycaps (`6px` gaps), clear function-key differentiation (`CTRL`/`STRG`, `?123`/`ABC`, `TAB`, locale switch, close), and zoom/scroll scaling (`0.7x`–`5.0x`).
   - Keep `DockedKeyboard` centered and bottom-docked in a scrollable viewport so it never covers input fields and automatically scrolls focused controls into view, with configurable floating popup fallback for dialogs and secondary windows.
   - Ensure drag-to-move on `movable` keys (e.g. spacebar) suppresses character emission once dragged, and keep long-press extended character popups and `repeatable` keys non-focusable and synced with the active theme.

## Architecture & Module Boundaries

| Module | Responsibility | Key Entry Points |
|---|---|---|
| `fx-onscreen-keyboard-bom` | Flattened Maven BOM (`pom` packaging) managing versions for all `org.comtel2000` keyboard artifacts. | `fx-onscreen-keyboard-bom/pom.xml` |
| `fx-onscreen-keyboard-core` | Pure Java 21 layout model, zero-dependency XML parser, locale/layer discovery, key codes, `InputMethodEngine` SPI, and `IRobot` contract (**no UI dependencies**). | `org.comtel2000.keyboard.core.KeyboardLocaleManager`<br>`org.comtel2000.keyboard.core.IRobot`<br>`org.comtel2000.keyboard.core.InputMethodEngine`<br>`org.comtel2000.keyboard.model.KeyboardLayout`<br>`org.comtel2000.keyboard.xml.KeyboardLayoutParser` |
| `fx-onscreen-keyboard-ime` | Optional pure-Java CJK IME module (`ko` Hangul 2-Bulsik + XML layouts, `ja` Romaji → Hiragana/Katakana, `zh` Pinyin → Hanzi) discovered via `ServiceLoader` (**no UI dependencies**). | `org.comtel2000.keyboard.ime.KoreanHangulEngine`<br>`org.comtel2000.keyboard.ime.JapaneseKanaEngine`<br>`org.comtel2000.keyboard.ime.ChinesePinyinEngine` |
| `fx-onscreen-keyboard-ui` | OpenJFX keyboard controls, floating popup window, in-window `DockedKeyboard`, text input skins, and CSS theme. | `org.comtel2000.keyboard.control.KeyboardPane`<br>`org.comtel2000.keyboard.control.KeyBoardPopup`<br>`org.comtel2000.keyboard.control.DockedKeyboard`<br>`org.comtel2000.keyboard.robot.FXRobotHandler` |
| `fx-onscreen-keyboard-swing` | Pure Java Swing keyboard panel, rounded vector-icon buttons, floating `KeyBoardWindow`, in-window `DockedKeyboard`, and AWT/Robot handlers (**no JavaFX**). | `org.comtel2000.swing.control.SwingKeyboardPane`<br>`org.comtel2000.swing.control.KeyBoardWindow`<br>`org.comtel2000.swing.control.DockedKeyboard`<br>`org.comtel2000.swing.robot.NativeAsciiRobotHandler` |
| `fx-onscreen-keyboard-samples` | Sample applications for FX floating, FX docked, Swing floating, Swing docked, and standalone mode. | `org.comtel2000.samples.fx.MainDemo`<br>`org.comtel2000.samples.fx.DockedDemo`<br>`org.comtel2000.samples.swing.SwingDemo`<br>`org.comtel2000.samples.swing.SwingDockedDemo` |

## Build & Verification Commands

All toolchain versions are pinned in `mise.toml`. Run commands through `mise` (or directly with `mvn` when Java 21 + Maven 3.9 are on `PATH`):

```shell
mise install               # Install pinned Java 21 and Maven 3.9
mise trust                 # Trust mise.toml if prompted
mise run build             # Compile and install all modules (skip tests)
mise run test              # Run all JUnit tests
mise run format            # Format all Java files with Spotless (Google Java Format)
mise run format-check      # Verify formatting without modifying files
mise run verify            # Clean, test, format-check, and package all modules
mise run run               # Launch JavaFX floating demo (MainDemo)
mise run run-docked        # Launch JavaFX in-window docked keyboard demo
mise run run-swing         # Launch pure Swing floating demo (SwingDemo)
mise run run-swing-docked  # Launch pure Swing in-window docked keyboard demo
```

Before finishing any change, run `mvn spotless:apply` (if Java files were edited) and `mvn clean verify`.

## Testing Guidelines

Keep the test suite fast, deterministic, and focused on preventing layout, XML parsing, and input regressions:

- **Core XML & Layout Tests** (`fx-onscreen-keyboard-core`):
  - Validate every embedded XML layout across all `DefaultLayer`s, `Locale`s, and `KeyboardType`s (`KeyboardLayoutParserTest`).
  - Test `XmlHelper`, hex/multi-key/placeholder parsing, and malformed XML error handling.
- **IME Engine & Layout Tests** (`fx-onscreen-keyboard-ime`):
  - Verify Korean Hangul 2-Bulsik Jamo composition/splitting/backspace, Japanese Romaji-to-Kana conversion, Chinese Pinyin dictionary/prefix lookup, `ServiceLoader` locale discovery, and parsing of all embedded Korean XML layouts across `DEFAULT` and `NUMBLOCK` layers (`ImeEngineTest`).
- **UI & Swing Tests** (`fx-onscreen-keyboard-ui`, `fx-onscreen-keyboard-swing`):
  - Verify lazy `KeyboardType` switching, locale switching, duplicate stylesheet prevention, batched `sendTextToComponent`, `DockedKeyboard` attachment, non-focusable compact buttons, and `NativeAsciiRobotHandler` robot reuse/clipboard batching.
  - Avoid brittle pixel-snapshot tests or tests that require a live display when running in headless mode.
