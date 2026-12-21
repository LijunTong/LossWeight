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
    fun `输入发送中生成中范围失败或错误时隐藏胶囊`() {
        assertTrue(AiQuickPromptRules.isVisible(AiUiState()))
        assertFalse(AiQuickPromptRules.isVisible(AiUiState(input = "正在输入")))
        assertFalse(AiQuickPromptRules.isVisible(AiUiState(sending = true)))
        assertFalse(AiQuickPromptRules.isVisible(AiUiState(streamingReply = "流式")))
        assertFalse(AiQuickPromptRules.isVisible(AiUiState(insightLoading = true)))
        assertFalse(AiQuickPromptRules.isVisible(AiUiState(validationFailed = true)))
        assertFalse(AiQuickPromptRules.isVisible(AiUiState(error = "连接失败")))
    }
}
