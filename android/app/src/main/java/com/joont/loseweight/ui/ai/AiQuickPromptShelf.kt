package com.joont.loseweight.ui.ai

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.joont.loseweight.R
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.ui.CompactButton

data class AiQuickPrompt(
    val task: AiInsightTask,
    @param:StringRes val labelRes: Int,
)

object AiQuickPromptRules {
    fun initialPrompts(): List<AiQuickPrompt> = listOf(
        AiQuickPrompt(AiInsightTask.NEXT_STEP, R.string.ai_prompt_next_step),
        AiQuickPrompt(AiInsightTask.PERIOD_SUMMARY, R.string.ai_prompt_period_summary),
        AiQuickPrompt(AiInsightTask.WEIGHT_TREND, R.string.ai_prompt_weight_trend),
        AiQuickPrompt(AiInsightTask.NEXT_MEAL, R.string.ai_prompt_next_meal),
    )

    fun isVisible(state: AiUiState): Boolean =
        state.input.isBlank() &&
            !state.sending &&
            state.streamingReply.isBlank() &&
            !state.insightLoading &&
            !state.validationFailed &&
            state.error == null
}

@Composable
fun AiQuickPromptShelf(
    prompts: List<AiQuickPrompt>,
    onPrompt: (AiInsightTask) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        prompts.forEach { prompt ->
            Box(Modifier.defaultMinSize(minHeight = 48.dp), contentAlignment = Alignment.Center) {
                CompactButton(
                    text = stringResource(prompt.labelRes),
                    onClick = { onPrompt(prompt.task) },
                    compact = true,
                    enabled = enabled,
                )
            }
        }
    }
}
