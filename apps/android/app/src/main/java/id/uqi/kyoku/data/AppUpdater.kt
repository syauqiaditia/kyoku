package id.uqi.kyoku.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val version: String,
    val tagName: String,
    val notes: String,
    val htmlUrl: String,
    val apkUrl: String?,
)

object AppUpdater {
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/syauqiaditia/kyoku/releases/latest"
    private const val PREFS = "ytm_mobile"
    private const val KEY_IGNORED_VERSION = "ignored_update_version"

    fun ignoreVersion(context: Context, version: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_IGNORED_VERSION, normalizeVersion(version))
            .apply()
    }

    private fun isIgnored(context: Context, version: String): Boolean {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_IGNORED_VERSION, "")
            .orEmpty()
        return saved.isNotBlank() && saved == normalizeVersion(version)
    }

    @Volatile
    private var checkedThisSession = false

    fun currentVersionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
            ?.trim()
            ?.ifBlank { "0.1.0" }
            ?: "0.1.0"
    }.getOrDefault("0.1.0")

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore("-").trim()

    fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = normalizeVersion(remote).split(".").map { it.toIntOrNull() ?: 0 }
        val cParts = normalizeVersion(current).split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    fun checkForUpdate(context: Context, force: Boolean = false): Result<AppUpdateInfo?> = runCatching {
        if (!force && checkedThisSession) return@runCatching null
        checkedThisSession = true

        val current = currentVersionName(context)
        val conn = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 7000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Kyoku-Android/$current")
        }
        try {
            if (conn.responseCode == 404) return@runCatching null
            if (conn.responseCode !in 200..299) {
                error("Gagal cek update (HTTP ${conn.responseCode})")
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val obj = JSONObject(body)
            val tagName = obj.optString("tag_name").trim()
            if (tagName.isBlank()) return@runCatching null
            val remoteVer = normalizeVersion(tagName)
            if (!isNewerVersion(remoteVer, current)) return@runCatching null
            if (!force && isIgnored(context, remoteVer)) return@runCatching null

            val assets = obj.optJSONArray("assets")
            var apkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    val name = a.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = a.optString("browser_download_url").ifBlank { null }
                        if (apkUrl != null) break
                    }
                }
            }
            val htmlUrl = obj.optString("html_url")
                .ifBlank { "https://github.com/syauqiaditia/kyoku/releases/latest" }
            val notes = obj.optString("body").trim()
            AppUpdateInfo(
                version = remoteVer,
                tagName = tagName,
                notes = notes,
                htmlUrl = htmlUrl,
                apkUrl = apkUrl,
            )
        } finally {
            conn.disconnect()
        }
    }

    fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = runCatching {
        val dir = File(context.applicationContext.cacheDir, "updates").apply {
            if (!exists()) mkdirs()
        }
        val tmp = File(dir, "kyoku-update.apk.tmp")
        val target = File(dir, "kyoku-update.apk")
        if (tmp.exists()) tmp.delete()

        val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 8000
            readTimeout = 20000
            setRequestProperty("User-Agent", "Kyoku-Android/${currentVersionName(context)}")
        }
        try {
            if (conn.responseCode !in 200..299) {
                error("HTTP ${conn.responseCode}")
            }
            val total = conn.contentLengthLong.coerceAtLeast(-1L)
            var downloaded = 0L
            var lastEmitMs = 0L
            val buf = ByteArray(16 * 1024)
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    while (true) {
                        if (Thread.currentThread().isInterrupted) {
                            error("Unduhan dibatalkan")
                        }
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        downloaded += n
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 80L || (total > 0L && downloaded >= total)) {
                            lastEmitMs = now
                            onProgress(downloaded, total)
                        }
                    }
                    output.flush()
                }
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            target
        } catch (t: Throwable) {
            if (tmp.exists()) tmp.delete()
            throw t
        } finally {
            conn.disconnect()
        }
    }

    /** Returns true if installer intent opened; false if user was sent to Unknown Sources setting first. */
    fun launchInstaller(context: Context, apkFile: File): Result<Boolean> = runCatching {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return@runCatching false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }
}
