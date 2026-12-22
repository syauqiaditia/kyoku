<div align="center">
  <img src="apps/android/kyoku_icon.svg" alt="Kyoku icon" width="104" />
  <h1>Kyoku (曲)</h1>
  <p><strong>Audio-first, battery-light, open-source mobile music client powered by a shared Rust core.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Android-8.0%2B%20(arm64--v8a)-FF3048?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+ arm64-v8a" />
    <img src="https://img.shields.io/badge/Core-Rust%20%2B%20JNI-1C1820?style=flat-square&logo=rust&logoColor=F2F0F5" alt="Rust Core + JNI" />
    <img src="https://img.shields.io/badge/iOS-Planned-26222A?style=flat-square&logo=apple&logoColor=B2ACBA" alt="iOS Planned" />
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0--only-FF5C70?style=flat-square" alt="License GPL-3.0-only" /></a>
  </p>

  <p>
    <a href="#screenshots">Screenshots</a> ·
    <a href="#highlights">Highlights</a> ·
    <a href="#measured-footprint">Footprint</a> ·
    <a href="#architecture">Architecture</a> ·
    <a href="#build-from-source">Build</a> ·
    <a href="docs/MOBILE_AUDIT.md">Mobile Audit</a>
  </p>
</div>

---

## Screenshots

Captured directly from a Samsung Galaxy A15 (`SM-A155F`, Android 16):

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/home-feed.png" alt="Home feed with genre filters" width="100%" /><br />
      <sub><strong>Home & Genres</strong><br />Cached shelves + pull-to-refresh</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/queue-playlists.png" alt="Queue and playlists screen" width="100%" /><br />
      <sub><strong>Queue & Playlists</strong><br />YTM sync + local playlists + cache</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/onboarding-driving.png" alt="Bluetooth driving mode onboarding" width="100%" /><br />
      <sub><strong>Auto Driving Mode</strong><br />Bluetooth radar & whitelist</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/onboarding-start.png" alt="Sign in or Guest onboarding" width="100%" /><br />
      <sub><strong>Account or Guest</strong><br />Keystore-encrypted YTM login</sub>
    </td>
  </tr>
</table>

---

## Highlights

Built on the lightweight philosophy of **[Aeri (`grapedjuice/ytm-rs`)](https://github.com/grapedjuice/ytm-rs)**, reimagined natively for phones:

- **Audio-only streaming:** skips video decoders and embedded browser players so CPU and battery stay cool while the screen is off.
- **Zero wasted mobile data:** adaptive `Opus` / `AAC` stream selection plus a **250 MiB LRU disk cache** (`Media3 SimpleCache`) keyed by `videoId` so replays and seeks hit disk (`0 B` network).
- **Smooth transitions:** pre-buffers the next track at `<= 25s` remaining or `>= 75%` progress (automatically skipped on cellular `Hemat`).
- **Automatic Driving Mode:** watches paired Bluetooth devices (`bondedDevices`) against a configurable whitelist, switches to large high-contrast controls, and supports per-device Auto Play / Auto Pause.
- **Synced lyrics & Karaoke view:** fetches LRC lyrics from `LRCLIB` with progress sweep bar, `-0.5s / 0.0s / +0.5s` sync offset, and clean original audio.
- **Your algorithm, your choice:** sign in via official Google/YouTube Music `WebView` (cookie encrypted locally with `Android Keystore` `AES-256-GCM`) to sync personalized Home, **Liked Songs** (`VLLM`), and playlists, or stay in **Guest** mode.

### Audio Data Profiles

| Profile | Target Bitrate | Pre-buffer on Cellular | Best For |
| --- | --- | --- | --- |
| **Hemat** (`Saver`) | up to `96 kbps` Opus/AAC | Disabled | Tight mobile data plans |
| **Seimbang** (`Balanced`) | up to `128 kbps` (upgrades on Wi-Fi) | `1.5 MB` cap | Daily commuting |
| **Tinggi** (`High`) | up to `160 kbps` Opus/AAC | Full track | Wi-Fi / wired & car audio |

---

## Measured Footprint

Real measurements on this repo (no estimates):

| Metric | Measured Value |
| --- | --- |
| Rust native library (`libytm_ffi.so`, `arm64-v8a` stripped) | **`574 KB`** (16 KB ELF aligned) |
| Android Release APK (`app-release.apk`, R8 + shrunk, signed) | **`3.3 MB`** |
| Android Debug APK (`app-debug.apk`) | **`20 MB`** |
| Device RAM (`TOTAL PSS`, release build, `SM-A155F` Android 16) | **`~58 MB`** (launch, debug ~146 MB) |
| Audio disk cache limit (`SimpleCache`, LRU) | **`250 MiB`** (user-clearable) |
| Core Rust unit tests (`ytm-core` + `ytm-ffi`) | **`21 passed, 0 failed`** |

---

## Architecture

```mermaid
flowchart TD
  subgraph Core["Shared Rust Core"]
    YTM["ytm-core<br/>DataProfile · LRU · InnerTube<br/>WEB_REMIX · LRCLIB · BT Rules"]
    FFI["ytm-ffi<br/>C-ABI JSON · Android JNI"]
    YTM --> FFI
  end

  subgraph Android["apps/android (Kotlin + Compose + Media3)"]
    UI["Compose UI<br/>Home · Search · Queue · Lyrics · Driving"]
    Play["PlaybackService<br/>ExoPlayer · SimpleCache 250 MiB · MediaSession"]
    BT["BluetoothDriveReceiver<br/>Whitelist · Auto Play/Pause"]
    Auth["SessionStore<br/>Android Keystore AES-256-GCM"]
  end

  subgraph iOS["apps/ios (Planned)"]
    Swift["SwiftUI · AVAudioSession"]
  end

  FFI --> UI
  FFI --> Play
  FFI --> BT
  UI --> Auth
  FFI -. "aarch64-apple-ios" .-> Swift
```

```text
kyoku/
├── crates/
│   ├── ytm-core/     # Pure Rust API builders, parsers, stream selector, LRU & Bluetooth logic
│   └── ytm-ffi/      # C-ABI & Android JNI bridge (libytm_ffi.so)
├── apps/
│   └── android/      # Kotlin + Jetpack Compose + Media3 app (see apps/android/README.md)
├── docs/
│   ├── MOBILE_AUDIT.md
│   └── screenshots/
└── src/              # Upstream grapedjuice/ytm-rs (Aeri) desktop source
```

---

## Feature Matrix

| Feature | Status | Details |
| --- | --- | --- |
| Audio-only playback (`Opus` / `AAC`) | Ready | `VISIONOS` with `IOS_PRODUCER` fallback |
| Persistent disk cache & smart pre-buffer | Ready | `SimpleCache` (250 MiB LRU), keyed by `videoId` |
| Personalized Home, genres, pagination | Ready | `FEmusic_home` + `FEmusic_explore` + disk `FeedCache` + pull-to-refresh |
| Live search autocomplete | Ready | `music/get_search_suggestions` (220 ms debounce, history + up to 10 items) |
| Splash, animated Onboarding & Guest mode | Ready | 3-page `Compose Canvas` animations + `Android Keystore` login |
| Liked Songs & YouTube Music playlists | Ready | `VLLM` + `FEmusic_liked_playlists` sync + local playlists |
| Queue actions & Up Next Radio | Ready | Play Next, Add to Queue, Add to Playlist, `/next` (`RDAMVM`) radio |
| Synced lyrics & Karaoke view | Ready | `LRCLIB` sweep bar, offset `-0.5s / 0.0s / +0.5s`, scrub slider |
| Bluetooth Driving Mode & whitelist | Ready | `bondedDevices` picker, Auto Play / Auto Pause, lock screen & notif controls |
| Signed R8 release build | Ready | **`3.3 MB`** APK (`isMinifyEnabled` + `isShrinkResources` + ProGuard keep rules; local `keystore.properties` gitignored) |
| AI vocal separation (Karaoke) | Not included | Mid-Side DSP was tested and removed due to muffled audio quality |
| iOS app (`SwiftUI` + `AVAudioSession`) | Planned | Shared Rust core already cross-compiles for `aarch64-apple-ios` |

---

## Build from source

### Prerequisites
- Rust toolchain + Android target: `rustup target add aarch64-linux-android`
- Android SDK + NDK 27+
- JDK 21 (e.g. bundled with Android Studio)

### 1. Run Rust unit tests
```sh
cargo test -p ytm-core -p ytm-ffi
```

### 2. Compile Android native library (`arm64-v8a`, 16 KB ELF aligned)
```sh
NDK="$ANDROID_HOME/ndk/27.0.12077973"
BIN="$NDK/toolchains/llvm/prebuilt/darwin-x86_64/bin"
[ -d "$BIN" ] || BIN="$NDK/toolchains/llvm/prebuilt/darwin-arm64/bin"

CC_aarch64_linux_android="$BIN/aarch64-linux-android26-clang" \
AR_aarch64_linux_android="$BIN/llvm-ar" \
CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$BIN/aarch64-linux-android26-clang" \
CARGO_TARGET_AARCH64_LINUX_ANDROID_RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384" \
cargo build -p ytm-ffi --release --target aarch64-linux-android

"$BIN/llvm-strip" --strip-unneeded \
  target/aarch64-linux-android/release/libytm_ffi.so \
  -o apps/android/app/src/main/jniLibs/arm64-v8a/libytm_ffi.so
```

### 3. Build APK
```sh
cd apps/android

# Debug APK (installable, ~20 MB)
./gradlew assembleDebug

# Release APK (R8 minified + resource shrunk, ~3.3 MB; signed if keystore.properties exists)
./gradlew assembleRelease
```

---

## License & Attribution

Kyoku is open-source software licensed under **[GPL-3.0-only](LICENSE)**.

This project is derived from **[grapedjuice/ytm-rs](https://github.com/grapedjuice/ytm-rs) (Aeri)** at commit `6e67f0a`. Upstream desktop source files remain under `src/`. All mobile additions and modifications (`crates/`, `apps/android/`, `docs/MOBILE_AUDIT.md`, `docs/screenshots/`) are published under the same `GPL-3.0-only` license.
