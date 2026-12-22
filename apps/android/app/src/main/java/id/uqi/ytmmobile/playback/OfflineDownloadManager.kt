package id.uqi.ytmmobile.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import id.uqi.ytmmobile.data.TrackItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@UnstableApi
object OfflineDownloadManager {
    private val metaLock = Any()
    private val _pinnedTracks = MutableStateFlow<List<TrackItem>>(emptyList())
    val pinnedTracks: StateFlow<List<TrackItem>> = _pinnedTracks.asStateFlow()

    @Volatile
    private var loaded = false

    @Volatile
    private var offlineCache: SimpleCache? = null

    @Volatile
    private var dbProvider: StandaloneDatabaseProvider? = null

    fun getOfflineCache(context: Context): SimpleCache {
        return offlineCache ?: synchronized(this) {
            offlineCache ?: run {
                val appCtx = context.applicationContext
                val dir = File(appCtx.filesDir, "offline_audio").apply { if (!exists()) mkdirs() }
                val db = StandaloneDatabaseProvider(appCtx)
                dbProvider = db
                SimpleCache(dir, NoOpCacheEvictor(), db).also { offlineCache = it }
            }
        }
    }

    fun ensureLoaded(context: Context) {
        if (loaded) return
        val appCtx = context.applicationContext
        synchronized(metaLock) {
            if (loaded) return
            val file = metadataFile(appCtx)
            if (file.exists()) {
                runCatching {
                    val arr = JSONArray(file.readText(Charsets.UTF_8))
                    _pinnedTracks.value = decodeTracks(arr)
                }
            }
            loaded = true
        }
    }

    fun isPinned(videoId: String): Boolean =
        _pinnedTracks.value.any { it.videoId == videoId }

    fun pinTrack(
        context: Context,
        track: TrackItem,
        audioUrl: String,
        userAgent: String,
    ): Result<Unit> = runCatching {
        require(track.videoId.isNotBlank() && audioUrl.isNotBlank()) { "Track/URL kosong" }
        val appCtx = context.applicationContext
        ensureLoaded(appCtx)

        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(6000)
            .setReadTimeoutMs(9000)
            .apply { if (userAgent.isNotBlank()) setUserAgent(userAgent) }

        val lruUpstream = CacheDataSource.Factory()
            .setCache(AudioCacheManager.getCache(appCtx))
            .setUpstreamDataSourceFactory(http)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val offlineSink = CacheDataSource.Factory()
            .setCache(getOfflineCache(appCtx))
            .setUpstreamDataSourceFactory(lruUpstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            .createDataSource()

        val spec = DataSpec.Builder()
            .setUri(Uri.parse(audioUrl))
            .setKey(track.videoId)
            .setPosition(0L)
            .setLength(C.LENGTH_UNSET.toLong())
            .build()

        CacheWriter(offlineSink, spec, null, null).cache()

        synchronized(metaLock) {
            val updated = listOf(track) + _pinnedTracks.value.filterNot { it.videoId == track.videoId }
            _pinnedTracks.value = updated
            saveMetadataLocked(appCtx, updated)
        }
    }

    fun unpinTrack(context: Context, videoId: String) {
        val appCtx = context.applicationContext
        ensureLoaded(appCtx)
        runCatching { getOfflineCache(appCtx).removeResource(videoId) }
        synchronized(metaLock) {
            val updated = _pinnedTracks.value.filterNot { it.videoId == videoId }
            _pinnedTracks.value = updated
            saveMetadataLocked(appCtx, updated)
        }
    }

    fun totalOfflineBytes(context: Context): Long =
        runCatching { getOfflineCache(context).cacheSpace }.getOrDefault(0L)

    fun buildDataSourceFactory(
        context: Context,
        upstreamFactory: DefaultHttpDataSource.Factory,
    ): DataSource.Factory {
        val appCtx = context.applicationContext
        val lruFactory = AudioCacheManager.dataSourceFactory(appCtx, upstreamFactory)
        return CacheDataSource.Factory()
            .setCache(getOfflineCache(appCtx))
            .setUpstreamDataSourceFactory(lruFactory)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private fun metadataFile(appCtx: Context): File =
        File(appCtx.filesDir, "offline_tracks.json")

    private fun saveMetadataLocked(appCtx: Context, tracks: List<TrackItem>) {
        runCatching {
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
            val target = metadataFile(appCtx)
            val tmp = File(appCtx.filesDir, "offline_tracks.json.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(arr.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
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
}
