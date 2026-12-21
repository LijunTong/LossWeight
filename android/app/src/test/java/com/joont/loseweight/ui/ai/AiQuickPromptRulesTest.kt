package com.joont.loseweight.ui.ai

import com.joont.loseweight.R
import com.joont.loseweight.domain.ai.AiInsightTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiQuickPromptRulesTest {
    @Test
    fun `快捷建议可扩展到多个分析问题且每项有独立标签和发送文本`() {
        val prompts = AiQuickPromptRules.initialPrompts()

        assertTrue(prompts.size >= 10)
        assertEquals(
            listOf(
                AiInsightTask.NEXT_STEP,
                AiInsightTask.PERIOD_SUMMARY,
                AiInsightTask.WEIGHT_TREND,
                AiInsightTask.NEXT_MEAL,
            ),
            prompts.take(4).map { it.task },
        )
        assertEquals(prompts.size, prompts.map { it.labelRes }.distinct().size)
        assertEquals(prompts.size, prompts.map { it.promptRes }.distinct().size)
        assertTrue(prompts.any { it.task == AiInsightTask.NEXT_MEAL && it.promptRes == R.string.ai_prompt_meal_breakfast })
        assertTrue(prompts.any { it.task == AiInsightTask.NEXT_MEAL && it.promptRes == R.string.ai_prompt_meal_lunch })
        assertTrue(prompts.any { it.task == AiInsightTask.NEXT_MEAL && it.promptRes == R.string.ai_prompt_meal_dinner })
        assertTrue(prompts.any { it.labelRes == R.string.ai_prompt_today_remaining })
        assertTrue(prompts.any { it.labelRes == R.string.ai_prompt_diet_habits })
        assertTrue(prompts.any { it.promptRes == R.string.ai_prompt_diet_habits_send })
    }
}
