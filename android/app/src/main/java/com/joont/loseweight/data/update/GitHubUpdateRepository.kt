package com.joont.loseweight.data.update

import com.joont.loseweight.domain.update.LatestRelease
import com.joont.loseweight.domain.update.ReleaseAsset
import com.joont.loseweight.domain.update.ReleaseAssetSelector
import com.joont.loseweight.domain.update.UpdateDownloadResult
import com.joont.loseweight.domain.update.UpdateCheckResult
import com.joont.loseweight.domain.update.UpdateRepository
import com.joont.loseweight.domain.update.VersionComparator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** 检查更新使用的公开仓库；tag 使用 vX.Y.Z 形式。 */
object GitHubRepo {
    const val OWNER = "LijunTong"
    const val NAME = "LossWeight"
}

@Serializable
private data class ReleaseAssetDto(
    @SerialName("name") val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
)

@Serializable
private data class ReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("body") val body: String? = null,
    @SerialName("assets") val assets: List<ReleaseAssetDto> = emptyList(),
)

class GitHubUpdateRepository(
    private val currentVersion: String,
    private val cacheDir: File,
    private val owner: String = GitHubRepo.OWNER,
    private val repoName: String = GitHubRepo.NAME,
) : UpdateRepository {

    companion object {
        private const val MAX_APK_BYTES = 200L * 1024 * 1024
    }

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL("https://api.github.com/repos/$owner/$repoName/releases/latest").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "LoseWeight-Android")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext UpdateCheckResult.Unavailable
            val payload = connection.inputStream.bufferedReader().use { it.readText() }
            val dto = json.decodeFromString<ReleaseDto>(payload)
            val version = dto.tagName.trim()
            if (version.isBlank() || !dto.htmlUrl.startsWith("https://github.com/")) return@withContext UpdateCheckResult.Unavailable
            val apkAsset = ReleaseAssetSelector.select(
                dto.assets.map { ReleaseAsset(it.name, it.browserDownloadUrl) },
                version,
            )
            val release = LatestRelease(
                version = version,
                releaseUrl = dto.htmlUrl,
                apkUrl = apkAsset?.downloadUrl,
                notes = dto.body?.trim()?.take(600) ?: "",
            )
            if (VersionComparator.isNewer(release.version, currentVersion)) UpdateCheckResult.Available(release) else UpdateCheckResult.UpToDate
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            UpdateCheckResult.Unavailable
        } finally {
            connection?.disconnect()
        }
    }

    override suspend fun downloadApk(url: String, onProgress: (Int) -> Unit): UpdateDownloadResult = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://github.com/")) return@withContext UpdateDownloadResult.Failed
        val target = File(cacheDir, "update.apk")
        var connection: HttpURLConnection? = null
        try {
            if (target.exists() && !target.delete()) return@withContext UpdateDownloadResult.Failed
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "LoseWeight-Android")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext UpdateDownloadResult.Failed
            val expectedBytes = connection.contentLength
            var total = 0L
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_APK_BYTES) throw IllegalStateException("APK exceeds size limit")
                        output.write(buffer, 0, read)
                        if (expectedBytes > 0) onProgress(((total * 100) / expectedBytes).coerceIn(0, 100).toInt())
                    }
                    output.flush()
                }
            }
            if (target.length() <= 0L) return@withContext UpdateDownloadResult.Failed
            onProgress(100)
            UpdateDownloadResult.Ready(target.absolutePath)
        } catch (e: CancellationException) {
            target.delete()
            throw e
        } catch (e: Exception) {
            target.delete()
            UpdateDownloadResult.Failed
        } finally {
            connection?.disconnect()
        }
    }
}
