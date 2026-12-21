package com.joont.loseweight.ui.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.joont.loseweight.domain.ai.AiEvidenceFact
import com.joont.loseweight.domain.ai.AiEvidenceKind
import com.joont.loseweight.domain.ai.AiInsight
import com.joont.loseweight.domain.ai.AiInsightSuggestion
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.domain.ai.AiFoodCandidate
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
            alternatives = listOf(
                AiInsightSuggestion(
                    title = "也可以这样安排",
                    bodyMarkdown = "也可以继续记录。",
                    evidenceIds = listOf("nutrition.avg_kcal_effective"),
                ),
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
        compose.onNodeWithText("也可以这样安排").assertExists()
    }

    @Test
    fun `整理中消息显示时间头像三点和状态且卡片内没有停止按钮`() {
        compose.setContent {
            LoseWeightTheme {
                AiInsightLoadingCard(createdAtMillis = 1_700_000_000_000L)
            }
        }

        compose.onNodeWithContentDescription("AI 助手头像").assertExists()
        compose.onNodeWithContentDescription("AI 正在输入").assertExists()
        compose.onNodeWithText("正在参考本机记录并整理").assertExists()
        compose.onNodeWithText("停止").assertDoesNotExist()
        compose.onNode(
            SemanticsMatcher("消息包含时分时间") { node ->
                node.config.getOrNull(SemanticsProperties.Text)
                    ?.any { text -> Regex("""\b\d{2}:\d{2}\b""").containsMatchIn(text.text) } == true
            },
        ).assertExists()
    }

    @Test
    fun `普通对话等待消息显示时间头像三点和正在思考`() {
        compose.setContent {
            LoseWeightTheme {
                AiStreamingCard(
                    text = "",
                    createdAtMillis = 1_700_000_000_000L,
                    waitingStatus = "正在思考",
                )
            }
        }

        compose.onNodeWithContentDescription("AI 助手头像").assertExists()
        compose.onNodeWithContentDescription("AI 正在输入").assertExists()
        compose.onNodeWithText("正在思考").assertExists()
        compose.onNode(
            SemanticsMatcher("消息包含时分时间") { node ->
                node.config.getOrNull(SemanticsProperties.Text)
                    ?.any { text -> Regex("""\b\d{2}:\d{2}\b""").containsMatchIn(text.text) } == true
            },
        ).assertExists()
        compose.onNodeWithText("停止").assertDoesNotExist()
    }

    @Test
    fun `总结卡反馈选中后显示文字和图标而非只换颜色`() {
        var helpful = 0
        var notSuitable = 0
        val insight = AiInsight(
            task = AiInsightTask.WEIGHT_TREND,
            primary = AiInsightSuggestion(
                title = "先观察",
                bodyMarkdown = "现有数据不足。",
                evidenceIds = listOf("a"),
            ),
        )
        val evidence = AiEvidenceFact("a", AiEvidenceKind.WEIGHT, numberValue = 1.0, observedEpochDay = 100)
        var rating by mutableStateOf<String?>(null)
        compose.setContent {
            LoseWeightTheme {
                AiInsightCard(
                    insight = insight,
                    evidence = listOf(evidence),
                    rating = rating,
                    onHelpful = {
                        helpful += 1
                        rating = "HELPFUL"
                    },
                    onNotSuitable = {
                        notSuitable += 1
                        rating = "NOT_SUITABLE"
                    },
                )
            }
        }
        compose.onNodeWithText("有帮助").performClick()
        compose.waitForIdle()
        assertEquals(1, helpful)
        assertEquals(0, notSuitable)
        compose.onNodeWithText("有帮助 · 已选择").assertExists()
    }

    @Test
    fun `没有本机数据时显示通用建议标签而不显示校验失败`() {
        val insight = AiInsight(
            task = AiInsightTask.NEXT_STEP,
            primary = AiInsightSuggestion(
                title = "先选一件容易做到的事",
                bodyMarkdown = "可以先准备一顿方便的正餐。",
                evidenceIds = emptyList(),
            ),
        )
        compose.setContent {
            LoseWeightTheme { AiInsightCard(insight, emptyList()) }
        }
        compose.onNodeWithText("通用建议 · 未引用本机记录").assertExists()
        compose.onNodeWithText("先选一件容易做到的事").assertExists()
        compose.onNodeWithText("依据本机记录").assertDoesNotExist()
    }

    @Test
    fun `候选卡可明确选择以后不推荐`() {
        var avoided: String? = null
        val insight = AiInsight(
            task = AiInsightTask.NEXT_MEAL,
            primary = AiInsightSuggestion(
                title = "先从本机食物里选",
                bodyMarkdown = "点开后还能修改。",
                evidenceIds = listOf("a"),
                foodCandidateId = "c1",
            ),
        )
        val evidence = AiEvidenceFact("a", AiEvidenceKind.TODAY, numberValue = 1.0, observedEpochDay = 100)
        compose.setContent {
            LoseWeightTheme {
                AiInsightCard(
                    insight = insight,
                    evidence = listOf(evidence),
                    candidates = listOf(AiFoodCandidate("c1", "鸡胸肉", "一份", 100.0, 165, 31.0, 3.6, 0.0)),
                    onAvoidFood = { avoided = it },
                )
            }
        }
        compose.onNodeWithText("以后别推荐这个食物").performClick()
        compose.waitForIdle()
        assertEquals("c1", avoided)
    }
}
