package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiEvidenceFact
import com.joont.loseweight.domain.review.NutritionAssessment
import java.util.Locale

enum class AiEvidenceLabel {
    PLAN_TARGET_KCAL,
    PLAN_TARGET_PROTEIN,
    PLAN_TARGET_FAT,
    PLAN_TARGET_CARBS,
    TODAY_INTAKE_KCAL,
    TODAY_INTAKE_PROTEIN,
    TODAY_REMAINING_KCAL,
    TODAY_OVER_KCAL,
    TODAY_REMAINING_PROTEIN,
    TODAY_MEALS,
    TODAY_WATER,
    TODAY_EXERCISE,
    WEIGHT_LATEST,
    WEIGHT_LATEST_DAY,
    WEIGHT_COUNT_7D,
    WEIGHT_COUNT_14D,
    WEIGHT_CHANGE_7D,
    WEIGHT_CHANGE_14D,
    WEIGHT_TREND_SUFFICIENT,
    WEIGHT_TREND_CODE,
    NUTRITION_EFFECTIVE_DAYS,
    NUTRITION_SUFFICIENT,
    NUTRITION_AVG_KCAL,
    NUTRITION_KCAL_DELTA,
    NUTRITION_AVG_PROTEIN,
    NUTRITION_AVG_FAT,
    NUTRITION_AVG_CARBS,
    NUTRITION_PROTEIN_DELTA,
    NUTRITION_FAT_DELTA,
    NUTRITION_CARBS_DELTA,
    NUTRITION_PROTEIN_DAYS,
    NUTRITION_REQUIRED_PROTEIN_DAYS,
    REVIEW_STAGE_WEEK,
    REVIEW_DUE,
    REVIEW_AVAILABLE,
    REVIEW_RULE,
    REVIEW_PROPOSAL,
    REVIEW_EFFECTIVE_DAYS,
    REVIEW_PROTEIN_DAYS,
    REVIEW_WEIGHT_CHANGE,
    NEXT_FOCUS,
    NEXT_REASON,
}

enum class AiEvidenceUnit {
    KCAL,
    GRAM,
    KG,
    MINUTE,
    MILLILITER,
    COUNT,
    DAY,
    EPOCH_DAY,
}

data class AiEvidenceView(
    val label: AiEvidenceLabel,
    val numberValue: Double? = null,
    val flagValue: Boolean? = null,
    val codes: List<String> = emptyList(),
    val unit: AiEvidenceUnit? = null,
) {
    val valueText: String?
        get() = when {
            numberValue != null && unit != null -> when (unit) {
                AiEvidenceUnit.COUNT, AiEvidenceUnit.MINUTE, AiEvidenceUnit.MILLILITER, AiEvidenceUnit.DAY ->
                    "${numberValue.toInt()} ${unit.name.lowercase()}"
                AiEvidenceUnit.EPOCH_DAY -> numberValue.toInt().toString()
                AiEvidenceUnit.KG -> "${one(numberValue)} kg"
                AiEvidenceUnit.GRAM -> "${one(numberValue)} g"
                AiEvidenceUnit.KCAL -> "${numberValue.toInt()} kcal"
            }
            codes.isNotEmpty() -> codes.joinToString(", ")
            flagValue != null -> flagValue.toString()
            else -> null
        }

    private fun one(value: Double): String = String.format(Locale.US, "%.1f", value)
}

object AiInsightPresentation {
    fun assessmentFromEvidence(evidence: List<AiEvidenceFact>): NutritionAssessment? {
        val byId = evidence.associateBy { it.id }
        val effective = byId["nutrition.effective_diet_days_14"]?.numberValue?.toInt() ?: return null
        val sufficient = byId["nutrition.data_sufficient"]?.flagValue ?: return null
        fun number(id: String): Double? = byId[id]?.numberValue
        return NutritionAssessment(
            effectiveDietDays = effective,
            dataSufficient = sufficient,
            averageKcal = if (sufficient) number("nutrition.avg_kcal_effective") else null,
            averageProteinG = if (sufficient) number("nutrition.avg_protein_effective") else null,
            averageFatG = if (sufficient) number("nutrition.avg_fat_effective") else null,
            averageCarbsG = if (sufficient) number("nutrition.avg_carbs_effective") else null,
            calorieDeltaKcal = if (sufficient) number("nutrition.kcal_delta_target") else null,
            proteinDeltaG = if (sufficient) number("nutrition.protein_delta_target") else null,
            fatDeltaG = if (sufficient) number("nutrition.fat_delta_target") else null,
            carbsDeltaG = if (sufficient) number("nutrition.carbs_delta_target") else null,
            proteinTargetDays = if (sufficient) number("nutrition.protein_target_days")?.toInt() else null,
            requiredProteinTargetDays = if (sufficient) number("nutrition.required_protein_days")?.toInt() else null,
        )
    }

    fun evidenceView(fact: AiEvidenceFact): AiEvidenceView? {
        val mapping = when (fact.id) {
            "plan.target.kcal" -> AiEvidenceLabel.PLAN_TARGET_KCAL to AiEvidenceUnit.KCAL
            "plan.target.protein" -> AiEvidenceLabel.PLAN_TARGET_PROTEIN to AiEvidenceUnit.GRAM
            "plan.target.fat" -> AiEvidenceLabel.PLAN_TARGET_FAT to AiEvidenceUnit.GRAM
            "plan.target.carbs" -> AiEvidenceLabel.PLAN_TARGET_CARBS to AiEvidenceUnit.GRAM
            "today.intake.kcal" -> AiEvidenceLabel.TODAY_INTAKE_KCAL to AiEvidenceUnit.KCAL
            "today.intake.protein" -> AiEvidenceLabel.TODAY_INTAKE_PROTEIN to AiEvidenceUnit.GRAM
            "today.remaining.kcal" -> AiEvidenceLabel.TODAY_REMAINING_KCAL to AiEvidenceUnit.KCAL
            "today.over.kcal" -> AiEvidenceLabel.TODAY_OVER_KCAL to AiEvidenceUnit.KCAL
            "today.remaining.protein" -> AiEvidenceLabel.TODAY_REMAINING_PROTEIN to AiEvidenceUnit.GRAM
            "today.meals" -> AiEvidenceLabel.TODAY_MEALS to null
            "today.water.ml" -> AiEvidenceLabel.TODAY_WATER to AiEvidenceUnit.MILLILITER
            "today.exercise.min" -> AiEvidenceLabel.TODAY_EXERCISE to AiEvidenceUnit.MINUTE
            "weight.latest.kg" -> AiEvidenceLabel.WEIGHT_LATEST to AiEvidenceUnit.KG
            "weight.latest.epoch_day" -> AiEvidenceLabel.WEIGHT_LATEST_DAY to AiEvidenceUnit.EPOCH_DAY
            "weight.weigh_ins_7d" -> AiEvidenceLabel.WEIGHT_COUNT_7D to AiEvidenceUnit.COUNT
            "weight.weigh_ins_14d" -> AiEvidenceLabel.WEIGHT_COUNT_14D to AiEvidenceUnit.COUNT
            "weight.change_7d.kg" -> AiEvidenceLabel.WEIGHT_CHANGE_7D to AiEvidenceUnit.KG
            "weight.change_14d.kg" -> AiEvidenceLabel.WEIGHT_CHANGE_14D to AiEvidenceUnit.KG
            "weight.trend.sufficient" -> AiEvidenceLabel.WEIGHT_TREND_SUFFICIENT to null
            "weight.trend.code" -> AiEvidenceLabel.WEIGHT_TREND_CODE to null
            "nutrition.effective_diet_days_14" -> AiEvidenceLabel.NUTRITION_EFFECTIVE_DAYS to AiEvidenceUnit.DAY
            "nutrition.data_sufficient" -> AiEvidenceLabel.NUTRITION_SUFFICIENT to null
            "nutrition.avg_kcal_effective" -> AiEvidenceLabel.NUTRITION_AVG_KCAL to AiEvidenceUnit.KCAL
            "nutrition.kcal_delta_target" -> AiEvidenceLabel.NUTRITION_KCAL_DELTA to AiEvidenceUnit.KCAL
            "nutrition.avg_protein_effective" -> AiEvidenceLabel.NUTRITION_AVG_PROTEIN to AiEvidenceUnit.GRAM
            "nutrition.avg_fat_effective" -> AiEvidenceLabel.NUTRITION_AVG_FAT to AiEvidenceUnit.GRAM
            "nutrition.avg_carbs_effective" -> AiEvidenceLabel.NUTRITION_AVG_CARBS to AiEvidenceUnit.GRAM
            "nutrition.protein_delta_target" -> AiEvidenceLabel.NUTRITION_PROTEIN_DELTA to AiEvidenceUnit.GRAM
            "nutrition.fat_delta_target" -> AiEvidenceLabel.NUTRITION_FAT_DELTA to AiEvidenceUnit.GRAM
            "nutrition.carbs_delta_target" -> AiEvidenceLabel.NUTRITION_CARBS_DELTA to AiEvidenceUnit.GRAM
            "nutrition.protein_target_days" -> AiEvidenceLabel.NUTRITION_PROTEIN_DAYS to AiEvidenceUnit.DAY
            "nutrition.required_protein_days" -> AiEvidenceLabel.NUTRITION_REQUIRED_PROTEIN_DAYS to AiEvidenceUnit.DAY
            "plan.stage.week" -> AiEvidenceLabel.REVIEW_STAGE_WEEK to AiEvidenceUnit.COUNT
            "review.due" -> AiEvidenceLabel.REVIEW_DUE to null
            "review.available" -> AiEvidenceLabel.REVIEW_AVAILABLE to null
            "review.rule_code" -> AiEvidenceLabel.REVIEW_RULE to null
            "review.plan_proposal_exists" -> AiEvidenceLabel.REVIEW_PROPOSAL to null
            "review.effective_diet_days" -> AiEvidenceLabel.REVIEW_EFFECTIVE_DAYS to AiEvidenceUnit.DAY
            "review.protein_target_days" -> AiEvidenceLabel.REVIEW_PROTEIN_DAYS to AiEvidenceUnit.DAY
            "review.weight_change_kg" -> AiEvidenceLabel.REVIEW_WEIGHT_CHANGE to AiEvidenceUnit.KG
            "next.focus" -> AiEvidenceLabel.NEXT_FOCUS to null
            "next.reason_code" -> AiEvidenceLabel.NEXT_REASON to null
            else -> return null
        }
        return AiEvidenceView(
            label = mapping.first,
            numberValue = fact.numberValue,
            flagValue = fact.flagValue,
            codes = fact.codes,
            unit = mapping.second,
        )
    }
}
