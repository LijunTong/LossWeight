package com.joont.loseweight.ui.ai

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joont.loseweight.R
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.ui.AppGlyph
import com.joont.loseweight.ui.AppIcon
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.SoftCard
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.AppShapes
import com.joont.loseweight.ui.theme.Hairline
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Muted
import com.joont.loseweight.ui.theme.Paper

enum class AiQuickPromptGroup(@param:StringRes val labelRes: Int) {
    TODAY(R.string.ai_quick_group_today),
    PROGRESS(R.string.ai_quick_group_progress),
    ACTION(R.string.ai_quick_group_action),
}

data class AiQuickPrompt(
    val task: AiInsightTask,
    @param:StringRes val labelRes: Int,
    val group: AiQuickPromptGroup,
    @param:StringRes val promptRes: Int = labelRes,
)

object AiQuickPromptRules {
    fun initialPrompts(): List<AiQuickPrompt> = listOf(
        AiQuickPrompt(
            task = AiInsightTask.NEXT_MEAL,
            labelRes = R.string.ai_prompt_today_remaining,
            group = AiQuickPromptGroup.TODAY,
            promptRes = R.string.ai_prompt_today_remaining_send,
        ),
        AiQuickPrompt(
            task = AiInsightTask.NEXT_MEAL,
            labelRes = R.string.ai_prompt_meal_breakfast,
            group = AiQuickPromptGroup.TODAY,
            promptRes = R.string.ai_prompt_meal_breakfast_send,
        ),
        AiQuickPrompt(
            task = AiInsightTask.NEXT_MEAL,
            labelRes = R.string.ai_prompt_meal_lunch,
            group = AiQuickPromptGroup.TODAY,
            promptRes = R.string.ai_prompt_meal_lunch_send,
        ),
        AiQuickPrompt(
            task = AiInsightTask.NEXT_MEAL,
            labelRes = R.string.ai_prompt_meal_dinner,
            group = AiQuickPromptGroup.TODAY,
            promptRes = R.string.ai_prompt_meal_dinner_send,
        ),
        AiQuickPrompt(
            task = AiInsightTask.WEIGHT_TREND,
            labelRes = R.string.ai_prompt_weight_trend,
            group = AiQuickPromptGroup.PROGRESS,
            promptRes = R.string.ai_prompt_weight_trend_send,
        ),
        AiQuickPrompt(
            task = AiInsightTask.STAGE_REVIEW_SUMMARY,
            labelRes = R.string.ai_prompt_stage_review,
            group = AiQuickPromptGroup.PROGRESS,
            promptRes = R.string.ai_prompt_stage_review_send,
        ),
        AiQuickPrompt(
            task = AiInsightTask.NEXT_STEP,
            labelRes = R.string.ai_prompt_nutrition_gaps,
            group = AiQuickPromptGroup.PROGRESS,
            promptRes = R.string.ai_prompt_nutrition_gaps_send,
        ),
        AiQuickPrompt(
            task = AiInsightTask.NEXT_STEP,
            labelRes = R.string.ai_prompt_next_step,
            group = AiQuickPromptGroup.ACTION,
            promptRes = R.string.ai_prompt_next_step_send,
        ),
        AiQuickPrompt(
            task = AiInsightTask.GENERAL_ADVICE,
            labelRes = R.string.ai_prompt_water,
            group = AiQuickPromptGroup.ACTION,
            promptRes = R.string.ai_prompt_water_send,
        ),
        AiQuickPrompt(
            task = AiInsightTask.GENERAL_ADVICE,
            labelRes = R.string.ai_prompt_exercise,
            group = AiQuickPromptGroup.ACTION,
            promptRes = R.string.ai_prompt_exercise_send,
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
        Text(
            stringResource(R.string.ai_quick_prompt_title),
            color = Ink,
            style = AppText.Emphasis,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.ai_quick_prompt_subtitle),
            color = Muted,
            style = AppText.Caption,
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(top = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            AiQuickPromptGroup.entries.forEach { group ->
                val groupPrompts = prompts.filter { it.group == group }
                if (groupPrompts.isNotEmpty()) {
                    item(key = "group_${group.name}") {
                        QuickPromptGroupHeader(group)
                    }
                    item(key = "card_${group.name}") {
                        QuickPromptGroupCard(groupPrompts, onPrompt)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPromptGroupHeader(group: AiQuickPromptGroup) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(Amber))
        Spacer(Modifier.width(7.dp))
        Text(
            stringResource(group.labelRes),
            color = InkSoft,
            style = AppText.Label,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun QuickPromptGroupCard(
    prompts: List<AiQuickPrompt>,
    onPrompt: (AiInsightTask, String) -> Unit,
) {
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.CardInset,
        contentPadding = PaddingValues(0.dp),
    ) {
        prompts.forEachIndexed { index, prompt ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 1.dp,
                    color = Hairline,
                )
            }
            QuickPromptRow(prompt, onPrompt)
        }
    }
}

@Composable
private fun QuickPromptRow(
    prompt: AiQuickPrompt,
    onPrompt: (AiInsightTask, String) -> Unit,
) {
    val label = stringResource(prompt.labelRes)
    val sentText = stringResource(prompt.promptRes)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable(role = Role.Button) { onPrompt(prompt.task, sentText) }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                label,
                color = Ink,
                style = AppText.Title,
                fontWeight = FontWeight.SemiBold,
            )
            if (prompt.promptRes != prompt.labelRes) {
                Text(
                    sentText,
                    color = InkSoft,
                    style = AppText.Caption,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        AppIcon(AppGlyph.CHEVRON_RIGHT, Muted, Modifier.size(16.dp), 1.8.dp)
    }
}
