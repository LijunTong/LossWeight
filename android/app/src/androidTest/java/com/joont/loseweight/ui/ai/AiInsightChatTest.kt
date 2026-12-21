package com.joont.loseweight.ui.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.joont.loseweight.domain.ai.AiEvidenceFact
import com.joont.loseweight.domain.ai.AiEvidenceKind
import com.joont.loseweight.domain.ai.AiInsight
import com.joont.loseweight.domain.ai.AiInsightSuggestion
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.ui.theme.LoseWeightTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AiInsightChatTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `任务胶囊点击只发起对应聊天任务`() {
        var selected: AiInsightTask? = null
        compose.setContent {
            LoseWeightTheme {
                AiQuickPromptShelf(
                    prompts = AiQuickPromptRules.initialPrompts(),
                    onPrompt = { selected = it },
                )
            }
        }
        compose.onNodeWithText("接下来怎么调").assertExists().performClick()
        compose.waitForIdle()
        assertEquals(AiInsightTask.NEXT_STEP, selected)
    }

    @Test
    fun `总结卡显示原生段落列表和事实不泄露标记`() {
        val evidence = AiEvidenceFact(
            "nutrition.avg_kcal_effective",
            AiEvidenceKind.NUTRITION,
            numberValue = 1450.0,
            observedEpochDay = 100,
        )
        val insight = AiInsight(
            task = AiInsightTask.WEIGHT_TREND,
            primary = AiInsightSuggestion(
                title = "更适合继续观察",
                bodyMarkdown = "现有记录还不足。\n\n- 按原节奏记录\n- **之后再判断**",
                evidenceIds = listOf("nutrition.avg_kcal_effective"),
            ),
        )
        compose.setContent {
            LoseWeightTheme { AiInsightCard(insight, listOf(evidence)) }
        }
        compose.onNodeWithText("更适合继续观察").assertExists()
        compose.onNodeWithText("按原节奏记录").assertExists()
        compose.onNodeWithText("之后再判断").assertExists()
        compose.onNodeWithText("有效记录日平均热量 · 1450 kcal").assertExists()
        compose.onNodeWithText("**之后再判断**").assertDoesNotExist()
    }

    @Test
    fun `整理中卡片只显示当前状态并可停止`() {
        var stopped = false
        var loading by mutableStateOf(true)
        compose.setContent {
            LoseWeightTheme {
                if (loading) {
                    AiInsightLoadingCard(onCancel = {
                        stopped = true
                        loading = false
                    })
                }
            }
        }
        compose.onNodeWithText("正在参考本机记录并整理").assertExists()
        compose.onNodeWithText("停止").performClick()
        compose.waitForIdle()
        assertTrue(stopped)
    }
}
