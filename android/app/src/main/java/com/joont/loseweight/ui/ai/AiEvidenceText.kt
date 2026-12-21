package com.joont.loseweight.ui.ai

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.joont.loseweight.R
import com.joont.loseweight.domain.model.MealType

@Composable
fun aiEvidenceText(view: AiEvidenceView): String? {
    val label = stringResource(labelRes(view.label))
    val codeParts = mutableListOf<String>()
    for (code in view.codes) {
        codeParts += codeText(code)
    }
    val value = when {
        view.flagValue != null -> stringResource(
            if (view.flagValue) R.string.ai_evidence_yes else R.string.ai_evidence_no,
        )
        codeParts.isNotEmpty() -> codeParts.joinToString("、")
        view.label == AiEvidenceLabel.WEIGHT_LATEST_DAY && view.numberValue != null ->
            java.time.LocalDate.ofEpochDay(view.numberValue.toLong()).toString()
        else -> view.valueText
    }
    return value?.let { "$label · $it" }
}

@StringRes
private fun labelRes(label: AiEvidenceLabel): Int = when (label) {
    AiEvidenceLabel.PLAN_TARGET_KCAL -> R.string.ai_evidence_plan_kcal
    AiEvidenceLabel.PLAN_TARGET_PROTEIN -> R.string.ai_evidence_plan_protein
    AiEvidenceLabel.PLAN_TARGET_FAT -> R.string.ai_evidence_plan_fat
    AiEvidenceLabel.PLAN_TARGET_CARBS -> R.string.ai_evidence_plan_carbs
    AiEvidenceLabel.TODAY_INTAKE_KCAL -> R.string.ai_evidence_today_kcal
    AiEvidenceLabel.TODAY_INTAKE_PROTEIN -> R.string.ai_evidence_today_protein
    AiEvidenceLabel.TODAY_REMAINING_KCAL -> R.string.ai_evidence_remaining_kcal
    AiEvidenceLabel.TODAY_OVER_KCAL -> R.string.ai_evidence_over_kcal
    AiEvidenceLabel.TODAY_REMAINING_PROTEIN -> R.string.ai_evidence_remaining_protein
    AiEvidenceLabel.TODAY_MEALS -> R.string.ai_evidence_today_meals
    AiEvidenceLabel.TODAY_WATER -> R.string.ai_evidence_today_water
    AiEvidenceLabel.TODAY_EXERCISE -> R.string.ai_evidence_today_exercise
    AiEvidenceLabel.WEIGHT_LATEST -> R.string.ai_evidence_weight_latest
    AiEvidenceLabel.WEIGHT_LATEST_DAY -> R.string.ai_evidence_weight_day
    AiEvidenceLabel.WEIGHT_COUNT_7D -> R.string.ai_evidence_weight_count_7d
    AiEvidenceLabel.WEIGHT_COUNT_14D -> R.string.ai_evidence_weight_count_14d
    AiEvidenceLabel.WEIGHT_CHANGE_7D -> R.string.ai_evidence_weight_change_7d
    AiEvidenceLabel.WEIGHT_CHANGE_14D -> R.string.ai_evidence_weight_change_14d
    AiEvidenceLabel.WEIGHT_TREND_SUFFICIENT -> R.string.ai_evidence_weight_sufficient
    AiEvidenceLabel.WEIGHT_TREND_CODE -> R.string.ai_evidence_weight_code
    AiEvidenceLabel.NUTRITION_EFFECTIVE_DAYS -> R.string.ai_evidence_nutrition_days
    AiEvidenceLabel.NUTRITION_SUFFICIENT -> R.string.ai_evidence_nutrition_sufficient
    AiEvidenceLabel.NUTRITION_AVG_KCAL -> R.string.ai_evidence_nutrition_kcal
    AiEvidenceLabel.NUTRITION_KCAL_DELTA -> R.string.ai_evidence_nutrition_kcal_delta
    AiEvidenceLabel.NUTRITION_AVG_PROTEIN -> R.string.ai_evidence_nutrition_protein
    AiEvidenceLabel.NUTRITION_AVG_FAT -> R.string.ai_evidence_nutrition_fat
    AiEvidenceLabel.NUTRITION_AVG_CARBS -> R.string.ai_evidence_nutrition_carbs
    AiEvidenceLabel.NUTRITION_PROTEIN_DELTA -> R.string.ai_evidence_nutrition_protein_delta
    AiEvidenceLabel.NUTRITION_FAT_DELTA -> R.string.ai_evidence_nutrition_fat_delta
    AiEvidenceLabel.NUTRITION_CARBS_DELTA -> R.string.ai_evidence_nutrition_carbs_delta
    AiEvidenceLabel.NUTRITION_PROTEIN_DAYS -> R.string.ai_evidence_protein_days
    AiEvidenceLabel.NUTRITION_REQUIRED_PROTEIN_DAYS -> R.string.ai_evidence_required_protein_days
    AiEvidenceLabel.REVIEW_STAGE_WEEK -> R.string.ai_evidence_stage_week
    AiEvidenceLabel.REVIEW_DUE -> R.string.ai_evidence_review_due
    AiEvidenceLabel.REVIEW_AVAILABLE -> R.string.ai_evidence_review_available
    AiEvidenceLabel.REVIEW_RULE -> R.string.ai_evidence_review_rule
    AiEvidenceLabel.REVIEW_PROPOSAL -> R.string.ai_evidence_review_proposal
    AiEvidenceLabel.REVIEW_EFFECTIVE_DAYS -> R.string.ai_evidence_review_days
    AiEvidenceLabel.REVIEW_PROTEIN_DAYS -> R.string.ai_evidence_review_protein_days
    AiEvidenceLabel.REVIEW_WEIGHT_CHANGE -> R.string.ai_evidence_review_weight_change
    AiEvidenceLabel.NEXT_FOCUS -> R.string.ai_evidence_next_focus
    AiEvidenceLabel.NEXT_REASON -> R.string.ai_evidence_next_reason
}

@Composable
private fun codeText(code: String): String = when (code) {
    MealType.BREAKFAST.name -> stringResource(R.string.meal_breakfast)
    MealType.LUNCH.name -> stringResource(R.string.meal_lunch)
    MealType.DINNER.name -> stringResource(R.string.meal_dinner)
    MealType.SNACK.name -> stringResource(R.string.meal_snack)
    "TRACKING" -> stringResource(R.string.ai_focus_tracking)
    "PLAN_REVIEW" -> stringResource(R.string.ai_focus_plan_review)
    "PROTEIN_FIRST" -> stringResource(R.string.ai_focus_protein_first)
    "ACTIVITY" -> stringResource(R.string.ai_focus_activity)
    "KEEP_RHYTHM" -> stringResource(R.string.ai_focus_keep_rhythm)
    "SAFETY" -> stringResource(R.string.ai_focus_safety)
    "INSUFFICIENT_DIET_DATA", "INSUFFICIENT_DATA" -> stringResource(R.string.ai_reason_insufficient)
    "ON_TRACK", "KEEP_RHYTHM" -> stringResource(R.string.ai_reason_on_track)
    "TOO_FAST" -> stringResource(R.string.ai_reason_too_fast)
    "PLATEAU_WATCH" -> stringResource(R.string.ai_reason_plateau_watch)
    "PLATEAU_CONFIRMED" -> stringResource(R.string.ai_reason_plateau_confirmed)
    "INCREASE_ACTIVITY" -> stringResource(R.string.ai_reason_increase_activity)
    "UNDERWEIGHT" -> stringResource(R.string.ai_reason_underweight)
    "NEEDS_PROFESSIONAL" -> stringResource(R.string.ai_reason_professional)
    "ENOUGH_FOR_ADJUSTMENT" -> stringResource(R.string.ai_reason_enough_data)
    "INSUFFICIENT_READINGS" -> stringResource(R.string.ai_reason_not_enough_readings)
    else -> code
}
