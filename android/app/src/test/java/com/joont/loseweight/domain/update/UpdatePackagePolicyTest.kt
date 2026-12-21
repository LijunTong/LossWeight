package com.joont.loseweight.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePackagePolicyTest {
    @Test
    fun `只有比当前版本更新的安装包才继续保留`() {
        assertTrue(UpdatePackagePolicy.shouldKeepPackage("v0.2.6", "0.2.5"))
        assertFalse(UpdatePackagePolicy.shouldKeepPackage("v0.2.5", "0.2.5"))
        assertFalse(UpdatePackagePolicy.shouldKeepPackage("v0.2.4", "0.2.5"))
        assertFalse(UpdatePackagePolicy.shouldKeepPackage(null, "0.2.5"))
        assertFalse(UpdatePackagePolicy.shouldKeepPackage("", "0.2.5"))
    }

    @Test
    fun `摘要只接受 sha256 六十四位十六进制`() {
        val hex = "a".repeat(64)
        assertEquals(hex, UpdatePackagePolicy.normalizeSha256("SHA256:" + hex.uppercase()))
        assertNull(UpdatePackagePolicy.normalizeSha256("sha1:abcd"))
        assertNull(UpdatePackagePolicy.normalizeSha256("sha256:" + "g".repeat(64)))
        assertNull(UpdatePackagePolicy.normalizeSha256(null))
        assertTrue(UpdatePackagePolicy.sha256Matches("sha256:" + hex, hex.uppercase()))
        assertFalse(UpdatePackagePolicy.sha256Matches(hex, "b".repeat(64)))
    }

    @Test
    fun `安装包必须同包名同签名且版本号严格更新`() {
        fun installable(
            packageName: String = "com.joont.loseweight",
            newVersion: String = "0.2.8",
            newCode: Long = 12,
            signer: Boolean = true,
            expectedSha256: String? = null,
            actualSha256: String? = null,
        ) = UpdatePackagePolicy.isInstallableUpdate(
            downloadedPackageName = packageName,
            currentPackageName = "com.joont.loseweight",
            downloadedVersion = newVersion,
            currentVersion = "0.2.7",
            downloadedVersionCode = newCode,
            currentVersionCode = 11,
            sameSigner = signer,
            expectedSha256 = expectedSha256,
            actualSha256 = actualSha256,
        )

        assertTrue(installable())
        assertFalse(installable(packageName = "com.example.other"))
        assertFalse(installable(newVersion = "0.2.7"))
        assertFalse(installable(newCode = 11))
        assertFalse(installable(signer = false))
        assertFalse(installable(expectedSha256 = "a".repeat(64), actualSha256 = "b".repeat(64)))
        assertTrue(installable(expectedSha256 = "a".repeat(64), actualSha256 = "A".repeat(64)))
    }
}
