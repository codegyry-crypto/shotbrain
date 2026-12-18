package com.example.shotbrain.data.update

import android.content.Context
import android.os.Build
import com.example.shotbrain.domain.update.GitHubReleaseInfo
import com.example.shotbrain.domain.update.ReleaseAsset
import com.example.shotbrain.domain.update.SemanticVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import kotlin.coroutines.coroutineContext

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

@Serializable
internal data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
internal data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0L,
)

class GitHubUpdater(
    private val context: Context,
    private val repoSlug: String,
    private val currentVersion: String,
) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkLatestRelease(
        supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList(),
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val apiUrl = "https://api.github.com/repos/$repoSlug/releases/latest"
        var conn: HttpURLConnection? = null
        try {
            conn = openHttpsConnection(apiUrl).apply {
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }
            val code = conn.responseCode
            when (code) {
                HttpURLConnection.HTTP_OK -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val dto = json.decodeFromString<GitHubReleaseDto>(body)
                    val remoteVersion = SemanticVersion.normalize(dto.tagName)
                    if (remoteVersion.isBlank() || !SemanticVersion.isNewer(remoteVersion, currentVersion)) {
                        return@withContext UpdateCheckResult.UpToDate
                    }
                    val assets = dto.assets.map {
                        ReleaseAsset(
                            name = it.name,
                            downloadUrl = it.downloadUrl,
                            sizeBytes = it.size,
                        )
                    }
                    val bestApk = SemanticVersion.selectBestApkAsset(assets, supportedAbis)
                    UpdateCheckResult.UpdateAvailable(
                        GitHubReleaseInfo(
                            tagName = dto.tagName,
                            version = remoteVersion,
                            title = dto.name.ifBlank { dto.tagName },
                            releaseNotes = dto.body.trim(),
                            htmlUrl = dto.htmlUrl,
                            apkAsset = bestApk,
                        ),
                    )
                }

                HttpURLConnection.HTTP_NOT_FOUND -> UpdateCheckResult.UpToDate
                HttpURLConnection.HTTP_FORBIDDEN -> UpdateCheckResult.Error("Лимит запросов GitHub — попробуйте позже")
                else -> UpdateCheckResult.Error("HTTP $code")
            }
        } catch (_: UnknownHostException) {
            UpdateCheckResult.Error("Нет подключения к интернету")
        } catch (e: IOException) {
            UpdateCheckResult.Error(e.message?.take(80) ?: "Ошибка сети")
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message?.take(80) ?: "Ошибка разбора ответа")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadApk(
        release: GitHubReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val asset = release.apkAsset ?: throw IOException("APK не найден в релизе")
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Keep cache clean before writing a new APK.
        updatesDir.listFiles()?.forEach { existing ->
            if (existing.name.endsWith(".apk") || existing.name.endsWith(".tmp")) {
                existing.delete()
            }
        }

        val safeVersion = release.version.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetFile = File(updatesDir, "shotbrain-$safeVersion.apk")
        val tmpFile = File(updatesDir, "shotbrain-$safeVersion.apk.tmp")

        var currentUrl = asset.downloadUrl
        var redirects = 0
        var conn: HttpURLConnection? = null
        try {
            while (true) {
                coroutineContext.ensureActive()
                conn = openHttpsConnection(currentUrl).apply {
                    instanceFollowRedirects = false
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                        ?: throw IOException("Пустой редирект загрузки")
                    conn.disconnect()
                    conn = null
                    redirects++
                    if (redirects > MAX_REDIRECTS) throw IOException("Слишком много перенаправлений")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    continue
                }
                if (code != HttpURLConnection.HTTP_OK) {
                    throw IOException("HTTP $code при загрузке APK")
                }

                val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: asset.sizeBytes
                var downloaded = 0L
                var lastReportMs = 0L

                conn.inputStream.use { input ->
                    tmpFile.outputStream().use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 140L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastReportMs = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                    }
                }
                break
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
            targetFile
        } catch (t: Throwable) {
            tmpFile.delete()
            throw t
        } finally {
            conn?.disconnect()
        }
    }

    private fun openHttpsConnection(rawUrl: String): HttpURLConnection {
        val url = URL(rawUrl)
        if (!url.protocol.equals("https", ignoreCase = true)) {
            throw IOException("Разрешён только HTTPS")
        }
        return (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("User-Agent", "ShotBrain-Android/$currentVersion")
        }
    }

    companion object {
        private const val MAX_REDIRECTS = 6
    }
}
