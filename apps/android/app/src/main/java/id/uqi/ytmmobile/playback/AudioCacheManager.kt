package id.uqi.ytmmobile.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

@UnstableApi
object AudioCacheManager {
    private const val MAX_CACHE_BYTES = 250L * 1024L * 1024L // 250 MiB LRU cap
    @Volatile
    private var cache: SimpleCache? = null
    @Volatile
    private var dbProvider: StandaloneDatabaseProvider? = null

    fun getCache(context: Context): SimpleCache {
        return cache ?: synchronized(this) {
            cache ?: run {
                val appCtx = context.applicationContext
                val dir = File(appCtx.cacheDir, "audio_cache")
                val db = StandaloneDatabaseProvider(appCtx)
                dbProvider = db
                SimpleCache(dir, LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES), db).also {
                    cache = it
                }
            }
        }
    }

    fun dataSourceFactory(
        context: Context,
        upstreamFactory: DefaultHttpDataSource.Factory,
    ): CacheDataSource.Factory {
        return CacheDataSource.Factory()
            .setCache(getCache(context))
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /** Returns how many bytes of `videoId` are already cached locally on disk. */
    fun cachedBytes(context: Context, videoId: String): Long {
        return runCatching { getCache(context).getCachedBytes(videoId, 0L, Long.MAX_VALUE) }
            .getOrDefault(0L)
    }

    fun totalCacheBytes(context: Context): Long {
        return runCatching { getCache(context).cacheSpace }.getOrDefault(0L)
    }

    fun clearCache(context: Context) {
        runCatching {
            val c = getCache(context)
            c.keys.toList().forEach { key -> c.removeResource(key) }
        }
    }

    /**
     * Pre-buffers audio bytes for the next track into SimpleCache.
     * `maxBytes <= 0` caches the entire track; otherwise caches only the first `maxBytes`.
     */
    fun prebuffer(
        context: Context,
        videoId: String,
        url: String,
        userAgent: String,
        maxBytes: Long,
    ) {
        val existing = cachedBytes(context, videoId)
        if (maxBytes > 0 && existing >= maxBytes) return
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(6000)
            .setReadTimeoutMs(9000)
            .apply { if (userAgent.isNotBlank()) setUserAgent(userAgent) }
        val cds = dataSourceFactory(context, http).createDataSource()
        val length = if (maxBytes > 0) maxBytes else androidx.media3.common.C.LENGTH_UNSET.toLong()
        val spec = DataSpec.Builder()
            .setUri(Uri.parse(url))
            .setKey(videoId)
            .setPosition(0L)
            .setLength(length)
            .build()
        runCatching {
            CacheWriter(cds, spec, null, null).cache()
        }
    }
}
