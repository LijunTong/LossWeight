package com.joont.loseweight.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joont.loseweight.R
import com.joont.loseweight.data.local.PlanEntity
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.suggestion.DailySuggestion
import com.joont.loseweight.domain.suggestion.DailySuggestionInput
import com.joont.loseweight.domain.suggestion.DailySuggestionKind
import com.joont.loseweight.domain.suggestion.DailySuggestions
import com.joont.loseweight.domain.suggestion.LoggedExercise
import com.joont.loseweight.ui.theme.AccentSoft
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.AppSpacing
import com.joont.loseweight.ui.theme.Bg
import com.joont.loseweight.ui.theme.Faint
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Line
import com.joont.loseweight.ui.theme.Muted

internal fun todaySuggestionInput(s: AppUiState, plan: PlanEntity?): DailySuggestionInput {
    val epochDay = s.today.toEpochDay()
    val entries = s.entries.filter { it.loggedEpochDay == epochDay }
    val exercises = s.exercises.filter { it.loggedEpochDay == epochDay }
    val mainMealTypes = setOf(MealType.BREAKFAST.name, MealType.LUNCH.name, MealType.DINNER.name)
    return DailySuggestionInput(
        planActive = plan != null,
        targetKcal = plan?.targetKcal ?: 0,
        consumedKcal = entries.sumOf { it.kcal },
        proteinTargetG = plan?.proteinG ?: 0,
        foodEntryCount = entries.size,
        loggedMainMealCount = entries.map { it.mealType }.filter { it in mainMealTypes }.toSet().size,
        proteinG = entries.sumOf { it.proteinG },
        waterMl = s.water.filter { it.epochDay == epochDay }.sumOf { it.amountMl },
        waterGoalMl = s.prefs.waterGoalMl,
        steps = s.steps.firstOrNull { it.epochDay == epochDay }?.steps ?: 0,
        stepGoal = s.prefs.stepGoal,
        exerciseMinutes = exercises.sumOf { it.durationMin },
        exerciseGoalMinutes = s.prefs.exerciseGoalMinutes,
        loggedExercises = exercises.map { LoggedExercise(it.exerciseTypeId, it.nameSnapshot, it.durationMin) },
    )
}

internal fun todaySuggestions(s: AppUiState, plan: PlanEntity?): List<DailySuggestion> =
    DailySuggestions.evaluate(todaySuggestionInput(s, plan))

@Composable
internal fun TodaySuggestionCard(suggestions: List<DailySuggestion>, onClick: () -> Unit) {
    val primary = suggestions.firstOrNull() ?: return
    val exercise = suggestions.firstOrNull { it.kind == DailySuggestionKind.EXERCISE }
        ?.takeIf { it != primary }
    SoftCard(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        onClick = onClick,
        contentPadding = PaddingValues(start = 16.dp, end = 12.dp, top = 13.dp, bottom = 13.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    primary.title,
                    color = Ink,
                    style = AppText.Subtitle,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    primary.action,
                    color = Muted,
                    style = AppText.Body,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (exercise != null) {
                    Spacer(Modifier.height(10.dp))
                    BoxedDivider()
                    Spacer(Modifier.height(9.dp))
                    Text(
                        stringResource(R.string.suggestion_exercise_label),
                        color = Amber,
                        style = AppText.Label,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        exercise.title,
                        color = Ink,
                        style = AppText.Body,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        exercise.action,
                        color = Muted,
                        style = AppText.Body,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            AppIcon(AppGlyph.CHEVRON_RIGHT, Faint, Modifier.padding(top = 4.dp).size(16.dp), 2.dp)
        }
    }
}

@Composable
internal fun SuggestionScreen(
    s: AppUiState,
    plan: PlanEntity?,
    onBack: () -> Unit,
    onAskAi: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val suggestions = todaySuggestions(s, plan)
    val primary = suggestions.firstOrNull()
    val askAiPrompt = primary?.let {
        stringResource(R.string.suggestion_ask_ai_prompt, it.title, it.action)
    }
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        DetailPageHeader(stringResource(R.string.suggestion_page_title), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.PageHorizontal),
        ) {
            Spacer(Modifier.height(4.dp))
            if (primary != null) {
                SoftCard(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = AccentSoft,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Text(
                        stringResource(R.string.suggestion_primary_label),
                        color = Amber,
                        style = AppText.Label,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(primary.title, color = Ink, style = AppText.Emphasis, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(7.dp))
                    Text(primary.action, color = Ink, style = AppText.Body)
                    Spacer(Modifier.height(12.dp))
                    BoxedDivider()
                    Spacer(Modifier.height(8.dp))
                    Text(primary.basis, color = InkSoft, style = AppText.Caption)
                }
                val more = suggestions.drop(1)
                if (more.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    PageSectionHeader(stringResource(R.string.suggestion_more_heading))
                    more.forEachIndexed { index, suggestion ->
                        if (index > 0) Spacer(Modifier.height(10.dp))
                        SoftCard(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            Text(suggestion.title, color = Ink, style = AppText.Subtitle, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(5.dp))
                            Text(suggestion.action, color = Ink, style = AppText.Body)
                            Spacer(Modifier.height(9.dp))
                            Text(suggestion.basis, color = Muted, style = AppText.Caption)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                SoftCard(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    onClick = { askAiPrompt?.let(onAskAi) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(AppGlyph.AI, Amber, Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            stringResource(R.string.suggestion_ask_ai),
                            color = Ink,
                            style = AppText.Subtitle,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        AppIcon(AppGlyph.CHEVRON_RIGHT, Faint, Modifier.size(16.dp), 2.dp)
                    }
                }
            }
            Spacer(Modifier.height(AppSpacing.DetailBottom))
        }
    }
}

@Composable
private fun BoxedDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp).background(Line.copy(alpha = 0.55f)),
    )
}
