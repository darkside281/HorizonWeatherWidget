package com.horizon.weather.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.coroutineContext

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class UpdateAvailable(
        val latestVersion: String,
        val notes: String,
        val downloadUrl: String,
        val isApk: Boolean = false,
        val sizeBytes: Long = 0L,
    ) : UpdateCheckResult
    data class NoReleasesYet(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateDownloadState
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState
    data class NeedsInstallPermission(val apkFile: File) : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}

object GitHubUpdateChecker {
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/darkside281/HorizonWeatherWidget/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkLatestRelease(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "HorizonWeatherAndroid/$currentVersion")
            }
            try {
                val code = conn.responseCode
                if (code == 404) {
                    return@withContext UpdateCheckResult.NoReleasesYet(currentVersion)
                }
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error("GitHub returned HTTP $code")
                }

                val release = json.decodeFromString<GitHubReleaseDto>(body)
                val latest = release.tagName.trim().removePrefix("v").removePrefix("V")
                val current = currentVersion.trim().removePrefix("v").removePrefix("V")

                if (isNewerVersion(latest, current)) {
                    val apkAsset = release.assets.firstOrNull {
                        it.name.endsWith(".apk", ignoreCase = true)
                    }
                    UpdateCheckResult.UpdateAvailable(
                        latestVersion = "v$latest",
                        notes = release.body?.trim().orEmpty().take(320),
                        downloadUrl = apkAsset?.downloadUrl ?: release.htmlUrl,
                        isApk = apkAsset != null,
                        sizeBytes = apkAsset?.size ?: 0L,
                    )
                } else {
                    UpdateCheckResult.UpToDate("v$current")
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "Unable to reach GitHub")
        }
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        versionTag: String,
        expectedSizeBytes: Long = 0L,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        var activeConn: HttpURLConnection? = null
        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Clean up any previously downloaded APKs so cache stays lean
            updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

            val safeTag = versionTag.replace(Regex("[^A-Za-z0-9._-]"), "")
            val partFile = File(updatesDir, "HorizonWeather-$safeTag.apk.part")
            val finalFile = File(updatesDir, "HorizonWeather-$safeTag.apk")

            // Follow GitHub redirects explicitly (github.com -> objects.githubusercontent.com)
            var currentUrl = downloadUrl
            var redirects = 0
            while (redirects < 6) {
                coroutineContext.ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "HorizonWeatherAndroid")
                    setRequestProperty("Accept", "application/octet-stream")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        return@withContext Result.failure(IllegalStateException("Redirect missing location"))
                    }
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                    continue
                }
                activeConn = conn
                break
            }

            val conn = activeConn ?: return@withContext Result.failure(
                IllegalStateException("Too many redirects while downloading update")
            )

            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("Download failed (HTTP $code)")
                )
            }

            val contentLength = conn.contentLengthLong.takeIf { it > 0L } ?: expectedSizeBytes
            var downloaded = 0L
            var lastReportedBytes = -1L

            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastReportedBytes >= 64 * 1024 || downloaded == contentLength) {
                            lastReportedBytes = downloaded
                            val fraction = if (contentLength > 0L) {
                                (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                            } else {
                                -1f
                            }
                            withContext(Dispatchers.Main) {
                                onProgress(fraction, downloaded, contentLength)
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (partFile.length() < 100_000L) {
                partFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("Downloaded file looks incomplete")
                )
            }

            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            withContext(Dispatchers.Main) {
                onProgress(1f, finalFile.length(), finalFile.length())
            }
            Result.success(finalFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            activeConn?.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }

    private fun isNewerVersion(latest: String, current: String): Boolean {
        val lParts = latest.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val cParts = current.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(lParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val l = lParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }
}

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String,
    @SerialName("html_url") val htmlUrl: String,
    val body: String? = null,
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
private data class GitHubAssetDto(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0L,
)
