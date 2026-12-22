//! Lightweight synced LRC lyrics parser and LRCLIB response picker.

use serde::{Deserialize, Serialize};
use serde_json::Value;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct LyricLine {
    /// Timestamp in milliseconds (`None` for unsynced plain lyrics).
    pub time_ms: Option<u64>,
    pub text: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ParsedLyrics {
    pub synced: bool,
    pub lines: Vec<LyricLine>,
}

/// Parses `[mm:ss.xx]` or `[mm:ss.xxx]` LRC timestamped lyrics.
pub fn parse_lrc(raw: &str) -> Vec<LyricLine> {
    let mut out = Vec::new();
    for line in raw.lines() {
        let line = line.trim();
        if !line.starts_with('[') {
            continue;
        }
        let Some(end) = line.find(']') else { continue };
        let tag = &line[1..end];
        let Some((min_s, sec_s)) = tag.split_once(':') else { continue };
        let Ok(mins) = min_s.parse::<u64>() else { continue };
        let Ok(secs) = sec_s.parse::<f64>() else { continue };
        let time_ms = mins.saturating_mul(60_000).saturating_add((secs * 1000.0).round() as u64);
        let text = line[end + 1..].trim().to_owned();
        if !text.is_empty() {
            out.push(LyricLine {
                time_ms: Some(time_ms),
                text,
            });
        }
    }
    out.sort_by_key(|l| l.time_ms.unwrap_or(0));
    out
}

/// Selects best lyrics from a `https://lrclib.net/api/search` JSON array.
/// Prefers `syncedLyrics` over `plainLyrics`.
pub fn pick_lrclib_lyrics(resp: &Value) -> Option<ParsedLyrics> {
    let items = resp.as_array()?;
    if let Some(synced) = items
        .iter()
        .filter_map(|i| i["syncedLyrics"].as_str())
        .find(|s| !s.trim().is_empty())
    {
        let lines = parse_lrc(synced);
        if !lines.is_empty() {
            return Some(ParsedLyrics {
                synced: true,
                lines,
            });
        }
    }
    if let Some(plain) = items
        .iter()
        .filter_map(|i| i["plainLyrics"].as_str())
        .find(|s| !s.trim().is_empty())
    {
        let lines: Vec<LyricLine> = plain
            .lines()
            .map(str::trim)
            .filter(|l| !l.is_empty())
            .map(|l| LyricLine {
                time_ms: None,
                text: l.to_owned(),
            })
            .collect();
        if !lines.is_empty() {
            return Some(ParsedLyrics {
                synced: false,
                lines,
            });
        }
    }
    None
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn parse_lrc_parses_timestamps_and_sorts() {
        let raw = "[00:18.10] Bertemu denganku\n[00:13.24] Perjalanan membawamu\n[00:26.5] \n";
        let lines = parse_lrc(raw);
        assert_eq!(lines.len(), 2);
        assert_eq!(lines[0].time_ms, Some(13_240));
        assert_eq!(lines[0].text, "Perjalanan membawamu");
        assert_eq!(lines[1].time_ms, Some(18_100));
    }

    #[test]
    fn pick_lrclib_prefers_synced_over_plain() {
        let sample = json!([
            {"plainLyrics": "Only plain"},
            {"syncedLyrics": "[00:05.00] Line one\n[00:10.50] Line two", "plainLyrics": "Line one"}
        ]);
        let picked = pick_lrclib_lyrics(&sample).unwrap();
        assert!(picked.synced);
        assert_eq!(picked.lines.len(), 2);
        assert_eq!(picked.lines[1].time_ms, Some(10_500));
    }
}
