# Mobile Core Audit (`ytm-mobile`)

- **Date:** 2026-12-22
- **Upstream:** `grapedjuice/ytm-rs` (Aeri `v0.5.0`, license `GPL-3.0-only`)
- **Branch:** `feat/mobile-core-scaffold`
- **Target Priority:** Android first, iOS second (shared Rust core)

## Key Findings

### 1. Embedded QuickJS already removes the `Node.js`/`yt-dlp` blocker
`src/jsc.rs` runs yt-dlp's EJS solver inside embedded `rquickjs` (QuickJS), solving YouTube `sig` and `n` parameters without spawning `Node.js` or `yt-dlp`. It also unloads the worker after 20s idle, releasing ~20 MB RAM.
- Impact: mobile builds do not need `src/node.rs` or `src/ytdlp.rs` (forbidden/impractical on iOS and wasteful on Android).

### 2. Core domain files are mostly decoupled from `egui` and desktop crates

| Reuse Directly (0 `egui`/desktop/`yt-dlp` hits) | Size | Role |
| --- | ---: | --- |
| `src/innertube.rs` | 26 KB | Innertube API client |
| `src/ytm.rs` | 367 KB | YouTube Music domain & parsing |
| `src/ytmapi.rs` | 57 KB | API helpers |
| `src/lyrics.rs` | 147 KB | Synced karaoke lyrics |
| `src/lyrics_cache.rs` | 16 KB | Lyrics disk cache |
| `src/audio_cache.rs` | 21 KB | Audio disk cache |
| `src/history.rs` | 33 KB | SQLite listening history |
| `src/quality.rs` | 24 KB | Quality/format selection |
| `src/jsc.rs` | 14 KB | Embedded QuickJS solver (`rquickjs`) |

### 3. Coupling hotspots to split or feature-gate

| File | Size | Issue | Mobile Plan |
| --- | ---: | --- | --- |
| `src/backend.rs` | 472 KB | 0 `egui`/`desktop_ui`, **81 `node`/`ytdlp` hits** | Gate `ytdlp` behind `desktop-ytdlp` feature; mobile uses `jsc.rs` + direct HTTP |
| `src/stream.rs` | 156 KB | 0 `egui`/`ytdlp`, 13 `video`, 27 `rodio` | Keep audio-only stream resolver; drop `openh264`/video; feed URL/bytes to `Media3`/`AVPlayer` |
| `src/model.rs` | 14 KB | 5 `egui` hits (only `square_uv` / `wide_uv` helpers) | Gate UV helpers behind `cfg(feature = "egui")` or move to desktop UI |
| `src/cache.rs` | 11 KB | 2 `egui::Context` params (`size`, `clear`) | Separate pure disk LRU logic from UI repaint trigger |
| `src/sources.rs` | 207 KB | Clean (1 comment hit for `vault`) | Reuse after checking imports |
| `src/vault.rs` | 21 KB | 24 OS keyring hits | Replace behind trait: Android Keystore / iOS Keychain |
| `src/login.rs` | 19 KB | 26 `wry`/desktop webview hits | Replace with native Android `WebView` / iOS `WKWebView` |

### 4. Desktop-only dependencies excluded from mobile
`eframe`, `egui`, `egui_extras`, `tao`, `wry`, `rfd`, `tray-icon`, `souvlaki`, `global-hotkey`, `discord-rich-presence`, `wgpu`, `openh264`, `ksni`, `dbus`, `x11rb`, `ort` (Sing ONNX local model, optional later).

## Workspace Scaffold (Phase 1)

- Root `Cargo.toml` keeps upstream desktop crate `.` intact and adds `[workspace]` members `crates/ytm-core` and `crates/ytm-ffi`.
- `crates/ytm-core`: shared pure-Rust policies & contracts (no `egui`, no desktop crates, no `yt-dlp`):
  - `DataProfile` (`Saver` 64–96 kbps Opus, `Balanced` 128 kbps, `High` 160 kbps; preload & cover-art policy)
  - `CachePolicy` + real `enforce_lru_limit` disk trimmer
  - `DriveModeMatcher` (Bluetooth device whitelist -> enter/exit drive mode + auto-pause)
  - `NowPlayingMeta` & `PlaybackCommand` (lock screen / notification bar contract for Android `MediaSessionService` & iOS `MPNowPlayingInfoCenter`)
- `crates/ytm-ffi`: mobile library facade (`cdylib`, `staticlib`, `lib`), ready for `UniFFI` bindings in Phase 2.

## Next Steps

1. Migrate pure modules (`quality.rs`, `innertube.rs`, `ytm.rs`, `ytmapi.rs`, `jsc.rs`, `audio_cache.rs`, `lyrics.rs`, `history.rs`) into `crates/ytm-core` incrementally behind minimal features.
2. Add `uniffi` bindings in `crates/ytm-ffi` for Kotlin (`Media3`/`MediaSessionService` + Bluetooth receiver).
3. Scaffold `apps/android/` (Kotlin + Compose + `Media3` + Driving Mode UI) and test on real device for RAM, data/hour, battery, and lock-screen controls.
4. Port iOS (`SwiftUI` + `AVAudioSession` + `MPNowPlayingInfoCenter`) reusing `crates/ytm-core`.
