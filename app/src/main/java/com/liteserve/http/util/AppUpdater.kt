package com.liteserve.http.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.liteserve.http.AppMetadata
import com.liteserve.http.BuildConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CancellationException

@Serializable
internal data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
internal data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val assetName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val htmlUrl: String
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object AppUpdater {

    private val json = Json { ignoreUnknownKeys = true }

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')

    /**
     * Compares two semantic version strings (e.g. "v1.3.0" vs "1.2.1").
     * Returns > 0 if [remote] is newer than [current], 0 if equal, < 0 if older.
     */
    fun compareVersions(remote: String, current: String): Int {
        val rParts = normalizeVersion(remote).split('.').map { it.toIntOrNull() ?: 0 }
        val cParts = normalizeVersion(current).split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val cv = cParts.getOrElse(i) { 0 }
            if (rv != cv) return rv.compareTo(cv)
        }
        return 0
    }

    internal fun parseReleaseJson(rawJson: String): UpdateInfo? {
        val dto = json.decodeFromString<GitHubReleaseDto>(rawJson)
        val tag = dto.tagName.trim()
        if (tag.isEmpty()) return null

        val apks = dto.assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
        }
        val selectedAsset = apks.firstOrNull { it.name.contains("-release.apk", ignoreCase = true) }
            ?: apks.firstOrNull { !it.name.contains("debug", ignoreCase = true) }
            ?: apks.firstOrNull()
            ?: return null

        val cleanVersion = normalizeVersion(tag)
        return UpdateInfo(
            tagName = tag,
            versionName = cleanVersion,
            title = dto.name.ifBlank { "${AppMetadata.APP_NAME} $tag" },
            releaseNotes = dto.body.trim(),
            assetName = selectedAsset.name,
            downloadUrl = selectedAsset.browserDownloadUrl,
            sizeBytes = selectedAsset.size,
            htmlUrl = dto.htmlUrl.ifBlank { AppMetadata.RELEASES_URL }
        )
    }

    fun checkLatestRelease(
        apiUrl: String = AppMetadata.LATEST_RELEASE_API_URL,
        currentVersion: String = AppMetadata.VERSION_NAME
    ): UpdateCheckResult {
        return try {
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "${AppMetadata.APP_NAME}/$currentVersion")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return UpdateCheckResult.Error("GitHub API HTTP $code")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val info = parseReleaseJson(body)
                    ?: return UpdateCheckResult.Error("No installable APK found in latest release.")

                if (compareVersions(info.versionName, currentVersion) > 0) {
                    UpdateCheckResult.UpdateAvailable(info)
                } else {
                    UpdateCheckResult.UpToDate(
                        currentVersion = normalizeVersion(currentVersion),
                        latestVersion = info.versionName
                    )
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Network error")
        }
    }

    fun downloadApk(
        info: UpdateInfo,
        updatesDir: File,
        isCancelled: () -> Boolean,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File {
        if (!updatesDir.exists()) updatesDir.mkdirs()
        // Clean previous cached update files
        updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

        val safeName = info.assetName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "update.apk" }
        val partFile = File(updatesDir, "$safeName.part")
        val finalFile = File(updatesDir, safeName)

        var currentUrl = info.downloadUrl
        var redirects = 0
        var conn: HttpURLConnection? = null
        try {
            while (true) {
                if (isCancelled()) throw CancellationException("Cancelled")
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "${AppMetadata.APP_NAME}/${AppMetadata.VERSION_NAME}")
                }
                val code = c.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = c.getHeaderField("Location")
                    c.disconnect()
                    if (loc.isNullOrBlank() || redirects >= 6) {
                        throw IOException("Too many redirects ($code)")
                    }
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    c.disconnect()
                    throw IOException("Download failed (HTTP $code)")
                }
                conn = c
                break
            }

            val activeConn = conn
            val contentLength = activeConn.contentLengthLong.takeIf { it > 0L } ?: info.sizeBytes
            var downloaded = 0L
            var lastEmitTime = 0L
            onProgress(0L, contentLength)

            activeConn.inputStream.use { input ->
                FileOutputStream(partFile, false).use { output ->
                    val buffer = ByteArray(32768)
                    while (true) {
                        if (isCancelled()) throw CancellationException("Cancelled")
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        downloaded += n
                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= 80L || downloaded == contentLength) {
                            onProgress(downloaded, contentLength)
                            lastEmitTime = now
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L) {
                throw IOException("Downloaded file is empty")
            }
            onProgress(downloaded, if (contentLength > 0L) contentLength else downloaded)

            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            return finalFile
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            throw e
        } finally {
            conn?.disconnect()
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    /**
     * Launches the Android system package installer for [apkFile].
     * Returns true if launched, false if unknown-sources permission needs to be granted first.
     */
    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!canRequestPackageInstalls(context)) {
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }
}
