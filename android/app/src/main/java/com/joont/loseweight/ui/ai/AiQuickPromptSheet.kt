package com.joont.loseweight.ui.ai

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joont.loseweight.R
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.photo.PhotoKind
import com.joont.loseweight.domain.rules.MealSuggestionRules
import com.joont.loseweight.ui.AppGlyph
import com.joont.loseweight.ui.AppIcon
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.SoftCard
import com.joont.loseweight.ui.theme.AccentSoft
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.AppShapes
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Line
import com.joont.loseweight.ui.theme.Muted
import com.joont.loseweight.ui.theme.Paper
import com.joont.loseweight.ui.theme.SurfaceSoft
import java.time.LocalTime
import kotlinx.coroutines.delay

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

data class AiMealShortcut(
    @param:StringRes val labelRes: Int,
    val prompt: AiQuickPrompt,
)

object AiQuickPromptRules {
    /**
     * 固定餐次入口沿用现有 [MealSuggestionRules.mealForHour] 的时段：
     * 05–09 早餐、10–13 午餐、14–16 加餐、其余晚餐。
     * 入口只显示三餐文案，14–16 的加餐时段按下一餐显示并发送晚餐问题。
     */
    fun mealShortcutForHour(hour: Int): AiMealShortcut {
        val (labelRes, fullLabelRes) = when (MealSuggestionRules.mealForHour(hour)) {
            MealType.BREAKFAST -> R.string.meal_breakfast to R.string.ai_prompt_meal_breakfast
            MealType.LUNCH -> R.string.meal_lunch to R.string.ai_prompt_meal_lunch
            MealType.DINNER, MealType.SNACK -> R.string.meal_dinner to R.string.ai_prompt_meal_dinner
        }
        val prompt = initialPrompts().first { it.labelRes == fullLabelRes }
        return AiMealShortcut(labelRes, prompt)
    }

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
fun AiAttachmentSheet(
    prompts: List<AiQuickPrompt>,
    hasExistingPhoto: Boolean = false,
    onDismiss: () -> Unit,
    onTakePhoto: (PhotoKind) -> Unit,
    onPickPhoto: (PhotoKind) -> Unit,
    onPrompt: (AiInsightTask, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Paper,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "photo_entry") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text(
                        stringResource(
                            if (hasExistingPhoto) R.string.ai_photo_panel_title_reselect
                            else R.string.ai_photo_panel_title,
                        ),
                        color = Ink,
                        style = AppText.Emphasis,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(
                            if (hasExistingPhoto) R.string.ai_photo_add_subtitle_reselect
                            else R.string.ai_photo_add_subtitle,
                        ),
                        color = Muted,
                        style = AppText.Caption,
                    )
                    Spacer(Modifier.height(14.dp))
                    PhotoTaskRow(
                        glyph = AppGlyph.LABEL,
                        title = stringResource(R.string.ai_photo_label_title),
                        description = stringResource(R.string.ai_photo_label_row_hint),
                        takeContentDescription = stringResource(R.string.ai_photo_take_label_cd),
                        pickContentDescription = stringResource(R.string.ai_photo_pick_label_cd),
                        onTake = { onTakePhoto(PhotoKind.NUTRITION_LABEL) },
                        onPick = { onPickPhoto(PhotoKind.NUTRITION_LABEL) },
                    )
                    Spacer(Modifier.height(8.dp))
                    PhotoTaskRow(
                        glyph = AppGlyph.PHOTO,
                        title = stringResource(R.string.ai_photo_dish_title),
                        description = stringResource(R.string.ai_photo_dish_row_hint),
                        takeContentDescription = stringResource(R.string.ai_photo_take_dish_cd),
                        pickContentDescription = stringResource(R.string.ai_photo_pick_dish_cd),
                        onTake = { onTakePhoto(PhotoKind.DISH_PHOTO) },
                        onPick = { onPickPhoto(PhotoKind.DISH_PHOTO) },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.ai_photo_source_privacy),
                        color = Muted,
                        style = AppText.Caption,
                    )
                    if (prompts.isNotEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        HorizontalDivider(thickness = 1.dp, color = Line)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            stringResource(R.string.ai_photo_prompts_heading),
                            color = Ink,
                            style = AppText.Title,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            if (prompts.isNotEmpty()) {
                item(key = "quick_prompts") {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        AiAttachmentQuickPrompts(prompts, onPrompt)
                    }
                }
            }
        }
    }
}

/**
 * 「＋」面板的固定快捷区：只展示当前时段对应的一个餐次入口，
 * 其余快捷问题默认收起，由用户通过「展开 / 收起」手动切换。
 */
@Composable
internal fun AiAttachmentQuickPrompts(
    prompts: List<AiQuickPrompt>,
    onPrompt: (AiInsightTask, String) -> Unit,
    nowHour: () -> Int = { LocalTime.now().hour },
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val hour by produceState(initialValue = nowHour()) {
        while (true) {
            delay(30_000)
            value = nowHour()
        }
    }
    val mealShortcut = AiQuickPromptRules.mealShortcutForHour(hour)
    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.ai_quick_group_today),
            color = InkSoft,
            style = AppText.Label,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        QuickMealShortcutItem(mealShortcut, onPrompt)
        Spacer(Modifier.height(8.dp))
        QuickPromptFoldToggle(
            expanded = expanded,
            onToggle = { expanded = !expanded },
        )
        if (expanded) {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AiQuickPromptGroup.entries.forEach { group ->
                    val groupPrompts = prompts.filter { it.group == group }
                    if (groupPrompts.isNotEmpty()) {
                        QuickPromptGroupHeader(group)
                        AiQuickPromptGrid(groupPrompts, onPrompt)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickMealShortcutItem(
    shortcut: AiMealShortcut,
    onPrompt: (AiInsightTask, String) -> Unit,
) {
    val label = stringResource(shortcut.labelRes)
    val sentText = stringResource(shortcut.prompt.promptRes)
    val shape = AppShapes.CardInset
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(SurfaceSoft)
            .border(1.dp, Line, shape)
            .clickable(role = Role.Button) { onPrompt(shortcut.prompt.task, sentText) }
            .padding(horizontal = 11.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(AppGlyph.MEAL, Amber, Modifier.size(18.dp), 1.8.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            color = Ink,
            style = AppText.Body,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun QuickPromptFoldToggle(
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val shape = AppShapes.Control
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(
                if (expanded) R.string.ai_photo_more_prompts_collapse
                else R.string.ai_photo_more_prompts_expand,
            ),
            color = Ink,
            style = AppText.Body,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(4.dp))
        AppIcon(
            AppGlyph.CHEVRON_DOWN,
            Amber,
            Modifier.size(16.dp).rotate(if (expanded) 180f else 0f),
            1.8.dp,
        )
    }
}

@Composable
private fun PhotoTaskRow(
    glyph: AppGlyph,
    title: String,
    description: String,
    takeContentDescription: String,
    pickContentDescription: String,
    onTake: () -> Unit,
    onPick: () -> Unit,
) {
    val singleColumnActions = LocalDensity.current.fontScale >= 1.4f
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.CardInset,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (singleColumnActions) {
            PhotoTaskHeading(glyph, title, description)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhotoTaskButton(
                    text = stringResource(R.string.ai_photo_source_camera),
                    contentDescription = takeContentDescription,
                    onClick = onTake,
                    modifier = Modifier.weight(1f),
                )
                PhotoTaskButton(
                    text = stringResource(R.string.ai_photo_source_gallery),
                    contentDescription = pickContentDescription,
                    onClick = onPick,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    PhotoTaskHeading(glyph, title, description)
                }
                Spacer(Modifier.width(6.dp))
                PhotoTaskButton(
                    text = stringResource(R.string.ai_photo_source_camera),
                    contentDescription = takeContentDescription,
                    onClick = onTake,
                )
                Spacer(Modifier.width(6.dp))
                PhotoTaskButton(
                    text = stringResource(R.string.ai_photo_source_gallery),
                    contentDescription = pickContentDescription,
                    onClick = onPick,
                )
            }
        }
    }
}

@Composable
private fun PhotoTaskHeading(glyph: AppGlyph, title: String, description: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(AccentSoft),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(glyph, Amber, Modifier.size(18.dp), 1.8.dp)
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, style = AppText.Body, fontWeight = FontWeight.SemiBold)
            Text(description, color = Muted, style = AppText.Caption)
        }
    }
}

@Composable
private fun PhotoTaskButton(
    text: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = AppShapes.Control
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 52.dp)
            .clip(shape)
            .background(SurfaceSoft)
            .border(1.dp, Line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription }
            .padding(horizontal = 11.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = Ink,
            style = AppText.Body,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
internal fun AiQuickPromptGrid(
    prompts: List<AiQuickPrompt>,
    onPrompt: (AiInsightTask, String) -> Unit,
) {
    val singleColumn = LocalDensity.current.fontScale >= 1.4f
    val rows = if (singleColumn) prompts.map(::listOf) else prompts.chunked(2)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { prompt ->
                    QuickPromptGridItem(prompt, onPrompt, Modifier.weight(1f))
                }
                if (!singleColumn && row.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuickPromptGridItem(
    prompt: AiQuickPrompt,
    onPrompt: (AiInsightTask, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(prompt.labelRes)
    val sentText = stringResource(prompt.promptRes)
    val shape = AppShapes.CardInset
    Row(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(SurfaceSoft)
            .border(1.dp, Line, shape)
            .clickable(role = Role.Button) { onPrompt(prompt.task, sentText) }
            .padding(horizontal = 11.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(promptGroupGlyph(prompt.group), Amber, Modifier.size(18.dp), 1.8.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            color = Ink,
            style = AppText.Body,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun promptGroupGlyph(group: AiQuickPromptGroup): AppGlyph = when (group) {
    AiQuickPromptGroup.TODAY -> AppGlyph.MEAL
    AiQuickPromptGroup.PROGRESS -> AppGlyph.TREND
    AiQuickPromptGroup.ACTION -> AppGlyph.LEAF
}

@Composable
internal fun AiQuickPromptList(
    prompts: List<AiQuickPrompt>,
    onPrompt: (AiInsightTask, String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") {
            Column {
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
            }
        }
        AiQuickPromptGroup.entries.forEach { group ->
            val groupPrompts = prompts.filter { it.group == group }
            if (groupPrompts.isNotEmpty()) {
                item(key = "group_${group.name}") { QuickPromptGroupHeader(group) }
                item(key = "grid_${group.name}") { AiQuickPromptGrid(groupPrompts, onPrompt) }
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
