package id.uqi.kyoku.data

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

data class EqBandInfo(
    val index: Int,
    val centerFreqHz: Int,
    val minMb: Int,
    val maxMb: Int,
)

data class EqProfile(
    val name: String,
    val bandsMb: List<Int>,
    val builtIn: Boolean = false,
)

data class EqCapabilities(
    val supported: Boolean = false,
    val checked: Boolean = false,
    val bands: List<EqBandInfo> = defaultEqBands,
)

val defaultEqBands: List<EqBandInfo> = listOf(
    EqBandInfo(index = 0, centerFreqHz = 60, minMb = -1500, maxMb = 1500),
    EqBandInfo(index = 1, centerFreqHz = 230, minMb = -1500, maxMb = 1500),
    EqBandInfo(index = 2, centerFreqHz = 910, minMb = -1500, maxMb = 1500),
    EqBandInfo(index = 3, centerFreqHz = 3600, minMb = -1500, maxMb = 1500),
    EqBandInfo(index = 4, centerFreqHz = 14000, minMb = -1500, maxMb = 1500),
)

val builtInEqProfiles: List<EqProfile> = listOf(
    EqProfile("Flat", listOf(0, 0, 0, 0, 0), builtIn = true),
    EqProfile("Bass Boost", listOf(600, 400, 0, 100, 200), builtIn = true),
    EqProfile("Vocal", listOf(-200, 100, 400, 400, 100), builtIn = true),
    EqProfile("Rock", listOf(500, 300, -100, 300, 500), builtIn = true),
    EqProfile("Pop", listOf(-100, 200, 400, 200, -100), builtIn = true),
    EqProfile("Acoustic", listOf(300, 200, 100, 300, 400), builtIn = true),
    EqProfile("Electronic", listOf(500, 300, 0, 200, 500), builtIn = true),
)

/** Maps a profile's band values onto the device's band count, clamped to hardware range. */
fun scaleEqBands(source: List<Int>, targetBands: List<EqBandInfo>): List<Int> {
    if (targetBands.isEmpty()) return emptyList()
    if (source.isEmpty()) return targetBands.map { 0 }
    return targetBands.mapIndexed { i, band ->
        val pos = if (targetBands.size == 1) 0.0 else i.toDouble() * (source.size - 1) / (targetBands.size - 1)
        val lo = pos.toInt().coerceIn(0, source.lastIndex)
        val hi = (lo + 1).coerceIn(0, source.lastIndex)
        val frac = pos - lo
        val value = (source[lo] + (source[hi] - source[lo]) * frac).toInt()
        value.coerceIn(band.minMb, band.maxMb)
    }
}
