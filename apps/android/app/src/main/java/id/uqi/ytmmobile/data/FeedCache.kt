package id.uqi.ytmmobile.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object FeedCache {
    private val memoryFeeds = ConcurrentHashMap<String, HomePage>()
    private val memoryPlaylists = ConcurrentHashMap<String, List<TrackItem>>()
    private var memorySavedPlaylists: List<PlaylistCard>? = null

    private fun safeKey(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").lowercase()

    private fun cacheDir(context: Context): File =
        File(context.cacheDir, "feed_cache").apply { if (!exists()) mkdirs() }

    fun getFeed(context: Context, key: String): HomePage? {
        memoryFeeds[key]?.let { return it }
        val file = File(cacheDir(context), "feed_${safeKey(key)}.json")
        if (!file.exists()) return null
        return runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val page = HomePage(
                shelves = decodeShelves(obj.optJSONArray("shelves") ?: JSONArray()),
                continuation = obj.optString("continuation").ifBlank { null },
            )
            memoryFeeds[key] = page
            page
        }.getOrNull()
    }

    fun putFeed(context: Context, key: String, page: HomePage) {
        memoryFeeds[key] = page
        runCatching {
            val obj = JSONObject().apply {
                put("shelves", encodeShelves(page.shelves))
                put("continuation", page.continuation ?: "")
                put("saved_at", System.currentTimeMillis())
            }
            File(cacheDir(context), "feed_${safeKey(key)}.json")
                .writeText(obj.toString(), Charsets.UTF_8)
        }
    }

    fun getPlaylist(context: Context, browseId: String): List<TrackItem>? {
        memoryPlaylists[browseId]?.let { return it }
        val file = File(cacheDir(context), "pl_${safeKey(browseId)}.json")
        if (!file.exists()) return null
        return runCatching {
            val list = decodeTracks(JSONArray(file.readText(Charsets.UTF_8)))
            memoryPlaylists[browseId] = list
            list
        }.getOrNull()
    }

    fun putPlaylist(context: Context, browseId: String, tracks: List<TrackItem>) {
        memoryPlaylists[browseId] = tracks
        runCatching {
            File(cacheDir(context), "pl_${safeKey(browseId)}.json")
                .writeText(encodeTracks(tracks).toString(), Charsets.UTF_8)
        }
    }

    fun getSavedPlaylists(context: Context): List<PlaylistCard>? {
        memorySavedPlaylists?.let { return it }
        val file = File(cacheDir(context), "saved_playlists.json")
        if (!file.exists()) return null
        return runCatching {
            val list = decodePlaylists(JSONArray(file.readText(Charsets.UTF_8)))
            memorySavedPlaylists = list
            list
        }.getOrNull()
    }

    fun putSavedPlaylists(context: Context, list: List<PlaylistCard>) {
        memorySavedPlaylists = list
        runCatching {
            File(cacheDir(context), "saved_playlists.json")
                .writeText(encodePlaylists(list).toString(), Charsets.UTF_8)
        }
    }

    fun clearAll(context: Context) {
        memoryFeeds.clear()
        memoryPlaylists.clear()
        memorySavedPlaylists = null
        runCatching { cacheDir(context).listFiles()?.forEach { it.delete() } }
    }

    private fun encodeShelves(shelves: List<HomeShelf>): JSONArray {
        val arr = JSONArray()
        shelves.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("title", s.title)
                    put("songs", encodeTracks(s.songs))
                    put("playlists", encodePlaylists(s.playlists))
                },
            )
        }
        return arr
    }

    private fun decodeShelves(arr: JSONArray): List<HomeShelf> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                HomeShelf(
                    title = o.optString("title", "Rekomendasi"),
                    songs = decodeTracks(o.optJSONArray("songs") ?: JSONArray()),
                    playlists = decodePlaylists(o.optJSONArray("playlists") ?: JSONArray()),
                ),
            )
        }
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

    private fun decodeTracks(arr: JSONArray): List<TrackItem> = buildList(arr.length()) {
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

    private fun encodePlaylists(list: List<PlaylistCard>): JSONArray {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("browse_id", p.browseId)
                    put("title", p.title)
                    put("subtitle", p.subtitle)
                    put("thumbnail_url", p.thumbnailUrl ?: "")
                },
            )
        }
        return arr
    }

    private fun decodePlaylists(arr: JSONArray): List<PlaylistCard> = buildList(arr.length()) {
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
