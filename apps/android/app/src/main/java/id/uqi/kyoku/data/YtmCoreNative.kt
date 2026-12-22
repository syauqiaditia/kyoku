package id.uqi.kyoku.data

object YtmCoreNative {
    init {
        System.loadLibrary("ytm_ffi")
    }

    external fun coreVersion(): String
    external fun extractVideoId(input: String): String
    external fun budgetJson(profile: String, onWifi: Boolean): String
    external fun playerRequestJson(videoId: String, visitorData: String, useIosProducer: Boolean): String
    external fun pickAudioJson(playerResponseJson: String, profile: String, onWifi: Boolean): String
    external fun evaluateBluetoothJson(rulesJson: String, connected: Boolean, address: String, name: String): String
    external fun homeRequestJson(hl: String, gl: String): String
    external fun homeMoreRequestJson(continuation: String, hl: String, gl: String): String
    external fun exploreRequestJson(hl: String, gl: String): String
    external fun parseHomeShelvesJson(responseJson: String): String
    external fun parseHomePageJson(responseJson: String): String
    external fun parseHomeMorePageJson(responseJson: String): String
    external fun suggestionsRequestJson(input: String, hl: String, gl: String): String
    external fun parseSuggestionsJson(responseJson: String): String
    external fun searchSongsRequestJson(query: String): String
    external fun searchMoreRequestJson(continuation: String): String
    external fun searchPlaylistsRequestJson(query: String): String
    external fun browsePlaylistRequestJson(browseId: String): String
    external fun parseSearchSongsJson(responseJson: String): String
    external fun parseSearchSongsPageJson(responseJson: String): String
    external fun parseSearchPlaylistsJson(responseJson: String): String
    external fun parsePlaylistTracksJson(responseJson: String): String
    external fun pickLyricsJson(lrclibResponseJson: String): String
    external fun savedPlaylistsRequestJson(hl: String, gl: String): String
    external fun parseSavedPlaylistsJson(responseJson: String): String
    external fun radioRequestJson(videoId: String, hl: String, gl: String): String
    external fun parseRadioTracksJson(responseJson: String, excludeVideoId: String): String
    external fun watchNextTabsRequestJson(videoId: String, hl: String, gl: String): String
    external fun parseLyricsBrowseId(responseJson: String): String
    external fun lyricsBrowseRequestJson(browseId: String, hl: String, gl: String): String
    external fun parseYtmLyricsJson(responseJson: String): String
    external fun extractHlsManifestUrl(playerResponseJson: String): String
}
