# Kyoku — Android Shell

Aplikasi musik mobile open-source (`GPL-3.0-only`) berbasis **Kotlin + Jetpack Compose + Media3** yang terhubung langsung ke core Rust bersama (`crates/ytm-core` + `crates/ytm-ffi` / `libytm_ffi.so` via JNI). Turunan dari [grapedjuice/ytm-rs](https://github.com/grapedjuice/ytm-rs) (Aeri).

## Fitur Saat Ini
- **Audio-only hemat kuota (`Opus`/`AAC`):** profil `Hemat` (96 kbps), `Seimbang` (128 kbps), `Tinggi` (160 kbps) dengan fallback `VISIONOS` → `IOS_PRODUCER` di Rust core.
- **Persistent disk buffer (`SimpleCache`, LRU 250 MiB):** keyed by `videoId` agar replay/seek tidak sedot kuota ulang, plus pre-buffer lagu berikutnya saat `<= 25s` / `>= 75%`.
- **Feed & Search:** `Beranda` rekomendasi `FEmusic_home` + `FEmusic_explore` dengan filter genre, `FeedCache` disk+memori, scroll pagination, pull-to-refresh, dan live autocomplete (`music/get_search_suggestions`).
- **Akun & Library:** Splash + Onboarding 3 halaman animasi, login Google/YouTube Music `WebView` (`Android Keystore` `AES-256-GCM` + `SAPISIDHASH`), opsi **Guest**, sinkron **Lagu Disukai** (`VLLM`) & playlist akun (`FEmusic_liked_playlists`), plus playlist lokal.
- **Antrian & Up Next Radio:** menu `⋮` Putar berikutnya / Tambah ke antrian / Tambah ke playlist, plus lanjut otomatis `/next` (`RDAMVM<video_id>`) saat antrian habis.
- **Lirik & Mode Karaoke:** lirik sinkron (`LRCLIB`) dengan tampilan full-screen, progress sweep bar, offset waktu (`-0.5s` / `0.0s` / `+0.5s`), dan scrub slider.
- **Mode Perjalanan Bluetooth:** UI tombol besar kontras tinggi, `Whitelist Bluetooth` perangkat terpasang (`bondedDevices`) dengan toggle Auto Play / Auto Pause, dan kontrol notifikasi/lock screen via `Media3`.

## Build APK Debug
```sh
export JAVA_HOME="/Applications/Android Studio 3.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="/Users/uqi/Library/Android/sdk"
./gradlew assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`.
