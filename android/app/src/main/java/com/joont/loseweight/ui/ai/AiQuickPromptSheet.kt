package com.joont.loseweight.ui.ai

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joont.loseweight.R
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.ui.AppGlyph
import com.joont.loseweight.ui.AppIcon
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.SoftCard
import com.joont.loseweight.ui.theme.AppShapes
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Muted
import com.joont.loseweight.ui.theme.Paper

data class AiQuickPrompt(
    val task: AiInsightTask,
    @param:StringRes val labelRes: Int,
    @param:StringRes val promptRes: Int = labelRes,
)

object AiQuickPromptRules {
    fun initialPrompts(): List<AiQuickPrompt> = listOf(
        AiQuickPrompt(AiInsightTask.NEXT_STEP, R.string.ai_prompt_next_step),
        AiQuickPrompt(AiInsightTask.PERIOD_SUMMARY, R.string.ai_prompt_period_summary),
        AiQuickPrompt(AiInsightTask.WEIGHT_TREND, R.string.ai_prompt_weight_trend),
        AiQuickPrompt(AiInsightTask.NEXT_MEAL, R.string.ai_prompt_meal_breakfast),
        AiQuickPrompt(AiInsightTask.NEXT_MEAL, R.string.ai_prompt_meal_lunch),
        AiQuickPrompt(AiInsightTask.NEXT_MEAL, R.string.ai_prompt_meal_dinner),
        AiQuickPrompt(
            AiInsightTask.STAGE_REVIEW_SUMMARY,
            R.string.ai_prompt_stage_review,
            R.string.ai_prompt_stage_review_send,
        ),
        AiQuickPrompt(
            AiInsightTask.NEXT_STEP,
            R.string.ai_prompt_diet_habits,
            R.string.ai_prompt_diet_habits_send,
        ),
        AiQuickPrompt(
            AiInsightTask.NEXT_STEP,
            R.string.ai_prompt_nutrition_gaps,
            R.string.ai_prompt_nutrition_gaps_send,
        ),
        AiQuickPrompt(
            AiInsightTask.NEXT_MEAL,
            R.string.ai_prompt_today_remaining,
            R.string.ai_prompt_today_remaining_send,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiQuickPromptSheet(
    prompts: List<AiQuickPrompt>,
    onDismiss: () -> Unit,
    onPrompt: (AiInsightTask, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Paper,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        AiQuickPromptList(prompts, onPrompt)
    }
}

@Composable
internal fun AiQuickPromptList(
    prompts: List<AiQuickPrompt>,
    onPrompt: (AiInsightTask, String) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text("想让 AI 帮你看什么？", color = Ink, style = AppText.Emphasis, fontWeight = FontWeight.Bold)
        Text(
            "选择后会结合任务所需的本机记录进行分析。",
            color = Muted,
            style = AppText.Caption,
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(prompts, key = { "${it.task.name}|${it.labelRes}" }) { prompt ->
                val label = stringResource(prompt.labelRes)
                val sentText = stringResource(prompt.promptRes)
                SoftCard(
                    modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) {
                        onPrompt(prompt.task, sentText)
                    },
                    shape = AppShapes.CardInset,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                label,
                                color = Ink,
                                style = AppText.Body,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (prompt.promptRes != prompt.labelRes) {
                                Text(
                                    sentText,
                                    color = InkSoft,
                                    style = AppText.Caption,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        AppIcon(AppGlyph.CHEVRON_RIGHT, Muted, Modifier.size(16.dp), 1.8.dp)
                    }
                }
            }
        }
    }
}
