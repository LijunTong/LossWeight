package com.joont.loseweight.data.update

import com.joont.loseweight.domain.update.LatestRelease
import com.joont.loseweight.domain.update.UpdateCheckResult
import com.joont.loseweight.domain.update.UpdateRepository
import com.joont.loseweight.domain.update.VersionComparator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

/** 换成自己的 GitHub 仓库后只需改这里；tag 使用 vX.Y.Z 形式。 */
object GitHubRepo {
    const val OWNER = "joont"
    const val NAME = "LoseWeight"
}

@Serializable
private data class ReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("body") val body: String? = null,
)

class GitHubUpdateRepository(
    private val currentVersion: String,
    private val owner: String = GitHubRepo.OWNER,
    private val repoName: String = GitHubRepo.NAME,
) : UpdateRepository {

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
            if (dto.tagName.isBlank() || !dto.htmlUrl.startsWith("https://github.com/")) return@withContext UpdateCheckResult.Unavailable
            val release = LatestRelease(
                version = dto.tagName,
                downloadUrl = dto.htmlUrl,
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
}
