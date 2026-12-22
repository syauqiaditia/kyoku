package id.uqi.kyoku.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.widget.RemoteViews
import id.uqi.kyoku.R
import id.uqi.kyoku.data.NowPlayingState
import id.uqi.kyoku.driving.DriveModeStore
import id.uqi.kyoku.playback.PlaybackService
import id.uqi.kyoku.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

class KyokuPlayerWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateAll(context, DriveModeStore.nowPlaying.value)
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val thumbCache = LruCache<String, Bitmap>(16)

        fun updateAll(context: Context, state: NowPlayingState) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, KyokuPlayerWidget::class.java))
            if (ids.isEmpty()) return

            val cachedThumb = state.artworkUrl?.let { thumbCache.get(it) }
            pushViews(appCtx, manager, ids, state, cachedThumb)

            val url = state.artworkUrl
            if (!url.isNullOrBlank() && cachedThumb == null) {
                scope.launch {
                    val bmp = fetchThumb(url) ?: return@launch
                    thumbCache.put(url, bmp)
                    if (DriveModeStore.nowPlaying.value.artworkUrl == url) {
                        val freshIds = manager.getAppWidgetIds(
                            ComponentName(appCtx, KyokuPlayerWidget::class.java),
                        )
                        if (freshIds.isNotEmpty()) {
                            pushViews(appCtx, manager, freshIds, DriveModeStore.nowPlaying.value, bmp)
                        }
                    }
                }
            }
        }

        private fun pushViews(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            state: NowPlayingState,
            artwork: Bitmap?,
        ) {
            val views = RemoteViews(context.packageName, R.layout.kyoku_widget)
            val title = state.title.ifBlank { "Kyoku" }
            val artist = state.artist.ifBlank { "Ketuk untuk membuka pemutar" }
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )
            if (artwork != null) {
                views.setImageViewBitmap(R.id.widget_artwork, artwork)
            } else {
                views.setImageViewResource(R.id.widget_artwork, R.mipmap.ic_launcher)
            }

            val openIntent = PendingIntent.getActivity(
                context,
                10,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)
            views.setOnClickPendingIntent(R.id.widget_artwork, openIntent)
            views.setOnClickPendingIntent(R.id.widget_meta, openIntent)

            views.setOnClickPendingIntent(
                R.id.widget_prev,
                servicePendingIntent(context, 11, PlaybackService.ACTION_PREV),
            )
            views.setOnClickPendingIntent(
                R.id.widget_play_pause,
                servicePendingIntent(
                    context,
                    12,
                    if (state.isPlaying) PlaybackService.ACTION_PAUSE else PlaybackService.ACTION_PLAY,
                ),
            )
            views.setOnClickPendingIntent(
                R.id.widget_next,
                servicePendingIntent(context, 13, PlaybackService.ACTION_NEXT),
            )

            ids.forEach { manager.updateAppWidget(it, views) }
        }

        private fun servicePendingIntent(context: Context, reqCode: Int, action: String): PendingIntent {
            val intent = Intent(context, PlaybackService::class.java).setAction(action)
            return PendingIntent.getForegroundService(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun fetchThumb(url: String): Bitmap? = runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 5000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val bytes = conn.inputStream.readBytes()
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 128 || bounds.outHeight / (sample * 2) >= 128) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
