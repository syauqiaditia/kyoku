package id.uqi.kyoku.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private object ArtworkCache {
    // Byte-budgeted LRU cache (~12 MB max) instead of unbounded full-resolution bitmaps.
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bmp: Bitmap) {
        cache.put(key, bmp)
    }
}

private fun decodeSampled(bytes: ByteArray, maxPx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxPx || bounds.outHeight / (sample * 2) >= maxPx) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.RGB_565 // half the RAM per pixel vs ARGB_8888
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}

private suspend fun loadBitmap(url: String, maxPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
    val key = "$url@$maxPx"
    ArtworkCache.get(key)?.let { return@withContext it.asImageBitmap() }
    runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 6000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val bytes = conn.inputStream.readBytes()
            val bmp = decodeSampled(bytes, maxPx) ?: return@runCatching null
            ArtworkCache.put(key, bmp)
            bmp.asImageBitmap()
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}

@Composable
fun AlbumArtwork(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    maxPx: Int = 256,
    placeholderColor: Color = Color(0xFF26222A),
    iconTint: Color = Color(0xFFB2ACBA),
) {
    val key = url?.let { "$it@$maxPx" }
    var image by remember(key) { mutableStateOf(key?.let { ArtworkCache.get(it)?.asImageBitmap() }) }

    LaunchedEffect(key) {
        if (url != null && image == null) {
            image = loadBitmap(url, maxPx)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(placeholderColor),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = image
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

private val colorCache = LruCache<String, Int>(64)

/**
 * Extracts a dark, atmospheric tint from album artwork for NowPlaying & Lyrics backgrounds.
 * Brightness is strictly clamped (v <= 0.22f) so foreground Ink/InkMuted remain WCAG AA readable.
 */
suspend fun extractDominantBgColor(
    url: String?,
    fallback: Color = Color(0xFF33141C),
): Color = withContext(Dispatchers.IO) {
    if (url.isNullOrBlank()) return@withContext fallback
    colorCache.get(url)?.let { return@withContext Color(it) }

    val bmp = runCatching {
        val key = "$url@64"
        ArtworkCache.get(key) ?: run {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 6000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@run null
                decodeSampled(conn.inputStream.readBytes(), 64)?.also { ArtworkCache.put(key, it) }
            } finally {
                conn.disconnect()
            }
        }
    }.getOrNull() ?: return@withContext fallback

    val w = bmp.width
    val h = bmp.height
    if (w <= 0 || h <= 0) return@withContext fallback

    val hsv = FloatArray(3)
    // 12 hue buckets (30 deg each), weighted by saturation so vivid cover tones win over gray borders.
    val weights = FloatArray(12)
    val sumR = FloatArray(12)
    val sumG = FloatArray(12)
    val sumB = FloatArray(12)
    val step = maxOf(1, minOf(w, h) / 24)
    for (y in 0 until h step step) {
        for (x in 0 until w step step) {
            val px = bmp.getPixel(x, y)
            android.graphics.Color.colorToHSV(px, hsv)
            val s = hsv[1]
            val v = hsv[2]
            if (v < 0.10f || (v > 0.90f && s < 0.15f) || s < 0.18f) continue
            val bucket = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
            val weight = s * (0.4f + v)
            weights[bucket] += weight
            sumR[bucket] += android.graphics.Color.red(px) * weight
            sumG[bucket] += android.graphics.Color.green(px) * weight
            sumB[bucket] += android.graphics.Color.blue(px) * weight
        }
    }

    var best = -1
    var bestW = 0f
    for (i in 0 until 12) {
        if (weights[i] > bestW) {
            bestW = weights[i]
            best = i
        }
    }
    if (best < 0 || bestW < 2.0f) return@withContext fallback

    val r = (sumR[best] / bestW).toInt().coerceIn(0, 255)
    val g = (sumG[best] / bestW).toInt().coerceIn(0, 255)
    val b = (sumB[best] / bestW).toInt().coerceIn(0, 255)
    android.graphics.Color.colorToHSV(android.graphics.Color.rgb(r, g, b), hsv)
    hsv[1] = hsv[1].coerceIn(0.28f, 0.56f)
    hsv[2] = hsv[2].coerceIn(0.16f, 0.22f)
    val argb = android.graphics.Color.HSVToColor(hsv)
    colorCache.put(url, argb)
    Color(argb)
}
