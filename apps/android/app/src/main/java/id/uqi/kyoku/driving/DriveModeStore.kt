package id.uqi.kyoku.driving

import android.content.Context
import id.uqi.kyoku.data.BluetoothDeviceRule
import id.uqi.kyoku.data.DataProfile
import id.uqi.kyoku.data.EqCapabilities
import id.uqi.kyoku.data.EqProfile
import id.uqi.kyoku.data.builtInEqProfiles
import id.uqi.kyoku.data.scaleEqBands
import id.uqi.kyoku.data.LocalPlaylist
import id.uqi.kyoku.data.LyricsData
import id.uqi.kyoku.data.NowPlayingState
import id.uqi.kyoku.data.RepeatMode
import id.uqi.kyoku.data.TrackItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object DriveModeStore {
    private const val PREFS = "ytm_mobile"
    private val _isDriving = MutableStateFlow(false)
    val isDriving: StateFlow<Boolean> = _isDriving.asStateFlow()

    private val _connectedDevice = MutableStateFlow<String?>(null)
    val connectedDevice: StateFlow<String?> = _connectedDevice.asStateFlow()

    private val _dataProfile = MutableStateFlow(DataProfile.BALANCED)
    val dataProfile: StateFlow<DataProfile> = _dataProfile.asStateFlow()

    private val _queue = MutableStateFlow<List<TrackItem>>(emptyList())
    val queue: StateFlow<List<TrackItem>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _nowPlaying = MutableStateFlow(NowPlayingState())
    val nowPlaying: StateFlow<NowPlayingState> = _nowPlaying.asStateFlow()

    private val _lyrics = MutableStateFlow<LyricsData?>(null)
    val lyrics: StateFlow<LyricsData?> = _lyrics.asStateFlow()

    private val _lyricOffsetMs = MutableStateFlow(0L)
    val lyricOffsetMs: StateFlow<Long> = _lyricOffsetMs.asStateFlow()

    private val _favorites = MutableStateFlow<List<TrackItem>>(emptyList())
    val favorites: StateFlow<List<TrackItem>> = _favorites.asStateFlow()

    private val _localPlaylists = MutableStateFlow<List<LocalPlaylist>>(emptyList())
    val localPlaylists: StateFlow<List<LocalPlaylist>> = _localPlaylists.asStateFlow()

    private val _autoDriveEnabled = MutableStateFlow(true)
    val autoDriveEnabled: StateFlow<Boolean> = _autoDriveEnabled.asStateFlow()

    private val _autoRadioEnabled = MutableStateFlow(true)
    val autoRadioEnabled: StateFlow<Boolean> = _autoRadioEnabled.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _loudnessNormEnabled = MutableStateFlow(true)
    val loudnessNormEnabled: StateFlow<Boolean> = _loudnessNormEnabled.asStateFlow()

    private val _eqEnabled = MutableStateFlow(false)
    val eqEnabled: StateFlow<Boolean> = _eqEnabled.asStateFlow()

    private val _eqPresetName = MutableStateFlow("Flat")
    val eqPresetName: StateFlow<String> = _eqPresetName.asStateFlow()

    private val _eqBandsMb = MutableStateFlow(listOf(0, 0, 0, 0, 0))
    val eqBandsMb: StateFlow<List<Int>> = _eqBandsMb.asStateFlow()

    private val _eqCustomProfiles = MutableStateFlow<List<EqProfile>>(emptyList())
    val eqCustomProfiles: StateFlow<List<EqProfile>> = _eqCustomProfiles.asStateFlow()

    private val _eqCapabilities = MutableStateFlow(EqCapabilities())
    val eqCapabilities: StateFlow<EqCapabilities> = _eqCapabilities.asStateFlow()

    private val _sleepTimerEndMs = MutableStateFlow(0L)
    val sleepTimerEndMs: StateFlow<Long> = _sleepTimerEndMs.asStateFlow()

    private val _sleepAfterCurrentTrack = MutableStateFlow(false)
    val sleepAfterCurrentTrack: StateFlow<Boolean> = _sleepAfterCurrentTrack.asStateFlow()

    private val defaultRules: List<BluetoothDeviceRule> = listOf(
        BluetoothDeviceRule(nameContains = "Car"),
        BluetoothDeviceRule(nameContains = "Honda"),
        BluetoothDeviceRule(nameContains = "Toyota"),
        BluetoothDeviceRule(nameContains = "Head Unit"),
    )

    private val _btRules = MutableStateFlow(defaultRules)
    val btRules: StateFlow<List<BluetoothDeviceRule>> = _btRules.asStateFlow()

    @Volatile
    private var loaded = false

    val rules: List<BluetoothDeviceRule>
        get() = _btRules.value

    fun ensureLoaded(context: Context) {
        if (!loaded) loadSavedData(context)
    }

    fun setDriving(enabled: Boolean, deviceName: String? = null) {
        _isDriving.value = enabled
        _connectedDevice.value = if (enabled) deviceName else null
    }

    fun setDataProfile(profile: DataProfile) {
        _dataProfile.value = profile
    }

    fun setDataProfile(context: Context, profile: DataProfile) {
        _dataProfile.value = profile
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("data_profile", profile.id)
            .apply()
    }

    fun setQueue(tracks: List<TrackItem>, startIndex: Int) {
        _queue.value = tracks
        _currentIndex.value = if (tracks.isEmpty()) -1 else startIndex.coerceIn(0, tracks.lastIndex)
    }

    fun setCurrentIndex(index: Int) {
        if (index in _queue.value.indices) {
            _currentIndex.value = index
        }
    }

    /** Appends unique radio/up-next tracks to the end of the queue. Returns number added. */
    fun appendTracks(tracks: List<TrackItem>): Int {
        if (tracks.isEmpty()) return 0
        val cur = _queue.value
        val seen = cur.map { it.videoId }.toHashSet()
        val fresh = tracks.filter { seen.add(it.videoId) }
        if (fresh.isEmpty()) return 0
        _queue.value = cur + fresh
        if (_currentIndex.value < 0) _currentIndex.value = 0
        return fresh.size
    }

    /** Inserts `track` right after the currently playing song. Returns true if queue was empty (caller should start). */
    fun insertPlayNext(track: TrackItem): Boolean {
        val cur = _queue.value.toMutableList()
        if (cur.isEmpty()) {
            _queue.value = listOf(track)
            _currentIndex.value = 0
            return true
        }
        val insertAt = (_currentIndex.value + 1).coerceIn(0, cur.size)
        cur.add(insertAt, track)
        _queue.value = cur
        return false
    }

    /** Appends `track` to the end of the queue. Returns true if queue was empty (caller should start). */
    fun appendToQueue(track: TrackItem): Boolean {
        val cur = _queue.value.toMutableList()
        if (cur.isEmpty()) {
            _queue.value = listOf(track)
            _currentIndex.value = 0
            return true
        }
        cur.add(track)
        _queue.value = cur
        return false
    }

    fun removeFromQueue(index: Int) {
        val cur = _queue.value.toMutableList()
        if (index !in cur.indices || index == _currentIndex.value) return
        cur.removeAt(index)
        _queue.value = cur
        if (index < _currentIndex.value) {
            _currentIndex.value = (_currentIndex.value - 1).coerceAtLeast(0)
        }
    }

    fun updateNowPlaying(transform: (NowPlayingState) -> NowPlayingState) {
        _nowPlaying.value = transform(_nowPlaying.value)
    }

    fun setLyrics(data: LyricsData?) {
        _lyrics.value = data
    }

    fun shiftLyricOffset(deltaMs: Long) {
        _lyricOffsetMs.value = (_lyricOffsetMs.value + deltaMs).coerceIn(-10_000L, 10_000L)
    }

    fun resetLyricOffset() {
        _lyricOffsetMs.value = 0L
    }

    fun loadSavedData(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _favorites.value = decodeTracks(prefs.getString("favorites", "[]") ?: "[]")

        val plRaw = prefs.getString("local_playlists", "[]") ?: "[]"
        val arr = runCatching { JSONArray(plRaw) }.getOrDefault(JSONArray())
        _localPlaylists.value = buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    LocalPlaylist(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        tracks = decodeTracks(o.optJSONArray("tracks")?.toString() ?: "[]"),
                    ),
                )
            }
        }

        _autoDriveEnabled.value = prefs.getBoolean("auto_drive_enabled", true)
        _autoRadioEnabled.value = prefs.getBoolean("auto_radio_enabled", true)
        _shuffleEnabled.value = prefs.getBoolean("shuffle_enabled", false)
        _repeatMode.value = runCatching {
            RepeatMode.valueOf(prefs.getString("repeat_mode", RepeatMode.OFF.name) ?: RepeatMode.OFF.name)
        }.getOrDefault(RepeatMode.OFF)
        val savedProfileId = prefs.getString("data_profile", DataProfile.BALANCED.id)
        _dataProfile.value = DataProfile.entries.firstOrNull { it.id == savedProfileId } ?: DataProfile.BALANCED
        _loudnessNormEnabled.value = prefs.getBoolean("loudness_norm_enabled", true)
        _eqEnabled.value = prefs.getBoolean("eq_enabled", false)
        _eqPresetName.value = prefs.getString("eq_preset", "Flat") ?: "Flat"
        _eqBandsMb.value = decodeIntList(prefs.getString("eq_bands_mb", "[0,0,0,0,0]") ?: "[0,0,0,0,0]")
            .ifEmpty { listOf(0, 0, 0, 0, 0) }
        _eqCustomProfiles.value = decodeEqProfiles(prefs.getString("eq_custom_profiles", "[]") ?: "[]")
        val savedSleepEnd = prefs.getLong("sleep_timer_end_ms", 0L)
        if (savedSleepEnd > System.currentTimeMillis()) {
            _sleepTimerEndMs.value = savedSleepEnd
            _sleepAfterCurrentTrack.value = false
        } else {
            _sleepTimerEndMs.value = 0L
            _sleepAfterCurrentTrack.value = prefs.getBoolean("sleep_after_track", false)
            if (savedSleepEnd != 0L) {
                prefs.edit().putLong("sleep_timer_end_ms", 0L).apply()
            }
        }
        if (prefs.contains("bt_rules")) {
            _btRules.value = decodeRules(prefs.getString("bt_rules", "[]") ?: "[]")
        } else {
            _btRules.value = defaultRules
        }
        loaded = true
    }

    fun setAutoDriveEnabled(context: Context, enabled: Boolean) {
        _autoDriveEnabled.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("auto_drive_enabled", enabled)
            .apply()
    }

    fun setAutoRadioEnabled(context: Context, enabled: Boolean) {
        _autoRadioEnabled.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("auto_radio_enabled", enabled)
            .apply()
    }

    fun toggleShuffle(context: Context) {
        val next = !_shuffleEnabled.value
        _shuffleEnabled.value = next
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("shuffle_enabled", next)
            .apply()
    }

    fun cycleRepeatMode(context: Context) {
        val next = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _repeatMode.value = next
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("repeat_mode", next.name)
            .apply()
    }

    fun setLoudnessNormEnabled(context: Context, enabled: Boolean) {
        _loudnessNormEnabled.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("loudness_norm_enabled", enabled)
            .apply()
    }

    fun setEqCapabilities(caps: EqCapabilities) {
        _eqCapabilities.value = caps
        if (caps.bands.isNotEmpty() && _eqBandsMb.value.size != caps.bands.size) {
            _eqBandsMb.value = scaleEqBands(_eqBandsMb.value, caps.bands)
        }
    }

    fun setEqEnabled(context: Context, enabled: Boolean) {
        _eqEnabled.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("eq_enabled", enabled)
            .apply()
    }

    fun applyEqProfile(context: Context, profile: EqProfile) {
        val bands = scaleEqBands(profile.bandsMb, _eqCapabilities.value.bands)
        _eqPresetName.value = profile.name
        _eqBandsMb.value = bands
        _eqEnabled.value = true
        persistEq(context)
    }

    fun setEqBandLevel(context: Context, bandIndex: Int, levelMb: Int) {
        val caps = _eqCapabilities.value.bands
        if (bandIndex !in caps.indices) return
        val cur = scaleEqBands(_eqBandsMb.value, caps).toMutableList()
        cur[bandIndex] = levelMb.coerceIn(caps[bandIndex].minMb, caps[bandIndex].maxMb)
        _eqBandsMb.value = cur
        _eqPresetName.value = "Custom"
        _eqEnabled.value = true
        persistEq(context)
    }

    fun saveCustomEqProfile(context: Context, rawName: String): Boolean {
        val name = rawName.trim()
        if (name.isBlank()) return false
        if (builtInEqProfiles.any { it.name.equals(name, ignoreCase = true) } || name.equals("Custom", ignoreCase = true)) {
            return false
        }
        val bands = scaleEqBands(_eqBandsMb.value, _eqCapabilities.value.bands)
        val profile = EqProfile(name = name, bandsMb = bands, builtIn = false)
        val updated = listOf(profile) + _eqCustomProfiles.value.filterNot { it.name.equals(name, ignoreCase = true) }
        _eqCustomProfiles.value = updated
        _eqPresetName.value = name
        persistEq(context)
        return true
    }

    fun deleteCustomEqProfile(context: Context, name: String) {
        val updated = _eqCustomProfiles.value.filterNot { it.name.equals(name, ignoreCase = true) }
        _eqCustomProfiles.value = updated
        if (_eqPresetName.value.equals(name, ignoreCase = true)) {
            _eqPresetName.value = "Custom"
        }
        persistEq(context)
    }

    private fun persistEq(context: Context) {
        val profilesArr = JSONArray()
        _eqCustomProfiles.value.forEach { p ->
            profilesArr.put(
                JSONObject().apply {
                    put("name", p.name)
                    put("bands_mb", JSONArray(p.bandsMb))
                },
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("eq_enabled", _eqEnabled.value)
            .putString("eq_preset", _eqPresetName.value)
            .putString("eq_bands_mb", JSONArray(_eqBandsMb.value).toString())
            .putString("eq_custom_profiles", profilesArr.toString())
            .apply()
    }

    private fun decodeIntList(raw: String): List<Int> {
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) add(arr.optInt(i, 0))
        }
    }

    private fun decodeEqProfiles(raw: String): List<EqProfile> {
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                if (name.isBlank()) continue
                val bandsArr = o.optJSONArray("bands_mb") ?: continue
                val bands = buildList(bandsArr.length()) {
                    for (j in 0 until bandsArr.length()) add(bandsArr.optInt(j, 0))
                }
                if (bands.isNotEmpty()) add(EqProfile(name = name, bandsMb = bands, builtIn = false))
            }
        }
    }

    fun setSleepTimerMinutes(context: Context, mins: Int) {
        val endMs = if (mins <= 0) 0L else System.currentTimeMillis() + mins * 60_000L
        _sleepAfterCurrentTrack.value = false
        _sleepTimerEndMs.value = endMs
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong("sleep_timer_end_ms", endMs)
            .putBoolean("sleep_after_track", false)
            .apply()
    }

    fun setSleepAfterTrack(context: Context, enabled: Boolean) {
        _sleepTimerEndMs.value = 0L
        _sleepAfterCurrentTrack.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong("sleep_timer_end_ms", 0L)
            .putBoolean("sleep_after_track", enabled)
            .apply()
    }

    fun clearSleepTimer() {
        _sleepTimerEndMs.value = 0L
        _sleepAfterCurrentTrack.value = false
    }

    fun clearSleepTimer(context: Context) {
        clearSleepTimer()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong("sleep_timer_end_ms", 0L)
            .putBoolean("sleep_after_track", false)
            .apply()
    }

    fun setBtRules(context: Context, rules: List<BluetoothDeviceRule>) {
        _btRules.value = rules
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("bt_rules", BluetoothDeviceRule.listToJson(rules))
            .apply()
    }

    fun upsertDeviceRule(
        context: Context,
        address: String,
        name: String,
        autoPlay: Boolean = true,
        autoPause: Boolean = true,
    ) {
        val cleanAddr = address.trim()
        val cur = _btRules.value.toMutableList()
        val idx = cur.indexOfFirst { !it.address.isNullOrBlank() && it.address.equals(cleanAddr, ignoreCase = true) }
        val next = BluetoothDeviceRule(
            address = cleanAddr,
            nameContains = name.ifBlank { null },
            autoPlayOnConnect = autoPlay,
            autoPauseOnDisconnect = autoPause,
        )
        if (idx >= 0) cur[idx] = next else cur.add(0, next)
        setBtRules(context, cur)
    }

    fun removeDeviceRuleByAddress(context: Context, address: String) {
        setBtRules(
            context,
            _btRules.value.filterNot { !it.address.isNullOrBlank() && it.address.equals(address, ignoreCase = true) },
        )
    }

    fun removeRuleAt(context: Context, index: Int) {
        val cur = _btRules.value.toMutableList()
        if (index !in cur.indices) return
        cur.removeAt(index)
        setBtRules(context, cur)
    }

    private fun decodeRules(raw: String): List<BluetoothDeviceRule> {
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    BluetoothDeviceRule(
                        address = if (o.isNull("address")) null else o.optString("address").ifBlank { null },
                        nameContains = if (o.isNull("name_contains")) null else o.optString("name_contains").ifBlank { null },
                        autoPlayOnConnect = o.optBoolean("auto_play_on_connect", true),
                        autoPauseOnDisconnect = o.optBoolean("auto_pause_on_disconnect", true),
                    ),
                )
            }
        }
    }

    fun toggleFavorite(context: Context, track: TrackItem) {
        val cur = _favorites.value.toMutableList()
        val idx = cur.indexOfFirst { it.videoId == track.videoId }
        if (idx >= 0) cur.removeAt(idx) else cur.add(0, track)
        _favorites.value = cur
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("favorites", encodeTracks(cur).toString())
            .apply()
    }

    fun createPlaylist(context: Context, name: String, firstTrack: TrackItem? = null): LocalPlaylist {
        val clean = name.trim().ifBlank { "Playlist Baru" }
        val pl = LocalPlaylist(
            id = UUID.randomUUID().toString(),
            name = clean,
            tracks = if (firstTrack != null) listOf(firstTrack) else emptyList(),
        )
        val updated = listOf(pl) + _localPlaylists.value
        _localPlaylists.value = updated
        persistPlaylists(context, updated)
        return pl
    }

    fun addTrackToPlaylist(context: Context, playlistId: String, track: TrackItem) {
        val updated = _localPlaylists.value.map { pl ->
            if (pl.id != playlistId) pl
            else if (pl.tracks.any { it.videoId == track.videoId }) pl
            else pl.copy(tracks = pl.tracks + track)
        }
        _localPlaylists.value = updated
        persistPlaylists(context, updated)
    }

    fun deletePlaylist(context: Context, playlistId: String) {
        val updated = _localPlaylists.value.filterNot { it.id == playlistId }
        _localPlaylists.value = updated
        persistPlaylists(context, updated)
    }

    private fun persistPlaylists(context: Context, list: List<LocalPlaylist>) {
        val arr = JSONArray()
        list.forEach { pl ->
            arr.put(
                JSONObject().apply {
                    put("id", pl.id)
                    put("name", pl.name)
                    put("tracks", encodeTracks(pl.tracks))
                },
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("local_playlists", arr.toString())
            .apply()
    }

    private fun encodeTracks(tracks: List<TrackItem>): JSONArray {
        val arr = JSONArray()
        tracks.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("video_id", t.videoId)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("subtitle", t.subtitle)
                    put("thumbnail_url", t.thumbnailUrl ?: "")
                },
            )
        }
        return arr
    }

    private fun decodeTracks(raw: String): List<TrackItem> {
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    TrackItem(
                        videoId = o.getString("video_id"),
                        title = o.getString("title"),
                        artist = o.optString("artist"),
                        subtitle = o.optString("subtitle"),
                        thumbnailUrl = o.optString("thumbnail_url").ifBlank { null },
                    ),
                )
            }
        }
    }
}
