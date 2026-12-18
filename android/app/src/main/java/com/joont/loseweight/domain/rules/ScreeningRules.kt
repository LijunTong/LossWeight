package com.joont.loseweight.domain.rules

const val SCREENING_RULES_VERSION = "screen-v1"

enum class ScreeningStatus { NOT_STARTED, PASSED, BLOCKED, MANUAL_ONLY }

enum class ScreeningReason(val code: String) {
    AGE_OUT_OF_RANGE("age"),
    PREGNANCY_OR_MEDICAL_NUTRITION("pregnancy_medical_nutrition"),
    EATING_DISORDER("eating_disorder"),
    DIET_TREATMENT_CONDITION("diet_treatment_condition"),
    WEIGHT_AFFECTING_MEDICATION("weight_affecting_medication"),
    OTHER_RECENT_MEDICAL_WARNING("other_medical_warning"),
}

data class ScreeningAnswers(
    val age: Int,
    val pregnancyOrMedicalNutrition: Boolean = false,
    val eatingDisorderHistoryOrCurrent: Boolean = false,
    val dietTreatmentConditionOrSurgery: Boolean = false,
    val weightAffectingMedication: Boolean = false,
    val otherRecentMedicalWarning: Boolean = false,
)

data class ScreeningResult(
    val status: ScreeningStatus,
    val reasons: List<ScreeningReason>,
    val rulesVersion: String = SCREENING_RULES_VERSION,
) {
    val isPassed: Boolean get() = status == ScreeningStatus.PASSED
}

data class SavedScreening(
    val status: ScreeningStatus,
    val reasonCodes: List<String>,
    val rulesVersion: String,
    val completedAtMillis: Long?,
) {
    val isCurrent: Boolean get() = rulesVersion == SCREENING_RULES_VERSION
    fun toResultOrNull(): ScreeningResult? {
        if (!isCurrent || status == ScreeningStatus.NOT_STARTED) return null
        val reasons = reasonCodes.mapNotNull { code -> ScreeningReason.entries.firstOrNull { it.code == code } }
        return ScreeningResult(status, reasons, rulesVersion)
    }
}

object ScreeningRules {
    /** 只返回派生结果与命中类别；调用方不得持久化原始答案。 */
    fun evaluate(answers: ScreeningAnswers): ScreeningResult {
        val hits = buildList {
            if (answers.age < 18 || answers.age >= 65) add(ScreeningReason.AGE_OUT_OF_RANGE)
            if (answers.pregnancyOrMedicalNutrition) add(ScreeningReason.PREGNANCY_OR_MEDICAL_NUTRITION)
            if (answers.eatingDisorderHistoryOrCurrent) add(ScreeningReason.EATING_DISORDER)
            if (answers.dietTreatmentConditionOrSurgery) add(ScreeningReason.DIET_TREATMENT_CONDITION)
            if (answers.weightAffectingMedication) add(ScreeningReason.WEIGHT_AFFECTING_MEDICATION)
            if (answers.otherRecentMedicalWarning) add(ScreeningReason.OTHER_RECENT_MEDICAL_WARNING)
        }
        return if (hits.isEmpty()) {
            ScreeningResult(ScreeningStatus.PASSED, emptyList())
        } else {
            ScreeningResult(ScreeningStatus.BLOCKED, hits)
        }
    }

    fun manualOnly(result: ScreeningResult): ScreeningResult {
        require(result.status == ScreeningStatus.BLOCKED) { "只有筛查命中时才能进入仅记录模式" }
        return result.copy(status = ScreeningStatus.MANUAL_ONLY)
    }

    fun canGeneratePlan(result: ScreeningResult?): Boolean =
        result != null && result.status == ScreeningStatus.PASSED && result.rulesVersion == SCREENING_RULES_VERSION
}
