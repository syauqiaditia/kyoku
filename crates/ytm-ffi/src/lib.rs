//! Mobile C-ABI bridge over `ytm-core`.
//!
//! Exposes JSON-encoded entrypoints so Android (Kotlin/JNI) and iOS (Swift)
//! can call shared Rust logic without desktop dependencies or `yt-dlp`.

use std::ffi::{CStr, CString, c_char};
use std::ptr;

#[cfg(target_os = "android")]
mod android_jni;

pub use ytm_core::{
    BluetoothDeviceRule, CachePolicy, DataProfile, DriveModeEvent, NowPlayingMeta,
    PlaybackCommand, StreamBudget, TrimReport, enforce_lru_limit, evaluate_bluetooth_event,
    innertube,
};

fn to_c_string(s: String) -> *mut c_char {
    CString::new(s).map(CString::into_raw).unwrap_or(ptr::null_mut())
}

/// # Safety
/// `ptr` must be null or a pointer previously returned by this crate.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn ytm_core_free_string(ptr: *mut c_char) {
    if !ptr.is_null() {
        unsafe { drop(CString::from_raw(ptr)) };
    }
}

/// Returns the core crate version as a heap-allocated C string.
#[unsafe(no_mangle)]
pub extern "C" fn ytm_core_version() -> *mut c_char {
    to_c_string(env!("CARGO_PKG_VERSION").to_owned())
}

/// Returns effective `StreamBudget` JSON for `profile` (`saver`, `balanced`, `high`) and `on_wifi`.
///
/// # Safety
/// `profile` must be a valid null-terminated UTF-8 C string.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn ytm_core_budget_json(profile: *const c_char, on_wifi: bool) -> *mut c_char {
    let raw = if profile.is_null() {
        "balanced"
    } else {
        unsafe { CStr::from_ptr(profile) }.to_str().unwrap_or("balanced")
    };
    let p = match raw {
        "saver" => DataProfile::Saver,
        "high" => DataProfile::High,
        _ => DataProfile::Balanced,
    };
    let json = serde_json::to_string(&p.effective_budget(on_wifi)).unwrap_or_else(|_| "{}".into());
    to_c_string(json)
}

/// Picks the best audio-only stream JSON from an InnerTube `/player` response JSON.
///
/// # Safety
/// Both pointers must be valid null-terminated UTF-8 C strings.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn ytm_core_pick_audio_json(
    player_response_json: *const c_char,
    profile: *const c_char,
    on_wifi: bool,
) -> *mut c_char {
    if player_response_json.is_null() {
        return ptr::null_mut();
    }
    let Ok(resp_str) = unsafe { CStr::from_ptr(player_response_json) }.to_str() else {
        return ptr::null_mut();
    };
    let Ok(resp) = serde_json::from_str::<serde_json::Value>(resp_str) else {
        return ptr::null_mut();
    };
    let prof_str = if profile.is_null() {
        "balanced"
    } else {
        unsafe { CStr::from_ptr(profile) }.to_str().unwrap_or("balanced")
    };
    let prof = match prof_str {
        "saver" => DataProfile::Saver,
        "high" => DataProfile::High,
        _ => DataProfile::Balanced,
    };
    let Some(stream) =
        innertube::pick_audio_for_profile(&resp, prof, on_wifi, innertube::PlayerClient::VisionOs)
    else {
        return ptr::null_mut();
    };
    serde_json::to_string(&stream)
        .map(to_c_string)
        .unwrap_or(ptr::null_mut())
}

/// Evaluates a Bluetooth connect/disconnect event against a JSON array of `BluetoothDeviceRule`.
///
/// # Safety
/// Non-null pointers must be valid null-terminated UTF-8 C strings.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn ytm_core_bluetooth_event_json(
    rules_json: *const c_char,
    connected: bool,
    address: *const c_char,
    name: *const c_char,
) -> *mut c_char {
    let rules_str = if rules_json.is_null() {
        "[]"
    } else {
        unsafe { CStr::from_ptr(rules_json) }.to_str().unwrap_or("[]")
    };
    let rules: Vec<BluetoothDeviceRule> = serde_json::from_str(rules_str).unwrap_or_default();
    let addr = if address.is_null() {
        None
    } else {
        unsafe { CStr::from_ptr(address) }.to_str().ok().filter(|s| !s.is_empty())
    };
    let dev_name = if name.is_null() {
        ""
    } else {
        unsafe { CStr::from_ptr(name) }.to_str().unwrap_or("")
    };
    let ev = evaluate_bluetooth_event(&rules, connected, addr, dev_name);
    let json = serde_json::to_string(&ev).unwrap_or_else(|_| "\"Ignore\"".into());
    to_c_string(json)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::ffi::CString;

    #[test]
    fn ffi_budget_and_bluetooth_roundtrip() {
        let p = CString::new("saver").unwrap();
        let ptr = unsafe { ytm_core_budget_json(p.as_ptr(), false) };
        let s = unsafe { CStr::from_ptr(ptr) }.to_str().unwrap().to_owned();
        unsafe { ytm_core_free_string(ptr) };
        assert!(s.contains("\"max_audio_kbps\":96"));
        assert!(s.contains("\"allow_video\":false"));

        let rules = CString::new(
            r#"[{"address":null,"name_contains":"Honda","auto_play_on_connect":true,"auto_pause_on_disconnect":true}]"#,
        )
        .unwrap();
        let name = CString::new("Honda Civic BT").unwrap();
        let ev_ptr = unsafe { ytm_core_bluetooth_event_json(rules.as_ptr(), true, ptr::null(), name.as_ptr()) };
        let ev = unsafe { CStr::from_ptr(ev_ptr) }.to_str().unwrap().to_owned();
        unsafe { ytm_core_free_string(ev_ptr) };
        assert!(ev.contains("Enter"));
    }
}
