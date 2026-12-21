package com.joont.loseweight.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.joont.loseweight.data.update.UpdateWorkState
import com.joont.loseweight.domain.update.LatestRelease
import com.joont.loseweight.ui.theme.LoseWeightTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class InfoUpdateFlowTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `进入版本与许可会请求检查更新`() {
        var checkCount = 0

        compose.setContent {
            LoseWeightTheme {
                InfoScreen(
                    doc = InfoDoc.ABOUT,
                    onBack = {},
                    onCheckUpdate = { checkCount += 1 },
                )
            }
        }
        compose.waitForIdle()

        assertEquals(1, checkCount)
    }

    @Test
    fun `已是最新版本时仍提供重新检查`() {
        var checkCount = 0

        compose.setContent {
            LoseWeightTheme {
                InfoScreen(
                    doc = InfoDoc.ABOUT,
                    onBack = {},
                    updateCheck = UpdateUiState(upToDate = true),
                    onCheckUpdate = { checkCount += 1 },
                    refreshUpdateOnOpen = false,
                )
            }
        }

        compose.waitForIdle()
        compose.onNodeWithText("重新检查").assertExists().performClick()
        compose.waitForIdle()

        assertEquals(1, checkCount)
    }

    @Test
    fun `下载失败后可以重试或清除任务`() {
        var retryCount = 0
        var clearCount = 0

        compose.setContent {
            LoseWeightTheme {
                InfoScreen(
                    doc = InfoDoc.ABOUT,
                    onBack = {},
                    updateCheck = UpdateUiState(
                        release = LatestRelease(
                            version = "v0.2.8",
                            releaseUrl = "https://github.com/LijunTong/LossWeight/releases/tag/v0.2.8",
                            apkUrl = "https://github.com/LijunTong/LossWeight/releases/download/v0.2.8/app.apk",
                            notes = "",
                        ),
                    ),
                    updateWork = UpdateWorkState(enqueued = true, failed = true),
                    onDownloadUpdate = { retryCount += 1 },
                    onCancelDownload = { clearCount += 1 },
                )
            }
        }

        compose.onNodeWithText("重试下载").performClick()
        compose.onNodeWithText("清除任务").performClick()
        compose.waitForIdle()

        assertEquals(1, retryCount)
        assertEquals(1, clearCount)
    }
}
