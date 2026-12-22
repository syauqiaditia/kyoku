//! Pure-Rust YouTube Music InnerTube payload builders and audio-only stream selector.
//!
//! Derived from upstream `src/innertube.rs` (grapedjuice/ytm-rs, GPL-3.0-only).
//! Network I/O stays in the caller/shell so this module compiles cleanly on every target.

use base64::Engine;
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};

use crate::DataProfile;

pub const VISIONOS_UA: &str = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15";
pub const IOS_PRODUCER_UA: &str = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)";
pub const PLAYER_ENDPOINT: &str = "https://youtubei.googleapis.com/youtubei/v1/player?prettyPrint=false";

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum PlayerClient {
    VisionOs,
    IosProducer,
}

struct ClientProfile {
    name: &'static str,
    id: &'static str,
    version: &'static str,
    ua: &'static str,
    model: &'static str,
    os: &'static str,
    os_version: &'static str,
}

const VISIONOS: ClientProfile = ClientProfile {
    name: "VISIONOS",
    id: "101",
    version: "1.02",
    ua: VISIONOS_UA,
    model: "RealityDevice17,1",
    os: "visionOS",
    os_version: "26.5.23O471",
};

// Uses YouTube IOS (20.10.4) so tracks blocked on VISIONOS still return Opus 249/250/251 + AAC 139/140.
const IOS_PRODUCER: ClientProfile = ClientProfile {
    name: "IOS",
    id: "5",
    version: "20.10.4",
    ua: IOS_PRODUCER_UA,
    model: "iPhone16,2",
    os: "iPhone",
    os_version: "18.3.2.22D82",
};

impl PlayerClient {
    fn profile(self) -> &'static ClientProfile {
        match self {
            Self::VisionOs => &VISIONOS,
            Self::IosProducer => &IOS_PRODUCER,
        }
    }
}

/// Ready-to-send InnerTube `/player` HTTP request descriptor.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PlayerRequest {
    pub url: String,
    pub headers: Vec<(String, String)>,
    pub body: Value,
}

/// Builds a `/player` request matching upstream `visionOS` or `IOS_PRODUCER`.
pub fn build_player_request(
    video_id: &str,
    visitor_data: &str,
    client: PlayerClient,
) -> PlayerRequest {
    let p = client.profile();
    let mut headers = vec![
        ("Content-Type".into(), "application/json".into()),
        ("User-Agent".into(), p.ua.into()),
        ("X-YouTube-Client-Name".into(), p.id.into()),
        ("X-YouTube-Client-Version".into(), p.version.into()),
    ];
    if !visitor_data.is_empty() {
        headers.push(("X-Goog-Visitor-Id".into(), visitor_data.into()));
    }

    let body = json!({
        "context": {
            "client": {
                "clientName": p.name,
                "clientVersion": p.version,
                "deviceMake": "Apple",
                "deviceModel": p.model,
                "userAgent": p.ua,
                "osName": p.os,
                "osVersion": p.os_version,
                "hl": "en",
                "gl": "US",
            }
        },
        "videoId": video_id,
        "contentCheckOk": true,
        "racyCheckOk": true,
    });

    PlayerRequest {
        url: PLAYER_ENDPOINT.into(),
        headers,
        body,
    }
}

/// Audio-only stream selected from InnerTube `streamingData.adaptiveFormats`.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct AudioStream {
    pub url: String,
    pub content_length: u64,
    pub duration_ms: u64,
    /// dB relative to YouTube's -14 LUFS loudness target (positive = louder).
    pub loudness_db: Option<f32>,
    /// True for Opus (WebM), false for AAC (MP4).
    pub opus: bool,
    pub itag: u32,
    /// Format bitrate in bps (averageBitrate preferred over peak bitrate).
    pub bitrate_bps: Option<u64>,
    pub user_agent: String,
}

/// Average bitrate (bps) from format metadata.
pub fn format_bitrate(format: &Value) -> Option<u64> {
    format["averageBitrate"]
        .as_u64()
        .or_else(|| format["bitrate"].as_u64())
        .filter(|&b| b > 0)
}

/// Track loudness offset (dB) relative to YouTube's -14 LUFS target.
pub fn format_loudness(resp: &Value, format: &Value) -> Option<f32> {
    format["loudnessDb"]
        .as_f64()
        .map(|v| v as f32)
        .or_else(|| {
            let a = &resp["playerConfig"]["audioConfig"];
            a["loudnessDb"]
                .as_f64()
                .map(|v| v as f32)
                .or_else(|| {
                    let track = a["trackAbsoluteLoudnessLkfs"]
                        .as_f64()
                        .or_else(|| a["perceptualLoudnessDb"].as_f64())?;
                    Some((track - a["loudnessTargetLkfs"].as_f64().unwrap_or(-14.0)) as f32)
                })
        })
}

/// Checks `xtags` protobuf for `acont=original` so dubbed tracks are skipped.
pub fn is_original_audio(xtags: &str) -> bool {
    const PAIR: &[u8] = b"\x05acont\x12\x08original";
    base64::engine::general_purpose::URL_SAFE_NO_PAD
        .decode(xtags.trim_end_matches('='))
        .is_ok_and(|b| b.windows(PAIR.len()).any(|w| w == PAIR))
}

/// Finds the original (or default) audio entry for a given YouTube `itag`.
pub fn find_audio_format(formats: &[Value], itag: u64) -> Option<&Value> {
    let same = || formats.iter().filter(|f| f["itag"].as_u64() == Some(itag));
    same()
        .find(|f| f["xtags"].as_str().is_some_and(is_original_audio))
        .or_else(|| same().find(|f| f["audioTrack"]["audioIsDefault"] == true))
        .or_else(|| same().next())
}

/// Selects the best audio-only stream matching `DataProfile` and network type.
///
/// Ordered preference:
/// - `Saver` (cellular or Wi-Fi): Opus 250 (~70 kbps) -> Opus 249 (~50 kbps) -> HE-AAC 139 (~48 kbps) -> Opus 251 -> AAC 140
/// - `Balanced` on cellular: Opus 250 (~70 kbps) -> AAC 140 (~128 kbps) -> Opus 251 -> HE-AAC 139
/// - `High` or `Balanced` on Wi-Fi: Opus 251 (~130–160 kbps) -> AAC 140 (~128 kbps) -> Opus 250 -> HE-AAC 139
pub fn pick_audio_for_profile(
    resp: &Value,
    profile: DataProfile,
    on_wifi: bool,
    client: PlayerClient,
) -> Option<AudioStream> {
    let formats = resp["streamingData"]["adaptiveFormats"]
        .as_array()
        .map(Vec::as_slice)
        .unwrap_or_default();

    // Keep all 3 profiles distinct on both Wi-Fi and cellular:
    // Saver -> Opus 250 (~67-81 kbps), Balanced -> AAC 140 (~129 kbps), High -> Opus 251 (~134-160 kbps).
    let order: &[u64] = match (profile, on_wifi) {
        (DataProfile::Saver, _) => &[250, 249, 139, 140, 251],
        (DataProfile::Balanced, _) => &[140, 250, 251, 249, 139],
        (DataProfile::High, _) => &[251, 140, 250, 249, 139],
    };

    let ua = client.profile().ua;
    order.iter().find_map(|&itag| {
        let f = find_audio_format(formats, itag)?;
        let url = f["url"].as_str()?.to_owned();
        let content_length = f["contentLength"].as_str()?.parse().ok()?;
        let duration_ms = f["approxDurationMs"]
            .as_str()
            .and_then(|d| d.parse().ok())
            .unwrap_or(0);
        Some(AudioStream {
            url,
            content_length,
            duration_ms,
            loudness_db: format_loudness(resp, f),
            opus: matches!(itag, 249 | 250 | 251),
            itag: itag as u32,
            bitrate_bps: format_bitrate(f),
            user_agent: ua.to_owned(),
        })
    })
}

/// Extracts `streamingData.hlsManifestUrl` for HLS audio fallback (e.g. `itag` 234).
pub fn extract_hls_manifest_url(resp: &Value) -> Option<String> {
    resp["streamingData"]["hlsManifestUrl"]
        .as_str()
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(str::to_owned)
}

/// Extracts the audio playlist URI (default group `234`, AAC-LC) from an HLS master playlist.
pub fn hls_audio_playlist(master: &str, group: &str, track_id: Option<&str>) -> Option<String> {
    let group_attr = format!("GROUP-ID=\"{group}\"");
    let renditions = || {
        master.lines().filter(|l| {
            l.starts_with("#EXT-X-MEDIA:")
                && l.contains("TYPE=AUDIO")
                && l.contains(&group_attr)
                && l.contains("URI=\"")
        })
    };
    let wanted = track_id.map(|t| format!("YT-EXT-AUDIO-CONTENT-ID=\"{t}\""));
    let line = wanted
        .and_then(|w| renditions().find(|l| l.contains(&w)))
        .or_else(|| renditions().next())?;
    let start = line.find("URI=\"")? + 5;
    let rest = &line[start..];
    Some(rest[..rest.find('"')?].to_owned())
}

/// Parses `#EXTINF` segment start times (seconds) and URLs from an HLS media playlist.
pub fn hls_segments(media: &str) -> (Vec<(f64, String)>, f64) {
    let (mut out, mut at, mut dur) = (Vec::new(), 0.0, 0.0);
    for line in media.lines().map(str::trim) {
        if let Some(d) = line.strip_prefix("#EXTINF:") {
            dur = d
                .split(',')
                .next()
                .and_then(|s| s.trim().parse().ok())
                .unwrap_or(0.0);
        } else if !line.is_empty() && !line.starts_with('#') {
            out.push((at, line.to_owned()));
            at += dur;
            dur = 0.0;
        }
    }
    (out, at)
}


/// Extracts an 11-character YouTube video ID from a raw ID or YouTube / YouTube Music URL.
pub fn extract_video_id(input: &str) -> Option<String> {
    let trimmed = input.trim();
    if trimmed.len() == 11
        && trimmed
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_')
    {
        return Some(trimmed.to_owned());
    }
    let after_scheme = trimmed.split("://").nth(1).unwrap_or(trimmed);
    let (host_and_path, query_and_frag) = match after_scheme.split_once('?') {
        Some((hp, qf)) => (hp, qf.split('#').next().unwrap_or(qf)),
        None => (after_scheme.split('#').next().unwrap_or(after_scheme), ""),
    };
    for pair in query_and_frag.split('&') {
        if let Some(val) = pair.strip_prefix("v=")
            && val.len() == 11
            && val
                .bytes()
                .all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_')
        {
            return Some(val.to_owned());
        }
    }
    if host_and_path.contains("youtu.be/") || host_and_path.contains("/shorts/") {
        let last = host_and_path.rsplit('/').next()?;
        let id = last.split(['?', '#']).next()?;
        if id.len() == 11
            && id
                .bytes()
                .all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_')
        {
            return Some(id.to_owned());
        }
    }
    None
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample_player_response() -> Value {
        let orig_xtags = base64::engine::general_purpose::URL_SAFE_NO_PAD
            .encode(b"\x0a\x11\x05acont\x12\x08original");
        let dub_xtags = base64::engine::general_purpose::URL_SAFE_NO_PAD
            .encode(b"\x0a\x11\x05acont\x12\x06dubbed");
        json!({
            "playerConfig": {
                "audioConfig": {
                    "perceptualLoudnessDb": -11.5,
                    "loudnessTargetLkfs": -14.0
                }
            },
            "streamingData": {
                "adaptiveFormats": [
                    {
                        "itag": 251,
                        "url": "https://example.com/dub.webm",
                        "contentLength": "3000000",
                        "approxDurationMs": "180000",
                        "averageBitrate": 132000,
                        "xtags": dub_xtags
                    },
                    {
                        "itag": 251,
                        "url": "https://example.com/orig-251.webm",
                        "contentLength": "3100000",
                        "approxDurationMs": "180000",
                        "averageBitrate": 136000,
                        "xtags": orig_xtags
                    },
                    {
                        "itag": 250,
                        "url": "https://example.com/orig-250.webm",
                        "contentLength": "1600000",
                        "approxDurationMs": "180000",
                        "averageBitrate": 70000,
                        "xtags": orig_xtags
                    },
                    {
                        "itag": 140,
                        "url": "https://example.com/orig-140.m4a",
                        "contentLength": "2900000",
                        "approxDurationMs": "180000",
                        "bitrate": 128000
                    }
                ]
            }
        })
    }

    #[test]
    fn saver_picks_low_bitrate_opus_original() {
        let resp = sample_player_response();
        let stream = pick_audio_for_profile(&resp, DataProfile::Saver, false, PlayerClient::VisionOs)
            .expect("should select stream");
        assert_eq!(stream.itag, 250);
        assert!(stream.opus);
        assert_eq!(stream.url, "https://example.com/orig-250.webm");
        assert_eq!(stream.loudness_db, Some(2.5));
    }

    #[test]
    fn profiles_pick_distinct_streams_skipping_dub() {
        let resp = sample_player_response();
        let saver = pick_audio_for_profile(&resp, DataProfile::Saver, true, PlayerClient::VisionOs)
            .unwrap();
        let balanced = pick_audio_for_profile(&resp, DataProfile::Balanced, true, PlayerClient::VisionOs)
            .unwrap();
        let high = pick_audio_for_profile(&resp, DataProfile::High, false, PlayerClient::VisionOs)
            .unwrap();
        assert_eq!(saver.itag, 250);
        assert_eq!(balanced.itag, 140);
        assert_eq!(high.itag, 251);
        assert_eq!(high.url, "https://example.com/orig-251.webm");
    }

    #[test]
    fn player_request_includes_visionos_headers_and_visitor_data() {
        let req = build_player_request("abc123", "vis999", PlayerClient::VisionOs);
        assert_eq!(req.url, PLAYER_ENDPOINT);
        assert_eq!(req.body["videoId"], "abc123");
        assert!(req.headers.iter().any(|(k, v)| k == "X-YouTube-Client-Name" && v == "101"));
        assert!(req.headers.iter().any(|(k, v)| k == "X-Goog-Visitor-Id" && v == "vis999"));
    }

    #[test]
    fn hls_playlist_and_segments_parse_correctly() {
        let master = r#"#EXTM3U
#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="234",NAME="Arabic",YT-EXT-AUDIO-CONTENT-ID="ar.1",URI="https://example.com/ar.m3u8"
#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="234",NAME="English",YT-EXT-AUDIO-CONTENT-ID="en.1",URI="https://example.com/en.m3u8"
"#;
        let uri = hls_audio_playlist(master, "234", Some("en.1")).unwrap();
        assert_eq!(uri, "https://example.com/en.m3u8");

        let media = "#EXTM3U\n#EXTINF:5.0,\nhttps://example.com/seg1\n#EXTINF:4.5,\nhttps://example.com/seg2\n";
        let (segs, total) = hls_segments(media);
        assert_eq!(segs.len(), 2);
        assert_eq!(segs[1].0, 5.0);
        assert_eq!(total, 9.5);
    }

    #[test]
    fn extract_video_id_handles_urls_and_raw_ids() {
        assert_eq!(extract_video_id("dQw4w9WgXcQ").as_deref(), Some("dQw4w9WgXcQ"));
        assert_eq!(
            extract_video_id("https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RD123").as_deref(),
            Some("dQw4w9WgXcQ")
        );
        assert_eq!(
            extract_video_id("https://youtu.be/dQw4w9WgXcQ?si=abc").as_deref(),
            Some("dQw4w9WgXcQ")
        );
        assert_eq!(extract_video_id("not-a-valid-url"), None);
    }

    #[test]
    fn audio_config_loudness_db_and_hls_manifest_url_are_extracted() {
        let resp = json!({
            "playerConfig": {
                "audioConfig": {
                    "loudnessDb": -3.25
                }
            },
            "streamingData": {
                "hlsManifestUrl": "https://manifest.googlevideo.com/api/manifest/hls_variant/example.m3u8",
                "adaptiveFormats": [
                    {
                        "itag": 251,
                        "url": "https://example.com/251.webm",
                        "contentLength": "123456",
                        "approxDurationMs": "120000"
                    }
                ]
            }
        });
        let stream = pick_audio_for_profile(&resp, DataProfile::High, true, PlayerClient::VisionOs)
            .expect("stream");
        assert_eq!(stream.loudness_db, Some(-3.25));
        assert_eq!(
            extract_hls_manifest_url(&resp).as_deref(),
            Some("https://manifest.googlevideo.com/api/manifest/hls_variant/example.m3u8")
        );
        assert_eq!(extract_hls_manifest_url(&json!({"streamingData": {"hlsManifestUrl": "  "}})), None);
    }
}
