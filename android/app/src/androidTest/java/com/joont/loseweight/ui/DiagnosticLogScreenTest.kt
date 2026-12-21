package com.joont.loseweight.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.joont.loseweight.ui.theme.LoseWeightTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DiagnosticLogScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `系统日志页只提供期限选择和导出而不展示日志正文`() {
        var selectedDays = 30
        compose.setContent {
            LoseWeightTheme {
                DiagnosticLogSettingsContent(
                    retentionDays = selectedDays,
                    busy = false,
                    onRetentionChange = { selectedDays = it },
                    onExportClick = {},
                )
            }
        }

        compose.onNodeWithText("7 天").performClick()
        compose.waitForIdle()
        assertEquals(7, selectedDays)
        compose.onNodeWithText("30 天").assertExists()
        compose.onNodeWithText("90 天").assertExists()
        compose.onNodeWithText("导出系统日志").assertExists()
        compose.onNodeWithText("保存期限").assertExists()
    }
}
