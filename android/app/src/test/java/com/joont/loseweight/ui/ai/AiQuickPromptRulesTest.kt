package com.joont.loseweight.ui.ai

import com.joont.loseweight.R
import com.joont.loseweight.domain.ai.AiInsightTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiQuickPromptRulesTest {
    @Test
    fun `固定餐次入口沿用现有四个时段但只显示三餐文案`() {
        val expected = mapOf(
            0 to Triple(R.string.meal_dinner, R.string.ai_prompt_meal_dinner, R.string.ai_prompt_meal_dinner_send),
            4 to Triple(R.string.meal_dinner, R.string.ai_prompt_meal_dinner, R.string.ai_prompt_meal_dinner_send),
            5 to Triple(R.string.meal_breakfast, R.string.ai_prompt_meal_breakfast, R.string.ai_prompt_meal_breakfast_send),
            9 to Triple(R.string.meal_breakfast, R.string.ai_prompt_meal_breakfast, R.string.ai_prompt_meal_breakfast_send),
            10 to Triple(R.string.meal_lunch, R.string.ai_prompt_meal_lunch, R.string.ai_prompt_meal_lunch_send),
            13 to Triple(R.string.meal_lunch, R.string.ai_prompt_meal_lunch, R.string.ai_prompt_meal_lunch_send),
            14 to Triple(R.string.meal_dinner, R.string.ai_prompt_meal_dinner, R.string.ai_prompt_meal_dinner_send),
            16 to Triple(R.string.meal_dinner, R.string.ai_prompt_meal_dinner, R.string.ai_prompt_meal_dinner_send),
            17 to Triple(R.string.meal_dinner, R.string.ai_prompt_meal_dinner, R.string.ai_prompt_meal_dinner_send),
            23 to Triple(R.string.meal_dinner, R.string.ai_prompt_meal_dinner, R.string.ai_prompt_meal_dinner_send),
        )

        for ((hour, expectedParts) in expected) {
            val shortcut = AiQuickPromptRules.mealShortcutForHour(hour)

            assertEquals("hour=$hour label", expectedParts.first, shortcut.labelRes)
            assertEquals("hour=$hour task", AiInsightTask.NEXT_MEAL, shortcut.prompt.task)
            assertEquals("hour=$hour prompt label", expectedParts.second, shortcut.prompt.labelRes)
            assertEquals("hour=$hour prompt", expectedParts.third, shortcut.prompt.promptRes)
        }
        assertEquals(
            setOf(R.string.meal_breakfast, R.string.meal_lunch, R.string.meal_dinner),
            (0..23).map { AiQuickPromptRules.mealShortcutForHour(it).labelRes }.toSet(),
        )
    }

    @Test
    fun `快捷建议按今天最近和接下来分组且每项有独立标签和具体发送文本`() {
        val prompts = AiQuickPromptRules.initialPrompts()

        assertEquals(10, prompts.size)
        assertEquals(
            listOf(
                AiInsightTask.NEXT_MEAL,
                AiInsightTask.NEXT_MEAL,
                AiInsightTask.NEXT_MEAL,
                AiInsightTask.NEXT_MEAL,
                AiInsightTask.WEIGHT_TREND,
                AiInsightTask.STAGE_REVIEW_SUMMARY,
                AiInsightTask.NEXT_STEP,
                AiInsightTask.NEXT_STEP,
                AiInsightTask.GENERAL_ADVICE,
                AiInsightTask.GENERAL_ADVICE,
            ),
            prompts.map { it.task },
        )
        assertEquals(
            listOf(
                AiQuickPromptGroup.TODAY,
                AiQuickPromptGroup.TODAY,
                AiQuickPromptGroup.TODAY,
                AiQuickPromptGroup.TODAY,
                AiQuickPromptGroup.PROGRESS,
                AiQuickPromptGroup.PROGRESS,
                AiQuickPromptGroup.PROGRESS,
                AiQuickPromptGroup.ACTION,
                AiQuickPromptGroup.ACTION,
                AiQuickPromptGroup.ACTION,
            ),
            prompts.map { it.group },
        )
        assertEquals(prompts.size, prompts.map { it.labelRes }.distinct().size)
        assertEquals(prompts.size, prompts.map { it.promptRes }.distinct().size)
        assertTrue(prompts.all { it.labelRes != it.promptRes })
        val labels = prompts.map { it.labelRes }
        assertTrue(
            listOf(
                R.string.ai_prompt_today_remaining,
                R.string.ai_prompt_meal_breakfast,
                R.string.ai_prompt_meal_lunch,
                R.string.ai_prompt_meal_dinner,
                R.string.ai_prompt_weight_trend,
                R.string.ai_prompt_stage_review,
                R.string.ai_prompt_nutrition_gaps,
                R.string.ai_prompt_next_step,
                R.string.ai_prompt_water,
                R.string.ai_prompt_exercise,
            ).all { it in labels },
        )
    }
}
