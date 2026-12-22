<div align="center">
  <img src="apps/android/kyoku_icon.svg" alt="Kyoku icon" width="96">
  <h1>Kyoku (曲)</h1>
  <p><strong>Lightweight, open-source mobile music client powered by a shared Rust core.</strong></p>
  <p>Derived from <a href="https://github.com/grapedjuice/ytm-rs">grapedjuice/ytm-rs</a> (Aeri) under <strong>GPL-3.0-only</strong>.</p>
  <p>
    <a href="LICENSE">License: GPL-3.0-only</a> ·
    <a href="#features">Features</a> ·
    <a href="#architecture">Architecture</a> ·
    <a href="#build-from-source">Build from source</a> ·
    <a href="docs/MOBILE_AUDIT.md">Mobile Audit</a>
  </p>
</div>

## Overview

**Kyoku** brings the lightweight, audio-first philosophy of [Aeri](https://github.com/grapedjuice/ytm-rs) to mobile:

- **Battery efficient:** audio-only playback, native Jetpack Compose UI (no browser engine or video decoder running while listening).
- **Data efficient:** adaptive `Opus` / `AAC` profiles (`Hemat` 96 kbps, `Seimbang` 128 kbps, `Tinggi` 160 kbps) plus persistent 250 MiB LRU disk cache keyed by `videoId` so replays and seeks use 0 bytes of network.
- **Small footprint:** core logic lives in `crates/ytm-core` + `crates/ytm-ffi` (`libytm_ffi.so`, 574 KB stripped `arm64-v8a`, 16 KB ELF aligned). Debug builds measure ~146 MB `TOTAL PSS` on Samsung Galaxy A15 (Android 16).
- **Automatic Driving Mode:** detects paired Bluetooth devices from a configurable whitelist with per-device Auto Play / Auto Pause toggles and large high-contrast controls.

## Features

| Area | Status | Notes |
| --- | --- | --- |
| Audio-only streaming (`Opus`/`AAC`) | Ready | `VISIONOS` with `IOS_PRODUCER` fallback via InnerTube |
| Disk cache & smart pre-buffer | Ready | `Media3 SimpleCache` (250 MiB LRU), pre-buffers next track at `<= 25s` or `>= 75%` (skipped on cellular `Hemat`) |
| Home feed & genres | Ready | `FEmusic_home` + `FEmusic_explore`, genre chips, disk `FeedCache`, infinite scroll pagination, pull-to-refresh |
| Search & live autocomplete | Ready | `music/get_search_suggestions` (220 ms debounce, history + up to 10 predictions) |
| Splash, Onboarding & Auth | Ready | 3-page animated onboarding, Google/YouTube Music `WebView` login encrypted with `Android Keystore` (`AES-256-GCM`), plus Guest mode |
| Liked Songs & account playlists | Ready | `VLLM` Liked Songs and `FEmusic_liked_playlists` sync when signed in, plus local playlists |
| Queue & Up Next Radio | Ready | Play Next, Add to Queue, Add to Playlist, and `/next` (`RDAMVM`) auto-continue toggle |
| Synced lyrics & Karaoke view | Ready | `LRCLIB` synced LRC, progress sweep bar, offset `-0.5s / 0.0s / +0.5s`, scrub slider (clean original audio; AI vocal separation not included) |
| Bluetooth Driving Mode & Whitelist | Ready | Paired device (`bondedDevices`) whitelist, Auto Play / Auto Pause, lock screen & notification bar controls |
| iOS app (`SwiftUI` + `AVAudioSession`) | Planned | Shared Rust core (`crates/ytm-core`, `crates/ytm-ffi`) already targets `aarch64-apple-ios` |

## Architecture

```text
kyoku/
├── crates/
│   ├── ytm-core/     # Pure Rust: DataProfile, LRU policy, InnerTube, WEB_REMIX feeds/search/library/radio, LRCLIB lyrics, Bluetooth rules
│   └── ytm-ffi/      # C-ABI JSON bridge + Android JNI (libytm_ffi.so)
├── apps/
│   └── android/      # Kotlin + Jetpack Compose + Media3 (ExoPlayer, MediaSessionService, SimpleCache)
├── docs/
│   └── MOBILE_AUDIT.md
└── src/              # Upstream grapedjuice/ytm-rs (Aeri) desktop source
```

See [apps/android/README.md](apps/android/README.md) for Android module details.

## Build from source

### Prerequisites
- Rust toolchain with `aarch64-linux-android` target (`rustup target add aarch64-linux-android`)
- Android SDK + NDK 27+
- JDK 21 (e.g. bundled with Android Studio)

### 1. Test Rust core
```sh
cargo test -p ytm-core -p ytm-ffi
```

### 2. Build Android native library (`arm64-v8a`, 16 KB ELF aligned)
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

### 3. Build Android debug APK
```sh
cd apps/android
./gradlew assembleDebug
```

Output: `apps/android/app/build/outputs/apk/debug/app-debug.apk`.

## License & Attribution

Kyoku is free and open-source software licensed under **[GPL-3.0-only](LICENSE)**.

This repository is derived from **[grapedjuice/ytm-rs](https://github.com/grapedjuice/ytm-rs) (Aeri)**, commit `6e67f0a`. Upstream desktop source files remain under `src/`. All modifications and mobile additions (`crates/`, `apps/android/`, `docs/MOBILE_AUDIT.md`) are distributed under the same `GPL-3.0-only` license.
