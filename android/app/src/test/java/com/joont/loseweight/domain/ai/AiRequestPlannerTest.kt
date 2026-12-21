package com.joont.loseweight.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiRequestPlannerTest {
    @Test
    fun `一般知识问题不附本机摘要也不进入洞察`() {
        listOf(
            "咖啡能不能帮助减肥",
            "减脂期喝美式有什么影响",
            "运动后可以喝咖啡吗",
            "目前有研究说咖啡能帮助减肥吗",
            "跑步30分钟能消耗多少热量？",
        ).forEach { question ->
            val plan = AiRequestPlanner.plan(question, requestedTask = null)
            assertFalse(question, plan.includeHealthSummary)
            assertNull(question, plan.guidanceTask)
            assertFalse(question, plan.shouldBufferResponse)
        }
    }

    @Test
    fun `明确记录语句保留基础摘要但不进入洞察`() {
        listOf(
            "嗯，我今天在外面跑了30分钟步。",
            "我早上吃了一个鸡蛋，一杯牛奶，中午喝了一杯咖啡，一个汉堡，然后晚上吃了一盘饺子。",
            "今天喝了500ml水",
            "我早上称了体重62.5kg",
        ).forEach { text ->
            val plan = AiRequestPlanner.plan(text, requestedTask = null)
            assertTrue(text, plan.includeHealthSummary)
            assertNull(text, plan.guidanceTask)
            assertFalse(text, plan.shouldBufferResponse)
        }
    }

    @Test
    fun `自由输入的个人分析问题首轮不附本机摘要并交由 AI 判断`() {
        listOf(
            "你觉得我这几天的饮食习惯有什么需要改变的吗？",
            "我今天还能吃多少",
            "帮我总结这阶段",
            "最近体重趋势怎么样",
            "接下来怎么调",
        ).forEach { question ->
            val plan = AiRequestPlanner.plan(question, requestedTask = null)
            assertFalse(question, plan.includeHealthSummary)
            assertNull(question, plan.guidanceTask)
            assertFalse(question, plan.shouldBufferResponse)
        }
    }

    @Test
    fun `确认自由分析后按问题语义选择对应任务`() {
        assertEquals(
            AiInsightTask.NEXT_STEP,
            AiRequestPlanner.taskForLocalAnalysis("你觉得我这几天的饮食习惯有什么需要改变的吗？"),
        )
        assertEquals(
            AiInsightTask.WEIGHT_TREND,
            AiRequestPlanner.taskForLocalAnalysis("帮我分析最近体重趋势怎么样"),
        )
        assertEquals(
            AiInsightTask.PERIOD_SUMMARY,
            AiRequestPlanner.taskForLocalAnalysis("帮我总结这阶段"),
        )
        assertEquals(
            AiInsightTask.STAGE_REVIEW_SUMMARY,
            AiRequestPlanner.taskForLocalAnalysis("帮我回顾这阶段"),
        )
        assertEquals(
            AiInsightTask.NEXT_MEAL,
            AiRequestPlanner.taskForLocalAnalysis("我今天还能吃多少？"),
        )
        assertEquals(
            AiInsightTask.NEXT_MEAL,
            AiRequestPlanner.taskForLocalAnalysis("早餐吃什么"),
        )
        assertEquals(
            AiInsightTask.NEXT_MEAL,
            AiRequestPlanner.taskForLocalAnalysis("晚餐吃什么？"),
        )
    }

    @Test
    fun `具体餐次问题直接携带本机摘要进入餐次建议`() {
        listOf("早餐吃什么", "午餐吃什么", "晚餐吃点什么好？", "加餐吃什么").forEach { question ->
            val plan = AiRequestPlanner.plan(question, requestedTask = null)
            assertTrue(question, plan.includeHealthSummary)
            assertEquals(question, AiInsightTask.NEXT_MEAL, plan.guidanceTask)
            assertTrue(question, plan.shouldBufferResponse)
        }
    }

    @Test
    fun `固定任务直接进入洞察并携带任务事实`() {
        val plan = AiRequestPlanner.plan(
            "下一餐怎么吃",
            requestedTask = AiInsightTask.NEXT_MEAL,
        )
        assertTrue(plan.includeHealthSummary)
        assertEquals(AiInsightTask.NEXT_MEAL, plan.guidanceTask)
        assertTrue(plan.shouldBufferResponse)
    }
}
