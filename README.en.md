<p align="center">
  <img src="assets/icon.png" width="84" alt="SoundFlow" />
</p>

<h1 align="center">SoundFlow</h1>

<p align="center">
  <b>A lightweight, fast Android SoundCloud client &amp; local audio player in Material You style</b>
</p>

<p align="center">
  <a href="README.md">Русский</a> · <b>English</b>
</p>

<p align="center">
  <a href="https://github.com/gloryrus/SoundFlow/releases">
    <img src="assets/download-apk-en.svg" alt="Download APK" />
  </a>
</p>

<p align="center">
  <code>Version 1.3.1</code> · <code>Android 8.0+ (API 26–35)</code> · <code>Java + Media3 ExoPlayer</code> · <code>GNU GPL v3</code>
</p>

---

## Why SoundFlow

**SoundFlow** combines SoundCloud and local audio files on your device in a single fast, clean native Android app — with no cluttered banners, third-party servers, or heavy wrappers.

It is built for when you want to:
- **listen to SoundCloud in a modern Pixel / Material You interface** with light and dark themes and an adaptive full-player background tinted from track artwork;
- **discover new music with "My Wave"** — a personalized recommendation feed shaped by your likes, plays, and skips locally on your device;
- **listen offline and keep local audio files in one player** — with Wi-Fi-only auto-downloads for selected playlists and per-track resume positions in the **Local** tab;
- **fine-tune audio for your headphones** with a built-in 10-band PCM equalizer, stereo width control, and calibrated studio presets.

---

## Features

- **Modern Pixel / Material You UI** — smooth `RecyclerView` lists with `DiffUtil` animations, quick-return collapsible search & filter headers on scroll, uniform square full-player cover art, circular artist avatars, instant real-time audio visualizers, and adaptive cover-art ambient lighting.
- **Smooth interactive player gestures** — pull up smoothly from the mini-player to reveal the full player and drag down to dismiss it, following your finger continuously; built-in **Sleep Timer** (`15 / 30 / 45 / 60 min` or End of Track with gentle fade-out) right next to the speed control.
- **Smooth track transitions (Crossfade)** — configurable fade-out & crossfade duration (`Off / 2s / 4s / 6s`) in Settings.
- **Deterministic queue & shuffle** — true deterministic shuffle order: Previous and Next always take you back and forward to the exact same tracks.
- **Unified search, SoundCloud deep links, artists & playlists** — parallel search across tracks, artists, and playlists, opening `soundcloud.com` and `on.soundcloud.com` links directly in SoundFlow, Share Track link action, dedicated artist & playlist headers with Play / Shuffle, and a synchronized mini-player on every screen.
- **Professional 10-band equalizer** — 12 calibrated studio presets with matched preamp and stereo width, accurate peak auto-headroom (preventing clipping without unnecessary volume drops), and left/right balance.
- **Reliable background playback & Android Auto** — Foreground Service (`mediaPlayback`), `MediaSession`, full **Android Auto** support (browse My Wave, Favorites, Playlists, Offline & Local + voice search), notification and headset controls, `WakeLock`, and async checkpoint persistence.
- **Offline & Local library** — caching of available tracks and playlists (including device Widevine offline licenses), Wi-Fi-only download mode, and direct playback of local audio files without copying.
- **In-app updates & automatic language detection (EN / RU)** — check for new GitHub Releases right inside Settings with in-app APK download, `SHA-256` verification, and system installer launch; every screen, dialog, notification, and error automatically follows your Android system language.
- **Direct connection to SoundCloud** — official web sign-in without exposing your password to the app, with no proxy servers, tracking, or traffic modification; the session HTTP cache resets automatically on cold start or cache clear.

---

## Audio & Equalizer

| Parameter | Details |
| --- | --- |
| **Equalizer bands** | 10 octave bands (`31`, `62`, `125`, `250`, `500`, `1k`, `2k`, `4k`, `8k`, `16k` Hz), `±12 dB` range |
| **Studio presets (12)** | Reference (Flat), Deep Bass (Sub & Punch), Studio (Harman), Electronic / Club, Hip-Hop / Phonk, Rock / Metal, Pop / Modern Mix, Vocal & Acoustic, Classical / Orchestra, Jazz / Warm Analog, Podcast / Speech, Night (Loudness Contour) |
| **Additional controls** | Preamp (`-12…+6 dB`), L/R balance, stereo width (`0–150%`), peak auto-headroom |
| **Speed & transitions** | Compact `0.5×`, `1×`, `1.5×`, `2×` selector, **Sleep Timer** (`☾`), and configurable **Crossfade** (`Off / 2s / 4s / 6s`) |

---

## Controls & Gestures

| Action | How to trigger |
| --- | --- |
| Smoothly open full player | Drag the mini-player up or tap it |
| Smoothly collapse full player | Drag the player screen down, tap `⌄`, or press Back |
| Next / previous track | Swipe left / right on the mini-player or full player, or tap `❮` / `❯` |
| Change playback speed | Tap the `1×` button in the full player |
| Track / playlist action menu | Long-press any list item or tap `⋯` in the full player |
| Refresh feed or library | Pull down on the list (Pull-to-Refresh) |
| Open artist page | Tap the artist name in the player or in search results |

---

## Installation & Updates

1. Download the signed `SoundFlow-1.3.1.apk` from **[Releases](https://github.com/gloryrus/SoundFlow/releases)** (or update directly via *Settings → Updates*).
2. Requires **Android 8.0 or newer**.
3. Updating over a previously installed version works seamlessly as long as the **package (`com.farika.soundflow`) and signing key** match and the new `versionCode` is higher (`1.3.1` uses `versionCode 46`).

> Debug test builds use a separate application ID (`com.farika.soundflow.dev`) and local debug signing key, so they install side-by-side without overwriting your release data.

---

## Building from Source

Requires **JDK 17 / 21**, **Android SDK Platform 35**, and **Build Tools 35.0.0**. Point to your SDK via `ANDROID_HOME` or a local `local.properties` file (ignored by Git).

### In VS Code

Press **`Ctrl+Shift+B`** (*Terminal → Run Build Task*) — **`SoundFlow: Build release`** is configured as the default build task.

### From the Command Line

Windows PowerShell:

```powershell
# Default build (release)
.\gradlew.bat --no-daemon

# Build debug APK and run tests & lint
.\gradlew.bat --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Linux / macOS / Git Bash:

```bash
chmod +x gradlew
./gradlew --no-daemon
./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Standalone verification suite (Bash, JDK, and Node.js):

```bash
bash tools/tests/run-unit.sh
```

> Release APKs are saved to `app/build/outputs/apk/release/`. For locally signed release builds, set the signing variables referenced in [app/build.gradle](app/build.gradle), or build and sign automatically via GitHub Actions on push to `main` (see [docs/GITHUB-RELEASE-RU.md](docs/GITHUB-RELEASE-RU.md)).

---

## License & Disclaimer

Source code is licensed under **[GNU GPL v3](LICENSE)**. Third-party libraries and attributions are listed in [docs/CREDITS.md](docs/CREDITS.md).

SoundFlow is an independent client and is not officially affiliated with SoundCloud. Availability of tracks, full streams, sign-in, and downloads is determined by SoundCloud servers, content rights, account subscription, and network region. The app does not bypass license restrictions, DRM, or regional blocks.
