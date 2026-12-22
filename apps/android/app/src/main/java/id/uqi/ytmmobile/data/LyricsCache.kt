package id.uqi.ytmmobile.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object LyricsCache {
    private val memory = ConcurrentHashMap<String, LyricsData>()

    private fun safeKey(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    private fun cacheDir(context: Context): File =
        File(context.applicationContext.cacheDir, "lyrics_cache").apply {
            if (!exists()) mkdirs()
        }

    fun get(context: Context, videoId: String): LyricsData? {
        if (videoId.isBlank()) return null
        memory[videoId]?.let { return it }
        val file = File(cacheDir(context), "${safeKey(videoId)}.json")
        if (!file.exists()) return null
        return runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val arr = obj.optJSONArray("lines") ?: JSONArray()
            val lines = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val timeMs = if (item.isNull("time_ms")) null else item.optLong("time_ms")
                    val text = item.optString("text")
                    if (text.isNotBlank()) add(LyricLine(timeMs = timeMs, text = text))
                }
            }
            if (lines.isEmpty()) return null
            LyricsData(
                synced = obj.optBoolean("synced", false),
                lines = lines,
            ).also { memory[videoId] = it }
        }.getOrNull()
    }

    fun put(context: Context, videoId: String, data: LyricsData) {
        if (videoId.isBlank() || data.lines.isEmpty()) return
        memory[videoId] = data
        runCatching {
            val linesArr = JSONArray()
            data.lines.forEach { line ->
                linesArr.put(
                    JSONObject().apply {
                        put("time_ms", line.timeMs ?: JSONObject.NULL)
                        put("text", line.text)
                    },
                )
            }
            val obj = JSONObject().apply {
                put("synced", data.synced)
                put("lines", linesArr)
                put("saved_at", System.currentTimeMillis())
            }
            File(cacheDir(context), "${safeKey(videoId)}.json")
                .writeText(obj.toString(), Charsets.UTF_8)
        }
    }

    fun clear(context: Context) {
        memory.clear()
        runCatching { cacheDir(context).listFiles()?.forEach { it.delete() } }
    }
}
