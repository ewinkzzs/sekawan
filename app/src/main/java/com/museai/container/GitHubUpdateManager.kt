package com.museai.container

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class AppUpdateInfo(
    val latestTag: String,
    val latestVersion: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val apkSha256: String,
    val releasePageUrl: String
)

sealed interface UpdateCheckResult {
    data class Available(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object GitHubUpdateManager {
    /** "owner/name" set at build time. Empty disables in-app updates. */
    private const val REPO = BuildConfig.UPDATE_REPO
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO/releases/latest"

    val isEnabled: Boolean get() = REPO.isNotEmpty()

    fun getInstalledVersionName(context: Context): String {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName?.trim().orEmpty().ifEmpty { "1.0.0" }
        }.getOrDefault("1.0.0")
    }

    suspend fun checkForUpdate(
        currentVersion: String,
        api: String = LATEST_RELEASE_API
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(api).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Sekawan-Android/$currentVersion")
            }

            try {
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error(tr("GitHub merespons HTTP $code", "GitHub answered HTTP $code"))
                }

                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                if (tag.isEmpty()) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }

                val latestNumeric = extractNumericVersion(tag)
                if (!isNewerVersion(latestNumeric, currentVersion)) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersion)
                }

                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                var apkSize = 0L
                var apkSha256 = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val item = assets.optJSONObject(i) ?: continue
                        val name = item.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = item.optString("browser_download_url", "")
                            apkSize = item.optLong("size", 0L)
                            apkSha256 = item.optString("digest", "").removePrefix("sha256:").lowercase()
                            break
                        }
                    }
                }

                if (apkUrl.isEmpty()) {
                    return@withContext UpdateCheckResult.Error(tr("Rilis $tag belum memiliki file APK", "Release $tag has no APK file yet"))
                }

                val title = json.optString("name", "").trim().ifEmpty { "Sekawan $tag" }
                val notes = json.optString("body", "").trim()
                val htmlUrl = json.optString("html_url", "https://github.com/$REPO/releases/latest")

                UpdateCheckResult.Available(
                    AppUpdateInfo(
                        latestTag = tag,
                        latestVersion = latestNumeric,
                        releaseTitle = title,
                        releaseNotes = notes,
                        apkUrl = apkUrl,
                        apkSizeBytes = apkSize,
                        apkSha256 = apkSha256,
                        releasePageUrl = htmlUrl
                    )
                )
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error(err.localizedMessage ?: tr("Gagal terhubung ke GitHub", "Could not connect to GitHub"))
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { it.delete() }
            val outFile = File(updatesDir, "Sekawan-${info.latestVersion}.apk")

            var currentUrl = info.apkUrl
            var redirects = 0
            var conn: HttpURLConnection
            while (true) {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 20000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "Sekawan-Android")
                }
                val code = conn.responseCode
                if (code in 300..399 && redirects < 5) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank() || !location.startsWith("https://")) error(tr("Redirect unduhan tidak valid", "Invalid download redirect"))
                    currentUrl = location
                    redirects++
                } else {
                    break
                }
            }

            try {
                if (conn.responseCode !in 200..299) {
                    error(tr("Gagal mengunduh APK (HTTP ${conn.responseCode})", "Could not download the APK (HTTP ${conn.responseCode})"))
                }
                val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: info.apkSizeBytes
                var downloaded = 0L
                var lastPct = -1

                val digest = java.security.MessageDigest.getInstance("SHA-256")
                conn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            }
                        }
                    }
                }
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (info.apkSha256.isNotEmpty() && actual != info.apkSha256) {
                    outFile.delete()
                    error(tr("File unduhan rusak atau berubah, pemasangan dibatalkan", "The downloaded file is damaged or was changed. Installation cancelled"))
                }
                withContext(Dispatchers.Main) { onProgress(100) }
                outFile
            } finally {
                conn.disconnect()
            }
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(
                context,
                tr("Aktifkan 'Izinkan dari sumber ini' untuk Sekawan, lalu tekan Pasang lagi.", "Turn on 'Allow from this source' for Sekawan, then press Install again."),
                Toast.LENGTH_LONG
            ).show()
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(settingsIntent) }
            return false
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(installIntent)
            true
        }.onFailure {
            Toast.makeText(context, tr("Tidak dapat membuka installer Android", "Could not open the Android installer"), Toast.LENGTH_SHORT).show()
        }.isSuccess
    }

    private fun extractNumericVersion(raw: String): String {
        val match = Regex("""(\d+(?:\.\d+)*)""").find(raw)
        return match?.groupValues?.getOrNull(1) ?: raw.trimStart('v', 'V')
    }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = extractNumericVersion(latest).split(".").map { it.toIntOrNull() ?: 0 }
        val currentParts = extractNumericVersion(current).split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }
}
