package com.joont.loseweight.data.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.joont.loseweight.domain.update.UpdatePackagePolicy
import java.io.File
import java.security.MessageDigest

/** 在交给系统安装器前确认 APK 属于本应用、签名一致且版本确实更新。 */
class ApkUpdateVerifier(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager
    private val currentPackageName = appContext.packageName
    private val currentPackageInfo = installedPackageInfo()

    fun isValidUpdate(file: File, expectedSha256: String? = null): Boolean {
        if (!file.isFile || file.length() <= 0L) return false
        if (expectedSha256 != null && !UpdatePackagePolicy.sha256Matches(expectedSha256, sha256(file))) return false
        val current = currentPackageInfo ?: return false
        val archive = archivePackageInfo(file) ?: return false
        val currentSigners = signersOf(current)
        val archiveSigners = signersOf(archive)
        val sameSigner = currentSigners.isNotEmpty() &&
            currentSigners.size == archiveSigners.size &&
            currentSigners.all { signer -> archiveSigners.any { it.contentEquals(signer) } }
        return UpdatePackagePolicy.isInstallableUpdate(
            downloadedPackageName = archive.packageName,
            currentPackageName = currentPackageName,
            downloadedVersion = archive.versionName,
            currentVersion = current.versionName.orEmpty(),
            downloadedVersionCode = PackageInfoCompat.getLongVersionCode(archive),
            currentVersionCode = PackageInfoCompat.getLongVersionCode(current),
            sameSigner = sameSigner,
        )
    }

    private fun signingFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

    private fun installedPackageInfo(): PackageInfo? {
        val flags = signingFlags()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(currentPackageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(currentPackageName, flags)
            }
        }.getOrNull()
    }

    private fun archivePackageInfo(file: File): PackageInfo? {
        val flags = signingFlags()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageArchiveInfo(file.absolutePath, flags)
            }
        }.getOrNull()
    }

    private fun signersOf(info: PackageInfo): List<ByteArray> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners?.map { it.toByteArray() }.orEmpty()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.map { it.toByteArray() }.orEmpty()
        }

    private fun sha256(file: File): String? =
        runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
}
