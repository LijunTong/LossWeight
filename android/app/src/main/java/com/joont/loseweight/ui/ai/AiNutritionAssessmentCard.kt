package com.joont.loseweight.ui.ai

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joont.loseweight.R
import com.joont.loseweight.domain.review.NutritionAssessment
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.SoftCard
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Muted
import java.util.Locale

@Composable
fun AiNutritionAssessmentCard(assessment: NutritionAssessment) {
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column {
            Text(
                stringResource(R.string.ai_nutrition_title),
                color = Ink,
                style = AppText.Subtitle,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            AssessmentRow(
                stringResource(R.string.ai_nutrition_effective_days),
                assessment.effectiveDietDays.toString(),
            )
            if (!assessment.dataSufficient) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.ai_nutrition_insufficient),
                    color = Muted,
                    style = AppText.Caption,
                )
                return@Column
            }
            assessment.averageKcal?.let {
                AssessmentRow(
                    stringResource(R.string.ai_nutrition_avg_kcal),
                    kcalLine(it, assessment.calorieDeltaKcal),
                )
            }
            assessment.averageProteinG?.let {
                AssessmentRow(
                    stringResource(R.string.ai_nutrition_avg_protein),
                    gramLine(it, assessment.proteinDeltaG),
                )
            }
            assessment.averageFatG?.let {
                AssessmentRow(
                    stringResource(R.string.ai_nutrition_avg_fat),
                    gramLine(it, assessment.fatDeltaG),
                )
            }
            assessment.averageCarbsG?.let {
                AssessmentRow(
                    stringResource(R.string.ai_nutrition_avg_carbs),
                    gramLine(it, assessment.carbsDeltaG),
                )
            }
            if (assessment.proteinTargetDays != null && assessment.requiredProteinTargetDays != null) {
                AssessmentRow(
                    stringResource(R.string.ai_nutrition_protein_days),
                    "${assessment.proteinTargetDays} / ${assessment.requiredProteinTargetDays}",
                )
            }
        }
    }
}

@Composable
private fun AssessmentRow(label: String, value: String) {
    Spacer(Modifier.height(4.dp))
    Text(
        "$label · $value",
        color = InkSoft,
        style = AppText.Body,
    )
}

private fun kcalLine(value: Double, delta: Double?): String =
    "${value.toInt()} kcal" + (delta?.let { " · ${signed(it.toInt())} kcal" } ?: "")

private fun gramLine(value: Double, delta: Double?): String =
    String.format(Locale.US, "%.1f g", value) +
        (delta?.let { String.format(Locale.US, " · %+.1f g", it) } ?: "")

private fun signed(value: Int): String = if (value > 0) "+$value" else value.toString()
