# The Interpreter

Native Android app (Kotlin + Jetpack Compose) for the Demon / Ridmik / Blocky ciphers.

- GitHub: `twooooooh-boop/the-interpreter-android`
- Package id: `com.twooooooh.theinterpreter` (code namespace stays `com.twooooooh.interpreter`)
- minSdk 24 · compile/target SDK 35 · AGP 8.7.3 · Kotlin 2.0.21 · Gradle 8.9 · JDK 17

## Open in Android Studio
*File ▸ Open* this folder (Android Studio Ladybug or newer). Run the `app` configuration.

## Build on GitHub
Every push to `main` runs **Actions ▸ Build Android APK** and publishes a release
`build-N` with `TheInterpreter-build-N.apk` (source zip / tar.gz are added by GitHub).
Builds are **release** builds (minified, signed). The signing key is persistent, so every new build
installs over the previous one.

### Signing key
`keystore/release.jks` + `keystore/release.properties` are used by default.
**Back both up** (losing the key means users must uninstall to update).
If the repo is public, move the key into GitHub secrets instead: *Settings ▸ Secrets and variables ▸ Actions*,
add `KEYSTORE_BASE64` (`base64 -w0 keystore/release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`
(same values as in `release.properties`), then delete the two keystore files from the repo.
The workflow uses the secrets automatically when `KEYSTORE_BASE64` exists.

## Notifications
Every build sends a push notification through ntfy (subscribe to topic `interpreter-eaf0904f7910` in the ntfy app):
success opens the Releases page, failure shows the first error lines and opens the failed run.

## Project layout
```
app/src/main/java/com/twooooooh/interpreter/
  domain/      pure Kotlin, no Android: maps, key rules, decode/encode  (unit tested)
  data/        key map storage (keymap.dat), saved sessions, preferences
  ui/          Compose: theme (fonts/colors), Interpreter, Saves, Settings
app/src/main/res/font/   Inter + JetBrains Mono (SIL OFL, see licenses/)
app/src/test/            parity tests against vectors recorded from the original Lua app
legacy-love/             the previous LÖVE version, kept for reference
```

## What is guaranteed unchanged
`domain/BuiltinMaps.kt` was generated from the Lua `eldaMaps` (same symbols, same order, same
"last duplicate wins" behaviour). `domain/Interpreter.kt` is the same decode / encode logic.
`LuaParityTest` replays ~900 conversions recorded from the Lua code and requires identical output.

## Settings tab
Pick a language, tap a letter, type a key, **Add**. A letter can have up to 8 keys (max 6
characters each). All keys decode; the first (green, **PRIMARY**) is used when encoding.
A key already used by another letter moves to the new one. **Reset** restores a language's built-in keys.

## One key, several letters
A key can be given to more than one letter (for example `ɣ` for **G** and **t**). When decoding, the first
meaning is shown and the others are listed under it, faded — letter by letter, inside the word
(three rows are visible, more scroll). The first meaning is the letter that has the key as its **first** key;
on a tie the capital letter comes first, then a–z.
Interpret chips (all show decoded normal text): **Words** (the faded meanings) · **Key 1, Key 2, …** · **All**.
**Key n** reads the text as if it was written with every letter's *n*-th key. Example: `Л` is V's first key and Y's third key —
Key 1 reads it as **V**, Key 3 reads it as **Y**. A symbol that is not an *n*-th key keeps its normal meaning, and a Key that would
repeat an earlier one is skipped.

## Reverse mode: one output per key
**Key 1, Key 2, …** — Key *n* uses every letter's *n*-th key (its primary key if it has fewer), plus **All**.
Key 1 is always the plain encoding. **Use as input** sends an output back in as the next input.
**Save session** writes `output(LANG).txt` / `output(NORMAL).txt` plus `output(LANG)-keyN.txt` for the extra styles.

## Look and feel
One slim top bar per screen with icon actions (save, ⋮ menu), one segmented language switch, one tap-to-flip direction bar
(**Encoded → Normal** / **Normal → Encoded**) and flat bordered panes. **Layout** (⋮ menu): *automatic* = stacked on phones,
side by side on wide screens / landscape · *side by side* · *stacked*. The key bar (one row with every key; **hold a key** to see which letters it stands for) floats over the bottom edge, just above the keyboard, only while you type
an encoded text (it never takes height from the boxes; collapse it to a small KEYS tab). **Drag the grip in the bottom-right corner of a box up / down to resize it**, and the tab bar, language switch and direction bar hide while the keyboard is open, so the boxes keep their room. Settings shows the letters as a compact two-column grid;
Backup / Restore / Reset are in its ⋮ menu. Spacing uses one scale (4 / 8 / 12 / 16 / 24 dp) from `ui/theme/Dimens.kt`;
shared parts (top bar, icon buttons, segmented control, pills, pane cards) live in `ui/Components.kt`.
Input: cursor-aware paste / key insert / delete · recognised keys tinted, unreadable symbols underlined red with a counter ·
**Clear** can be undone.

## Backup / Restore
Settings ▸ ⋮ ▸ **Backup** lets you tick which maps (Demon / Ridmik / Blocky) go into a `.json` file;
**Restore** accepts `.json` files only, shows which maps the file contains and applies only the ones you tick
(they replace that language's current keys). Format: `{"format":"the-interpreter-keymaps","version":1,"maps":{"demon":{"a":["Δ"],…}}}`
— first key of a letter = primary.

## Where sessions are saved
Not in app data any more: the first **Save session** asks you to pick a folder
(Android's folder picker). Sessions go into `The Interpreter/` inside it; **Saves ▸ Change folder** switches it.

## Fonts
UI: Inter · cipher text and keys: JetBrains Mono. Symbols a font lacks fall back to the system font.
