//! Shared mobile core policies and contracts for Android and iOS shells.
//!
//! Deliberately avoids `egui`, desktop windowing, video decoding, and `yt-dlp`.

use std::fs;
use std::io;
use std::path::{Path, PathBuf};
use std::time::SystemTime;

use serde::{Deserialize, Serialize};

pub mod innertube;
pub mod lyrics;
pub mod ytm;

/// Network and audio quality profile tuned for mobile battery and data savings.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum DataProfile {
    /// Opus 64–96 kbps, no mobile preload, small cover art.
    Saver,
    /// Opus 128 kbps, Wi-Fi preload only, medium cover art.
    Balanced,
    /// Opus 160 kbps, preload allowed, high cover art.
    High,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct StreamBudget {
    pub preferred_codec: &'static str,
    pub max_audio_kbps: u16,
    pub allow_video: bool,
    pub preload_on_cellular: bool,
    pub max_artwork_px: u16,
}

impl DataProfile {
    pub const fn budget(self) -> StreamBudget {
        match self {
            Self::Saver => StreamBudget {
                preferred_codec: "opus",
                max_audio_kbps: 96,
                allow_video: false,
                preload_on_cellular: false,
                max_artwork_px: 256,
            },
            Self::Balanced => StreamBudget {
                preferred_codec: "opus",
                max_audio_kbps: 128,
                allow_video: false,
                preload_on_cellular: false,
                max_artwork_px: 512,
            },
            Self::High => StreamBudget {
                preferred_codec: "opus",
                max_audio_kbps: 160,
                allow_video: false,
                preload_on_cellular: true,
                max_artwork_px: 1024,
            },
        }
    }

    /// Selects the best budget given whether the device is on Wi-Fi or cellular.
    pub const fn effective_budget(self, on_wifi: bool) -> StreamBudget {
        if on_wifi && matches!(self, Self::Balanced) {
            Self::High.budget()
        } else {
            self.budget()
        }
    }
}

/// Disk cache policy preventing runaway mobile storage growth.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct CachePolicy {
    pub max_bytes: u64,
}

impl Default for CachePolicy {
    fn default() -> Self {
        // 250 MiB default ceiling for audio + artwork cache on phones.
        Self {
            max_bytes: 250 * 1024 * 1024,
        }
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct TrimReport {
    pub removed_files: usize,
    pub reclaimed_bytes: u64,
    pub remaining_bytes: u64,
}

/// Deletes the oldest files (by modification time) until total size <= `policy.max_bytes`.
pub fn enforce_lru_limit(dir: &Path, policy: CachePolicy) -> io::Result<TrimReport> {
    if !dir.exists() {
        return Ok(TrimReport::default());
    }

    let mut entries: Vec<(PathBuf, u64, SystemTime)> = Vec::new();
    let mut total: u64 = 0;

    for item in fs::read_dir(dir)? {
        let item = item?;
        let meta = item.metadata()?;
        if !meta.is_file() {
            continue;
        }
        let len = meta.len();
        let modified = meta.modified().unwrap_or(SystemTime::UNIX_EPOCH);
        total = total.saturating_add(len);
        entries.push((item.path(), len, modified));
    }

    if total <= policy.max_bytes {
        return Ok(TrimReport {
            removed_files: 0,
            reclaimed_bytes: 0,
            remaining_bytes: total,
        });
    }

    entries.sort_by_key(|(_, _, modified)| *modified);

    let mut removed_files = 0;
    let mut reclaimed_bytes: u64 = 0;
    for (path, len, _) in entries {
        if total <= policy.max_bytes {
            break;
        }
        fs::remove_file(&path)?;
        total = total.saturating_sub(len);
        reclaimed_bytes = reclaimed_bytes.saturating_add(len);
        removed_files += 1;
    }

    Ok(TrimReport {
        removed_files,
        reclaimed_bytes,
        remaining_bytes: total,
    })
}

/// Metadata pushed to OS lock screen and notification media controls.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct NowPlayingMeta {
    pub track_id: String,
    pub title: String,
    pub artist: String,
    pub album: String,
    pub artwork_url: Option<String>,
    pub duration_ms: u64,
    pub position_ms: u64,
    pub is_playing: bool,
}

/// Playback actions arriving from app UI, lock screen, notification bar, or Bluetooth buttons.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum PlaybackCommand {
    Play,
    Pause,
    TogglePlayPause,
    Next,
    Previous,
    SeekTo { position_ms: u64 },
}

/// Rule matching Bluetooth audio devices that trigger automatic Driving Mode.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct BluetoothDeviceRule {
    /// Device MAC address (Android) or stable identifier (case-insensitive exact match).
    pub address: Option<String>,
    /// Optional name substring fallback (case-insensitive, e.g. "Car Audio", "Honda").
    pub name_contains: Option<String>,
    pub auto_play_on_connect: bool,
    pub auto_pause_on_disconnect: bool,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum DriveModeEvent {
    Enter { auto_play: bool },
    Exit { auto_pause: bool },
    Ignore,
}

impl BluetoothDeviceRule {
    pub fn matches(&self, address: Option<&str>, name: &str) -> bool {
        if let (Some(rule_addr), Some(dev_addr)) = (&self.address, address)
            && rule_addr.eq_ignore_ascii_case(dev_addr)
        {
            return true;
        }
        if let Some(needle) = &self.name_contains {
            let needle = needle.trim();
            if !needle.is_empty() && name.to_ascii_lowercase().contains(&needle.to_ascii_lowercase()) {
                return true;
            }
        }
        false
    }
}

/// Evaluates whether a Bluetooth route change should toggle Driving Mode.
pub fn evaluate_bluetooth_event(
    rules: &[BluetoothDeviceRule],
    connected: bool,
    address: Option<&str>,
    name: &str,
) -> DriveModeEvent {
    let Some(rule) = rules.iter().find(|r| r.matches(address, name)) else {
        return DriveModeEvent::Ignore;
    };
    if connected {
        DriveModeEvent::Enter {
            auto_play: rule.auto_play_on_connect,
        }
    } else {
        DriveModeEvent::Exit {
            auto_pause: rule.auto_pause_on_disconnect,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::{Duration, SystemTime};

    #[test]
    fn saver_profile_disables_video_and_cellular_preload() {
        let b = DataProfile::Saver.effective_budget(false);
        assert_eq!(b.preferred_codec, "opus");
        assert_eq!(b.max_audio_kbps, 96);
        assert!(!b.allow_video);
        assert!(!b.preload_on_cellular);
    }

    #[test]
    fn balanced_profile_upgrades_on_wifi() {
        assert_eq!(DataProfile::Balanced.effective_budget(false).max_audio_kbps, 128);
        assert_eq!(DataProfile::Balanced.effective_budget(true).max_audio_kbps, 160);
    }

    #[test]
    fn bluetooth_rule_matches_address_or_name() {
        let rules = vec![BluetoothDeviceRule {
            address: Some("AA:BB:CC:11:22:33".into()),
            name_contains: Some("Honda".into()),
            auto_play_on_connect: true,
            auto_pause_on_disconnect: true,
        }];
        assert_eq!(
            evaluate_bluetooth_event(&rules, true, Some("aa:bb:cc:11:22:33"), "Unknown"),
            DriveModeEvent::Enter { auto_play: true }
        );
        assert_eq!(
            evaluate_bluetooth_event(&rules, false, None, "My HONDA Audio"),
            DriveModeEvent::Exit { auto_pause: true }
        );
        assert_eq!(
            evaluate_bluetooth_event(&rules, true, Some("00:00:00:00:00:00"), "Office TV"),
            DriveModeEvent::Ignore
        );
    }

    #[test]
    fn lru_trim_removes_oldest_files_first() {
        let dir = std::env::temp_dir().join(format!(
            "ytm-core-lru-test-{}",
            SystemTime::now()
                .duration_since(SystemTime::UNIX_EPOCH)
                .unwrap_or(Duration::ZERO)
                .as_nanos()
        ));
        fs::create_dir_all(&dir).unwrap();
        let old = dir.join("old.opus");
        let mid = dir.join("mid.opus");
        let new = dir.join("new.opus");
        fs::write(&old, vec![0u8; 60]).unwrap();
        std::thread::sleep(Duration::from_millis(20));
        fs::write(&mid, vec![0u8; 60]).unwrap();
        std::thread::sleep(Duration::from_millis(20));
        fs::write(&new, vec![0u8; 60]).unwrap();

        let report = enforce_lru_limit(&dir, CachePolicy { max_bytes: 120 }).unwrap();
        assert_eq!(report.removed_files, 1);
        assert_eq!(report.reclaimed_bytes, 60);
        assert_eq!(report.remaining_bytes, 120);
        assert!(!old.exists());
        assert!(mid.exists());
        assert!(new.exists());

        let _ = fs::remove_dir_all(&dir);
    }
}
