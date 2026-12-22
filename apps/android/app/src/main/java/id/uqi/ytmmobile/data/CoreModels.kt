package id.uqi.ytmmobile.data

import org.json.JSONArray
import org.json.JSONObject

enum class DataProfile(val id: String, val label: String, val maxKbps: Int) {
    SAVER("saver", "Hemat", 96),
    BALANCED("balanced", "Seimbang", 128),
    HIGH("high", "Tinggi", 160),
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

data class TrackItem(
    val videoId: String,
    val title: String,
    val artist: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null,
)

data class PlaylistCard(
    val browseId: String,
    val title: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null,
)

data class LocalPlaylist(
    val id: String,
    val name: String,
    val tracks: List<TrackItem>,
)

data class HomeShelf(
    val title: String,
    val songs: List<TrackItem>,
    val playlists: List<PlaylistCard>,
)

data class LyricLine(
    val timeMs: Long?,
    val text: String,
)

data class LyricsData(
    val synced: Boolean,
    val lines: List<LyricLine>,
)

data class BluetoothDeviceRule(
    val address: String? = null,
    val nameContains: String? = null,
    val autoPlayOnConnect: Boolean = true,
    val autoPauseOnDisconnect: Boolean = true,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("address", address ?: JSONObject.NULL)
        put("name_contains", nameContains ?: JSONObject.NULL)
        put("auto_play_on_connect", autoPlayOnConnect)
        put("auto_pause_on_disconnect", autoPauseOnDisconnect)
    }

    companion object {
        fun listToJson(rules: List<BluetoothDeviceRule>): String {
            val arr = JSONArray()
            rules.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }
    }
}

data class NowPlayingState(
    val trackId: String = "",
    val title: String = "Belum ada lagu",
    val artist: String = "Pilih dari Beranda atau Cari",
    val streamInfo: String = "",
    val artworkUrl: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isFromCache: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val loudnessDb: Double? = null,
    val hlsUrl: String? = null,
)

data class HomePage(
    val shelves: List<HomeShelf>,
    val continuation: String? = null,
)

data class SongsPage(
    val songs: List<TrackItem>,
    val continuation: String? = null,
)

data class SearchSuggestion(
    val query: String,
    val isHistory: Boolean,
)
