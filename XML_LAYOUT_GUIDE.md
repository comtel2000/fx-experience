# XML Keyboard Layout Structure

This document describes the XML schema, directory layout, key codes, and styling conventions used by `fx-onscreen-keyboard-core` (`KeyboardLayoutParser`, `KeyboardLocaleManager`, and `kb-layout.xsd`).

## 1. Directory & Layer Structure

Embedded layouts live under `fx-onscreen-keyboard-core/src/main/resources/org/comtel2000/keyboard/core/layer/` and are organized by `DefaultLayer` and `Locale`:

```text
layer/
├── kb-layout.xsd                  # XML Schema definition
├── default/                       # DefaultLayer.DEFAULT (standard compact layout)
│   ├── kb-layout.xml              # English (fallback/default locale)
│   ├── kb-layout-shift.xml
│   ├── kb-layout-sym.xml
│   ├── kb-layout-sym-shift.xml
│   ├── kb-layout-ctrl.xml
│   ├── kb-layout-numeric.xml
│   ├── kb-layout-email.xml
│   ├── kb-layout-url.xml
│   ├── de/                        # Locale-specific overrides (German, Spanish, French, etc.)
│   ├── es/
│   ├── fr/
│   ├── it/
│   ├── pl/
│   ├── pt/
│   ├── sv/
│   └── tr/
└── numblock/                      # DefaultLayer.NUMBLOCK (with right-side numpad)
    ├── kb-layout*.xml             # English (fallback/default locale)
    ├── de/
    ├── es/
    ├── fr/
    ├── it/
    ├── pl/
    ├── pt/
    ├── sv/
    └── tr/
```

### Locale & File Resolution (`KeyboardLocaleManager`)

- **Custom layer directory**: You can override the embedded layouts by setting `layerPath` (via `KeyBoardBuilder.layerPath(Path)` / `KeyBoardWindowBuilder.layerPath(Path)`).
- **Locale discovery**: Subdirectories under the active layer folder are registered by language tag (for example `de`, `es`, `fr`, `it`, `pl`, `pt`, `sv`, `tr`). The root directory serves as `Locale.ENGLISH` fallback.
- **Optional IME locales (`InputMethodEngine` SPI)**: Providers discovered via `ServiceLoader<InputMethodEngine>` (such as `fx-onscreen-keyboard-ime` for `ko`, `ja`, `zh`) are automatically registered in `KeyboardLocaleManager`. An engine may supply its own XML layouts via `resolveLayouts(DefaultLayer)` (e.g., Korean 2-Bulsik under `fx-onscreen-keyboard-ime/src/main/resources/org/comtel2000/keyboard/ime/layer/`), while any omitted `KeyboardType`s (such as `ja` Romaji and `zh` Pinyin) automatically fall back to `Locale.ENGLISH` layouts and update the `LOCALE_SWITCH` (`-7`) button label to the active language code (`JA`, `ZH`, `KO`).
- **Per-type fallback**: If a locale directory omits a specific layout file (for example `kb-layout-numeric.xml`), `KeyboardLocaleManager` automatically falls back to the root (`en`) file for that `KeyboardType`.

### `KeyboardType` to Filename Mapping

| `KeyboardType` | XML Filename | Purpose |
|---|---|---|
| `TEXT` | `kb-layout.xml` | Primary lowercase layout |
| `TEXT_SHIFT` | `kb-layout-shift.xml` | Uppercase / shifted layout |
| `SYMBOL` | `kb-layout-sym.xml` | Symbols & numbers page 1 |
| `SYMBOL_SHIFT` | `kb-layout-sym-shift.xml` | Symbols & numbers page 2 |
| `CTRL` | `kb-layout-ctrl.xml` | Function keys (`F1`–`F10`), navigation, clipboard/zoom shortcuts |
| `NUMERIC` | `kb-layout-numeric.xml` | Numeric keypad (`vkType="numeric"`) |
| `EMAIL` | `kb-layout-email.xml` | Email-optimized layout (`vkType="email"`) |
| `URL` | `kb-layout-url.xml` | URL-optimized layout (`vkType="url"`) |

---

## 2. XML Schema (`kb-layout.xsd`)

Schema location: [kb-layout.xsd](file:///c:/Users/comte/git/comtel2000/fx-experience/fx-onscreen-keyboard-core/src/main/resources/org/comtel2000/keyboard/core/layer/kb-layout.xsd)

### `<Keyboard>` (Root Element)

| Attribute | Type | Description |
|---|---|---|
| `keyWidth` | `double` | Default key width (pixels). Individual `<Key>` elements can override this. |
| `keyHeight` | `double` | Default key height (pixels), excluding vertical gap. |
| `horizontalGap` | `double` | Default horizontal spacing between keys (pixels). |
| `verticalGap` | `double` | Default vertical spacing between rows (pixels). |

### `<Row>`

Contains one or more `<Key>` elements.

| Attribute | Type | Values | Description |
|---|---|---|---|
| `rowEdgeFlags` | `string` | `top`, `bottom` | Optional edge hint for the first or last row. |

### `<Key>`

| Attribute | Type | Required | Description |
|---|---|---|---|
| `codes` | `string` | Yes | Primary key code and optional comma-separated popup/extended key codes (decimal Unicode, `0x` hex, or negative `StandardKeyCode`). |
| `keyLabel` | `string` | No | Text or glyph displayed on the key. Defaults to the character for positive `codes` if omitted. |
| `keyOutputText` | `string` | No | Multi-character text emitted when pressed (for example `.com`, `http://`). |
| `popupCharacters` | `string` | No | Comma-separated Unicode characters/codes shown in the long-press popup keyboard. |
| `popupKeyboard` | `string` | No | Path/reference to an XML layout file for a custom popup keyboard. |
| `keyWidth` | `double` | No | Overrides the `<Keyboard>` default `keyWidth` for this key. |
| `horizontalGap` | `double` | No | Overrides horizontal gap before this key (for indentation or spacing, e.g., separating the numblock). |
| `keyEdgeFlags` | `string` | No | `left` or `right` alignment hint. |
| `keyLabelStyle` | `string` | No | Style class for the key label (`.small-style`, `.font-fxkeyboard`, `.font-fxkeyboard-alpha`, etc.). |
| `keyIconStyle` | `string` | No | CSS icon style class reference. |
| `modifier` | `boolean` | No | Marks the key as a modifier (e.g., Shift, Ctrl, Symbol). |
| `sticky` | `boolean` | No | Marks the key as a toggleable sticky key (e.g., Shift, CapsLock, Ctrl). |
| `repeatable` | `boolean` | No | Enables key-repeat while held down (e.g., letters, Backspace, Space, Arrow keys). |
| `movable` | `boolean` | No | Allows dragging the key (typically Spacebar) to reposition the keyboard window without emitting a key event on drag. |

---

## 3. Key Codes (`StandardKeyCode`)

Positive values represent Unicode code points (decimal like `32` for Space, `64` for `@`, or hex like `0x0040`).  
Negative values map to built-in control actions in `org.comtel2000.keyboard.core.StandardKeyCode`:

| Code | Constant | Action |
|---|---|---|
| `-1` | `SHIFT_DOWN` | Toggle Shift layer (`TEXT_SHIFT` / `SYMBOL_SHIFT`) |
| `-2` | `SYMBOL_DOWN` | Toggle Symbol layer (`SYMBOL` / `TEXT`) |
| `-3` | `CLOSE` | Hide/close the keyboard |
| `-4` | `TAB` | Send Tab key |
| `-5` | `BACK_SPACE` | Send Backspace |
| `-6` | `CTRL_DOWN` | Toggle Ctrl layer (`CTRL`) |
| `-7` | `LOCALE_SWITCH` | Open locale switcher popup or cycle active locale |
| `-8` | `DELETE` | Send Delete |
| `-9` | `ENTER` | Send Enter / Return |
| `-10` | `ARROW_UP` | Up arrow |
| `-11` | `ARROW_DOWN` | Down arrow |
| `-12` | `ARROW_LEFT` | Left arrow |
| `-13` | `ARROW_RIGHT` | Right arrow |
| `-14` | `UNDO` | Undo (`Ctrl+Z`) |
| `-15` | `REDO` | Redo (`Ctrl+Y`) |
| `-16` | `NUMERIC_TYPE` | Switch to `NUMERIC` layout |
| `-17` | `EMAIL_TYPE` | Switch to `EMAIL` layout |
| `-18` | `URL_TYPE` | Switch to `URL` layout |
| `-19` | `CAPS_LOCK` | Toggle Caps Lock |
| `-20` | `HOME` | Home key |
| `-21` | `END` | End key |
| `-22` | `PAGE_UP` | Page Up |
| `-23` | `PAGE_DOWN` | Page Down |
| `-24` | `HELP` | Help key |
| `-25` | `PRINTSCREEN` | Print Screen |
| `-112` .. `-123` | `F1` .. `F12` | Function keys `F1` through `F12` |

---

## 4. Styling & Themes

- Keys with negative `codes` (`keyCode < 0`) are automatically styled as function keys (`.function-key` in JavaFX CSS, darker/muted key fill in Swing) to visually distinguish them from character keys.
- Common `keyLabelStyle` classes:
  - `.small-style`: Bold compact label for action keys (`ENTER`, `TAB`, `CTRL`, `ABC`, `?&123`, `EN`).
  - `.font-fxkeyboard`: Uses `FontKeyboardFX.ttf` / vector icons (`BACK_SPACE`, `SHIFT`, `CLOSE`, etc.).
  - `.font-fxkeyboard-alpha`: Translucent move/spacebar icon style.
- Built-in themes (`KeyboardTheme.DARK` and `KeyboardTheme.LIGHT`) style both the keyboard panel (`KeyboardButtonStyle.css` / `KeyboardButtonLightStyle.css` in JavaFX and `SwingKeyboardPane` / `SwingKeyButton` in Swing) and the `DockedKeyboard` container.

---

## 5. Minimal Example

```xml
<?xml version="1.0" encoding="UTF-8"?>
<Keyboard keyWidth="48" keyHeight="44" horizontalGap="6" verticalGap="6">
  <Row rowEdgeFlags="top">
    <Key codes="113" repeatable="true" />
    <Key codes="119" repeatable="true" />
    <Key codes="101,233,232,234,235" repeatable="true" />
    <Key codes="-5" keyLabel="!" keyLabelStyle=".font-fxkeyboard" keyWidth="64" repeatable="true" />
  </Row>
  <Row rowEdgeFlags="bottom">
    <Key codes="-6" keyLabel="CTRL" keyLabelStyle=".small-style" keyWidth="64" modifier="true" sticky="true" />
    <Key codes="-2" keyLabel="?123" keyLabelStyle=".small-style" keyWidth="64" />
    <Key codes="32" keyLabel="3" keyLabelStyle=".font-fxkeyboard-alpha" movable="true" keyWidth="260" repeatable="true" />
    <Key codes="-4" keyLabel="TAB" keyLabelStyle=".small-style" keyWidth="56" />
    <Key codes="-3" keyLabel="A" keyLabelStyle=".font-fxkeyboard" keyWidth="56" />
  </Row>
</Keyboard>
```
