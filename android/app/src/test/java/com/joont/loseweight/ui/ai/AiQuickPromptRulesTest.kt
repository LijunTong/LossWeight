package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiInsightTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiQuickPromptRulesTest {
    @Test
    fun `空会话提供四个固定聊天任务`() {
        assertEquals(
            listOf(
                AiInsightTask.NEXT_STEP,
                AiInsightTask.PERIOD_SUMMARY,
                AiInsightTask.WEIGHT_TREND,
                AiInsightTask.NEXT_MEAL,
            ),
            AiQuickPromptRules.initialPrompts().map { it.task },
        )
    }

    @Test
    fun `只有用户正在输入时隐藏胶囊发送和错误状态仍保持可见`() {
        assertTrue(AiQuickPromptRules.isVisible(AiUiState()))
        assertFalse(AiQuickPromptRules.isVisible(AiUiState(input = "正在输入")))
        assertTrue(AiQuickPromptRules.isVisible(AiUiState(sending = true)))
        assertTrue(AiQuickPromptRules.isVisible(AiUiState(streamingReply = "流式")))
        assertTrue(AiQuickPromptRules.isVisible(AiUiState(insightLoading = true)))
        assertTrue(AiQuickPromptRules.isVisible(AiUiState(validationFailed = true)))
        assertTrue(AiQuickPromptRules.isVisible(AiUiState(error = "连接失败")))
    }
}
