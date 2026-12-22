//! Pure-Rust YouTube Music (`WEB_REMIX`) request builders and response parsers.
//!
//! Derived from `src/ytm.rs` and `src/ytmapi.rs` (grapedjuice/ytm-rs, GPL-3.0-only).

use serde::{Deserialize, Serialize};
use serde_json::{Value, json};

pub const YTM_ORIGIN: &str = "https://music.youtube.com";
pub const WEB_REMIX_VERSION: &str = "1.20261201.01.00";
pub const WEB_REMIX_UA: &str = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36";

pub const SEARCH_SONGS_PARAMS: &str = "EgWKAQIIAWoQEAMQBBAJEAoQBRAREBAQFQ%3D%3D";
pub const SEARCH_PLAYLISTS_PARAMS: &str = "EgeKAQQoADgBahIQAxAEEAkQDhAKEAUQERAQEBU%3D";

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct TrackItem {
    pub video_id: String,
    pub title: String,
    pub artist: String,
    pub subtitle: String,
    pub thumbnail_url: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct PlaylistCard {
    pub browse_id: String,
    pub title: String,
    pub subtitle: String,
    pub thumbnail_url: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct WebRequest {
    pub url: String,
    pub headers: Vec<(String, String)>,
    pub body: Value,
}

fn web_request(endpoint: &str, payload: Value) -> WebRequest {
    let mut body = payload;
    body["context"] = json!({
        "client": {
            "clientName": "WEB_REMIX",
            "clientVersion": WEB_REMIX_VERSION,
            "hl": "en",
            "gl": "US",
        }
    });
    WebRequest {
        url: format!("{YTM_ORIGIN}/youtubei/v1/{endpoint}?prettyPrint=false"),
        headers: vec![
            ("Content-Type".into(), "application/json".into()),
            ("Origin".into(), YTM_ORIGIN.into()),
            ("Referer".into(), format!("{YTM_ORIGIN}/")),
            ("User-Agent".into(), WEB_REMIX_UA.into()),
        ],
        body,
    }
}

pub fn build_search_songs_request(query: &str) -> WebRequest {
    web_request("search", json!({ "query": query, "params": SEARCH_SONGS_PARAMS }))
}

pub fn build_search_playlists_request(query: &str) -> WebRequest {
    web_request("search", json!({ "query": query, "params": SEARCH_PLAYLISTS_PARAMS }))
}

pub fn build_browse_playlist_request(browse_id: &str) -> WebRequest {
    let normalized = if browse_id.starts_with("VL") {
        browse_id.to_owned()
    } else {
        format!("VL{browse_id}")
    };
    web_request("browse", json!({ "browseId": normalized }))
}

fn runs_text(col: &Value) -> String {
    col["musicResponsiveListItemFlexColumnRenderer"]["text"]["runs"]
        .as_array()
        .map(|runs| {
            runs.iter()
                .filter_map(|r| r["text"].as_str())
                .collect::<String>()
        })
        .unwrap_or_default()
}

fn first_artist(col: &Value) -> String {
    let full = runs_text(col);
    full.split(" • ").next().unwrap_or(&full).trim().to_owned()
}

fn best_thumb(renderer: &Value) -> Option<String> {
    renderer["thumbnail"]["musicThumbnailRenderer"]["thumbnail"]["thumbnails"]
        .as_array()
        .and_then(|arr| arr.last())
        .and_then(|t| t["url"].as_str())
        .map(str::to_owned)
}

fn shelf_items(resp: &Value) -> Vec<&Value> {
    let mut out = Vec::new();
    let sections = resp["contents"]["tabbedSearchResultsRenderer"]["tabs"][0]["tabRenderer"]
        ["content"]["sectionListRenderer"]["contents"]
        .as_array();
    if let Some(secs) = sections {
        for s in secs {
            if let Some(items) = s["musicShelfRenderer"]["contents"].as_array() {
                out.extend(items.iter());
            }
        }
    }
    out
}

pub fn parse_search_songs(resp: &Value) -> Vec<TrackItem> {
    shelf_items(resp)
        .into_iter()
        .filter_map(|item| {
            let r = &item["musicResponsiveListItemRenderer"];
            let video_id = r["playlistItemData"]["videoId"].as_str()?;
            let cols = r["flexColumns"].as_array()?;
            let title = cols.first().map(runs_text).unwrap_or_default();
            if title.is_empty() {
                return None;
            }
            let subtitle = cols.get(1).map(runs_text).unwrap_or_default();
            let artist = cols.get(1).map(first_artist).unwrap_or_default();
            Some(TrackItem {
                video_id: video_id.to_owned(),
                title,
                artist,
                subtitle,
                thumbnail_url: best_thumb(r),
            })
        })
        .collect()
}

pub fn parse_search_playlists(resp: &Value) -> Vec<PlaylistCard> {
    shelf_items(resp)
        .into_iter()
        .filter_map(|item| {
            let r = &item["musicResponsiveListItemRenderer"];
            let browse_id = r["navigationEndpoint"]["browseEndpoint"]["browseId"].as_str()?;
            let cols = r["flexColumns"].as_array()?;
            let title = cols.first().map(runs_text).unwrap_or_default();
            if title.is_empty() {
                return None;
            }
            let subtitle = cols.get(1).map(runs_text).unwrap_or_default();
            Some(PlaylistCard {
                browse_id: browse_id.to_owned(),
                title,
                subtitle,
                thumbnail_url: best_thumb(r),
            })
        })
        .collect()
}

pub fn parse_playlist_tracks(resp: &Value) -> Vec<TrackItem> {
    let mut rows: Vec<&Value> = Vec::new();
    let two_col = resp["contents"]["twoColumnBrowseResultsRenderer"]["secondaryContents"]
        ["sectionListRenderer"]["contents"]
        .as_array();
    if let Some(secs) = two_col {
        for s in secs {
            for key in ["musicPlaylistShelfRenderer", "musicShelfRenderer"] {
                if let Some(items) = s[key]["contents"].as_array() {
                    rows.extend(items.iter());
                }
            }
        }
    }
    if rows.is_empty()
        && let Some(secs) = resp["contents"]["singleColumnBrowseResultsRenderer"]["tabs"][0]
            ["tabRenderer"]["content"]["sectionListRenderer"]["contents"]
            .as_array()
    {
        for s in secs {
            for key in ["musicPlaylistShelfRenderer", "musicShelfRenderer"] {
                if let Some(items) = s[key]["contents"].as_array() {
                    rows.extend(items.iter());
                }
            }
        }
    }

    rows.into_iter()
        .filter_map(|item| {
            let r = &item["musicResponsiveListItemRenderer"];
            let video_id = r["playlistItemData"]["videoId"].as_str()?;
            let cols = r["flexColumns"].as_array()?;
            let title = cols.first().map(runs_text).unwrap_or_default();
            if title.is_empty() {
                return None;
            }
            let subtitle = cols.get(1).map(runs_text).unwrap_or_default();
            let artist = cols.get(1).map(first_artist).unwrap_or_default();
            Some(TrackItem {
                video_id: video_id.to_owned(),
                title,
                artist,
                subtitle,
                thumbnail_url: best_thumb(r),
            })
        })
        .collect()
}


#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct HomeShelf {
    pub title: String,
    pub songs: Vec<TrackItem>,
    pub playlists: Vec<PlaylistCard>,
}

/// Builds a localized YouTube Music Home (`FEmusic_home`) browse request (no login required).
pub fn build_home_request(hl: &str, gl: &str) -> WebRequest {
    WebRequest {
        url: format!("{YTM_ORIGIN}/youtubei/v1/browse?prettyPrint=false"),
        headers: vec![
            ("Content-Type".into(), "application/json".into()),
            ("Origin".into(), YTM_ORIGIN.into()),
            ("Referer".into(), format!("{YTM_ORIGIN}/")),
            ("User-Agent".into(), WEB_REMIX_UA.into()),
        ],
        body: json!({
            "context": {
                "client": {
                    "clientName": "WEB_REMIX",
                    "clientVersion": WEB_REMIX_VERSION,
                    "hl": hl,
                    "gl": gl,
                }
            },
            "browseId": "FEmusic_home",
        }),
    }
}

fn plain_runs_text(v: &Value) -> String {
    v["runs"]
        .as_array()
        .map(|runs| runs.iter().filter_map(|r| r["text"].as_str()).collect::<String>())
        .unwrap_or_default()
}

fn two_row_thumb(r: &Value) -> Option<String> {
    r["thumbnailRenderer"]["musicThumbnailRenderer"]["thumbnail"]["thumbnails"]
        .as_array()
        .and_then(|arr| arr.last())
        .and_then(|t| t["url"].as_str())
        .map(str::to_owned)
}

/// Parses `FEmusic_home` carousel shelves into song rows and playlist/album cards.
pub fn parse_home_shelves(resp: &Value) -> Vec<HomeShelf> {
    let mut out = Vec::new();
    let sections = resp["contents"]["singleColumnBrowseResultsRenderer"]["tabs"][0]
        ["tabRenderer"]["content"]["sectionListRenderer"]["contents"]
        .as_array();
    let Some(secs) = sections else { return out };

    for sec in secs {
        let cr = &sec["musicCarouselShelfRenderer"];
        if cr.is_null() {
            continue;
        }
        let title = plain_runs_text(&cr["header"]["musicCarouselShelfBasicHeaderRenderer"]["title"]);
        let mut songs = Vec::new();
        let mut playlists = Vec::new();
        if let Some(items) = cr["contents"].as_array() {
            for item in items {
                let r = &item["musicResponsiveListItemRenderer"];
                if !r.is_null() {
                    let Some(video_id) = r["playlistItemData"]["videoId"].as_str() else { continue };
                    let cols = r["flexColumns"].as_array();
                    let t = cols.and_then(|c| c.first()).map(runs_text).unwrap_or_default();
                    if t.is_empty() {
                        continue;
                    }
                    let subtitle = cols.and_then(|c| c.get(1)).map(runs_text).unwrap_or_default();
                    let artist = cols.and_then(|c| c.get(1)).map(first_artist).unwrap_or_default();
                    songs.push(TrackItem {
                        video_id: video_id.to_owned(),
                        title: t,
                        artist,
                        subtitle,
                        thumbnail_url: best_thumb(r),
                    });
                    continue;
                }
                let card = &item["musicTwoRowItemRenderer"];
                if !card.is_null() {
                    let t = plain_runs_text(&card["title"]);
                    if t.is_empty() {
                        continue;
                    }
                    let subtitle = plain_runs_text(&card["subtitle"]);
                    let thumb = two_row_thumb(card);
                    if let Some(bid) = card["navigationEndpoint"]["browseEndpoint"]["browseId"].as_str() {
                        playlists.push(PlaylistCard {
                            browse_id: bid.to_owned(),
                            title: t,
                            subtitle,
                            thumbnail_url: thumb,
                        });
                    } else if let Some(vid) = card["navigationEndpoint"]["watchEndpoint"]["videoId"].as_str() {
                        let artist = subtitle.split(" • ").next().unwrap_or(&subtitle).trim().to_owned();
                        songs.push(TrackItem {
                            video_id: vid.to_owned(),
                            title: t,
                            artist,
                            subtitle,
                            thumbnail_url: thumb,
                        });
                    }
                }
            }
        }
        if !songs.is_empty() || !playlists.is_empty() {
            out.push(HomeShelf {
                title: if title.is_empty() { "Rekomendasi".into() } else { title },
                songs,
                playlists,
            });
        }
    }
    out
}


/// Builds a localized YouTube Music Explore (`FEmusic_explore`) browse request.
pub fn build_explore_request(hl: &str, gl: &str) -> WebRequest {
    WebRequest {
        url: format!("{YTM_ORIGIN}/youtubei/v1/browse?prettyPrint=false"),
        headers: vec![
            ("Content-Type".into(), "application/json".into()),
            ("Origin".into(), YTM_ORIGIN.into()),
            ("Referer".into(), format!("{YTM_ORIGIN}/")),
            ("User-Agent".into(), WEB_REMIX_UA.into()),
        ],
        body: json!({
            "context": {
                "client": {
                    "clientName": "WEB_REMIX",
                    "clientVersion": WEB_REMIX_VERSION,
                    "hl": hl,
                    "gl": gl,
                }
            },
            "browseId": "FEmusic_explore",
        }),
    }
}


#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct SongsPage {
    pub songs: Vec<TrackItem>,
    pub continuation: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct HomePageResult {
    pub shelves: Vec<HomeShelf>,
    pub continuation: Option<String>,
}

fn next_continuation(node: &Value) -> Option<String> {
    node["continuations"][0]["nextContinuationData"]["continuation"]
        .as_str()
        .map(str::to_owned)
}

fn parse_track_item(item: &Value) -> Option<TrackItem> {
    let r = &item["musicResponsiveListItemRenderer"];
    let video_id = r["playlistItemData"]["videoId"].as_str()?;
    let cols = r["flexColumns"].as_array()?;
    let title = cols.first().map(runs_text).unwrap_or_default();
    if title.is_empty() {
        return None;
    }
    let subtitle = cols.get(1).map(runs_text).unwrap_or_default();
    let artist = cols.get(1).map(first_artist).unwrap_or_default();
    Some(TrackItem {
        video_id: video_id.to_owned(),
        title,
        artist,
        subtitle,
        thumbnail_url: best_thumb(r),
    })
}

fn parse_shelves_from_sections(secs: &[Value]) -> Vec<HomeShelf> {
    let mut out = Vec::new();
    for sec in secs {
        let cr = &sec["musicCarouselShelfRenderer"];
        if cr.is_null() {
            continue;
        }
        let title = plain_runs_text(&cr["header"]["musicCarouselShelfBasicHeaderRenderer"]["title"]);
        let mut songs = Vec::new();
        let mut playlists = Vec::new();
        if let Some(items) = cr["contents"].as_array() {
            for item in items {
                if let Some(song) = parse_track_item(item) {
                    songs.push(song);
                    continue;
                }
                let card = &item["musicTwoRowItemRenderer"];
                if !card.is_null() {
                    let t = plain_runs_text(&card["title"]);
                    if t.is_empty() {
                        continue;
                    }
                    let subtitle = plain_runs_text(&card["subtitle"]);
                    let thumb = two_row_thumb(card);
                    if let Some(bid) = card["navigationEndpoint"]["browseEndpoint"]["browseId"].as_str() {
                        playlists.push(PlaylistCard {
                            browse_id: bid.to_owned(),
                            title: t,
                            subtitle,
                            thumbnail_url: thumb,
                        });
                    } else if let Some(vid) = card["navigationEndpoint"]["watchEndpoint"]["videoId"].as_str() {
                        let artist = subtitle.split(" • ").next().unwrap_or(&subtitle).trim().to_owned();
                        songs.push(TrackItem {
                            video_id: vid.to_owned(),
                            title: t,
                            artist,
                            subtitle,
                            thumbnail_url: thumb,
                        });
                    }
                }
            }
        }
        if !songs.is_empty() || !playlists.is_empty() {
            out.push(HomeShelf {
                title: if title.is_empty() { "Rekomendasi".into() } else { title },
                songs,
                playlists,
            });
        }
    }
    out
}

pub fn build_home_more_request(continuation: &str, hl: &str, gl: &str) -> WebRequest {
    WebRequest {
        url: format!("{YTM_ORIGIN}/youtubei/v1/browse?prettyPrint=false"),
        headers: vec![
            ("Content-Type".into(), "application/json".into()),
            ("Origin".into(), YTM_ORIGIN.into()),
            ("Referer".into(), format!("{YTM_ORIGIN}/")),
            ("User-Agent".into(), WEB_REMIX_UA.into()),
        ],
        body: json!({
            "context": {
                "client": {
                    "clientName": "WEB_REMIX",
                    "clientVersion": WEB_REMIX_VERSION,
                    "hl": hl,
                    "gl": gl,
                }
            },
            "continuation": continuation,
        }),
    }
}

pub fn build_search_more_request(continuation: &str) -> WebRequest {
    web_request("search", json!({ "continuation": continuation }))
}

pub fn parse_home_page(resp: &Value) -> HomePageResult {
    let sec = &resp["contents"]["singleColumnBrowseResultsRenderer"]["tabs"][0]
        ["tabRenderer"]["content"]["sectionListRenderer"];
    let shelves = sec["contents"]
        .as_array()
        .map(|a| parse_shelves_from_sections(a))
        .unwrap_or_default();
    let continuation = next_continuation(sec);
    HomePageResult { shelves, continuation }
}

pub fn parse_home_more_page(resp: &Value) -> HomePageResult {
    let sec = &resp["continuationContents"]["sectionListContinuation"];
    let shelves = sec["contents"]
        .as_array()
        .map(|a| parse_shelves_from_sections(a))
        .unwrap_or_default();
    let continuation = next_continuation(sec);
    HomePageResult { shelves, continuation }
}

pub fn parse_search_songs_page(resp: &Value) -> SongsPage {
    let mut songs = Vec::new();
    let mut token = None;

    if let Some(secs) = resp["contents"]["tabbedSearchResultsRenderer"]["tabs"][0]["tabRenderer"]
        ["content"]["sectionListRenderer"]["contents"]
        .as_array()
    {
        for s in secs {
            let shelf = &s["musicShelfRenderer"];
            if let Some(items) = shelf["contents"].as_array() {
                songs.extend(items.iter().filter_map(parse_track_item));
                token = token.or_else(|| next_continuation(shelf));
            }
        }
        return SongsPage { songs, continuation: token };
    }

    let shelf = &resp["continuationContents"]["musicShelfContinuation"];
    if !shelf.is_null() {
        if let Some(items) = shelf["contents"].as_array() {
            songs.extend(items.iter().filter_map(parse_track_item));
        }
        token = next_continuation(shelf);
    }
    SongsPage { songs, continuation: token }
}


#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct SearchSuggestion {
    pub query: String,
    pub is_history: bool,
}

/// Builds a `music/get_search_suggestions` request (`WEB_REMIX`).
/// When signed in, an empty `input` returns recent searches.
pub fn build_search_suggestions_request(input: &str, hl: &str, gl: &str) -> WebRequest {
    WebRequest {
        url: format!("{YTM_ORIGIN}/youtubei/v1/music/get_search_suggestions?prettyPrint=false"),
        headers: vec![
            ("Content-Type".into(), "application/json".into()),
            ("Origin".into(), YTM_ORIGIN.into()),
            ("Referer".into(), format!("{YTM_ORIGIN}/")),
            ("User-Agent".into(), WEB_REMIX_UA.into()),
        ],
        body: json!({
            "context": {
                "client": {
                    "clientName": "WEB_REMIX",
                    "clientVersion": WEB_REMIX_VERSION,
                    "hl": hl,
                    "gl": gl,
                }
            },
            "input": input,
        }),
    }
}

/// Extracts up to 10 autocomplete queries (`historySuggestionRenderer` and `searchSuggestionRenderer`).
pub fn parse_search_suggestions(resp: &Value) -> Vec<SearchSuggestion> {
    let mut out = Vec::new();
    let Some(sections) = resp["contents"].as_array() else {
        return out;
    };
    for sec in sections {
        let Some(items) = sec["searchSuggestionsSectionRenderer"]["contents"].as_array() else {
            continue;
        };
        for item in items {
            let hist = &item["historySuggestionRenderer"];
            let sugg = &item["searchSuggestionRenderer"];
            let (node, is_history) = if !hist.is_null() {
                (hist, true)
            } else if !sugg.is_null() {
                (sugg, false)
            } else {
                continue;
            };
            let q = node["navigationEndpoint"]["searchEndpoint"]["query"]
                .as_str()
                .map(str::to_owned)
                .or_else(|| {
                    node["suggestion"]["runs"]
                        .as_array()
                        .map(|runs| runs.iter().filter_map(|r| r["text"].as_str()).collect())
                })
                .unwrap_or_default();
            if q.trim().is_empty() || out.iter().any(|x: &SearchSuggestion| x.query.eq_ignore_ascii_case(&q)) {
                continue;
            }
            out.push(SearchSuggestion { query: q, is_history });
            if out.len() >= 10 {
                return out;
            }
        }
    }
    out
}

pub const SAVED_PLAYLISTS_CONTINUATION: &str =
    "4qmFsgIrEhdGRW11c2ljX2xpa2VkX3BsYXlsaXN0cxoQZ2dNR0tnUUlBQkFCb0FZQg%3D%3D";

/// Builds a signed-in `browse` continuation request for Library › Playlists (`FEmusic_liked_playlists`).
pub fn build_saved_playlists_request(hl: &str, gl: &str) -> WebRequest {
    WebRequest {
        url: format!("{YTM_ORIGIN}/youtubei/v1/browse?prettyPrint=false"),
        headers: vec![
            ("Content-Type".into(), "application/json".into()),
            ("Origin".into(), YTM_ORIGIN.into()),
            ("Referer".into(), format!("{YTM_ORIGIN}/")),
            ("User-Agent".into(), WEB_REMIX_UA.into()),
        ],
        body: json!({
            "context": {
                "client": {
                    "clientName": "WEB_REMIX",
                    "clientVersion": WEB_REMIX_VERSION,
                    "hl": hl,
                    "gl": gl,
                }
            },
            "continuation": SAVED_PLAYLISTS_CONTINUATION,
        }),
    }
}

/// Parses Library › Playlists (`gridRenderer` / `musicShelfRenderer`) into `PlaylistCard` items.
pub fn parse_saved_playlists(resp: &Value) -> Vec<PlaylistCard> {
    let mut out = Vec::new();
    let mut sections: Vec<&Value> = Vec::new();

    if let Some(arr) = resp["continuationContents"]["sectionListContinuation"]["contents"].as_array() {
        sections.extend(arr.iter());
    }
    if sections.is_empty()
        && let Some(arr) = resp["contents"]["singleColumnBrowseResultsRenderer"]["tabs"][0]
            ["tabRenderer"]["content"]["sectionListRenderer"]["contents"]
            .as_array()
    {
        sections.extend(arr.iter());
    }

    for sec in sections {
        if let Some(items) = sec["gridRenderer"]["items"].as_array() {
            for item in items {
                let card = &item["musicTwoRowItemRenderer"];
                if card.is_null() {
                    continue;
                }
                let title = plain_runs_text(&card["title"]);
                let Some(bid) = card["navigationEndpoint"]["browseEndpoint"]["browseId"].as_str() else {
                    continue;
                };
                if title.is_empty() || out.iter().any(|p: &PlaylistCard| p.browse_id == bid) {
                    continue;
                }
                out.push(PlaylistCard {
                    browse_id: bid.to_owned(),
                    title,
                    subtitle: plain_runs_text(&card["subtitle"]),
                    thumbnail_url: two_row_thumb(card),
                });
            }
        }
        if let Some(items) = sec["musicShelfRenderer"]["contents"].as_array() {
            for item in items {
                let r = &item["musicResponsiveListItemRenderer"];
                if r.is_null() {
                    continue;
                }
                let Some(bid) = r["navigationEndpoint"]["browseEndpoint"]["browseId"].as_str() else {
                    continue;
                };
                let cols = r["flexColumns"].as_array();
                let title = cols.and_then(|c| c.first()).map(runs_text).unwrap_or_default();
                if title.is_empty() || out.iter().any(|p: &PlaylistCard| p.browse_id == bid) {
                    continue;
                }
                out.push(PlaylistCard {
                    browse_id: bid.to_owned(),
                    title,
                    subtitle: cols.and_then(|c| c.get(1)).map(runs_text).unwrap_or_default(),
                    thumbnail_url: best_thumb(r),
                });
            }
        }
    }
    out
}

fn web_request_loc(endpoint: &str, mut payload: Value, hl: &str, gl: &str) -> WebRequest {
    payload["context"] = json!({
        "client": {
            "clientName": "WEB_REMIX",
            "clientVersion": WEB_REMIX_VERSION,
            "hl": hl,
            "gl": gl,
        }
    });
    WebRequest {
        url: format!("{YTM_ORIGIN}/youtubei/v1/{endpoint}?prettyPrint=false"),
        headers: vec![
            ("Content-Type".into(), "application/json".into()),
            ("Origin".into(), YTM_ORIGIN.into()),
            ("Referer".into(), format!("{YTM_ORIGIN}/")),
            ("User-Agent".into(), WEB_REMIX_UA.into()),
        ],
        body: payload,
    }
}

/// Builds a YouTube Music `/next` radio request (`RDAMVM<video_id>`) for Up Next Radio.
pub fn build_radio_request(video_id: &str, hl: &str, gl: &str) -> WebRequest {
    web_request_loc(
        "next",
        json!({
            "playlistId": format!("RDAMVM{video_id}"),
            "params": "wAEB8gECeAE%3D",
            "enablePersistentPlaylistPanel": true,
            "isAudioOnly": true,
            "tunerSettingValue": "AUTOMIX_SETTING_NORMAL",
        }),
        hl,
        gl,
    )
}

/// Builds a `/next` request for a track to inspect its watch tabs (e.g. Lyrics `MPLY…`).
pub fn build_watch_next_tabs_request(video_id: &str, hl: &str, gl: &str) -> WebRequest {
    web_request_loc("next", json!({ "videoId": video_id }), hl, gl)
}

/// Extracts the `MPLY…` Lyrics tab `browseId` from a `/next` response.
pub fn parse_lyrics_browse_id(next_resp: &Value) -> Option<String> {
    let tabs = next_resp["contents"]["singleColumnMusicWatchNextResultsRenderer"]["tabbedRenderer"]
        ["watchNextTabbedResultsRenderer"]["tabs"]
        .as_array()?;
    tabs.iter()
        .filter_map(|t| t["tabRenderer"]["endpoint"]["browseEndpoint"]["browseId"].as_str())
        .find(|id| id.starts_with("MPLY"))
        .map(str::to_owned)
}

/// Builds a `/browse` request for a lyrics `browseId` (typically `MPLY…`).
pub fn build_lyrics_browse_request(browse_id: &str, hl: &str, gl: &str) -> WebRequest {
    web_request_loc("browse", json!({ "browseId": browse_id }), hl, gl)
}

/// Parses plain-text YTM lyrics (`musicDescriptionShelfRenderer`) into unsynced `ParsedLyrics`.
pub fn parse_ytm_lyrics(browse_resp: &Value) -> Option<crate::lyrics::ParsedLyrics> {
    let sections = browse_resp["contents"]["sectionListRenderer"]["contents"].as_array()?;
    let raw: String = sections
        .iter()
        .filter_map(|s| s["musicDescriptionShelfRenderer"]["description"]["runs"].as_array())
        .flatten()
        .filter_map(|r| r["text"].as_str())
        .collect();
    let lines: Vec<crate::lyrics::LyricLine> = raw
        .lines()
        .map(str::trim)
        .filter(|l| !l.is_empty())
        .map(|l| crate::lyrics::LyricLine {
            time_ms: None,
            text: l.to_owned(),
        })
        .collect();
    if lines.is_empty() {
        return None;
    }
    Some(crate::lyrics::ParsedLyrics {
        synced: false,
        lines,
    })
}

fn panel_thumb(r: &Value) -> Option<String> {
    r["thumbnail"]["thumbnails"]
        .as_array()
        .and_then(|arr| arr.last())
        .and_then(|t| t["url"].as_str())
        .map(str::to_owned)
}

fn is_panel_video(r: &Value) -> bool {
    let kind = r["navigationEndpoint"]["watchEndpoint"]["watchEndpointMusicSupportedConfigs"]
        ["watchEndpointMusicConfig"]["musicVideoType"]
        .as_str()
        .unwrap_or("");
    matches!(kind, "MUSIC_VIDEO_TYPE_OMV" | "MUSIC_VIDEO_TYPE_UGC")
}

/// Parses a `/next` radio panel into upcoming `TrackItem`s.
/// Prefers audio tracks (`!is_video`) when present, and skips `exclude_video_id`.
pub fn parse_radio_tracks(resp: &Value, exclude_video_id: &str) -> Vec<TrackItem> {
    let panel = &resp["contents"]["singleColumnMusicWatchNextResultsRenderer"]["tabbedRenderer"]
        ["watchNextTabbedResultsRenderer"]["tabs"][0]["tabRenderer"]["content"]
        ["musicQueueRenderer"]["content"]["playlistPanelRenderer"];
    let Some(contents) = panel["contents"].as_array() else {
        return Vec::new();
    };

    let mut raw: Vec<(TrackItem, bool)> = Vec::new();
    for item in contents {
        let wrapped = &item["playlistPanelVideoWrapperRenderer"]["primaryRenderer"]
            ["playlistPanelVideoRenderer"];
        let r = if wrapped.is_null() {
            &item["playlistPanelVideoRenderer"]
        } else {
            wrapped
        };
        if r.is_null() {
            continue;
        }
        let Some(video_id) = r["videoId"].as_str() else {
            continue;
        };
        if !exclude_video_id.is_empty() && video_id == exclude_video_id {
            continue;
        }
        let title = plain_runs_text(&r["title"]);
        if title.is_empty() {
            continue;
        }
        let subtitle = {
            let long = plain_runs_text(&r["longBylineText"]);
            if long.is_empty() {
                plain_runs_text(&r["shortBylineText"])
            } else {
                long
            }
        };
        let artist = subtitle.split(" • ").next().unwrap_or(&subtitle).trim().to_owned();
        raw.push((
            TrackItem {
                video_id: video_id.to_owned(),
                title,
                artist,
                subtitle,
                thumbnail_url: panel_thumb(r),
            },
            is_panel_video(r),
        ));
    }

    let has_audio = raw.iter().any(|(_, video)| !video);
    raw.into_iter()
        .filter(|(_, video)| !has_audio || !video)
        .map(|(t, _)| t)
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parse_songs_extracts_id_title_artist_and_thumb() {
        let sample = json!({
            "contents": {"tabbedSearchResultsRenderer": {"tabs": [{"tabRenderer": {"content": {"sectionListRenderer": {"contents": [
                {"musicShelfRenderer": {"contents": [
                    {"musicResponsiveListItemRenderer": {
                        "playlistItemData": {"videoId": "E7kHvjvU6JY"},
                        "thumbnail": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [
                            {"url": "https://img.example/small.jpg"},
                            {"url": "https://img.example/big.jpg"}
                        ]}}},
                        "flexColumns": [
                            {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Hati-Hati di Jalan"}]}}},
                            {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Tulus"}, {"text": " • "}, {"text": "Manusia"}, {"text": " • "}, {"text": "4:02"}]}}}
                        ]
                    }}
                ]}}
            ]}}}}]}}
        });
        let tracks = parse_search_songs(&sample);
        assert_eq!(tracks.len(), 1);
        assert_eq!(tracks[0].video_id, "E7kHvjvU6JY");
        assert_eq!(tracks[0].title, "Hati-Hati di Jalan");
        assert_eq!(tracks[0].artist, "Tulus");
        assert_eq!(tracks[0].thumbnail_url.as_deref(), Some("https://img.example/big.jpg"));
    }

    #[test]
    fn parse_playlist_tracks_reads_two_column_browse() {
        let sample = json!({
            "contents": {"twoColumnBrowseResultsRenderer": {"secondaryContents": {"sectionListRenderer": {"contents": [
                {"musicPlaylistShelfRenderer": {"contents": [
                    {"musicResponsiveListItemRenderer": {
                        "playlistItemData": {"videoId": "WZYUSaHlGlk"},
                        "flexColumns": [
                            {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Negoro Angin"}]}}},
                            {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Denny Caknan"}]}}}
                        ]
                    }}
                ]}}
            ]}}}}
        });
        let tracks = parse_playlist_tracks(&sample);
        assert_eq!(tracks.len(), 1);
        assert_eq!(tracks[0].video_id, "WZYUSaHlGlk");
        assert_eq!(tracks[0].artist, "Denny Caknan");
    }

    #[test]
    fn browse_request_prefixes_vl_only_once() {
        let r1 = build_browse_playlist_request("PL123");
        let r2 = build_browse_playlist_request("VLPL123");
        assert_eq!(r1.body["browseId"], "VLPL123");
        assert_eq!(r2.body["browseId"], "VLPL123");
    }

    #[test]
    fn parse_home_shelves_extracts_songs_and_cards() {
        let sample = json!({
            "contents": {"singleColumnBrowseResultsRenderer": {"tabs": [{"tabRenderer": {"content": {"sectionListRenderer": {"contents": [
                {"musicCarouselShelfRenderer": {
                    "header": {"musicCarouselShelfBasicHeaderRenderer": {"title": {"runs": [{"text": "Mix lagu"}]}}},
                    "contents": [
                        {"musicResponsiveListItemRenderer": {
                            "playlistItemData": {"videoId": "BLQPNaBklGA"},
                            "flexColumns": [
                                {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Negoro Angin"}]}}},
                                {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Denny Caknan"}]}}}
                            ]
                        }}
                    ]
                }},
                {"musicCarouselShelfRenderer": {
                    "header": {"musicCarouselShelfBasicHeaderRenderer": {"title": {"runs": [{"text": "Playlist pilihan"}]}}},
                    "contents": [
                        {"musicTwoRowItemRenderer": {
                            "title": {"runs": [{"text": "Jam Galau"}]},
                            "subtitle": {"runs": [{"text": "YouTube Music"}]},
                            "navigationEndpoint": {"browseEndpoint": {"browseId": "VLPL123"}},
                            "thumbnailRenderer": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://img/p.jpg"}]}}}
                        }}
                    ]
                }}
            ]}}}}]}}
        });
        let shelves = parse_home_shelves(&sample);
        assert_eq!(shelves.len(), 2);
        assert_eq!(shelves[0].title, "Mix lagu");
        assert_eq!(shelves[0].songs.len(), 1);
        assert_eq!(shelves[1].playlists[0].browse_id, "VLPL123");
    }

    #[test]
    fn parse_search_songs_page_and_continuation() {
        let sample = json!({
            "continuationContents": {"musicShelfContinuation": {
                "contents": [
                    {"musicResponsiveListItemRenderer": {
                        "playlistItemData": {"videoId": "abc123def45"},
                        "flexColumns": [
                            {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Lagu Lanjutan"}]}}},
                            {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Artis"}]}}}
                        ]
                    }}
                ],
                "continuations": [{"nextContinuationData": {"continuation": "TOK_NEXT_2"}}]
            }}
        });
        let page = parse_search_songs_page(&sample);
        assert_eq!(page.songs.len(), 1);
        assert_eq!(page.songs[0].title, "Lagu Lanjutan");
        assert_eq!(page.continuation.as_deref(), Some("TOK_NEXT_2"));
    }

    #[test]
    fn parse_home_page_returns_continuation_token() {
        let sample = json!({
            "contents": {"singleColumnBrowseResultsRenderer": {"tabs": [{"tabRenderer": {"content": {"sectionListRenderer": {
                "contents": [],
                "continuations": [{"nextContinuationData": {"continuation": "HOME_TOK_1"}}]
            }}}}]}}
        });
        let page = parse_home_page(&sample);
        assert_eq!(page.continuation.as_deref(), Some("HOME_TOK_1"));
    }

    #[test]
    fn parse_search_suggestions_keeps_history_and_predictions_capped_at_10() {
        let sample = json!({
            "contents": [{"searchSuggestionsSectionRenderer": {"contents": [
                {"historySuggestionRenderer": {"navigationEndpoint": {"searchEndpoint": {"query": "for revenge"}}}},
                {"searchSuggestionRenderer": {"navigationEndpoint": {"searchEndpoint": {"query": "for revenge"}}}},
                {"searchSuggestionRenderer": {"navigationEndpoint": {"searchEndpoint": {"query": "for revenge serana"}}}}
            ]}}]
        });
        let list = parse_search_suggestions(&sample);
        assert_eq!(list.len(), 2);
        assert!(list[0].is_history);
        assert_eq!(list[1].query, "for revenge serana");
        assert!(!list[1].is_history);
    }

    #[test]
    fn parse_saved_playlists_reads_grid_cards() {
        let sample = json!({
            "continuationContents": {"sectionListContinuation": {"contents": [
                {"gridRenderer": {"items": [
                    {"musicTwoRowItemRenderer": {
                        "title": {"runs": [{"text": "Lagu Kerja"}]},
                        "subtitle": {"runs": [{"text": "Playlist • 24 lagu"}]},
                        "navigationEndpoint": {"browseEndpoint": {"browseId": "VLPL_WORK"}},
                        "thumbnailRenderer": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://img/work.jpg"}]}}}
                    }},
                    {"musicTwoRowItemRenderer": {
                        "title": {"runs": [{"text": "Liked Music"}]},
                        "subtitle": {"runs": [{"text": "Auto playlist"}]},
                        "navigationEndpoint": {"browseEndpoint": {"browseId": "VLLM"}}
                    }}
                ]}}
            ]}}
        });
        let list = parse_saved_playlists(&sample);
        assert_eq!(list.len(), 2);
        assert_eq!(list[0].browse_id, "VLPL_WORK");
        assert_eq!(list[0].thumbnail_url.as_deref(), Some("https://img/work.jpg"));
        assert_eq!(list[1].browse_id, "VLLM");
    }

    #[test]
    fn parse_radio_tracks_skips_current_and_prefers_audio() {
        let req = build_radio_request("CUR_ID", "id", "ID");
        assert_eq!(req.body["playlistId"], "RDAMVMCUR_ID");

        let sample = json!({
            "contents": {"singleColumnMusicWatchNextResultsRenderer": {"tabbedRenderer": {"watchNextTabbedResultsRenderer": {"tabs": [{"tabRenderer": {"content": {"musicQueueRenderer": {"content": {"playlistPanelRenderer": {"contents": [
                {"playlistPanelVideoRenderer": {
                    "videoId": "CUR_ID",
                    "title": {"runs": [{"text": "Current"}]},
                    "longBylineText": {"runs": [{"text": "Artist A"}]}
                }},
                {"playlistPanelVideoWrapperRenderer": {"primaryRenderer": {"playlistPanelVideoRenderer": {
                    "videoId": "NEXT_AUDIO",
                    "title": {"runs": [{"text": "Serana"}]},
                    "longBylineText": {"runs": [{"text": "For Revenge"}, {"text": " • "}, {"text": "4:12"}]},
                    "thumbnail": {"thumbnails": [{"url": "https://img/small.jpg"}, {"url": "https://img/big.jpg"}]},
                    "navigationEndpoint": {"watchEndpoint": {"watchEndpointMusicSupportedConfigs": {"watchEndpointMusicConfig": {"musicVideoType": "MUSIC_VIDEO_TYPE_ATV"}}}}
                }}}},
                {"playlistPanelVideoRenderer": {
                    "videoId": "OMV_VIDEO",
                    "title": {"runs": [{"text": "Official MV"}]},
                    "longBylineText": {"runs": [{"text": "Artist B"}]},
                    "navigationEndpoint": {"watchEndpoint": {"watchEndpointMusicSupportedConfigs": {"watchEndpointMusicConfig": {"musicVideoType": "MUSIC_VIDEO_TYPE_OMV"}}}}
                }}
            ]}}}}}}]}}}}
        });
        let tracks = parse_radio_tracks(&sample, "CUR_ID");
        assert_eq!(tracks.len(), 1);
        assert_eq!(tracks[0].video_id, "NEXT_AUDIO");
        assert_eq!(tracks[0].artist, "For Revenge");
        assert_eq!(tracks[0].thumbnail_url.as_deref(), Some("https://img/big.jpg"));
    }

    #[test]
    fn ytm_lyrics_requests_and_parsers_work() {
        let next_req = build_watch_next_tabs_request("VID_LYR", "id", "ID");
        assert!(next_req.url.ends_with("/youtubei/v1/next?prettyPrint=false"));
        assert_eq!(next_req.body["videoId"], "VID_LYR");
        assert_eq!(next_req.body["context"]["client"]["hl"], "id");

        let next_resp = json!({
            "contents": {"singleColumnMusicWatchNextResultsRenderer": {"tabbedRenderer": {"watchNextTabbedResultsRenderer": {"tabs": [
                {"tabRenderer": {"title": "Up next"}},
                {"tabRenderer": {"title": "Lirik", "endpoint": {"browseEndpoint": {"browseId": "MPLYt_abc123"}}}},
                {"tabRenderer": {"title": "Related", "endpoint": {"browseEndpoint": {"browseId": "MPTR_xyz"}}}}
            ]}}}}
        });
        let browse_id = parse_lyrics_browse_id(&next_resp).expect("MPLY id");
        assert_eq!(browse_id, "MPLYt_abc123");

        let browse_req = build_lyrics_browse_request(&browse_id, "id", "ID");
        assert!(browse_req.url.ends_with("/youtubei/v1/browse?prettyPrint=false"));
        assert_eq!(browse_req.body["browseId"], "MPLYt_abc123");

        let browse_resp = json!({
            "contents": {"sectionListRenderer": {"contents": [
                {"musicDescriptionShelfRenderer": {
                    "description": {"runs": [
                        {"text": "  Baris pertama  \n\nBaris kedua\n"},
                        {"text": "   \nBaris ketiga  "}
                    ]}
                }}
            ]}}
        });
        let parsed = parse_ytm_lyrics(&browse_resp).expect("parsed lyrics");
        assert!(!parsed.synced);
        assert_eq!(parsed.lines.len(), 3);
        assert_eq!(parsed.lines[0].time_ms, None);
        assert_eq!(parsed.lines[0].text, "Baris pertama");
        assert_eq!(parsed.lines[2].text, "Baris ketiga");

        let empty_resp = json!({"contents": {"sectionListRenderer": {"contents": [
            {"musicDescriptionShelfRenderer": {"description": {"runs": [{"text": "   \n\n  "}]}}}
        ]}}});
        assert!(parse_ytm_lyrics(&empty_resp).is_none());
    }
}
