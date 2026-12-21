package com.joont.loseweight.domain.update

import org.junit.Assert.assertFalse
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
}
