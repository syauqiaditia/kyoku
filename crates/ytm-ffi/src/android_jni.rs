//! Android JNI entrypoints for `id.uqi.kyoku.data.YtmCoreNative`.

use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jstring};

use ytm_core::innertube::{self, PlayerClient};
use ytm_core::{BluetoothDeviceRule, DataProfile, evaluate_bluetooth_event};

fn parse_profile(raw: &str) -> DataProfile {
    match raw {
        "saver" => DataProfile::Saver,
        "high" => DataProfile::High,
        _ => DataProfile::Balanced,
    }
}

fn read_jstring(env: &mut JNIEnv, value: JString) -> String {
    env.get_string(&value)
        .map(|s| s.into())
        .unwrap_or_default()
}

fn make_jstring(env: &mut JNIEnv, s: String) -> jstring {
    env.new_string(s)
        .map(|js| js.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_coreVersion(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    make_jstring(&mut env, env!("CARGO_PKG_VERSION").to_owned())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_extractVideoId(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    let raw = read_jstring(&mut env, input);
    let out = innertube::extract_video_id(&raw).unwrap_or_default();
    make_jstring(&mut env, out)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_budgetJson(
    mut env: JNIEnv,
    _class: JClass,
    profile: JString,
    on_wifi: jboolean,
) -> jstring {
    let prof = parse_profile(&read_jstring(&mut env, profile));
    let json = serde_json::to_string(&prof.effective_budget(on_wifi != 0))
        .unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_playerRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    video_id: JString,
    visitor_data: JString,
    use_ios_producer: jboolean,
) -> jstring {
    let vid = read_jstring(&mut env, video_id);
    let vis = read_jstring(&mut env, visitor_data);
    let client = if use_ios_producer != 0 {
        PlayerClient::IosProducer
    } else {
        PlayerClient::VisionOs
    };
    let req = innertube::build_player_request(&vid, &vis, client);
    let json = serde_json::to_string(&req).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_pickAudioJson(
    mut env: JNIEnv,
    _class: JClass,
    player_response_json: JString,
    profile: JString,
    on_wifi: jboolean,
) -> jstring {
    let resp_str = read_jstring(&mut env, player_response_json);
    let prof = parse_profile(&read_jstring(&mut env, profile));
    let out = serde_json::from_str::<serde_json::Value>(&resp_str)
        .ok()
        .and_then(|resp| {
            innertube::pick_audio_for_profile(&resp, prof, on_wifi != 0, PlayerClient::VisionOs)
        })
        .and_then(|s| serde_json::to_string(&s).ok())
        .unwrap_or_default();
    make_jstring(&mut env, out)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_evaluateBluetoothJson(
    mut env: JNIEnv,
    _class: JClass,
    rules_json: JString,
    connected: jboolean,
    address: JString,
    name: JString,
) -> jstring {
    let rules_str = read_jstring(&mut env, rules_json);
    let rules: Vec<BluetoothDeviceRule> = serde_json::from_str(&rules_str).unwrap_or_default();
    let addr = read_jstring(&mut env, address);
    let addr_opt = if addr.is_empty() { None } else { Some(addr.as_str()) };
    let dev_name = read_jstring(&mut env, name);
    let ev = evaluate_bluetooth_event(&rules, connected != 0, addr_opt, &dev_name);
    let json = serde_json::to_string(&ev).unwrap_or_else(|_| "\"Ignore\"".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_searchSongsRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    query: JString,
) -> jstring {
    let q = read_jstring(&mut env, query);
    let json = serde_json::to_string(&ytm_core::ytm::build_search_songs_request(&q))
        .unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_searchPlaylistsRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    query: JString,
) -> jstring {
    let q = read_jstring(&mut env, query);
    let json = serde_json::to_string(&ytm_core::ytm::build_search_playlists_request(&q))
        .unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_browsePlaylistRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    browse_id: JString,
) -> jstring {
    let id = read_jstring(&mut env, browse_id);
    let json = serde_json::to_string(&ytm_core::ytm::build_browse_playlist_request(&id))
        .unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parseSearchSongsJson(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .map(|v| ytm_core::ytm::parse_search_songs(&v))
        .unwrap_or_default();
    let json = serde_json::to_string(&out).unwrap_or_else(|_| "[]".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parseSearchPlaylistsJson(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .map(|v| ytm_core::ytm::parse_search_playlists(&v))
        .unwrap_or_default();
    let json = serde_json::to_string(&out).unwrap_or_else(|_| "[]".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parsePlaylistTracksJson(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .map(|v| ytm_core::ytm::parse_playlist_tracks(&v))
        .unwrap_or_default();
    let json = serde_json::to_string(&out).unwrap_or_else(|_| "[]".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_pickLyricsJson(
    mut env: JNIEnv,
    _class: JClass,
    lrclib_response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, lrclib_response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .ok()
        .and_then(|v| ytm_core::lyrics::pick_lrclib_lyrics(&v))
        .and_then(|l| serde_json::to_string(&l).ok())
        .unwrap_or_default();
    make_jstring(&mut env, out)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_homeRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    hl: JString,
    gl: JString,
) -> jstring {
    let h = read_jstring(&mut env, hl);
    let g = read_jstring(&mut env, gl);
    let req = ytm_core::ytm::build_home_request(
        if h.is_empty() { "id" } else { &h },
        if g.is_empty() { "ID" } else { &g },
    );
    let json = serde_json::to_string(&req).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parseHomeShelvesJson(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .map(|v| ytm_core::ytm::parse_home_shelves(&v))
        .unwrap_or_default();
    let json = serde_json::to_string(&out).unwrap_or_else(|_| "[]".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_exploreRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    hl: JString,
    gl: JString,
) -> jstring {
    let h = read_jstring(&mut env, hl);
    let g = read_jstring(&mut env, gl);
    let req = ytm_core::ytm::build_explore_request(
        if h.is_empty() { "id" } else { &h },
        if g.is_empty() { "ID" } else { &g },
    );
    let json = serde_json::to_string(&req).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_homeMoreRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    continuation: JString,
    hl: JString,
    gl: JString,
) -> jstring {
    let c = read_jstring(&mut env, continuation);
    let h = read_jstring(&mut env, hl);
    let g = read_jstring(&mut env, gl);
    let req = ytm_core::ytm::build_home_more_request(
        &c,
        if h.is_empty() { "id" } else { &h },
        if g.is_empty() { "ID" } else { &g },
    );
    let json = serde_json::to_string(&req).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parseHomePageJson(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .map(|v| ytm_core::ytm::parse_home_page(&v))
        .unwrap_or(ytm_core::ytm::HomePageResult { shelves: vec![], continuation: None });
    let json = serde_json::to_string(&out).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parseHomeMorePageJson(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .map(|v| ytm_core::ytm::parse_home_more_page(&v))
        .unwrap_or(ytm_core::ytm::HomePageResult { shelves: vec![], continuation: None });
    let json = serde_json::to_string(&out).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_searchMoreRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    continuation: JString,
) -> jstring {
    let c = read_jstring(&mut env, continuation);
    let req = ytm_core::ytm::build_search_more_request(&c);
    let json = serde_json::to_string(&req).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parseSearchSongsPageJson(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .map(|v| ytm_core::ytm::parse_search_songs_page(&v))
        .unwrap_or(ytm_core::ytm::SongsPage { songs: vec![], continuation: None });
    let json = serde_json::to_string(&out).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_suggestionsRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
    hl: JString,
    gl: JString,
) -> jstring {
    let q = read_jstring(&mut env, input);
    let h = read_jstring(&mut env, hl);
    let g = read_jstring(&mut env, gl);
    let req = ytm_core::ytm::build_search_suggestions_request(
        &q,
        if h.is_empty() { "id" } else { &h },
        if g.is_empty() { "ID" } else { &g },
    );
    let json = serde_json::to_string(&req).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parseSuggestionsJson(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .map(|v| ytm_core::ytm::parse_search_suggestions(&v))
        .unwrap_or_default();
    let json = serde_json::to_string(&out).unwrap_or_else(|_| "[]".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_savedPlaylistsRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    hl: JString,
    gl: JString,
) -> jstring {
    let h = read_jstring(&mut env, hl);
    let g = read_jstring(&mut env, gl);
    let req = ytm_core::ytm::build_saved_playlists_request(
        if h.is_empty() { "id" } else { &h },
        if g.is_empty() { "ID" } else { &g },
    );
    let json = serde_json::to_string(&req).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parseSavedPlaylistsJson(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .map(|v| ytm_core::ytm::parse_saved_playlists(&v))
        .unwrap_or_default();
    let json = serde_json::to_string(&out).unwrap_or_else(|_| "[]".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_radioRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    video_id: JString,
    hl: JString,
    gl: JString,
) -> jstring {
    let vid = read_jstring(&mut env, video_id);
    let h = read_jstring(&mut env, hl);
    let g = read_jstring(&mut env, gl);
    let req = ytm_core::ytm::build_radio_request(
        &vid,
        if h.is_empty() { "id" } else { &h },
        if g.is_empty() { "ID" } else { &g },
    );
    let json = serde_json::to_string(&req).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parseRadioTracksJson(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
    exclude_video_id: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let exclude = read_jstring(&mut env, exclude_video_id);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .map(|v| ytm_core::ytm::parse_radio_tracks(&v, &exclude))
        .unwrap_or_default();
    let json = serde_json::to_string(&out).unwrap_or_else(|_| "[]".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_watchNextTabsRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    video_id: JString,
    hl: JString,
    gl: JString,
) -> jstring {
    let vid = read_jstring(&mut env, video_id);
    let h = read_jstring(&mut env, hl);
    let g = read_jstring(&mut env, gl);
    let req = ytm_core::ytm::build_watch_next_tabs_request(
        &vid,
        if h.is_empty() { "id" } else { &h },
        if g.is_empty() { "ID" } else { &g },
    );
    let json = serde_json::to_string(&req).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parseLyricsBrowseId(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .ok()
        .and_then(|v| ytm_core::ytm::parse_lyrics_browse_id(&v))
        .unwrap_or_default();
    make_jstring(&mut env, out)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_lyricsBrowseRequestJson(
    mut env: JNIEnv,
    _class: JClass,
    browse_id: JString,
    hl: JString,
    gl: JString,
) -> jstring {
    let bid = read_jstring(&mut env, browse_id);
    let h = read_jstring(&mut env, hl);
    let g = read_jstring(&mut env, gl);
    let req = ytm_core::ytm::build_lyrics_browse_request(
        &bid,
        if h.is_empty() { "id" } else { &h },
        if g.is_empty() { "ID" } else { &g },
    );
    let json = serde_json::to_string(&req).unwrap_or_else(|_| "{}".into());
    make_jstring(&mut env, json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_parseYtmLyricsJson(
    mut env: JNIEnv,
    _class: JClass,
    response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .ok()
        .and_then(|v| ytm_core::ytm::parse_ytm_lyrics(&v))
        .and_then(|l| serde_json::to_string(&l).ok())
        .unwrap_or_default();
    make_jstring(&mut env, out)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_id_uqi_kyoku_data_YtmCoreNative_extractHlsManifestUrl(
    mut env: JNIEnv,
    _class: JClass,
    player_response_json: JString,
) -> jstring {
    let raw = read_jstring(&mut env, player_response_json);
    let out = serde_json::from_str::<serde_json::Value>(&raw)
        .ok()
        .and_then(|v| innertube::extract_hls_manifest_url(&v))
        .unwrap_or_default();
    make_jstring(&mut env, out)
}
