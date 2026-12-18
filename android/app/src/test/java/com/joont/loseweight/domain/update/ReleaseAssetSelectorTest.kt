package com.joont.loseweight.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseAssetSelectorTest {
    @Test
    fun `selects asset matching version and product naming`() {
        val assets = listOf(
            ReleaseAsset("LoseWeight-v0.1.0-android36.apk", "https://github.com/LijunTong/LossWeight/releases/download/v0.1.0/old.apk"),
            ReleaseAsset("source.zip", "https://github.com/LijunTong/LossWeight/releases/download/v0.2.0/source.zip"),
            ReleaseAsset("LoseWeight-v0.2.0-android36.apk", "https://github.com/LijunTong/LossWeight/releases/download/v0.2.0/new.apk"),
        )
        val selected = ReleaseAssetSelector.select(assets, "v0.2.0")
        assertEquals("LoseWeight-v0.2.0-android36.apk", selected?.name)
        assertEquals("https://github.com/LijunTong/LossWeight/releases/download/v0.2.0/new.apk", selected?.downloadUrl)
    }

    @Test
    fun `ignores version prefix and case in asset name`() {
        val asset = ReleaseAsset("loseweight-v0.2.0-android35.apk", "https://github.com/x/y/releases/download/v0.2.0/a.apk")
        assertEquals(asset, ReleaseAssetSelector.select(listOf(asset), "0.2.0"))
    }

    @Test
    fun `rejects wrong version non-https and non-apk names`() {
        val assets = listOf(
            ReleaseAsset("LoseWeight-v0.3.0-android36.apk", "https://github.com/x/y/releases/download/v0.2.0/a.apk"),
            ReleaseAsset("LoseWeight-v0.2.0-android36.apk", "http://github.com/x/y/a.apk"),
            ReleaseAsset("LoseWeight-v0.2.0-android36.zip", "https://github.com/x/y/a.zip"),
        )
        assertNull(ReleaseAssetSelector.select(assets, "v0.2.0"))
    }
}
