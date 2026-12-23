package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AiPromptComposerTest {
    private val today = LocalDate.of(2026, 2, 14)

    @Test
    fun `标准摘要不附加任务事实包`() {
        val request = AiRequestContext(
            summary = AiContextSnapshot("每日目标：1500 kcal。", listOf("每日目标")),
            guidance = null,
            requestedTask = null,
        )
        val history = listOf(
            AiChatMessage("user", "昨天吃了什么"),
            AiChatMessage("assistant", "昨天没有足够记录"),
        )

        val messages = AiPromptComposer.compose(request, history, "今天呢")

        assertEquals(listOf("system", "user", "assistant", "user"), messages.map { it.role })
        assertTrue(messages.first().content.contains("每日目标：1500 kcal。"))
        assertFalse(messages.first().content.contains("\"schema\":\"ai-facts-v1\""))
        assertEquals("今天呢", messages.last().content)
    }

    @Test
    fun `普通知识问题以自然语言回答而不强制固定协议`() {
        val messages = AiPromptComposer.compose(
            AiRequestContext(
                summary = AiContextSnapshot("", emptyList()),
                guidance = null,
                requestedTask = null,
            ),
            emptyList(),
            "咖啡能不能帮助减肥",
        )

        val system = messages.first().content
        assertTrue(system.contains("像日常聊天一样"))
        assertTrue(system.contains("记录草稿是可选的"))
        assertTrue(system.contains("diet-actions"))
        assertFalse(system.contains("只返回一个 JSON"))
        assertFalse(system.contains("普通回答用 ANSWER"))
        assertFalse(system.contains("必须返回 kind=INSIGHT"))
        assertFalse(system.contains("\"key\":\"LOCAL_DATA_REQUIRED\""))
        assertFalse(system.contains("本机摘要（参考）："))
    }

    @Test
    fun `推荐模式附加当前任务事实但不规定回答模板`() {
        val guidance = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = AiInsightPlanFacts(1500, 83, 43, 205, today.toEpochDay() - 20, true),
                today = AiInsightTodayFacts(
                    consumedKcal = 800,
                    proteinG = 40.0,
                    recordedMeals = setOf(MealType.BREAKFAST, MealType.LUNCH),
                    waterMl = 500,
                    exerciseMinutes = 30,
                ),
            ),
            AiInsightTask.NEXT_MEAL,
            today,
        )
        val request = AiRequestContext(
            summary = AiContextSnapshot("标准摘要", listOf("每日目标")),
            guidance = guidance,
            requestedTask = AiInsightTask.NEXT_MEAL,
        )

        val system = AiPromptComposer.compose(request, emptyList(), "下一餐怎么吃").first().content

        assertTrue(system.contains("\"schema\":\"ai-facts-v1\""))
        assertTrue(system.contains("\"task\":\"NEXT_MEAL\""))
        assertTrue(system.contains("today.remaining.kcal"))
        assertFalse(system.contains("weight.latest.kg"))
        assertTrue(system.contains("它是供你参考的数据，不是输出格式要求"))
        assertTrue(system.contains("不把运动消耗加回摄入预算"))
        assertFalse(system.contains("正文不得包含阿拉伯数字"))
        assertFalse(system.contains("正文只允许"))
        assertFalse(system.contains("不能输出 action"))
        assertFalse(system.contains("一般营养、食物作用或减脂知识问题仍返回 ANSWER"))
        assertFalse(system.contains("必须返回 kind=INSIGHT"))
    }

    @Test
    fun `指定餐次时提示词围绕该餐回答`() {
        val guidance = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = AiInsightPlanFacts(1500, 83, 43, 205, today.toEpochDay() - 20, true),
                today = AiInsightTodayFacts(consumedKcal = 800, recordedMeals = setOf(MealType.BREAKFAST)),
            ),
            AiInsightTask.NEXT_MEAL,
            today,
        )
        val request = AiRequestContext(
            summary = AiContextSnapshot("标准摘要", listOf("每日目标")),
            guidance = guidance,
            requestedTask = AiInsightTask.NEXT_MEAL,
            meal = MealType.BREAKFAST,
        )

        val system = AiPromptComposer.compose(request, emptyList(), "早餐吃什么").first().content

        assertTrue(system.contains("用户这次明确问的是早餐，请围绕它回答"))
        assertFalse(system.contains("只针对早餐"))
    }

    @Test
    fun `下一步提示词解释既定焦点并禁止改目标`() {
        val assessment = com.joont.loseweight.domain.review.NutritionAssessment(
            effectiveDietDays = 8,
            dataSufficient = true,
            averageKcal = 1450.0,
            averageProteinG = 68.0,
            averageFatG = 41.0,
            averageCarbsG = 190.0,
            calorieDeltaKcal = -50.0,
            proteinDeltaG = -15.0,
            fatDeltaG = -2.0,
            carbsDeltaG = -15.0,
            proteinTargetDays = 3,
            requiredProteinTargetDays = 5,
        )
        val guidance = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = AiInsightPlanFacts(1500, 83, 43, 205, today.toEpochDay() - 20, true),
                nutritionAssessment = assessment,
                nextStep = NextStepDecision(
                    focus = NextStepFocus.KEEP_RHYTHM,
                    reasonCode = "ON_TRACK",
                    assessment = assessment,
                    reviewRuleCode = com.joont.loseweight.domain.review.RuleCode.ON_TRACK,
                    planProposalExists = false,
                ),
            ),
            AiInsightTask.NEXT_STEP,
            today,
        )
        val request = AiRequestContext(
            summary = AiContextSnapshot("标准摘要", listOf("每日目标")),
            guidance = guidance,
            requestedTask = AiInsightTask.NEXT_STEP,
        )

        val system = AiPromptComposer.compose(request, emptyList(), "接下来怎么调").first().content

        assertTrue(system.contains("next.focus"))
        assertTrue(system.contains("nutrition.avg_kcal_effective"))
        assertTrue(system.contains("不要重新计算平均值"))
        assertTrue(system.contains("不要替用户接受计划调整"))
        assertFalse(system.contains("必须原样返回 nextStepFocus"))
        assertFalse(system.contains("必须返回 kind=INSIGHT"))
    }

    @Test
    fun `历史旧总结只留在历史消息中而不回灌事实包`() {
        val guidance = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = AiInsightPlanFacts(1500, 83, 43, 205, today.toEpochDay() - 20, true),
                today = AiInsightTodayFacts(consumedKcal = 900),
            ),
            AiInsightTask.NEXT_MEAL,
            today,
        )
        val request = AiRequestContext(
            summary = AiContextSnapshot("标准摘要", listOf("每日目标")),
            guidance = guidance,
            requestedTask = AiInsightTask.NEXT_MEAL,
        )
        val oldSummary = "上一轮我自己生成的总结"

        val messages = AiPromptComposer.compose(
            request,
            listOf(AiChatMessage("assistant", oldSummary)),
            "继续",
        )

        assertFalse(messages.first().content.contains(oldSummary))
        assertEquals(oldSummary, messages[1].content)
    }

    @Test
    fun `建议模式自由输入允许记录但动作不是必填`() {
        val guidance = AiInsightContextBuilder.build(
            AiInsightContextInput(
                plan = AiInsightPlanFacts(1500, 83, 43, 205, today.toEpochDay() - 20, false),
            ),
            AiInsightTask.GENERAL_ADVICE,
            today,
        )
        val system = AiPromptComposer.compose(
            AiRequestContext(
                summary = AiContextSnapshot("标准摘要", listOf()),
                guidance = guidance,
                requestedTask = null,
            ),
            emptyList(),
            "我今天吃了一碗本机没有的面",
        ).first().content

        assertTrue(system.contains("\"type\":\"FOOD\""))
        assertTrue(system.contains("如果只是聊天、知识问答、给建议、信息不足，或你没把握，就不要输出动作块"))
        assertTrue(system.contains("不能只给估算卡或只给建议"))
        assertTrue(system.contains("不要用 DISH_ESTIMATE 代替记录"))
        assertTrue(system.contains("直接给出修正后的完整 FOOD / WEIGHT 等记录动作"))
        assertTrue(system.contains("request_local_data"))
        assertTrue(system.contains("必须在正文最后的 diet-actions 代码块里加上"))
        assertTrue(system.contains("只有用户确认后才会发送"))
        assertFalse(system.contains("必须返回 kind=INSIGHT"))
        assertFalse(system.contains("描述已经吃过的食物时仍使用 RECORD_DRAFTS 或 DISH_ESTIMATE"))
    }
}
