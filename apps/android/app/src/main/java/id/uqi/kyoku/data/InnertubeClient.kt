package id.uqi.kyoku.data

import android.content.Context
import android.util.Log
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

data class ResolvedAudio(
    val videoId: String,
    val title: String,
    val artist: String,
    val url: String,
    val userAgent: String,
    val itag: Int,
    val kbps: Int,
    val opus: Boolean,
    val artworkUrl: String? = null,
    val loudnessDb: Double? = null,
    val hlsUrl: String? = null,
)

private data class CachedAudio(
    val key: String,
    val audio: ResolvedAudio,
    val savedAtMs: Long,
)

object InnertubeClient {
    private const val STREAM_TTL_MS = 15L * 60L * 1000L
    private const val VISITOR_TTL_MS = 6L * 60L * 60L * 1000L
    private val visitorRegex = Regex("\"VISITOR_DATA\":\"([^\"]+)\"")
    @Volatile
    private var cachedVisitorData: String = ""
    @Volatile
    private var visitorFetchedAtMs: Long = 0L

    private fun getVisitorData(): String {
        val now = System.currentTimeMillis()
        if (cachedVisitorData.isNotBlank() && now - visitorFetchedAtMs < VISITOR_TTL_MS) {
            return cachedVisitorData
        }
        val fetched = runCatching {
            val conn = (URL("https://music.youtube.com/").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 7000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15")
            }
            try {
                if (conn.responseCode in 200..299) {
                    val html = conn.inputStream.bufferedReader().use { it.readText() }
                    visitorRegex.find(html)?.groupValues?.getOrNull(1).orEmpty()
                } else {
                    ""
                }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault("")
        if (fetched.isNotBlank()) {
            cachedVisitorData = fetched
            visitorFetchedAtMs = now
        }
        return cachedVisitorData
    }
    private const val MAX_CACHE_ENTRIES = 10
    private val streamCache = ConcurrentHashMap<String, CachedAudio>()

    fun isOnWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun fetchHomeShelves(hl: String = "id", gl: String = "ID"): Result<List<HomeShelf>> = runCatching {
        val body = executePostSpec(YtmCoreNative.homeRequestJson(hl, gl))
        val arr = JSONArray(YtmCoreNative.parseHomeShelvesJson(body))
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val songsArr = o.optJSONArray("songs") ?: JSONArray()
                val plArr = o.optJSONArray("playlists") ?: JSONArray()
                add(
                    HomeShelf(
                        title = o.optString("title", "Rekomendasi"),
                        songs = parseTrackItems(songsArr.toString()),
                        playlists = parsePlaylists(plArr.toString()),
                    ),
                )
            }
        }
    }




    fun fetchAccountProfile(): Result<Pair<String?, String?>> = runCatching {
        val spec = JSONObject().apply {
            put("url", "https://music.youtube.com/youtubei/v1/account/account_menu?prettyPrint=false")
            put("headers", JSONArray().apply {
                put(JSONArray().put("Content-Type").put("application/json"))
                put(JSONArray().put("Origin").put("https://music.youtube.com"))
                put(JSONArray().put("Referer").put("https://music.youtube.com/"))
                put(JSONArray().put("User-Agent").put("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"))
            })
            put("body", JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20261201.01.00")
                        put("hl", "id")
                        put("gl", "ID")
                    })
                })
            })
        }
        val body = executePostSpec(spec.toString())
        val root = JSONObject(body)
        val header = findJsonObjectByKey(root, "activeAccountHeaderRenderer")
            ?: return@runCatching (null to null)
        val name = extractRunsText(header.optJSONObject("accountName")).ifBlank { null }
        val thumbs = header.optJSONObject("accountPhoto")?.optJSONArray("thumbnails")
        val photo = if (thumbs != null && thumbs.length() > 0) {
            thumbs.getJSONObject(thumbs.length() - 1).optString("url").ifBlank { null }
        } else null
        name to photo
    }

    private fun findJsonObjectByKey(node: Any?, key: String): JSONObject? {
        when (node) {
            is JSONObject -> {
                if (node.has(key)) return node.optJSONObject(key)
                val it = node.keys()
                while (it.hasNext()) {
                    findJsonObjectByKey(node.opt(it.next()), key)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findJsonObjectByKey(node.opt(i), key)?.let { return it }
                }
            }
        }
        return null
    }

    private fun extractRunsText(obj: JSONObject?): String {
        if (obj == null) return ""
        obj.optString("simpleText").takeIf { it.isNotBlank() }?.let { return it }
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.getJSONObject(i).optString("text"))
        }
        return sb.toString()
    }

    fun fetchHomePage(hl: String = "id", gl: String = "ID"): Result<HomePage> = runCatching {
        val body = executePostSpec(YtmCoreNative.homeRequestJson(hl, gl))
        parseHomePage(YtmCoreNative.parseHomePageJson(body))
    }

    fun fetchHomeMore(continuation: String, hl: String = "id", gl: String = "ID"): Result<HomePage> = runCatching {
        val body = executePostSpec(YtmCoreNative.homeMoreRequestJson(continuation, hl, gl))
        parseHomePage(YtmCoreNative.parseHomeMorePageJson(body))
    }

    fun searchSongsPage(query: String): Result<SongsPage> = runCatching {
        val body = executePostSpec(YtmCoreNative.searchSongsRequestJson(query))
        parseSongsPage(YtmCoreNative.parseSearchSongsPageJson(body))
    }

    fun searchSongsMore(continuation: String): Result<SongsPage> = runCatching {
        val body = executePostSpec(YtmCoreNative.searchMoreRequestJson(continuation))
        parseSongsPage(YtmCoreNative.parseSearchSongsPageJson(body))
    }

    private fun parseHomePage(rawJson: String): HomePage {
        val obj = JSONObject(rawJson)
        val arr = obj.optJSONArray("shelves") ?: JSONArray()
        val shelves = buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    HomeShelf(
                        title = o.optString("title", "Rekomendasi"),
                        songs = parseTrackItems((o.optJSONArray("songs") ?: JSONArray()).toString()),
                        playlists = parsePlaylists((o.optJSONArray("playlists") ?: JSONArray()).toString()),
                    ),
                )
            }
        }
        val tok = if (obj.isNull("continuation")) null else obj.optString("continuation").ifBlank { null }
        return HomePage(shelves = shelves, continuation = tok)
    }

    private fun parseSongsPage(rawJson: String): SongsPage {
        val obj = JSONObject(rawJson)
        val arr = obj.optJSONArray("songs") ?: JSONArray()
        val tok = if (obj.isNull("continuation")) null else obj.optString("continuation").ifBlank { null }
        return SongsPage(songs = parseTrackItems(arr.toString()), continuation = tok)
    }

    fun fetchExploreShelves(hl: String = "id", gl: String = "ID"): Result<List<HomeShelf>> = runCatching {
        val body = executePostSpec(YtmCoreNative.exploreRequestJson(hl, gl))
        val arr = JSONArray(YtmCoreNative.parseHomeShelvesJson(body))
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val songsArr = o.optJSONArray("songs") ?: JSONArray()
                val plArr = o.optJSONArray("playlists") ?: JSONArray()
                add(
                    HomeShelf(
                        title = o.optString("title", "Jelajah"),
                        songs = parseTrackItems(songsArr.toString()),
                        playlists = parsePlaylists(plArr.toString()),
                    ),
                )
            }
        }
    }


    fun fetchSuggestions(input: String, hl: String = "id", gl: String = "ID"): Result<List<SearchSuggestion>> = runCatching {
        val body = executePostSpec(YtmCoreNative.suggestionsRequestJson(input, hl, gl))
        val arr = JSONArray(YtmCoreNative.parseSuggestionsJson(body))
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    SearchSuggestion(
                        query = o.getString("query"),
                        isHistory = o.optBoolean("is_history", false),
                    ),
                )
            }
        }
    }

    fun searchSongs(query: String): Result<List<TrackItem>> = runCatching {
        val body = executePostSpec(YtmCoreNative.searchSongsRequestJson(query))
        parseTrackItems(YtmCoreNative.parseSearchSongsJson(body))
    }

    fun searchPlaylists(query: String): Result<List<PlaylistCard>> = runCatching {
        val body = executePostSpec(YtmCoreNative.searchPlaylistsRequestJson(query))
        parsePlaylists(YtmCoreNative.parseSearchPlaylistsJson(body))
    }

    fun browsePlaylist(browseId: String): Result<List<TrackItem>> = runCatching {
        val body = executePostSpec(YtmCoreNative.browsePlaylistRequestJson(browseId))
        parseTrackItems(YtmCoreNative.parsePlaylistTracksJson(body))
    }

    fun fetchSavedPlaylists(hl: String = "id", gl: String = "ID"): Result<List<PlaylistCard>> = runCatching {
        val body = executePostSpec(YtmCoreNative.savedPlaylistsRequestJson(hl, gl))
        parsePlaylists(YtmCoreNative.parseSavedPlaylistsJson(body))
    }

    fun fetchLikedSongs(): Result<List<TrackItem>> = browsePlaylist("LM")

    fun fetchRadio(videoId: String, hl: String = "id", gl: String = "ID"): Result<List<TrackItem>> = runCatching {
        val body = executePostSpec(YtmCoreNative.radioRequestJson(videoId, hl, gl))
        parseTrackItems(YtmCoreNative.parseRadioTracksJson(body, videoId))
    }

    fun fetchLyrics(
        context: Context,
        videoId: String,
        title: String,
        artist: String,
    ): Result<LyricsData?> = runCatching {
        LyricsCache.get(context, videoId)?.let { return@runCatching it }

        val fromLrcLib = fetchLyrics(title, artist).getOrNull()
        val resolved = fromLrcLib ?: fetchYtmNativeLyrics(videoId).getOrNull()
        if (resolved != null && resolved.lines.isNotEmpty()) {
            LyricsCache.put(context, videoId, resolved)
        }
        resolved
    }

    private fun fetchYtmNativeLyrics(videoId: String): Result<LyricsData?> = runCatching {
        if (videoId.isBlank()) return@runCatching null
        val nextBody = executePostSpec(YtmCoreNative.watchNextTabsRequestJson(videoId, "id", "ID"))
        val browseId = YtmCoreNative.parseLyricsBrowseId(nextBody)
        if (browseId.isBlank()) return@runCatching null
        val browseBody = executePostSpec(YtmCoreNative.lyricsBrowseRequestJson(browseId, "id", "ID"))
        val parsed = YtmCoreNative.parseYtmLyricsJson(browseBody)
        if (parsed.isBlank()) return@runCatching null
        parseLyricsPayload(parsed)
    }

    private fun parseLyricsPayload(pickedRaw: String): LyricsData {
        val obj = JSONObject(pickedRaw)
        val arr = obj.getJSONArray("lines")
        val lines = buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val l = arr.getJSONObject(i)
                add(
                    LyricLine(
                        timeMs = if (l.isNull("time_ms")) null else l.getLong("time_ms"),
                        text = l.getString("text"),
                    ),
                )
            }
        }
        return LyricsData(synced = obj.optBoolean("synced"), lines = lines)
    }

    fun fetchLyrics(title: String, artist: String): Result<LyricsData?> = runCatching {
        val cleanTitle = URLEncoder.encode(title.trim(), "UTF-8")
        val cleanArtist = URLEncoder.encode(artist.replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "").trim(), "UTF-8")
        val url = URL("https://lrclib.net/api/search?track_name=$cleanTitle&artist_name=$cleanArtist")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6000
            readTimeout = 7000
            setRequestProperty("User-Agent", "YTM-Mobile/0.1 (GPL-3.0)")
        }
        val body = try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            require(code in 200..299) { "LRCLIB HTTP $code" }
            text
        } finally {
            conn.disconnect()
        }

        val pickedRaw = YtmCoreNative.pickLyricsJson(body)
        if (pickedRaw.isBlank()) return@runCatching null
        parseLyricsPayload(pickedRaw)
    }

    fun resolveAudio(
        context: Context,
        input: String,
        profile: DataProfile,
        fallbackArtwork: String? = null,
    ): Result<ResolvedAudio> = runCatching {
        val videoId = YtmCoreNative.extractVideoId(input)
        require(videoId.isNotBlank()) { "Link atau ID YouTube Music tidak valid." }

        val onWifi = isOnWifi(context)
        val cacheKey = "$videoId:${profile.id}:$onWifi"
        val now = System.currentTimeMillis()
        streamCache[cacheKey]?.let { hit ->
            if (now - hit.savedAtMs < STREAM_TTL_MS) {
                return@runCatching hit.audio
            } else {
                streamCache.remove(cacheKey)
            }
        }

        val visitorData = getVisitorData()
        val first = executePostSpec(YtmCoreNative.playerRequestJson(videoId, visitorData, false))
        var pickedJson = YtmCoreNative.pickAudioJson(first, profile.id, onWifi)
        var playerJson = first
        var usedClient = "VISIONOS"

        if (pickedJson.isBlank()) {
            val fallback = executePostSpec(YtmCoreNative.playerRequestJson(videoId, visitorData, true))
            pickedJson = YtmCoreNative.pickAudioJson(fallback, profile.id, onWifi)
            playerJson = fallback
            usedClient = "IOS_PRODUCER"
        }
        Log.i("YtmPlayback", "resolve vid=$videoId prof=${profile.id} wifi=$onWifi client=$usedClient vdataLen=${visitorData.length}")
        require(pickedJson.isNotBlank()) { "Tidak ada stream audio yang cocok ditemukan." }

        val picked = JSONObject(pickedJson)
        val playerObj = JSONObject(playerJson)
        val details = playerObj.optJSONObject("videoDetails")
        val title = details?.optString("title").orEmpty().ifBlank { videoId }
        val artist = details?.optString("author").orEmpty().replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "").trim().ifBlank { "YouTube Music" }
        val thumbs = details?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val bestThumb = if (thumbs != null && thumbs.length() > 0) {
            thumbs.getJSONObject(thumbs.length() - 1).optString("url").ifBlank { fallbackArtwork }
        } else {
            fallbackArtwork
        }
        val bps = picked.optLong("bitrate_bps", 0L)
        val loudnessDb = if (picked.isNull("loudness_db")) {
            null
        } else {
            picked.optDouble("loudness_db").takeIf { it.isFinite() }
        }
        val hlsUrl = playerObj.optJSONObject("streamingData")
            ?.optString("hlsManifestUrl")
            ?.ifBlank { null }
            ?: YtmCoreNative.extractHlsManifestUrl(playerJson).ifBlank { null }

        val resolved = ResolvedAudio(
            videoId = videoId,
            title = title,
            artist = artist,
            url = picked.getString("url"),
            userAgent = picked.optString("user_agent"),
            itag = picked.optInt("itag"),
            kbps = (bps / 1000L).toInt(),
            opus = picked.optBoolean("opus"),
            artworkUrl = bestThumb,
            loudnessDb = loudnessDb,
            hlsUrl = hlsUrl,
        )

        if (streamCache.size >= MAX_CACHE_ENTRIES) {
            val oldest = streamCache.values.minByOrNull { it.savedAtMs }
            if (oldest != null) streamCache.remove(oldest.key)
        }
        streamCache[cacheKey] = CachedAudio(cacheKey, resolved, now)
        resolved
    }

    private fun parseTrackItems(jsonArrayRaw: String): List<TrackItem> {
        val arr = JSONArray(jsonArrayRaw)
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

    private fun parsePlaylists(jsonArrayRaw: String): List<PlaylistCard> {
        val arr = JSONArray(jsonArrayRaw)
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    PlaylistCard(
                        browseId = o.getString("browse_id"),
                        title = o.getString("title"),
                        subtitle = o.optString("subtitle"),
                        thumbnailUrl = o.optString("thumbnail_url").ifBlank { null },
                    ),
                )
            }
        }
    }

    private fun executePostSpec(reqSpecJson: String): String {
        val reqSpec = JSONObject(reqSpecJson)
        val url = URL(reqSpec.getString("url"))
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 7000
            readTimeout = 9000
            doOutput = true
        }
        try {
            val headers: JSONArray = reqSpec.getJSONArray("headers")
            for (i in 0 until headers.length()) {
                val pair = headers.getJSONArray(i)
                conn.setRequestProperty(pair.getString(0), pair.getString(1))
            }
            if (url.host.contains("music.youtube.com")) {
                SessionStore.authHeaders().forEach { (k, v) ->
                    conn.setRequestProperty(k, v)
                }
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(reqSpec.getJSONObject("body").toString())
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            require(code in 200..299) { "InnerTube HTTP $code" }
            return body
        } finally {
            conn.disconnect()
        }
    }
}
