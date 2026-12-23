package com.joont.loseweight.ui.ai

import com.joont.loseweight.R
import com.joont.loseweight.domain.ai.AiInsightTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiQuickPromptRulesTest {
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
