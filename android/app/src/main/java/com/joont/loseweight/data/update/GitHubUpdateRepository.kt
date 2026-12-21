package com.joont.loseweight.data.update

import com.joont.loseweight.domain.update.LatestRelease
import com.joont.loseweight.domain.update.ReleaseAsset
import com.joont.loseweight.domain.update.ReleaseAssetSelector
import com.joont.loseweight.domain.update.UpdateDownloadResult
import com.joont.loseweight.domain.update.UpdateCheckResult
import com.joont.loseweight.domain.update.UpdateRepository
import com.joont.loseweight.domain.update.UpdatePackagePolicy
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
import java.security.MessageDigest

/** 检查更新使用的公开仓库；tag 使用 vX.Y.Z 形式。 */
object GitHubRepo {
    const val OWNER = "LijunTong"
    const val NAME = "LossWeight"
}

@Serializable
private data class ReleaseAssetDto(
    @SerialName("name") val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    @SerialName("digest") val digest: String? = null,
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
                dto.assets.map { ReleaseAsset(it.name, it.browserDownloadUrl, it.digest.orEmpty()) },
                version,
            )
            val apkSha256 = UpdatePackagePolicy.normalizeSha256(apkAsset?.digest)
            val release = LatestRelease(
                version = version,
                releaseUrl = dto.htmlUrl,
                // 没有可信摘要时只提供发布页入口，不在应用内直接下载并安装。
                apkUrl = apkAsset?.takeIf { apkSha256 != null }?.downloadUrl,
                notes = dto.body?.trim()?.take(600) ?: "",
                apkSha256 = apkSha256,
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

    override suspend fun downloadApk(
        url: String,
        expectedSha256: String,
        onProgress: (Int) -> Unit,
    ): UpdateDownloadResult = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://github.com/")) return@withContext UpdateDownloadResult.Failed
        val expectedDigest = UpdatePackagePolicy.normalizeSha256(expectedSha256)
            ?: return@withContext UpdateDownloadResult.Failed
        val target = File(cacheDir, "update.apk")
        val partial = File(cacheDir, "update.apk.part")
        var connection: HttpURLConnection? = null
        try {
            if (target.exists() && !target.delete()) return@withContext UpdateDownloadResult.Failed
            if (partial.exists() && !partial.delete()) return@withContext UpdateDownloadResult.Failed
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "LoseWeight-Android")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext UpdateDownloadResult.Failed
            val expectedBytes = connection.contentLength
            if (expectedBytes > MAX_APK_BYTES) return@withContext UpdateDownloadResult.Failed
            var total = 0L
            val digest = MessageDigest.getInstance("SHA-256")
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_APK_BYTES) throw IllegalStateException("APK exceeds size limit")
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        if (expectedBytes > 0) onProgress(((total * 100) / expectedBytes).coerceIn(0, 100).toInt())
                    }
                    output.flush()
                }
            }
            if (partial.length() <= 0L) return@withContext UpdateDownloadResult.Failed
            val actualDigest = digest.digest().joinToString("") { "%02x".format(it) }
            if (!UpdatePackagePolicy.sha256Matches(expectedDigest, actualDigest)) {
                partial.delete()
                return@withContext UpdateDownloadResult.Failed
            }
            if (!partial.renameTo(target)) {
                partial.delete()
                return@withContext UpdateDownloadResult.Failed
            }
            onProgress(100)
            UpdateDownloadResult.Ready(target.absolutePath)
        } catch (e: CancellationException) {
            partial.delete()
            target.delete()
            throw e
        } catch (e: Exception) {
            partial.delete()
            target.delete()
            UpdateDownloadResult.Failed
        } finally {
            connection?.disconnect()
        }
    }
}
