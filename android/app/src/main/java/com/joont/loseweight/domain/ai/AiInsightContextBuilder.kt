package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.review.NutritionAssessment
import com.joont.loseweight.domain.review.ReviewAdvice
import com.joont.loseweight.domain.review.RuleCode
import com.joont.loseweight.domain.review.WeeklyReviewEvaluator
import com.joont.loseweight.domain.rules.DailyBudgetRules
import com.joont.loseweight.domain.rules.PlanPhaseCalculator
import com.joont.loseweight.domain.rules.WeightReading
import com.joont.loseweight.domain.rules.WeightTrendCalculator
import java.time.LocalDate
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

enum class AiEvidenceKind {
    PLAN,
    TODAY,
    WEIGHT,
    NUTRITION,
    DECISION,
    REVIEW,
}

data class AiEvidenceFact(
    val id: String,
    val kind: AiEvidenceKind,
    val numberValue: Double? = null,
    val flagValue: Boolean? = null,
    val codes: List<String> = emptyList(),
    val observedEpochDay: Long,
)

data class AiInsightPlanFacts(
    val targetKcal: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
    val startEpochDay: Long,
    val reviewDue: Boolean,
)

data class AiInsightTodayFacts(
    val consumedKcal: Int? = null,
    val proteinG: Double? = null,
    val recordedMeals: Set<MealType> = emptySet(),
    val waterMl: Int? = null,
    val exerciseMinutes: Int? = null,
)

data class AiInsightContextInput(
    val plan: AiInsightPlanFacts? = null,
    val today: AiInsightTodayFacts? = null,
    val weightReadings: List<WeightReading> = emptyList(),
    val review: ReviewAdvice? = null,
    val nutritionAssessment: NutritionAssessment? = null,
    val nextStep: NextStepDecision? = null,
    val foodCandidates: AiFoodCandidateBundle? = null,
    val foodCandidatesByMeal: Map<MealType, AiFoodCandidateBundle> = emptyMap(),
)

data class AiInsightContext(
    val task: AiInsightTask,
    val asOfEpochDay: Long,
    val facts: List<AiEvidenceFact>,
    val unavailable: List<String> = emptyList(),
    val nextStep: NextStepDecision? = null,
) {
    fun allowsGeneralAdvice(): Boolean = facts.none { fact ->
        fact.kind == AiEvidenceKind.TODAY ||
            fact.kind == AiEvidenceKind.WEIGHT ||
            fact.id.startsWith("nutrition.avg_") ||
            fact.id == "review.rule_code"
    }

    fun serialize(): AiInsightPromptResult {
        if (facts.size > MAX_FACTS) return AiInsightPromptResult.Failure("事实数量超过上限")
        val root = buildJsonObject {
            put("schema", "ai-facts-v1")
            put("task", task.name)
            put("asOfEpochDay", asOfEpochDay)
            putJsonArray("facts") {
                facts.forEach { fact ->
                    addJsonObject {
                        put("id", fact.id)
                        put("kind", fact.kind.name)
                        fact.numberValue?.let { put("value", it) }
                        fact.flagValue?.let { put("value", it) }
                        if (fact.codes.isNotEmpty()) {
                            putJsonArray("codes") { fact.codes.forEach { add(JsonPrimitive(it)) } }
                        }
                    }
                }
            }
            putJsonArray("unavailable") { unavailable.forEach { add(JsonPrimitive(it)) } }
        }
        val encoded = root.toString()
        if (encoded.length > MAX_CHARS) return AiInsightPromptResult.Failure("事实包超过字符上限")
        return AiInsightPromptResult.Success(encoded)
    }

    companion object {
        const val MAX_FACTS = 40
        const val MAX_CHARS = 6000
    }
}

sealed interface AiInsightPromptResult {
    data class Success(val json: String) : AiInsightPromptResult
    data class Failure(val reason: String) : AiInsightPromptResult
}

object AiInsightContextBuilder {
    fun build(
        input: AiInsightContextInput,
        task: AiInsightTask,
        today: LocalDate,
    ): AiInsightContext {
        val day = today.toEpochDay()
        val facts = linkedMapOf<String, AiEvidenceFact>()
        val unavailable = mutableListOf<String>()
        fun add(fact: AiEvidenceFact) {
            facts.putIfAbsent(fact.id, fact)
        }

        fun addPlanTargets() {
            val plan = input.plan ?: return
            add(number("plan.target.kcal", AiEvidenceKind.PLAN, plan.targetKcal, day))
            add(number("plan.target.protein", AiEvidenceKind.PLAN, plan.proteinG, day))
            add(number("plan.target.fat", AiEvidenceKind.PLAN, plan.fatG, day))
            add(number("plan.target.carbs", AiEvidenceKind.PLAN, plan.carbsG, day))
        }

        fun addToday() {
            val todayFacts = input.today ?: return
            todayFacts.consumedKcal?.let {
                add(number("today.intake.kcal", AiEvidenceKind.TODAY, it, day))
            }
            todayFacts.proteinG?.let {
                add(number("today.intake.protein", AiEvidenceKind.TODAY, it, day))
            }
            val target = input.plan
            if (target != null && todayFacts.consumedKcal != null) {
                val budget = DailyBudgetRules.display(target.targetKcal, todayFacts.consumedKcal)
                add(number("today.remaining.kcal", AiEvidenceKind.TODAY, budget.remainingKcal, day))
                budget.overKcal?.let {
                    add(number("today.over.kcal", AiEvidenceKind.TODAY, it, day))
                }
            }
            if (target != null && todayFacts.proteinG != null) {
                add(
                    number(
                        "today.remaining.protein",
                        AiEvidenceKind.TODAY,
                        (target.proteinG - todayFacts.proteinG).coerceAtLeast(0.0),
                        day,
                    ),
                )
            }
            if (todayFacts.recordedMeals.isNotEmpty()) {
                add(
                    AiEvidenceFact(
                        id = "today.meals",
                        kind = AiEvidenceKind.TODAY,
                        codes = todayFacts.recordedMeals.sortedBy { it.ordinal }.map { it.name },
                        observedEpochDay = day,
                    ),
                )
            }
            todayFacts.waterMl?.let { add(number("today.water.ml", AiEvidenceKind.TODAY, it, day)) }
            todayFacts.exerciseMinutes?.takeIf { it > 0 }?.let {
                add(number("today.exercise.min", AiEvidenceKind.TODAY, it, day))
            }
        }

        fun addWeight() {
            val readings = input.weightReadings.filter { it.weightKg.isFinite() && it.weightKg > 0.0 }
            val latest = readings.maxByOrNull { it.epochDay } ?: run {
                unavailable += "weight.no_records"
                return
            }
            val trend = WeightTrendCalculator.trend(readings, today)
            add(number("weight.latest.kg", AiEvidenceKind.WEIGHT, latest.weightKg, day))
            add(number("weight.latest.epoch_day", AiEvidenceKind.WEIGHT, latest.epochDay, day))
            add(number("weight.weigh_ins_7d", AiEvidenceKind.WEIGHT, trend.recent.validReadings, day))
            add(
                number(
                    "weight.weigh_ins_14d",
                    AiEvidenceKind.WEIGHT,
                    trend.recent.validReadings + trend.prior.validReadings,
                    day,
                ),
            )
            trend.weeklyChangeKg?.let {
                add(number("weight.change_7d.kg", AiEvidenceKind.WEIGHT, it, day))
            }
            WeightTrendCalculator.observedRangeChange(readings, day)?.let {
                add(
                    AiEvidenceFact(
                        id = "weight.change_14d.kg",
                        kind = AiEvidenceKind.WEIGHT,
                        numberValue = it,
                        codes = listOf("OBSERVED_RANGE"),
                        observedEpochDay = day,
                    ),
                )
            }
            add(
                flag(
                    "weight.trend.sufficient",
                    AiEvidenceKind.WEIGHT,
                    trend.hasEnoughForAdjustment,
                    day,
                ),
            )
            add(
                AiEvidenceFact(
                    id = "weight.trend.code",
                    kind = AiEvidenceKind.WEIGHT,
                    codes = listOf(
                        if (trend.hasEnoughForAdjustment) "ENOUGH_FOR_ADJUSTMENT" else "INSUFFICIENT_READINGS",
                    ),
                    observedEpochDay = day,
                ),
            )
            if (!trend.hasEnoughForAdjustment) unavailable += "weight.trend.confirmation"
        }

        fun addNutrition() {
            val assessment = input.nutritionAssessment ?: run {
                unavailable += "nutrition.no_assessment"
                return
            }
            add(
                number(
                    "nutrition.effective_diet_days_14",
                    AiEvidenceKind.NUTRITION,
                    assessment.effectiveDietDays,
                    day,
                ),
            )
            add(
                flag(
                    "nutrition.data_sufficient",
                    AiEvidenceKind.NUTRITION,
                    assessment.dataSufficient,
                    day,
                ),
            )
            if (!assessment.dataSufficient) {
                unavailable += "nutrition.average_unavailable"
                return
            }
            assessment.averageKcal?.let {
                add(number("nutrition.avg_kcal_effective", AiEvidenceKind.NUTRITION, it, day))
            }
            assessment.calorieDeltaKcal?.let {
                add(number("nutrition.kcal_delta_target", AiEvidenceKind.NUTRITION, it, day))
            }
            assessment.averageProteinG?.let {
                add(number("nutrition.avg_protein_effective", AiEvidenceKind.NUTRITION, it, day))
            }
            assessment.averageFatG?.let {
                add(number("nutrition.avg_fat_effective", AiEvidenceKind.NUTRITION, it, day))
            }
            assessment.averageCarbsG?.let {
                add(number("nutrition.avg_carbs_effective", AiEvidenceKind.NUTRITION, it, day))
            }
            assessment.proteinDeltaG?.let {
                add(number("nutrition.protein_delta_target", AiEvidenceKind.NUTRITION, it, day))
            }
            assessment.fatDeltaG?.let {
                add(number("nutrition.fat_delta_target", AiEvidenceKind.NUTRITION, it, day))
            }
            assessment.carbsDeltaG?.let {
                add(number("nutrition.carbs_delta_target", AiEvidenceKind.NUTRITION, it, day))
            }
            assessment.proteinTargetDays?.let {
                add(number("nutrition.protein_target_days", AiEvidenceKind.NUTRITION, it, day))
            }
            assessment.requiredProteinTargetDays?.let {
                add(number("nutrition.required_protein_days", AiEvidenceKind.NUTRITION, it, day))
            }
        }

        fun addReview() {
            val advice = input.review
            input.plan?.let { plan ->
                add(
                    number(
                        "plan.stage.week",
                        AiEvidenceKind.REVIEW,
                        PlanPhaseCalculator.weekFor(plan.startEpochDay, day),
                        day,
                    ),
                )
                add(flag("review.due", AiEvidenceKind.REVIEW, plan.reviewDue, day))
            }
            add(flag("review.available", AiEvidenceKind.REVIEW, advice != null, day))
            if (advice == null) {
                unavailable += "review.not_available"
                return
            }
            add(
                AiEvidenceFact(
                    id = "review.rule_code",
                    kind = AiEvidenceKind.REVIEW,
                    codes = listOf(advice.code.name),
                    observedEpochDay = day,
                ),
            )
            add(
                flag(
                    "review.plan_proposal_exists",
                    AiEvidenceKind.REVIEW,
                    advice.proposal != null,
                    day,
                ),
            )
            add(number("review.effective_diet_days", AiEvidenceKind.REVIEW, advice.evidence.effectiveDietDays, day))
            add(number("review.protein_target_days", AiEvidenceKind.REVIEW, advice.evidence.proteinTargetDays, day))
            advice.evidence.weeklyChangeKg?.let {
                add(number("review.weight_change_kg", AiEvidenceKind.REVIEW, it, day))
            }
        }

        fun addDecision() {
            val decision = input.nextStep ?: run {
                unavailable += "next.no_decision"
                return
            }
            add(
                AiEvidenceFact(
                    id = "next.focus",
                    kind = AiEvidenceKind.DECISION,
                    codes = listOf(decision.focus.name),
                    observedEpochDay = day,
                ),
            )
            add(
                AiEvidenceFact(
                    id = "next.reason_code",
                    kind = AiEvidenceKind.DECISION,
                    codes = listOf(decision.reasonCode),
                    observedEpochDay = day,
                ),
            )
        }

        when (task) {
            AiInsightTask.WEIGHT_TREND -> addWeight()
            AiInsightTask.NEXT_MEAL -> {
                addPlanTargets()
                addToday()
            }
            AiInsightTask.PERIOD_SUMMARY -> {
                addPlanTargets()
                addWeight()
                addNutrition()
                addReview()
            }
            AiInsightTask.STAGE_REVIEW_SUMMARY -> {
                addPlanTargets()
                addNutrition()
                addReview()
            }
            AiInsightTask.NEXT_STEP -> {
                addPlanTargets()
                addNutrition()
                addReview()
                addDecision()
            }
            AiInsightTask.GENERAL_ADVICE -> {
                addPlanTargets()
                addToday()
            }
        }

        return AiInsightContext(
            task = task,
            asOfEpochDay = day,
            facts = facts.values.toList(),
            unavailable = unavailable.distinct(),
            nextStep = input.nextStep.takeIf { task == AiInsightTask.NEXT_STEP },
        )
    }

    private fun number(
        id: String,
        kind: AiEvidenceKind,
        value: Number,
        observedEpochDay: Long,
    ) = AiEvidenceFact(
        id = id,
        kind = kind,
        numberValue = value.toDouble(),
        observedEpochDay = observedEpochDay,
    )

    private fun flag(
        id: String,
        kind: AiEvidenceKind,
        value: Boolean,
        observedEpochDay: Long,
    ) = AiEvidenceFact(
        id = id,
        kind = kind,
        flagValue = value,
        observedEpochDay = observedEpochDay,
    )
}
