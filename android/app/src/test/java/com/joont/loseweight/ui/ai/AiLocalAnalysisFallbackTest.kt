package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiInsightTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiLocalAnalysisFallbackTest {
    private val user = AiChatEntry(
        id = "u-1",
        role = "user",
        text = "今天吃得怎么样？",
        createdAtMillis = 1L,
    )
    private val assistant = AiChatEntry(
        id = "a-1",
        role = "assistant",
        text = "今天全天的饮食、喝水和活动记录我还没拿到。方便的话，把今天的记录摘要发给我，或者让我读一下。",
        createdAtMillis = 2L,
    )

    @Test
    fun `历史里只口头索要记录时补出确认请求`() {
        val pending = pendingLocalAnalysisFromHistory(listOf(user, assistant))

        assertEquals(
            PendingLocalAnalysisRequest(
                prompt = "今天吃得怎么样？",
                task = AiInsightTask.NEXT_STEP,
                userMessageId = "u-1",
                clarificationMessageId = "a-1",
            ),
            pending,
        )
    }

    @Test
    fun `同一回复拆成多个助手消息时合并正文并取首条作为入口`() {
        val actions = AiChatEntry(
            id = "a-2",
            role = "assistant",
            text = "我也可以继续给出建议。",
            createdAtMillis = 3L,
        )

        val pending = pendingLocalAnalysisFromHistory(listOf(user, assistant, actions))

        assertEquals("a-1", pending?.clarificationMessageId)
        assertEquals("u-1", pending?.userMessageId)
    }

    @Test
    fun `最后一条是用户消息或普通建议时不补请求`() {
        assertNull(pendingLocalAnalysisFromHistory(listOf(assistant, user)))
        assertNull(
            pendingLocalAnalysisFromHistory(
                listOf(
                    user,
                    assistant.copy(text = "晚餐可以加一份蔬菜。你也可以记录每天的饮水和运动。"),
                ),
            ),
        )
    }

    @Test
    fun `不同问题沿用对应的本机分析任务`() {
        assertEquals(
            AiInsightTask.NEXT_MEAL,
            pendingLocalAnalysisFromHistory(
                listOf(user.copy(text = "晚餐吃什么？"), assistant),
            )?.task,
        )
        assertEquals(
            AiInsightTask.WEIGHT_TREND,
            pendingLocalAnalysisFromHistory(
                listOf(user.copy(text = "看看我的体重趋势"), assistant),
            )?.task,
        )
    }

    @Test
    fun `正文没有索要记录时也不补请求`() {
        assertNull(
            pendingLocalAnalysisFromHistory(
                listOf(user, assistant.copy(text = "今天全天的饮食、喝水和活动记录我还没拿到。")),
            ),
        )
    }
}
