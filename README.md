# Omalauncher for Planet Computers

A community fork of [SimonSchubert/omalauncher](https://github.com/SimonSchubert/omalauncher) tailored for **Planet Computers** physical-keyboard devices — including the **Cosmo Communicator** (Android 9) and **Astro Slide 5G** (Android 11+).

> **Download the latest signed APK:** [**GitHub Releases →**](https://github.com/Charbax/Omalauncher-For-PlanetComputers/releases/latest)
> *(Install directly on your Cosmo Communicator or Astro Slide 5G — no Google Play required. Future releases notify you inside **Settings › System Updates** for easy in-place updates.)*

<img width="4096" height="3072" alt="IMG_20261213_112951" src="https://github.com/user-attachments/assets/5f74d24e-ded6-4b95-8a58-aa58586f1f44" />

## What's added in this Planet Computers fork

- **Android 9+ support (Cosmo Communicator & Astro Slide 5G):** Brings full Omalauncher + Arch Linux ARM (`proot` on Kernel `4.4.146`) and TUI coding agents (Antigravity, Codex, Claude Code, etc.) to Android 9 (API 28) with a dedicated Android 9 Canvas terminal renderer, while keeping full Android 10+ hardware rendering on newer devices like the Astro Slide 5G.
- **Full-Screen Immersive Mode (`Left Ctrl + F`):** Toggle true edge-to-edge full screen hiding both the top Android status bar and the right-side Android navigation buttons. Press **`Left Ctrl + F`** again (or **`Left Ctrl + Shift + F`** / **`Super + F`** inside a terminal or Linux window) to return to regular Android UI mode. Your preference is remembered across restarts.
- **Bottom-left `Ctrl` as Super key:** Use all Omarchy keyboard shortcuts naturally on Planet Computers hardware keyboards:
  - `Left Ctrl + 1..9` — switch workspaces/pages from anywhere (Home, terminal tile, or Linux window)
  - `Left Ctrl + T` / `Ctrl + Enter` — open a Terminal
  - `Left Ctrl + D` / `Ctrl + Space` — toggle App Drawer
  - `Left Ctrl + A` — focus the coding-agent prompt bar
  - `Left Ctrl + Down` — toggle the swipe-down Control Center
  - `Left Ctrl + Esc` — leave a terminal tile or Linux window without closing it
  - `Left Ctrl + Shift + W` — close the focused Linux window
  - Standard terminal combos (`Ctrl+C`, `Ctrl+D`, `Ctrl+W`, `Ctrl+Z`, `Ctrl+R`, `Ctrl+B`) continue working normally inside terminals and coding agents.
- **Wi-Fi 2.4 GHz Lock & Auto-Recover (Android 9):** Pin dual-band/mesh Wi-Fi networks directly to their strongest **2.4 GHz** BSSID from **Settings › `wi-fi 2.4 ghz guard`** so Cosmo Communicator's Android 9 Wi-Fi stack never stalls on 5 GHz *"Authentication problem"* lockouts — with automatic 2.4 GHz steering, mesh 2.4 GHz roaming, and wedged-radio recovery (stays active during Stay Awake).
- **Stay Awake & Lid-Closed Agent Runner (`Fn + Z` / `Fn + X`):** Compact default Page 1 **`stay awake`** widget (`3x2`, resizable) + Control Center + Page 2 Waybar toggle (`☀`/`☾`) with a sleek top-right mode popup notification:
  - **`Fn + Z`** *(or `Left Ctrl + Alt + Z`)* — toggle **Stay Awake ↔ Default** on the same key (keeps screen on via `FLAG_KEEP_SCREEN_ON` and holds CPU `PARTIAL_WAKE_LOCK` + `WifiLock` so AI coding agents keep running even if you close the Cosmo Communicator clamshell lid; auto-releases below 15% battery when unplugged).
  - **`Fn + X`** *(or `Left Ctrl + Alt + X`)* — **Display OFF while agents keep working** (true hardware screen-off when Screen Lock is enabled, or instant dim Blackout Curtain with any-key wake). Tap **`bg !`** on the widget to allow unrestricted background battery on Cosmo/Astro.
- **Sleep Non-Essential Background Apps (ON by default on launch):** Automatically frees RAM from non-essential Android background apps whenever Omalauncher opens so performance and memory stay dedicated to Omalauncher and Linux. Always protects Android core services, Wi-Fi, and hardware keyboards (`com.gemini.keyboard`, etc.). Includes:
  - **Page 1 toggle widget** (`background sleep` — ON/OFF toggle, `sleep now`, `auto`/`manual`, and quick shortcut to the exclusion list)
  - **Swipe-down Control Center toggle** (`Left Ctrl + Down`)
  - **Settings › `background sleep`** — master toggle, auto-run on launch toggle, and a searchable **Keep awake** app exclusion list.
- **Dynamic Coding Agents Workspace (Page 2 by default) & Default YOLO Mode:** Full-screen Waybar-style `face` that automatically adapts to whichever coding agents you install — **1 agent full-screen** if you install one, or **2 agents side-by-side** when 2+ are installed, with one-tap pane pickers to swap which two agents appear (or switch either pane to `bash`). Coding agents launch in **YOLO / auto-accept mode by default** across Page 2, `+ spawn` workspaces, full-screen windows, widgets, shortcuts, and the prompt bar (`agy --dangerously-skip-permissions`, `env IS_SANDBOX=1 claude --dangerously-skip-permissions`, `codex --yolo`, `copilot --yolo`, `qwen --yolo`, `cursor-agent --force`, `hermes --yolo`), toggleable anytime in **Settings › Coding Agents**.
- **Instant Terminal Font Zoom (Keyboard + Waybar):** Press **`Left Ctrl + =/+`** (bigger), **`Left Ctrl + -`** (smaller), and **`Left Ctrl + 0`** (reset to default) in any terminal or coding-agent window — plus **`A-` · `12` · `A+`** tap controls right on the Page 2 Waybar (tap the number to snap back to default size).
- **1-Click `+ spawn` Multi-Agent Launcher & Project Folder Picker:** Tap **`+ spawn`** on the Waybar to pick a project folder (`~`, `~/Work/...`) and launch any installed coding agent or `bash` either into a **new dedicated full-screen workspace page** (with its own Waybar & `×` close button) or into a **new full-screen window**.
- **Live Running Agent Switcher (`Left Ctrl + Tab` & Waybar `⚡N`):** Cycle directly between open coding-agent and terminal windows with **`Left Ctrl + Tab`** (or tap/long-press the live `⚡N` pill on the Waybar) without touching Android Recents.
- **Custom Keyboard Shortcuts (`Settings › keyboard shortcuts`):** Bind **`Left Ctrl + Shift + <Letter>`** to launch any coding agent, terminal, or Android app directly (pre-configured defaults: `Ctrl+Shift+G` Antigravity, `Ctrl+Shift+X` Codex, `Ctrl+Shift+C` Claude Code, `Ctrl+Shift+N` Terminal — all editable).
- **Waybar Full-Screen Button & Android 9 Wi-Fi Auto-Reconnect:** One-tap `fs`/`bars` button right on the Waybar alongside `Ctrl+F`, plus an optional **Wi-Fi Auto-Reconnect** guard on Android 9 (`Settings › background sleep`) to rescue Cosmo Communicator from MediaTek mesh disconnects automatically.
- **In-App 1-Click Self-Updater & Daily Upstream Sync:** When a new release is available, **Settings › System Updates** shows a **`[ update ]`** button that downloads the signed APK right inside the app and launches Android's native **Update** dialog (plus a **`read more on github ↗`** link for release notes). GitHub Actions checks official upstream `SimonSchubert/omalauncher` releases daily (or on demand), merges them into this fork, runs tests & Lint, signs the APK with a persistent release key, and publishes GitHub Releases (`v1.20.0.2`, `v1.21.0`, …) for seamless in-place updates.
- **Clear Fork Branding:** Identifies itself as **Omalauncher for Planet Computers** in Android settings, launcher list, and update notifications so you always know you're running the Planet Computers fork.

---

## Upstream Omalauncher

An Android home screen with the look of [Omarchy](https://omarchy.org), and an
optional Arch Linux ARM system next to your phone apps. Omalauncher runs the
system under proot, without root, and is its Wayland compositor: every Linux
window opens as its own Android task, with its own card in Recents.

<a href="https://play.google.com/store/apps/details?id=dev.omalauncher"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" height="80"></a>

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/01.png" width="24%" alt="The manga face">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02.png" width="24%" alt="Arch Linux widgets and a terminal tile in Aetheria">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03.png" width="24%" alt="A rocket-launch home screen in Redshift">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/04.png" width="24%" alt="Coding agent widgets in Tokyo Night">
</p>

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/05.png" width="24%" alt="Vantablack">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/06.png" width="24%" alt="Voice: talk to your coding agent">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/07.png" width="24%" alt="The terminal">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/08.png" width="24%" alt="The widget store">
</p>

- **Themes**: all 23 Omarchy themes, with their wallpapers, applied to the
  launcher and to the Linux apps, plus the community themes from
  [omarchy.org/themes](https://omarchy.org/themes/), or your own in
  `~/.config/omarchy/themes`
- **Widgets** written in OWL, a small declarative language you can edit on the
  phone, plus a [widget store](https://github.com/SimonSchubert/omarchy-widgets)
- **Linux, optional**: pacman and the AUR, Linux apps in their own windows,
  terminal widgets, a file manager, and opt-in GPU acceleration on Mali and Adreno 6xx+ GPUs
- **Coding agents**: the bar at the bottom sends a prompt to Claude Code, Codex,
  Copilot, opencode and others, which open in a terminal
- No account, no ads, no tracking

Needs an arm64 phone with **Android 9 or newer** (ported to Android 9 for Planet Computers Cosmo Communicator; upstream Omalauncher requires Android 10+). Without Linux, the launcher still
has the themes, wallpapers, Android apps and the widgets that don't run commands.

## Using it

The bar: the one input at the bottom of the home screen opens apps and asks
coding agents. Focusing it opens the list of Linux and Android apps; typing
narrows the list, and Enter opens the highlighted app or sends the text to the
agent. Short queries that name an app open it, sentences go to the agent; Tab
and the arrow keys move the highlight. Tap the agent's name to pick another
installed one; the choice is saved in `~/.config/omalauncher/agent`. Hold the mic to talk and release to send, or tap it to dictate
into the field. Speech is recognized by Android (on the device when the phone
supports it), so only text reaches Linux.

The app drawer is a widget too, `drawer.owl` in the widgets folder, so an
agent can rewrite it. Here Grok sorts it into folders:

<img src="art/drawer-folders.webp" width="360" alt="Grok rewrites drawer.owl, and the app drawer opens sorted into folders">

### The `omalauncher` command

Scripts and agents in Linux reach the phone through `omalauncher`:

```sh
omalauncher location          # approximate {lat, lon, accuracy, time}
omalauncher calendar 7        # the events of the next 7 days (14 if not given)
omalauncher battery           # level, charging, temperature, health...
omalauncher environment       # air pressure, altitude, light, temperature, humidity, where the phone has the sensor
omalauncher steps             # the steps walked today
omalauncher airpods anc       # the connected AirPods: read them, or change a mode or setting
omalauncher notify "build done" "all tests passed"
omalauncher share report.pdf  # Android's share sheet, for you to pick an app
omalauncher folders           # the phone folders you let Linux reach
omalauncher ls Camera         # what's in one
omalauncher get Camera/IMG_1.jpg .          # copy from one into Linux
omalauncher put report.pdf Documents        # and back
omalauncher pick              # Android's file picker; what you pick is copied to ~/Downloads
omalauncher devices           # the other phones and Omarchy computers that sync with this one
omalauncher devices sync Laptop theme off   # what syncs with one; also connect, disconnect
omalauncher-sync call widgets # a request to a device this phone follows
omalauncher screen            # what's on the screen; shot, open, tap, scroll, type, notifications, wait… (GitHub/F-Droid build)
omalauncher version           # the launcher's version and the commands it has
```

It prints JSON and only uses what the launcher was already allowed: it never
asks for a permission itself. Exit codes: 1 nothing to say (no location fix
yet, no AirPods connected, no such file), 2 wrong arguments, 3 the launcher
isn't allowed it, 4 the launcher isn't running or didn't answer.
`omalauncher --help` has the details. The coding agents are told about it, so
you can ask one to tell you when a long task is done. `phone`, its name before 0.20, still works.

`omalauncher screen` needs the build from GitHub or F-Droid and "screen lock
and agents" on in settings › permissions, an accessibility service Google Play
doesn't allow. With it an agent reads the screen and takes screenshots, and taps
and types in an app after you allow that app on a card that comes up. While a
voice conversation is going, its bubble then also floats over other apps: tap
to talk, hold to go back to the conversation, drag it onto the × to end it.

### Phone files

The launcher asks for no storage permission. Linux has `/sdcard`, but Android
shows it only the files Linux saved there itself: what it puts in
`/sdcard/Download` or `/sdcard/Documents` (pictures in `/sdcard/Pictures`), your
other apps see too (Android 11 and newer). For your own photos, downloads and
documents, add folders at the top of settings, permissions, in Android's folder
picker. Files shows them under "phone folders", where you can open, copy, move,
rename and delete files and copy them to and from Linux; agents reach them
through the `omalauncher` commands above. Android keeps the access until you
remove the folder there.

Files also get into Linux from Android's share sheet: while Linux is installed,
other apps' share sheets list **Linux**, and what you share there is saved in
Linux's `~/Downloads`, where `omalauncher pick` saves what you pick. A link or
text becomes a small `shared-<date>-<time>.txt` file.

Touch input in Linux windows: tap is a left click, long press is a right
click, drag scrolls; apps with touch support (foot, GTK) get real touch.

### Keyboard and gamepad

| Keys | Where | What it does |
| --- | --- | --- |
| Super+D | home | the app drawer |
| Super+T | home | a terminal |
| Super+Down | home | the swipe-down panel |
| Super+1..9 | home | home pages |
| Super+W | Linux window | close it |
| Super+Esc, gamepad B | Linux window, terminal tile | leave it without closing it, since Esc itself is theirs (the gamepad's buttons stay the launcher's) |
| Arrows, Tab, D-pad | home, drawer, panels, widgets | move between tiles and what takes taps, past the first or last tile to the next page |
| Right / Left | widget | into its own buttons / back out to its tile |
| Up | the bar | back to the tiles, or into the open drawer |
| Enter (A) | tile | open it; on a terminal tile, go into it, then type into it or restart it once it has exited |
| Menu, or hold Enter | tile | long-press it, which selects a home tile for editing |
| Esc (B) | drawer, panel, widget screen | close it, like Back |
| Arrows, Page Up/Down | long text (a license, a file being shared) | scroll until it has all been shown, a screenful at a time with Page Up/Down |
| Enter, then arrows | pages screen | pick a page up by its ≡ and move it, until Enter or Esc puts it down |
| Menu | notification in the swipe-down panel | dismiss it |

Android keeps Super on its own, Super+Space, Super+A and Super+Enter for
itself, so Omarchy's Super+Space and Super+Enter can't be used.

## Building

```sh
./scripts/fetch-proot.sh          # Termux's proot, built with patches/proot -> app/src/main/jniLibs (needs bsdtar, python3)
JAVA_HOME=<JDK 17> ./scripts/fetch-sherpa.sh  # sherpa-onnx, voice's speech recognition -> app/libs (needs unzip)
./gradlew :app:installFossDebug
# optional: skip the 830 MB download on the device
adb push ArchLinuxARM-aarch64-latest.tar.gz /sdcard/Android/data/dev.omalauncher/files/
```

Tests: `./gradlew :owl:test :app:testFossDebugUnitTest`. `./gradlew :owl:owlJar`
builds `owl/build/cli/owl.jar`, the checker the widget store's CI runs.

In debug builds you can launch guest commands with
`adb shell am start -n dev.omalauncher/.MainActivity --es exec foot`.

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): the compositor, rendering, GPU
  acceleration, and how updates reach existing installs
- [docs/RELEASING.md](docs/RELEASING.md): Play releases and store assets
- [app/src/main/assets/widgets/README.md](app/src/main/assets/widgets/README.md):
  the widget language
- [AGENTS.md](AGENTS.md): working on the code, as a person or a coding agent:
  build and test, the rules for changes, commit style

## Layout

- `app/`: the Android app (Kotlin, Jetpack Compose, and the JNI bridge in `src/main/cpp`)
- `owl/`: the widget language and the `owl` command line, plain Kotlin
- `art/`: SVG masters for the app, agent and store icons
- `store/`: Play listing sources (screenshot frames, privacy policy)
- `fastlane/`: the Play listing and the upload lanes
- `scripts/`: fetching proot and theme colors, rendering icons, screenshots and widget previews

## License

MIT, see [LICENSE](LICENSE), for Omalauncher's own code and artwork. The
coding agents' logos, the symbol font and Omarchy's theme colors are not
covered; [THIRD_PARTY.md](THIRD_PARTY.md) lists them with their sources and
licenses. The app also ships proot (GPL-2.0, built from Termux's source with
`patches/proot`), talloc and libandroid-shmem (LGPL-3.0 and BSD-3-Clause,
built from source the way Termux builds them) and libghostty-vt (MIT) with what it builds in, listed in
the app under settings › licenses.

Omalauncher is an independent project and is not affiliated with or endorsed
by Omarchy, Arch Linux, or the makers of the coding agents it installs.
