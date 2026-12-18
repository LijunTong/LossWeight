package com.joont.loseweight.domain.update

/** GitHub 发布页上可供下载的一个版本，只保留展示所需的最小信息。 */
data class LatestRelease(
    val version: String,
    val downloadUrl: String,
    val notes: String,
)

sealed interface UpdateCheckResult {
    data class Available(val release: LatestRelease) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object Unavailable : UpdateCheckResult
}

interface UpdateRepository {
    suspend fun checkForUpdate(): UpdateCheckResult
}
