package com.joont.loseweight.data.backup

import com.joont.loseweight.domain.model.ActivityLevel
import com.joont.loseweight.domain.ai.AiUserPreferences
import com.joont.loseweight.domain.model.EnergySex
import com.joont.loseweight.domain.model.ExerciseIntensity
import com.joont.loseweight.domain.model.FoodIcon
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.review.RuleCode
import com.joont.loseweight.domain.reminder.ReminderSchedule
import com.joont.loseweight.domain.rules.ScreeningStatus
import com.joont.loseweight.domain.rules.StoredRecordLimits
import com.joont.loseweight.data.diagnostics.DiagnosticLogPolicy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** 值域、枚举、唯一键和引用一致性均为恢复前检查；日志允许引用已删除食物，因为展示使用快照。 */
object BackupValidator {
    private val reminderKinds = listOf("BREAKFAST", "LUNCH", "DINNER", "WEIGHT", "WATER", "WAIST", "WEEKLY")
    private const val RECORD_INVALID = "备份中的记录不一致或超出允许范围，未导入。"

    private fun validDay(day: Long) = day in -100_000L..100_000L
    private fun validTime(time: Long) = time in 1L..4_102_444_800_000L

    fun validate(p: BackupPayload): String? {
        val settings = p.settings
        if (settings.displayName.length > 20 || settings.waterGoalMl !in 500..5000 || settings.waterServingMl !in 50..1000 || settings.stepGoal !in 1000..50000 || settings.exerciseGoalMinutes !in 5..300) return RECORD_INVALID
        if (settings.aiPreferencesJson.length > AiUserPreferences.MAX_STORED_JSON_LENGTH) return RECORD_INVALID
        if (settings.diagnosticLogRetentionDays !in DiagnosticLogPolicy.retentionDayOptions) return RECORD_INVALID
        for (kind in reminderKinds) {
            val minutes = settings.reminderMinutes(kind)
            if (minutes !in 0..1439) return RECORD_INVALID
            if (settings.isReminderEnabled(kind) && !ReminderSchedule.isAllowed(minutes)) return RECORD_INVALID
        }

        p.profile?.let { profile ->
            if (profile.id != 1 || profile.ageYears !in 1..120 || !profile.heightCm.isFinite() || profile.heightCm !in 100.0..250.0) return RECORD_INVALID
            if (!profile.startWeightKg.isFinite() || profile.startWeightKg !in 20.0..500.0 || !profile.currentWeightGoalKg.isFinite() || profile.currentWeightGoalKg !in 20.0..500.0) return RECORD_INVALID
            if (profile.sexForEnergy !in EnergySex.entries.map { it.name } || profile.activityLevel !in ActivityLevel.entries.map { it.name } || !validTime(profile.updatedAtMillis)) return RECORD_INVALID
        }
        p.screening?.let { s ->
            if (s.id != 1 || s.status !in listOf(ScreeningStatus.PASSED.name, ScreeningStatus.BLOCKED.name, ScreeningStatus.MANUAL_ONLY.name) || s.rulesVersion.isBlank() || s.rulesVersion.length > 64 || s.reasonCodes.length > 2000) return RECORD_INVALID
            if (s.completedAtMillis != null && !validTime(s.completedAtMillis)) return RECORD_INVALID
        }
        p.consent?.let { c ->
            if (c.id != 1 || c.privacyPolicyVersion.isBlank() || c.privacyPolicyVersion.length > 100 || c.userNoticeVersion.isBlank() || c.userNoticeVersion.length > 100 || !validTime(c.acceptedAtMillis)) return RECORD_INVALID
        }

        val planIds = HashSet<String>()
        p.plans.forEach { plan ->
            if (plan.id.isBlank() || plan.id.length > 100 || !planIds.add(plan.id)) return RECORD_INVALID
            if (plan.status !in setOf("ACTIVE", "SUPERSEDED", "COMPLETED", "PAUSED") || plan.durationWeeks !in 1..52) return RECORD_INVALID
            if (!validDay(plan.startEpochDay) || !validDay(plan.effectiveFromEpochDay) || !validTime(plan.createdAtMillis) || !validTime(plan.updatedAtMillis)) return RECORD_INVALID
            if (!plan.bmrKcal.isFinite() || plan.bmrKcal !in 0.0..100_000.0 || !plan.tdeeKcal.isFinite() || plan.tdeeKcal !in 0.0..100_000.0 || !plan.deficitKcal.isFinite() || plan.deficitKcal !in 0.0..100_000.0) return RECORD_INVALID
            if (plan.targetKcal !in 800..10_000 || plan.proteinG !in 0..1000 || plan.fatG !in 0..1000 || plan.carbsG !in 0..1000 || plan.formulaVersion.isBlank() || plan.formulaVersion.length > 100) return RECORD_INVALID
        }
        if (p.plans.count { it.status == "ACTIVE" } > 1) return RECORD_INVALID
        for (plan in p.plans) if (plan.parentPlanId != null && (plan.parentPlanId == plan.id || plan.parentPlanId !in planIds)) return RECORD_INVALID
        if (p.plans.any { it.status == "ACTIVE" } && p.profile == null) return RECORD_INVALID
        if (p.plans.any { it.status == "ACTIVE" } && p.screening?.status != ScreeningStatus.PASSED.name) return RECORD_INVALID

        val adjustmentIds = HashSet<String>()
        val ruleNames = RuleCode.entries.map { it.name }
        p.planAdjustments.forEach { a ->
            if (a.id.isBlank() || a.id.length > 100 || !adjustmentIds.add(a.id)) return RECORD_INVALID
            if (a.fromPlanId !in planIds || (a.toPlanId != null && a.toPlanId !in planIds)) return RECORD_INVALID
            if (!validDay(a.evaluatedOnEpochDay) || !validTime(a.createdAtMillis) || (a.decidedAtMillis != null && !validTime(a.decidedAtMillis))) return RECORD_INVALID
            if (a.ruleCode !in ruleNames || a.status !in setOf("PROPOSED", "ACCEPTED", "DECLINED", "EXPIRED") || a.deltaKcal !in -1000..1000) return RECORD_INVALID
            if (a.recommendation.length > 10_000 || a.evidenceJson.length > 100_000 || (a.userNote?.length ?: 0) > 2000) return RECORD_INVALID
            if (runCatching { Json.parseToJsonElement(a.evidenceJson) as? JsonObject }.getOrNull() == null) return RECORD_INVALID
        }

        val customFoodIds = HashSet<String>()
        p.customFoods.forEach { f ->
            if (f.id.isBlank() || f.id.length > 100 || !customFoodIds.add(f.id) || f.isBuiltin) return RECORD_INVALID
            if (!StoredRecordLimits.isValidFoodName(f.name) || f.aliases.length > 2000 || f.category.isBlank() || f.category.length > StoredRecordLimits.MAX_FOOD_CATEGORY || (f.source?.length ?: 0) > StoredRecordLimits.MAX_SOURCE || (f.sourceVersion?.length ?: 0) > StoredRecordLimits.MAX_SOURCE_VERSION) return RECORD_INVALID
            if (!StoredRecordLimits.isValidStoredFoodNutrition(f.kcalPer100g, f.proteinPer100g, f.fatPer100g, f.carbsPer100g)) return RECORD_INVALID
            if (!validTime(f.createdAtMillis) || !validTime(f.updatedAtMillis) || FoodIcon.entries.none { it.name == f.icon }) return RECORD_INVALID
        }
        val portionIds = HashSet<String>()
        p.customPortions.forEach { portion ->
            if (portion.id.isBlank() || portion.id.length > 100 || !portionIds.add(portion.id) || portion.foodId !in customFoodIds) return RECORD_INVALID
            if (!StoredRecordLimits.isValidPortionLabel(portion.label) || !portion.grams.isFinite() || portion.grams !in StoredRecordLimits.PORTION_GRAMS) return RECORD_INVALID
        }
        val favoriteIds = HashSet<String>()
        p.favoriteFoods.forEach { fav ->
            if (fav.foodId.isBlank() || fav.foodId.length > 100 || !favoriteIds.add(fav.foodId) || !validTime(fav.createdAtMillis)) return RECORD_INVALID
        }
        val recipeIds = HashSet<String>()
        p.recipeComponents.forEach { component ->
            if (component.id.isBlank() || component.id.length > 100 || !recipeIds.add(component.id)) return RECORD_INVALID
            if (component.dishFoodId !in customFoodIds || !StoredRecordLimits.isValidFoodName(component.nameSnapshot)) return RECORD_INVALID
            if (!component.grams.isFinite() || component.grams !in StoredRecordLimits.RECIPE_COMPONENT_GRAMS || component.sortOrder < 0) return RECORD_INVALID
            if (component.source !in setOf("LOCAL_DATABASE", "LOCAL_COMPOSITION", "AI_ESTIMATE")) return RECORD_INVALID
            if ((component.ingredientFoodId?.length ?: 0) > 100 || (component.sourceVersion?.length ?: 0) > StoredRecordLimits.MAX_RECIPE_SOURCE_VERSION) return RECORD_INVALID
        }

        val mealNames = MealType.entries.map { it.name }
        val entryIds = HashSet<String>()
        p.foodEntries.forEach { e ->
            if (e.id.isBlank() || e.id.length > 100 || !entryIds.add(e.id) || !validDay(e.loggedEpochDay)) return RECORD_INVALID
            if (e.mealType !in mealNames || !StoredRecordLimits.isValidFoodName(e.nameSnapshot) || !e.grams.isFinite() || e.grams !in StoredRecordLimits.ENTRY_GRAMS) return RECORD_INVALID
            if (!StoredRecordLimits.isValidEntryNutrition(e.kcal, e.proteinG, e.fatG, e.carbsG)) return RECORD_INVALID
            if ((e.foodId?.length ?: 0) > 100 || (e.source?.length ?: 0) > StoredRecordLimits.MAX_SOURCE || (e.portionLabel?.length ?: 0) > StoredRecordLimits.MAX_PORTION_LABEL || (e.note?.length ?: 0) > StoredRecordLimits.MAX_NOTE || !validTime(e.loggedAtMillis) || !validTime(e.createdAtMillis) || !validTime(e.updatedAtMillis)) return RECORD_INVALID
        }

        val exerciseIds = HashSet<String>()
        val intensityNames = ExerciseIntensity.entries.map { it.name }
        p.exerciseEntries.forEach { e ->
            if (e.id.isBlank() || e.id.length > 100 || !exerciseIds.add(e.id) || !validDay(e.loggedEpochDay)) return RECORD_INVALID
            if ((e.exerciseTypeId?.length ?: 0) > 100 || !StoredRecordLimits.isValidFoodName(e.nameSnapshot) || e.durationMin !in StoredRecordLimits.EXERCISE_DURATION_MIN || e.intensity !in intensityNames) return RECORD_INVALID
            if (!e.met.isFinite() || e.met !in StoredRecordLimits.EXERCISE_MET || !e.weightSnapshotKg.isFinite() || (e.weightSnapshotKg != 0.0 && e.weightSnapshotKg !in StoredRecordLimits.WEIGHT_KG) || e.kcalEstimated !in StoredRecordLimits.EXERCISE_KCAL || (e.note?.length ?: 0) > StoredRecordLimits.MAX_NOTE) return RECORD_INVALID
            if (!validTime(e.loggedAtMillis) || !validTime(e.createdAtMillis) || !validTime(e.updatedAtMillis)) return RECORD_INVALID
        }

        val stepDays = HashSet<Long>()
        p.dailySteps.forEach { d ->
            if (!validDay(d.epochDay) || !stepDays.add(d.epochDay) || d.steps !in 0..200_000 || d.source.length > 50 || !validTime(d.updatedAtMillis)) return RECORD_INVALID
        }
        val weightIds = HashSet<String>()
        val weightDays = HashSet<Long>()
        p.weightEntries.forEach { w ->
            if (w.id.isBlank() || w.id.length > 100 || !weightIds.add(w.id) || !validDay(w.epochDay) || !weightDays.add(w.epochDay)) return RECORD_INVALID
            if (!w.weightKg.isFinite() || w.weightKg !in StoredRecordLimits.WEIGHT_KG || (w.note?.length ?: 0) > StoredRecordLimits.MAX_NOTE || !validTime(w.measuredAtMillis) || !validTime(w.createdAtMillis) || !validTime(w.updatedAtMillis)) return RECORD_INVALID
        }
        val waistIds = HashSet<String>()
        val waistDays = HashSet<Long>()
        p.waistEntries.forEach { w ->
            if (w.id.isBlank() || w.id.length > 100 || !waistIds.add(w.id) || !validDay(w.epochDay) || !waistDays.add(w.epochDay) || !w.waistCm.isFinite() || w.waistCm !in 30.0..300.0 || !validTime(w.createdAtMillis) || !validTime(w.updatedAtMillis)) return RECORD_INVALID
        }
        val waterIds = HashSet<String>()
        p.waterEntries.forEach { w ->
            if (w.id.isBlank() || w.id.length > 100 || !waterIds.add(w.id) || !validDay(w.epochDay) || w.amountMl !in StoredRecordLimits.WATER_ML || !validTime(w.loggedAtMillis)) return RECORD_INVALID
        }
        return null
    }
}
