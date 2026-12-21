package com.joont.loseweight.domain.update

import java.security.MessageDigest

object UpdatePackagePolicy {
    fun shouldKeepPackage(downloadedVersion: String?, currentVersion: String): Boolean =
        !downloadedVersion.isNullOrBlank() && VersionComparator.isNewer(downloadedVersion, currentVersion)

    /** 只有同一个应用、同一签名、版本严格更新的 APK 才允许交给系统安装器。 */
    fun isInstallableUpdate(
        downloadedPackageName: String?,
        currentPackageName: String,
        downloadedVersion: String?,
        currentVersion: String,
        downloadedVersionCode: Long?,
        currentVersionCode: Long?,
        sameSigner: Boolean,
        expectedSha256: String? = null,
        actualSha256: String? = null,
    ): Boolean =
        downloadedPackageName == currentPackageName &&
            shouldKeepPackage(downloadedVersion, currentVersion) &&
            downloadedVersionCode != null &&
            currentVersionCode != null &&
            downloadedVersionCode > currentVersionCode &&
            sameSigner &&
            (expectedSha256 == null || sha256Matches(expectedSha256, actualSha256))

    /** 接受 GitHub 的 `sha256:<hex>` 或裸 64 位十六进制摘要，其他格式一律视为缺失。 */
    fun normalizeSha256(digest: String?): String? {
        val hex = digest?.trim()?.lowercase()?.removePrefix("sha256:") ?: return null
        return hex.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
    }

    fun sha256Matches(expected: String, actual: String?): Boolean {
        val expectedHex = normalizeSha256(expected) ?: return false
        val actualHex = normalizeSha256(actual) ?: return false
        return MessageDigest.isEqual(expectedHex.toByteArray(), actualHex.toByteArray())
    }
}
