# Planet Computers Hardware Keyboards (Cosmo Communicator & Astro Slide 5G)

This document records the official Planet Computers physical keyboard models, regional layouts, hardware key matrix, Android input behavior, auto-detection rules, and complete `Fn` / `Shift+Fn` mappings encoded in Omalauncher for Planet Computers.

## Sources

1. **Planet Computers Official Support Portal** — device guides, keyboard configuration, and Planet Keyboard Android app (`com.gemini.keyboard`):
   - https://support.planetcom.co.uk/
   - https://support.planetcom.co.uk/index.php/Cosmo_Configuration
   - https://support.planetcom.co.uk/index.php/Linux_for_Cosmo
   - https://play.google.com/store/apps/details?id=com.gemini.keyboard
2. **Official Gemian / Planet Computers XKB Symbol Definitions** (`planet_vndr/cosmo` and `planet_vndr/astro`, 26 regional variants):
   - https://github.com/gemian/xkeyboard-config/blob/bookworm/symbols/planet_vndr/cosmo
   - https://github.com/gemian/xkeyboard-config/blob/bookworm/symbols/planet_vndr/astro
3. **Official Planet Computers Linux/Android Kernel AW9523 Keyboard Drivers** (matrix layout, evdev codes, and `InputDevice` name `"Integrated keyboard"`):
   - Cosmo Communicator (MT6771, Kernel 4.4): https://github.com/gemian/cosmo-linux-kernel-4.4/blob/packaging/drivers/misc/mediatek/aw9523/aw9523_key.c
   - Astro Slide 5G (MT6873): https://github.com/planet-com/astro-kernel/blob/main/drivers/misc/mediatek/aw9523/aw9523_key.c

## Hardware Matrix & Cosmo vs Astro Differences

Both the **Cosmo Communicator** (Android 9, MediaTek MT6771 / Helio P70) and **Astro Slide 5G** (Android 11+, MediaTek MT6873 / Dimensity 800) use the same AW9523 I2C keyboard controller matrix (`AW9523_I2C_NAME = "Integrated keyboard"`) with 5 compact rows and **no dedicated physical `-`, `=`, `[`, `]`, `;`, `/`, or `\` keys**. Those symbols live on the `Fn` and `Shift+Fn` layers.

- **Android `Fn` key event**: On Android, pressing `Fn` emits Linux `KEY_FN` (`464`) → Android `KeyEvent.KEYCODE_FUNCTION` and sets `KeyEvent.META_FUNCTION_ON`. (In Gemian Linux kernel builds, Cosmo patches that matrix entry to `KEY_LEFTMETA` / XKB `ISO_Level3_Shift`, while Astro's kernel keeps `KEY_FN`.)
- **Common navigation & function combos (all layouts)**:
  - `Shift + Fn + 1..0` → `F1` .. `F10`
  - `Fn + Up` / `Fn + Down` → `PageUp` / `PageDown`
  - `Fn + Left` / `Fn + Right` → `Home` / `End`
  - `Shift + Del (Backspace)` → forward `Delete`
  - `Fn + Tab` → `Caps Lock`
- **Cosmo vs Astro layout difference**: All 26 regional layouts are identical between Cosmo Communicator and Astro Slide 5G except **Japanese (`jp`)**, where Cosmo maps `Fn + ,` (`AB08`) to `ISO_First_Group` and `Fn + Left Alt` to `ISO_Last_Group`, whereas Astro maps `Fn + ,` / `Shift+Fn+,` to `ISO_Next_Group` / `ISO_Prev_Group` and `Fn + Left Alt` / `Shift+Fn+Left Alt` to `Menu` / `×`.
- **Omalauncher launcher shortcuts**:
  - Bottom-left `Ctrl` acts as `Super` for launcher shortcuts (`Left Ctrl + 1..9` workspaces, `Left Ctrl + F` full-screen, `Left Ctrl + Shift + W` close window, `Left Ctrl + Tab` cycle agent windows, `Left Ctrl + Esc` leave terminal, custom `Left Ctrl + Shift + <Letter>` shortcuts), while standard terminal chords (`Ctrl+C`, `Ctrl+D`, `Ctrl+W`, `Ctrl+Z`, `Ctrl+R`, `Ctrl+B`) continue working normally inside terminals.
  - `Fn + Z` (and `Left Ctrl + Alt + Z`) toggles Stay Awake; `Fn + X` (and `Left Ctrl + Alt + X`) triggers Display Off.

## Root Cause of Broken `Fn` Keys in the Arch Linux Terminal

Previously, `KeyboardBridge.handle(event)` (`app/src/main/kotlin/dev/omalauncher/ui/Keyboard.kt`) mapped Android `KeyEvent` solely by `Keys.evdev(event)` (`KeyEvent.keyCode` → US evdev scancode) and forwarded raw evdev codes to `TerminalKeyboard` (`app/src/main/kotlin/dev/omalauncher/terminal/TerminalKeyboard.kt`) and the Wayland server (`app/src/main/kotlin/dev/omalauncher/wayland/Keymap.kt`):

1. `KeyboardBridge.handle()` ignored both `KeyEvent.META_FUNCTION_ON` (`Fn`) and `KeyEvent.unicodeChar`. `Keys.byKeyCode` had no entry for `KEYCODE_FUNCTION`, so pressing `Fn` forwarded raw evdev `464` (unmapped in `TerminalKeyboard.byCode` and the US XKB keymap).
2. Pressing `Fn + O` arrived as `KEYCODE_O` with `META_FUNCTION_ON`. `KeyboardBridge` dropped `Fn` and sent raw evdev `24` (`KEY_O`), so `TerminalKeyboard` typed literal `o` instead of `-` (and `p` instead of `=` for `Fn + P`).
3. `TerminalKeyboard.byCode` hardcoded a US QWERTY layout with no `Fn` layer and no regional keymaps, so non-US Planet keyboards (UK, DE, FR, CH, IT, ES, Nordic, etc.) also produced US symbols instead of their printed legends.

The fix introduces `PlanetKeyboardLayouts`, `PlanetKeyboardConfig`, and `PlanetKeyTranslator`, integrated into `KeyboardBridge.handle()`. It tracks `KEYCODE_FUNCTION` / `META_FUNCTION_ON`, resolves plain / `Shift` / `Fn` / `Shift+Fn` / dead-key combinations across all 26 official Planet layouts, supports `Ctrl`/`Alt` + `Fn` terminal chords (e.g., `Ctrl + Fn + 7` for `Ctrl + [`), preserves all `Left Ctrl`/Super and standard terminal shortcuts, and lets hardware media/volume/brightness `Fn` keys pass back to Android.

## Auto-Detection vs Manual Selection

- **Model detection (reliable)**: `PlanetKeyboardDetector.detectModel()` checks `Build.MODEL`, `Build.DEVICE`, `Build.PRODUCT`, `Build.MANUFACTURER`, `Build.BRAND`, `Build.HARDWARE` (`mt6771` vs `mt6873`), Android SDK level, and connected non-virtual alphabetic `InputDevice` names (`"Integrated keyboard"` / `aw9523`).
- **Regional layout detection (best-effort + manual override)**: Because all 26 regional Planet keyboards share the exact same AW9523 electrical matrix and do not expose a hardware country code, Android cannot identify physical keycap printing from hardware alone unless a regional `.kcm` (such as `com.gemini.keyboard`) is configured in Android Settings. `PlanetKeyboardDetector.detectLayout()` first probes the internal `InputDevice.keyCharacterMap` across discriminating base, `Shift`, and `Fn` keys; if a configured regional/Planet `.kcm` is detected, it matches against all 26 layouts. Otherwise it falls back to the active IME subtype / system `Locale` (and defaults to `gb`). Users can always override both model and regional layout in **Settings › Key Mapping**.

## Official Regional Layouts (26 Variants)

| ID | Code | Layout | Type | `-` | `=` | `+` | `_` | `\|` | `\\` | `[` | `]` | `{` | `}` |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `gb` | `UK` | English (UK) | QWERTY | Fn+O | Fn+P | Fn+I | Fn+J | Fn+1 | Fn+3 | Fn+7 | Fn+8 | Fn+9 | Fn+0 |
| `us` | `US` | English (US) | QWERTY | Fn+O | Fn+P | Fn+I | Fn+J | Sh+' | ' | Fn+7 | Fn+8 | Fn+9 | Fn+0 |
| `ie` | `IE` | English (Ireland / ROI) | QWERTY (identical to UK) | Fn+O | Fn+P | Fn+I | Fn+J | Fn+1 | Fn+3 | Fn+7 | Fn+8 | Fn+9 | Fn+0 |
| `de` | `DE` | German | QWERTZ | Fn+K | Sh+0 | Fn+L | Fn+G | Fn+R | Fn+3 | Fn+8 | Fn+9 | Fn+7 | Fn+0 |
| `ch-de` | `CH` | Swiss German | QWERTZ | ' | Sh+0 | Sh+1 | Sh+' | Fn+R | Fn+7 | Fn+8 | Fn+9 | Sh+Fn+8 | Sh+Fn+9 |
| `at` | `AT` | Austrian | QWERTZ (identical to DE) | Fn+K | Sh+0 | Fn+L | Fn+G | Fn+R | Fn+3 | Fn+8 | Fn+9 | Fn+7 | Fn+0 |
| `fr` | `FR` | French | AZERTY | 6 | Fn+0 | Fn+6 | 8 | Fn+R | Fn+3 | Fn+7 | Fn+8 | Fn+U | Fn+I |
| `be` | `BE` | Belgian | AZERTY (identical to FR) | 6 | Fn+0 | Fn+6 | 8 | Fn+R | Fn+3 | Fn+7 | Fn+8 | Fn+U | Fn+I |
| `it` | `IT` | Italian | QWERTY | Fn+. | Sh+0 | Fn+I | Fn+M | Fn+2 | Fn+1 | Fn+Y | Fn+U | Fn+H | Fn+J |
| `es` | `ES` | Spanish | QWERTY | Fn+U | Sh+0 | Fn+Y | Fn+G | Fn+1 | Fn+L | Fn+7 | Fn+8 | Fn+9 | Fn+0 |
| `cat` | `CAT` | Catalan | QWERTY | Fn+U | Sh+0 | Fn+Y | Fn+G | Fn+1 | Fn+L | Fn+7 | Fn+8 | Fn+9 | Fn+0 |
| `pt` | `PT` | Portuguese | QWERTY | Fn+I | Sh+0 | Fn+U | Fn+K | Fn+1 | Fn+S | Fn+8 | Fn+9 | Fn+7 | Fn+0 |
| `se` | `SE` | Swedish (Nordic) | QWERTY | Fn+U | Sh+0 | Fn+Y | Fn+G | Fn+X | Fn+L | Fn+8 | Fn+9 | Fn+7 | Fn+0 |
| `fi` | `FI` | Finnish (Nordic) | QWERTY (identical to SE) | Fn+U | Sh+0 | Fn+Y | Fn+G | Fn+X | Fn+L | Fn+8 | Fn+9 | Fn+7 | Fn+0 |
| `no` | `NO` | Norwegian (Nordic) | QWERTY | Fn+U | Sh+0 | Fn+Y | Fn+I | Fn+1 | Fn+3 | Fn+8 | Fn+9 | Fn+7 | Fn+0 |
| `dk` | `DK` | Danish (Nordic) | QWERTY (identical to NO) | Fn+U | Sh+0 | Fn+Y | Fn+I | Fn+1 | Fn+3 | Fn+8 | Fn+9 | Fn+7 | Fn+0 |
| `jp` | `JP` | Japanese (English / Kana) | QWERTY + Kana Group 2 | Sh+, | Fn+I | Sh+. | Fn+H | Fn+1 | Fn+3 | Fn+7 | Fn+8 | Sh+Fn+7 | Sh+Fn+8 |
| `ru` | `RU` | Russian (English / Cyrillic) | QWERTY + Cyrillic Group 2 | Fn+O | Fn+P | Fn+I | Fn+R | Fn+Z | Fn+3 | Fn+7 | Fn+8 | Fn+9 | Fn+0 |
| `ara` | `AR` | Arabic (English / Arabic) | QWERTY + Arabic Group 2 | Fn+9 | — | Fn+0 | Fn+Y | Fn+L | Fn+3 | Fn+7 | Fn+8 | — | — |
| `cz` | `CZ` | Czech (QWERTZ / QWERTY) | QWERTZ + QWERTY Group 2 | ' | Fn+0 | 1 | Sh+' | Fn+3 | Fn+2 | Fn+W | Fn+E | Fn+7 | Fn+8 |
| `sk` | `SK` | Slovak (QWERTZ / QWERTY) | QWERTZ + QWERTY Group 2 | ' | Fn+0 | 1 | Sh+' | Fn+3 | Fn+2 | Fn+W | Fn+E | Fn+7 | Fn+8 |
| `hr` | `HR` | Croatian | QWERTZ | Fn+U | Sh+0 | Sh+3 | Fn+G | Fn+R | Fn+3 | Fn+7 | Fn+8 | Fn+9 | Fn+0 |
| `gr` | `GR` | Greek (English / Greek) | QWERTY + Greek Group 2 | Fn+O | Fn+P | Fn+I | Fn+K | — | Fn+3 | Fn+7 | Fn+8 | Fn+9 | Fn+0 |
| `hu` | `HU` | Hungarian | QWERTZ | ' | Sh+8 | Sh+4 | Sh+' | Sh+Fn+W | Fn+3 | Fn+8 | Fn+9 | Fn+6 | Fn+7 |
| `pl` | `PL` | Polish | QWERTY | Fn+I | Fn+P | Fn+Y | Fn+J | Fn+4 | Fn+3 | Fn+7 | Fn+8 | Fn+9 | Fn+0 |
| `dvorak-us` | `DV` | English (US Dvorak) | Dvorak | Fn+9 | Fn+0 | Fn+I | Fn+' | Fn+O | Fn+P | Fn+5 | Fn+6 | Fn+7 | Fn+8 |

## Key `Fn` and `Shift+Fn` Reference (Primary Regional Layouts)

### English (UK) — `gb` (also Ireland `ie`)

| Key | Plain | Shift | Fn | Shift+Fn |
| --- | --- | --- | --- | --- |
| `1` | 1 | ! | \| | F1 |
| `2` | 2 | " | # | F2 |
| `3` | 3 | £ | \ | F3 |
| `4` | 4 | $ | € | F4 |
| `5` | 5 | % | < | F5 |
| `6` | 6 | ^ | > | F6 |
| `7` | 7 | & | [ | F7 |
| `8` | 8 | * | ] | F8 |
| `9` | 9 | ( | { | F9 |
| `0` | 0 | ) | } | F10 |
| `Q` | q | Q | Play/Pause | Ω |
| `W` | w | W | Prev | Ł |
| `E` | e | E | Next | ™ |
| `R` | r | R | Print | ® |
| `T` | t | T | Mute | ¥ |
| `Y` | y | Y | ← | → |
| `U` | u | U | ↓ | ↑ |
| `I` | i | I | + | ± |
| `O` | o | O | - | Ø |
| `P` | p | P | = | Þ |
| `A` | a | A | Apps | Æ |
| `S` | s | S | ß | § |
| `D` | d | D | Desktop | Ð |
| `F` | f | F | Search | ª |
| `G` | g | G | ŋ | Ŋ |
| `H` | h | H | ÷ | dead ¨ |
| `J` | j | J | _ | dead ^ |
| `K` | k | K | @ | ° |
| `L` | l | L | ; | dead ˇ |
| `'` | ' | ~ | : | dead ´ |
| `Z` | z | Z | « | dead . |
| `X` | x | X | » | dead ˙ |
| `C` | c | C | Vol- | © |
| `V` | v | V | Vol+ | ‘ |
| `B` | b | B | Bright- | KbdLight- |
| `N` | n | N | Bright+ | KbdLight+ |
| `M` | m | M | \` | dead \` |
| `,` | , | / | Menu | × |
| `.` | . | ? | ☺ | dead ~ |

### English (US) — `us`

| Key | Plain | Shift | Fn | Shift+Fn |
| --- | --- | --- | --- | --- |
| `1` | 1 | ! | ~ | F1 |
| `2` | 2 | @ | \` | F2 |
| `3` | 3 | # | £ | F3 |
| `4` | 4 | $ | € | F4 |
| `5` | 5 | % | < | F5 |
| `6` | 6 | ^ | > | F6 |
| `7` | 7 | & | [ | F7 |
| `8` | 8 | * | ] | F8 |
| `9` | 9 | ( | { | F9 |
| `0` | 0 | ) | } | F10 |
| `Q` | q | Q | Play/Pause | Ω |
| `W` | w | W | Prev | Ł |
| `E` | e | E | Next | ™ |
| `R` | r | R | Print | ® |
| `T` | t | T | Mute | ¥ |
| `Y` | y | Y | ← | → |
| `U` | u | U | ↓ | ↑ |
| `I` | i | I | + | ± |
| `O` | o | O | - | Ø |
| `P` | p | P | = | Þ |
| `A` | a | A | Apps | Æ |
| `S` | s | S | ß | § |
| `D` | d | D | Desktop | Ð |
| `F` | f | F | Search | ª |
| `G` | g | G | ŋ | Ŋ |
| `H` | h | H | ÷ | dead ¨ |
| `J` | j | J | _ | dead ^ |
| `K` | k | K | ; | ° |
| `L` | l | L | " | dead ˇ |
| `'` | \ | \| | : | dead ´ |
| `Z` | z | Z | « | dead . |
| `X` | x | X | » | dead ˙ |
| `C` | c | C | Vol- | © |
| `V` | v | V | Vol+ | ‘ |
| `B` | b | B | Bright- | KbdLight- |
| `N` | n | N | Bright+ | KbdLight+ |
| `M` | m | M | ' | dead \` |
| `,` | , | / | Menu | × |
| `.` | . | ? | ☺ | dead ~ |

### German — `de` (also Austrian `at`)

| Key | Plain | Shift | Fn | Shift+Fn |
| --- | --- | --- | --- | --- |
| `1` | 1 | ! | ~ | F1 |
| `2` | 2 | " | # | F2 |
| `3` | 3 | § | \ | F3 |
| `4` | 4 | $ | € | F4 |
| `5` | 5 | % | < | F5 |
| `6` | 6 | & | > | F6 |
| `7` | 7 | / | { | F7 |
| `8` | 8 | ( | [ | F8 |
| `9` | 9 | ) | ] | F9 |
| `0` | 0 | = | } | F10 |
| `Q` | q | Q | Play/Pause | Ω |
| `W` | w | W | Prev | Ł |
| `E` | e | E | Next | ™ |
| `R` | r | R | \| | ® |
| `T` | t | T | Mute | ¥ |
| `Y` | z | Z | Print | < |
| `U` | u | U | ü | Ü |
| `I` | i | I | \` | ± |
| `O` | o | O | ö | Ö |
| `P` | p | P | = | Apps |
| `A` | a | A | ä | Ä |
| `S` | s | S | ß | § |
| `D` | d | D | Desktop | Ð |
| `F` | f | F | Search | ª |
| `G` | g | G | _ | Ŋ |
| `H` | h | H | ÷ | dead ¨ |
| `J` | j | J | ' | dead horn |
| `K` | k | K | - | ° |
| `L` | l | L | + | Ł |
| `'` | ? | * | @ | dead ˇ |
| `Z` | y | Y | ^ | < |
| `X` | x | X | ° | > |
| `C` | c | C | Vol- | © |
| `V` | v | V | Vol+ | ‘ |
| `B` | b | B | Bright- | KbdLight- |
| `N` | n | N | Bright+ | KbdLight+ |
| `M` | m | M | μ | Μ |
| `,` | , | ; | Menu | × |
| `.` | . | : | ☺ | ÷ |

### Swiss German — `ch-de`

| Key | Plain | Shift | Fn | Shift+Fn |
| --- | --- | --- | --- | --- |
| `1` | 1 | + | § | F1 |
| `2` | 2 | " | # | F2 |
| `3` | 3 | * | $ | F3 |
| `4` | 4 | ç | € | £ |
| `5` | 5 | % | < | F5 |
| `6` | 6 | & | > | F6 |
| `7` | 7 | / | \ | F7 |
| `8` | 8 | ( | [ | { |
| `9` | 9 | ) | ] | } |
| `0` | 0 | = | ~ | F10 |
| `Q` | q | Q | Play/Pause | Ω |
| `W` | w | W | Prev | Ł |
| `E` | e | E | Next | ™ |
| `R` | r | R | \| | ® |
| `T` | t | T | Mute | ¥ |
| `Y` | z | Z | Print | < |
| `U` | u | U | ü | Ü |
| `I` | i | I | \` | ± |
| `O` | o | O | ö | Ö |
| `P` | p | P | É | Apps |
| `A` | a | A | ä | Ä |
| `S` | s | S | ß | § |
| `D` | d | D | Desktop | Ð |
| `F` | f | F | Search | ª |
| `G` | g | G | Apps | Ŋ |
| `H` | h | H | @ | dead ¨ |
| `J` | j | J | ' | dead horn |
| `K` | k | K | ? | ° |
| `L` | l | L | é | Ł |
| `'` | - | _ | À | dead ˇ |
| `Z` | y | Y | ^ | < |
| `X` | x | X | ° | > |
| `C` | c | C | Vol- | © |
| `V` | v | V | Vol+ | ‘ |
| `B` | b | B | Bright- | KbdLight- |
| `N` | n | N | Bright+ | KbdLight+ |
| `M` | m | M | ! | Μ |
| `,` | , | ; | Menu | × |
| `.` | . | : | ☺ | ÷ |

### French (AZERTY) — `fr` (also Belgian `be`)

| Key | Plain | Shift | Fn | Shift+Fn |
| --- | --- | --- | --- | --- |
| `1` | & | 1 | ~ | F1 |
| `2` | é | 2 | # | F2 |
| `3` | " | 3 | \ | F3 |
| `4` | ' | 4 | € | F4 |
| `5` | ( | 5 | ) | F5 |
| `6` | - | 6 | + | F6 |
| `7` | è | 7 | [ | F7 |
| `8` | _ | 8 | ] | F8 |
| `9` | ç | 9 | ^ | F9 |
| `0` | à | 0 | = | F10 |
| `Q` | a | A | Play/Pause | Æ |
| `W` | z | Z | Prev | < |
| `E` | e | E | Next | ¢ |
| `R` | r | R | \| | ® |
| `T` | t | T | Mute | ¥ |
| `Y` | y | Y | · | → |
| `U` | u | U | { | ↑ |
| `I` | i | I | } | ± |
| `O` | o | O | $ | Ø |
| `P` | p | P | * | Þ |
| `A` | q | Q | Apps | dead ˝ |
| `S` | s | S | § | ¬ |
| `D` | d | D | Desktop | dead ˘ |
| `F` | f | F | Search | dead ° |
| `G` | g | G | _ | dead ¯ |
| `H` | h | H | Print | dead ¨ |
| `J` | j | J | % | dead ^ |
| `K` | k | K | ! | ¡ |
| `L` | l | L | @ | dead ˇ |
| `'` | m | M | µ | dead ´ |
| `Z` | w | W | < | « |
| `X` | x | X | > | » |
| `C` | c | C | Vol- | © |
| `V` | v | V | Vol+ | dead . |
| `B` | b | B | Bright- | KbdLight- |
| `N` | n | N | Bright+ | KbdLight+ |
| `M` | ; | . | \` | dead \` |
| `,` | , | ? | Menu | × |
| `.` | : | / | ☺ | dead ~ |

### Italian — `it`

| Key | Plain | Shift | Fn | Shift+Fn |
| --- | --- | --- | --- | --- |
| `1` | 1 | ! | \ | F1 |
| `2` | 2 | " | \| | F2 |
| `3` | 3 | £ | € | F3 |
| `4` | 4 | $ | @ | F4 |
| `5` | 5 | % | \` | F5 |
| `6` | 6 | & | ° | F6 |
| `7` | 7 | / | ^ | F7 |
| `8` | 8 | ( | ' | F8 |
| `9` | 9 | ) | ? | F9 |
| `0` | 0 | = | ì | F10 |
| `Q` | q | Q | Play/Pause | Ω |
| `W` | w | W | Prev | Ł |
| `E` | e | E | Next | ™ |
| `R` | r | R | Print | ® |
| `T` | t | T | Mute | ¥ |
| `Y` | y | Y | [ | → |
| `U` | u | U | ] | ↑ |
| `I` | i | I | + | ± |
| `O` | o | O | * | Ø |
| `P` | p | P | # | Þ |
| `A` | a | A | Apps | Æ |
| `S` | s | S | ~ | § |
| `D` | d | D | Desktop | Ð |
| `F` | f | F | Search | ª |
| `G` | g | G | ☺ | Ŋ |
| `H` | h | H | { | dead ¨ |
| `J` | j | J | } | dead ^ |
| `K` | k | K | ò | ° |
| `L` | l | L | à | dead ˇ |
| `'` | è | é | ù | dead ´ |
| `Z` | z | Z | < | dead . |
| `X` | x | X | > | dead ˙ |
| `C` | c | C | Vol- | © |
| `V` | v | V | Vol+ | ‘ |
| `B` | b | B | Bright- | KbdLight- |
| `N` | n | N | Bright+ | KbdLight+ |
| `M` | m | M | _ | dead \` |
| `,` | , | ; | Menu | × |
| `.` | . | : | - | dead ~ |

### Spanish — `es` (and Catalan `cat`)

| Key | Plain | Shift | Fn | Shift+Fn |
| --- | --- | --- | --- | --- |
| `1` | 1 | ! | \| | F1 |
| `2` | 2 | " | @ | F2 |
| `3` | 3 | £ | # | F3 |
| `4` | 4 | $ | ~ | F4 |
| `5` | 5 | % | € | F5 |
| `6` | 6 | & | * | F6 |
| `7` | 7 | / | [ | F7 |
| `8` | 8 | ( | ] | F8 |
| `9` | 9 | ) | { | F9 |
| `0` | 0 | = | } | F10 |
| `Q` | q | Q | Play/Pause | Ω |
| `W` | w | W | Prev | Ł |
| `E` | e | E | Next | ™ |
| `R` | r | R | Print | ® |
| `T` | t | T | Mute | ¥ |
| `Y` | y | Y | + | → |
| `U` | u | U | - | ↑ |
| `I` | i | I | ¡ | ± |
| `O` | o | O | ¿ | Ø |
| `P` | p | P | ? | Þ |
| `A` | a | A | Apps | Æ |
| `S` | s | S | ° | § |
| `D` | d | D | Desktop | Ð |
| `F` | f | F | Search | ª |
| `G` | g | G | _ | Ŋ |
| `H` | h | H | ¬ | dead ¨ |
| `J` | j | J | < | dead ^ |
| `K` | k | K | > | ° |
| `L` | l | L | \ | dead ˇ |
| `'` | ñ | Ñ | ç | Ç |
| `Z` | z | Z | ª | dead . |
| `X` | x | X | º | dead ˙ |
| `C` | c | C | Vol- | © |
| `V` | v | V | Vol+ | ‘ |
| `B` | b | B | Bright- | KbdLight- |
| `N` | n | N | Bright+ | KbdLight+ |
| `M` | m | M | ' | dead \` |
| `,` | , | ; | Menu | × |
| `.` | . | : | ☺ | dead ~ |

### Swedish / Finnish (Nordic) — `se` / `fi`

| Key | Plain | Shift | Fn | Shift+Fn |
| --- | --- | --- | --- | --- |
| `1` | 1 | ! | § | F1 |
| `2` | 2 | " | @ | F2 |
| `3` | 3 | # | £ | F3 |
| `4` | 4 | ¤ | $ | F4 |
| `5` | 5 | % | € | F5 |
| `6` | 6 | & | * | F6 |
| `7` | 7 | / | { | F7 |
| `8` | 8 | ( | [ | F8 |
| `9` | 9 | ) | ] | F9 |
| `0` | 0 | = | } | F10 |
| `Q` | q | Q | Play/Pause | Ω |
| `W` | w | W | Prev | Ł |
| `E` | e | E | Next | ™ |
| `R` | r | R | dead ^ | ® |
| `T` | t | T | Mute | þ |
| `Y` | y | Y | + | ± |
| `U` | u | U | - | ü |
| `I` | i | I | \` | ı |
| `O` | o | O | ? | ø |
| `P` | p | P | å | Å |
| `A` | a | A | Apps | æ |
| `S` | s | S | ~ | dead ~ |
| `D` | d | D | Desktop | Ð |
| `F` | f | F | Search | ª |
| `G` | g | G | _ | ° |
| `H` | h | H | ÷ | dead ¨ |
| `J` | j | J | < | « |
| `K` | k | K | > | » |
| `L` | l | L | \ | dead / |
| `'` | ö | Ö | ä | Ä |
| `Z` | z | Z | ʒ | Ʒ |
| `X` | x | X | \| | × |
| `C` | c | C | Vol- | © |
| `V` | v | V | Vol+ | ‘ |
| `B` | b | B | Bright- | KbdLight- |
| `N` | n | N | Bright+ | KbdLight+ |
| `M` | m | M | ' | dead ´ |
| `,` | , | ; | Menu | dead ¨ |
| `.` | . | : | ☺ | ÷ |

### Norwegian / Danish (Nordic) — `no` / `dk`

| Key | Plain | Shift | Fn | Shift+Fn |
| --- | --- | --- | --- | --- |
| `1` | 1 | ! | \| | F1 |
| `2` | 2 | " | @ | F2 |
| `3` | 3 | # | \ | F3 |
| `4` | 4 | ¤ | $ | F4 |
| `5` | 5 | % | ^ | F5 |
| `6` | 6 | & | ° | F6 |
| `7` | 7 | / | { | F7 |
| `8` | 8 | ( | [ | F8 |
| `9` | 9 | ) | ] | F9 |
| `0` | 0 | = | } | F10 |
| `Q` | q | Q | Play/Pause | Ω |
| `W` | w | W | Prev | Ł |
| `E` | e | E | Next | ™ |
| `R` | r | R | Print | ® |
| `T` | t | T | Mute | ¥ |
| `Y` | y | Y | + | → |
| `U` | u | U | - | ↑ |
| `I` | i | I | _ | ± |
| `O` | o | O | ø | Ø |
| `P` | p | P | å | Å |
| `A` | a | A | Apps | ¸ |
| `S` | s | S | ß | ˛ |
| `D` | d | D | Desktop | Ð |
| `F` | f | F | Search | ª |
| `G` | g | G | ☺ | Ŋ |
| `H` | h | H | £ | dead ¨ |
| `J` | j | J | € | dead ^ |
| `K` | k | K | ~ | ° |
| `L` | l | L | * | dead ˇ |
| `'` | ' | ? | æ | Æ |
| `Z` | z | Z | « | dead . |
| `X` | x | X | » | dead ˙ |
| `C` | c | C | Vol- | © |
| `V` | v | V | Vol+ | ‘ |
| `B` | b | B | Bright- | KbdLight- |
| `N` | n | N | Bright+ | KbdLight+ |
| `M` | m | M | \` | dead \` |
| `,` | , | ; | Menu | × |
| `.` | . | : | § | dead ~ |

### Japanese (English / Kana) — `jp`

| Key | Plain | Shift | Fn | Shift+Fn |
| --- | --- | --- | --- | --- |
| `1` | 1 | ! | \| | F1 |
| `2` | 2 | " | \` | F2 |
| `3` | 3 | # | \ | F3 |
| `4` | 4 | $ | ¥ | F4 |
| `5` | 5 | % | < | F5 |
| `6` | 6 | & | > | F6 |
| `7` | 7 | ' | [ | { |
| `8` | 8 | ( | ] | } |
| `9` | 9 | ) | ホ | F9 |
| `0` | 0 | ~ | ヘ | ー |
| `Q` | q | Q | NextGrp | PrevGrp |
| `W` | w | W | Prev | Ł |
| `E` | e | E | Next | ™ |
| `R` | r | R | Print | ® |
| `T` | t | T | Mute | Ŧ |
| `Y` | y | Y | / | ← |
| `U` | u | U | ↓ | ↑ |
| `I` | i | I | = | ± |
| `O` | o | O | ゛ | Ø |
| `P` | p | P | ゜ | Þ |
| `A` | a | A | Apps | Æ |
| `S` | s | S | Play/Pause | § |
| `D` | d | D | Desktop | Ð |
| `F` | f | F | Search | ª |
| `G` | g | G | ☺ | ÷ |
| `H` | h | H | _ | ° |
| `J` | j | J | @ | Ŋ |
| `K` | k | K | ? | Ħ |
| `L` | l | L | ; | Ł |
| `'` | : | * | Menu | dead ˇ |
| `Z` | z | Z | ^ | « |
| `X` | x | X | dead horn | » |
| `C` | c | C | Vol- | © |
| `V` | v | V | Vol+ | ‘ |
| `B` | b | B | Bright- | KbdLight- |
| `N` | n | N | Bright+ | KbdLight+ |
| `M` | m | M | メ | º |
| `,` | , | - | Latin | Latin |
| `.` | . | + | ロ | ÷ |

### Russian (English / Cyrillic) — `ru`

| Key | Plain | Shift | Fn | Shift+Fn |
| --- | --- | --- | --- | --- |
| `1` | 1 | ! | @ | F1 |
| `2` | 2 | " | # | F2 |
| `3` | 3 | £ | \ | F3 |
| `4` | 4 | $ | € | F4 |
| `5` | 5 | % | < | F5 |
| `6` | 6 | ^ | > | F6 |
| `7` | 7 | & | [ | F7 |
| `8` | 8 | * | ] | F8 |
| `9` | 9 | ( | { | F9 |
| `0` | 0 | ) | } | F10 |
| `Q` | q | Q | Play/Pause | Ω |
| `W` | w | W | Prev | Ł |
| `E` | e | E | Next | ™ |
| `R` | r | R | _ | ® |
| `T` | t | T | Mute | Ŧ |
| `Y` | y | Y | х | Х |
| `U` | u | U | ъ | Ъ |
| `I` | i | I | + | ± |
| `O` | o | O | - | Ø |
| `P` | p | P | = | Þ |
| `A` | a | A | Apps | Æ |
| `S` | s | S | щ | Щ |
| `D` | d | D | Desktop | Ð |
| `F` | f | F | Search | ª |
| `G` | g | G | ж | Ж |
| `H` | h | H | э | Э |
| `J` | j | J | ю | Ю |
| `K` | k | K | ё | Ё |
| `L` | l | L | / | Ł |
| `'` | ' | ~ | : | dead ˇ |
| `Z` | z | Z | \| | « |
| `X` | x | X | Print | » |
| `C` | c | C | Vol- | © |
| `V` | v | V | Vol+ | ‘ |
| `B` | b | B | Bright- | KbdLight- |
| `N` | n | N | Bright+ | KbdLight+ |
| `M` | m | M | б | б |
| `,` | , | ; | Menu | × |
| `.` | . | ? | ☺ | ÷ |

