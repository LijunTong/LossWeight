package com.joont.loseweight.domain.update

/** GitHub release 资产中符合应用产物命名的一个安装包。 */
data class ReleaseAsset(val name: String, val downloadUrl: String, val digest: String = "")

/** 产物命名约定：LoseWeight-vX.Y.Z-androidNN.apk。 */
object ReleaseAssetSelector {
    private val APK_NAME = Regex("""^LoseWeight-v([0-9]+(?:\.[0-9]+)*)-android[0-9]+\.apk$""", RegexOption.IGNORE_CASE)

    fun select(assets: List<ReleaseAsset>, version: String): ReleaseAsset? {
        val expected = version.removePrefix("v").removePrefix("V")
        return assets.firstOrNull { asset ->
            APK_NAME.matchEntire(asset.name)?.groupValues?.get(1) == expected &&
                asset.downloadUrl.startsWith("https://")
        }
    }
}
