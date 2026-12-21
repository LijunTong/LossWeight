package com.joont.loseweight.domain.update

/** GitHub 发布页上可供下载的一个版本，只保留展示与下载所需的最小信息。 */
data class LatestRelease(
    val version: String,
    val releaseUrl: String,
    val apkUrl: String?,
    val notes: String,
    val apkSha256: String? = null,
)

sealed interface UpdateCheckResult {
    data class Available(val release: LatestRelease) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object Unavailable : UpdateCheckResult
}

interface UpdateRepository {
    suspend fun checkForUpdate(): UpdateCheckResult
    suspend fun downloadApk(url: String, expectedSha256: String, onProgress: (Int) -> Unit = {}): UpdateDownloadResult
}

sealed interface UpdateDownloadResult {
    data class Ready(val localPath: String) : UpdateDownloadResult
    data object Failed : UpdateDownloadResult
}
