package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiRequestPlannerTest {
    @Test
    fun `普通知识问题不附本机摘要也不进入洞察整理态`() {
        listOf(
            "咖啡能不能帮助减肥",
            "减脂期喝美式有什么影响",
            "运动后可以喝咖啡吗",
            "目前有研究说咖啡能帮助减肥吗",
            "帮我查一下咖啡能不能帮助减肥",
        ).forEach { question ->
            val plan = AiRequestPlanner.plan(
                userText = question,
                scope = AiContextScope.GUIDED,
                requestedTask = null,
            )
            assertFalse(question, plan.includeHealthSummary)
            assertNull(question, plan.guidanceTask)
            assertFalse(question, plan.shouldBufferResponse)
        }
    }

    @Test
    fun `个人记录问题在建议模式下仍使用本机事实`() {
        listOf(
            "我今天还能吃多少",
            "帮我总结这阶段",
            "最近体重趋势怎么样",
            "接下来怎么调",
        ).forEach { question ->
            val plan = AiRequestPlanner.plan(
                userText = question,
                scope = AiContextScope.GUIDED,
                requestedTask = null,
            )
            assertTrue(question, plan.includeHealthSummary)
            assertEquals(question, AiInsightTask.GENERAL_ADVICE, plan.guidanceTask)
            assertTrue(question, plan.shouldBufferResponse)
        }
    }

    @Test
    fun `固定任务始终携带本机事实并使用对应任务`() {
        val plan = AiRequestPlanner.plan(
            userText = "下一餐怎么吃",
            scope = AiContextScope.STANDARD,
            requestedTask = AiInsightTask.NEXT_MEAL,
        )
        assertTrue(plan.includeHealthSummary)
        assertEquals(AiInsightTask.NEXT_MEAL, plan.guidanceTask)
        assertTrue(plan.shouldBufferResponse)
    }

    @Test
    fun `详细摘要只影响个人问题的摘要深度不影响普通知识聊天`() {
        val personal = AiRequestPlanner.plan(
            userText = "我最近体重趋势怎么样",
            scope = AiContextScope.DETAILED,
            requestedTask = null,
        )
        assertTrue(personal.includeHealthSummary)
        assertNull(personal.guidanceTask)
        assertFalse(personal.shouldBufferResponse)

        val general = AiRequestPlanner.plan(
            userText = "咖啡能不能帮助减肥",
            scope = AiContextScope.DETAILED,
            requestedTask = null,
        )
        assertFalse(general.includeHealthSummary)
    }
}
