package com.joont.loseweight.data

import android.content.Context
import androidx.room.withTransaction
import com.joont.loseweight.data.backup.BackupRepository
import com.joont.loseweight.data.ai.AiKeyVault
import com.joont.loseweight.data.ai.AiPhotoPreviewStore
import com.joont.loseweight.data.local.AppDatabase
import com.joont.loseweight.data.local.DailyStepsEntity
import com.joont.loseweight.data.local.ExerciseCatalogEntity
import com.joont.loseweight.data.local.ExerciseEntryEntity
import com.joont.loseweight.data.local.FoodEntryEntity
import com.joont.loseweight.data.local.FoodItemEntity
import com.joont.loseweight.data.local.FoodPortionEntity
import com.joont.loseweight.data.local.MetaEntity
import com.joont.loseweight.data.local.PlanAdjustmentEntity
import com.joont.loseweight.data.local.PlanEntity
import com.joont.loseweight.data.local.ScreeningStateEntity
import com.joont.loseweight.data.local.UserProfileEntity
import com.joont.loseweight.data.reminder.ReminderScheduler
import com.joont.loseweight.data.reminder.OnboardingReminderOutcome
import com.joont.loseweight.domain.model.ActivityLevel
import com.joont.loseweight.domain.model.DailyTargets
import com.joont.loseweight.domain.model.EnergySex
import com.joont.loseweight.domain.model.ExerciseIntensity
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.model.NutritionSnapshot
import com.joont.loseweight.domain.model.PlanInput
import com.joont.loseweight.domain.model.PlanOutcome
import com.joont.loseweight.domain.review.PlanAdjustmentPolicy
import com.joont.loseweight.domain.review.ReviewAdvice
import com.joont.loseweight.domain.review.RuleCode
import com.joont.loseweight.domain.rules.CustomFoodDraft
import com.joont.loseweight.domain.rules.CustomFoodRules
import com.joont.loseweight.domain.rules.CustomFoodValidation
import com.joont.loseweight.domain.model.FoodIcon
import com.joont.loseweight.domain.rules.EnergyPlanCalculator
import com.joont.loseweight.domain.rules.ExerciseCatalog
import com.joont.loseweight.domain.rules.ExerciseCalculator
import com.joont.loseweight.domain.rules.FoodEntryEditRules
import com.joont.loseweight.domain.rules.FoodEntryEditValidation
import com.joont.loseweight.domain.rules.SCREENING_RULES_VERSION
import com.joont.loseweight.domain.rules.ScreeningResult
import com.joont.loseweight.domain.rules.ScreeningRules
import com.joont.loseweight.domain.rules.ScreeningStatus
import com.joont.loseweight.domain.rules.StepCounterReading
import com.joont.loseweight.domain.rules.SystemStepCalculator
import com.joont.loseweight.domain.rules.WeightTrendCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.security.MessageDigest
import java.time.LocalDate
import java.util.UUID

const val PRIVACY_VERSION = "privacy-2026.12-ai-6"
const val USER_NOTICE_VERSION = "notice-2026.12-ai-5"
const val POLICY_EFFECTIVE_DATE = "2026-12-22"
data class ReviewSaveResult(val id: String, val status: String)
data class FoodBatchItem(val foodId: String, val grams: Double, val portionLabel: String? = null)
private class AdjustmentStateConflictException : Exception()

internal fun planInputForReset(profile: UserProfileEntity, latestWeightKg: Double?): PlanInput? {
    val sex = runCatching { EnergySex.valueOf(profile.sexForEnergy) }.getOrNull() ?: return null
    val activity = runCatching { ActivityLevel.valueOf(profile.activityLevel) }.getOrNull() ?: return null
    val weight = latestWeightKg?.takeIf { it.isFinite() && it > 0.0 } ?: profile.startWeightKg
    return PlanInput(
        age = profile.ageYears,
        heightCm = profile.heightCm,
        weightKg = weight,
        goalWeightKg = profile.currentWeightGoalKg,
        sex = sex,
        activity = activity,
    )
}

@Serializable private data class SeedPortion(val id: String, val label: String, val grams: Double, val sortOrder: Int = 0, val isDefault: Boolean = false)
@Serializable private data class SeedFood(
    val id: String, val name: String, val aliases: List<String> = emptyList(), val category: String,
    val kcalPer100g: Double, val proteinPer100g: Double, val fatPer100g: Double, val carbsPer100g: Double,
    val portions: List<SeedPortion> = emptyList(),
    val source: String? = null, val sourceVersion: String? = null,
    val icon: String = FoodIcon.OTHER.name,
)
@Serializable private data class SeedFoodsFile(val version: String, val items: List<SeedFood>)
@Serializable private data class SeedManifest(val version: String, val count: Int, val sha256: String, val source: String, val license: String)

/**
 * 本地数据的唯一写入口：负责演示种子导入、日志快照和事务。
 * 这里不实现第二套健康公式；能量、宏量与计划调整全部委托给 domain。
 */
class HealthRepository(
    private val context: Context,
    val db: AppDatabase,
    val settings: SettingsStore,
    private val stepCounterStore: StepCounterStore,
    private val aiKeyVault: AiKeyVault,
    private val aiPhotoPreviewStore: AiPhotoPreviewStore,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val reminderScheduler = ReminderScheduler(context)
    val backup: BackupRepository = BackupRepository(context.applicationContext, db, settings, aiPhotoPreviewStore)
    private val metaDao get() = db.metaDao()
    val profileFlow get() = db.profileDao().observe()
    val screeningFlow get() = db.screeningDao().observe()
    val consentFlow get() = db.consentDao().observe()
    val plansFlow get() = db.planDao().observeAll()
    val adjustmentsFlow get() = db.planAdjustmentDao().observeAll()
    val foodsFlow get() = db.foodDao().observeAvailable()
    val favoritesFlow get() = db.foodDao().observeFavorites()
    val foodUsageFlow get() = db.foodEntryDao().observeUsageSummary()
    /** 观察范围覆盖全部历史，补录任意过去日期后当日与趋势都能立即收到更新。 */
    private val historyStartEpochDay get() = Long.MIN_VALUE
    val entriesFlow get() = db.foodEntryDao().observeRange(historyStartEpochDay, Long.MAX_VALUE)
    val exercisesFlow get() = db.exerciseDao().observeRange(historyStartEpochDay, Long.MAX_VALUE)
    val catalogFlow get() = db.exerciseDao().observeCatalog()
    val weightsFlow get() = db.weightDao().observeAll()
    val waistFlow get() = db.bodyMetricDao().observeWaist()
    val waterFlow get() = db.bodyMetricDao().observeWater(historyStartEpochDay, Long.MAX_VALUE)
    val stepsFlow get() = db.bodyMetricDao().observeSteps(historyStartEpochDay, Long.MAX_VALUE)

    suspend fun initialize() = withContext(Dispatchers.IO) {
        importDemoFoodsIfNeeded()
        seedExerciseCatalogIfNeeded()
        reminderScheduler.sync(settings.current())
    }
    suspend fun syncReminders() = withContext(Dispatchers.IO) { reminderScheduler.sync(settings.current()) }
    /** 只启用用户明确勾选并授权的类别，保存后立即同步调度；返回测试通知是否实际发出。 */
    suspend fun enableOnboardingReminders(kinds: Set<String>): OnboardingReminderOutcome = withContext(Dispatchers.IO) {
        settings.enableReminders(kinds)
        reminderScheduler.sync(settings.current())
        if (reminderScheduler.showTestReminder()) OnboardingReminderOutcome.TEST_SHOWN else OnboardingReminderOutcome.TEST_NOT_SHOWN
    }

    private suspend fun importDemoFoodsIfNeeded() {
        val manifestText = context.assets.open("food/manifest.json").bufferedReader().use { it.readText() }
        val foodsText = context.assets.open("food/foods_v1.json").bufferedReader().use { it.readText() }
        val manifest = json.decodeFromString<SeedManifest>(manifestText)
        val foods = json.decodeFromString<SeedFoodsFile>(foodsText)
        val hash = MessageDigest.getInstance("SHA-256").digest(foodsText.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        require(hash.equals(manifest.sha256, ignoreCase = true)) { "食物种子数据校验失败" }
        require(foods.items.size == manifest.count && foods.version == manifest.version) { "食物种子数据版本不一致" }
        require(foods.items.all { it.id.isNotBlank() && it.name.isNotBlank() && it.kcalPer100g >= 0 && it.kcalPer100g < 2000 &&
            it.proteinPer100g >= 0 && it.fatPer100g >= 0 && it.carbsPer100g >= 0 && it.portions.all { p -> p.grams > 0 } &&
            FoodIcon.entries.any { icon -> icon.name == it.icon } }) { "食物种子数据字段无效" }
        require(foods.items.map { it.id }.distinct().size == foods.items.size) { "食物种子数据 id 重复" }
        if (metaDao.get(SEED_VERSION_KEY) == manifest.version) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existingRows = db.foodDao().getAllItems().associateBy { it.id }
            val incomingIds = foods.items.map { it.id }.toSet()
            // 用户改过的内置食物已转为自己维护的条目，后续升级食物库时不再覆盖它。
            val editedBuiltinIds = incomingIds.filter { existingRows[it]?.isBuiltin == false }.toSet()
            val entities = foods.items.filter { it.id !in editedBuiltinIds }.map { item ->
                FoodItemEntity(
                    id = item.id, name = item.name, aliases = item.aliases.joinToString("|"), category = item.category,
                    kcalPer100g = item.kcalPer100g, proteinPer100g = item.proteinPer100g,
                    fatPer100g = item.fatPer100g, carbsPer100g = item.carbsPer100g,
                    isBuiltin = true, isArchived = false,
                    source = item.source ?: manifest.source,
                    sourceVersion = item.sourceVersion ?: manifest.version,
                    createdAtMillis = existingRows[item.id]?.createdAtMillis ?: now, updatedAtMillis = now,
                    icon = FoodIcon.fromStored(item.icon).name,
                )
            }
            db.foodDao().upsertItems(entities)
            val ids = entities.map { it.id }
            db.foodDao().deletePortions(ids)
            db.foodDao().upsertPortions(foods.items.filter { it.id !in editedBuiltinIds }.flatMap { item ->
                item.portions.map { p -> FoodPortionEntity(p.id, item.id, p.label, p.grams, p.sortOrder, p.isDefault) }
            })
            val removedBuiltinIds = existingRows.values
                .filter { it.isBuiltin && it.id !in incomingIds }
                .map { it.id }
            if (removedBuiltinIds.isNotEmpty()) db.foodDao().deleteItems(removedBuiltinIds)
            metaDao.put(MetaEntity(SEED_VERSION_KEY, manifest.version))
            metaDao.put(MetaEntity("seed_food_sha256", manifest.sha256))
            metaDao.put(MetaEntity("seed_food_count", manifest.count.toString()))
            metaDao.put(MetaEntity("seed_food_license", manifest.license))
        }
    }

    private suspend fun seedExerciseCatalogIfNeeded() {
        if (metaDao.get("exercise_catalog_version") == ExerciseCatalog.VERSION) return
        // 演示 MET 值，仅用于运动消耗估算；正式版须换成可追溯来源。
        db.exerciseDao().upsertCatalog(ExerciseCatalog.types.map {
            ExerciseCatalogEntity(
                it.id, it.name, it.met, it.category,
                true,
                if (it.id == ExerciseCatalog.OTHER_ID) ExerciseCatalog.MANUAL_SOURCE_VERSION else ExerciseCatalog.VERSION,
            )
        })
        metaDao.put(MetaEntity("exercise_catalog_version", ExerciseCatalog.VERSION))
    }

    suspend fun acceptConsent(nowMillis: Long) = db.consentDao().save(
        com.joont.loseweight.data.local.ConsentStateEntity(privacyPolicyVersion = PRIVACY_VERSION, userNoticeVersion = USER_NOTICE_VERSION, acceptedAtMillis = nowMillis),
    )
    suspend fun saveScreening(result: ScreeningResult, nowMillis: Long) = db.withTransaction {
        db.screeningDao().save(ScreeningStateEntity(
            status = result.status.name, reasonCodes = result.reasons.joinToString(",") { it.code },
            rulesVersion = result.rulesVersion, completedAtMillis = nowMillis,
        ))
        // 重做筛查命中风险时立即停用现有计划；历史行保留，不可再用于生成预算。
        if (result.status != ScreeningStatus.PASSED) {
            db.planDao().getActive()?.let { db.planDao().updateStatusIfCurrent(it.id, "ACTIVE", "SUPERSEDED", nowMillis) }
        }
    }
    suspend fun enterManualOnly(nowMillis: Long): Boolean {
        val saved = db.screeningDao().get() ?: return false
        val current = com.joont.loseweight.domain.rules.SavedScreening(
            saved.status.let { runCatching { ScreeningStatus.valueOf(it) }.getOrDefault(ScreeningStatus.NOT_STARTED) },
            saved.reasonCodes.split(",").filter { it.isNotBlank() }, saved.rulesVersion, saved.completedAtMillis,
        ).toResultOrNull() ?: return false
        if (current.status != ScreeningStatus.BLOCKED) return false
        val manual = ScreeningRules.manualOnly(current)
        db.screeningDao().save(ScreeningStateEntity(status = manual.status.name, reasonCodes = manual.reasons.joinToString(",") { it.code }, rulesVersion = manual.rulesVersion, completedAtMillis = nowMillis))
        db.profileDao().get()?.let { db.profileDao().save(it.copy(updatedAtMillis = nowMillis)) }
        // 仅记录模式也保存档案，但不创建 plan 行。
        return true
    }

    /** 返回 null 表示计划已生成；否则为安全拒绝原因。调用方必须先在 UI 展示，不得绕过。 */
    suspend fun createInitialPlan(input: PlanInput, name: String, targets: DailyTargets, startEpochDay: Long, nowMillis: Long): String? {
        val error = db.withTransaction {
            val saved = db.screeningDao().get() ?: return@withTransaction "请先完成健康筛查。"
            val screening = com.joont.loseweight.domain.rules.SavedScreening(
                saved.status.let { runCatching { ScreeningStatus.valueOf(it) }.getOrDefault(ScreeningStatus.NOT_STARTED) },
                saved.reasonCodes.split(",").filter { it.isNotBlank() }, saved.rulesVersion, saved.completedAtMillis,
            ).toResultOrNull()
            if (!ScreeningRules.canGeneratePlan(screening)) return@withTransaction "健康筛查未通过，不能生成减脂计划。"
            val recalculated = EnergyPlanCalculator.evaluate(input, screeningPassed = true)
            val eligible = recalculated as? PlanOutcome.Eligible
                ?: return@withTransaction (recalculated as PlanOutcome.Rejected).message
            // 只接受与领域计算结果一致的目标，避免 UI 传入被篡改的数值。
            if (eligible.targets != targets) return@withTransaction "预算与当前档案不一致，请重新评估。"
            val planId = UUID.randomUUID().toString()
            db.planDao().getActive()?.let { active ->
                if (db.planDao().updateStatusIfCurrent(active.id, "ACTIVE", "SUPERSEDED", nowMillis) != 1) {
                    return@withTransaction "当前计划状态已变化，请重试。"
                }
            }
            db.profileDao().save(UserProfileEntity(
                1, input.age, input.heightCm, input.sex.name, input.activity.name,
                input.weightKg, input.goalWeightKg, nowMillis,
            ))
            if (db.weightDao().getByDay(startEpochDay.toLong()) == null) {
                db.weightDao().upsert(com.joont.loseweight.data.local.WeightEntryEntity(
                    UUID.randomUUID().toString(), startEpochDay, input.weightKg, nowMillis, null, nowMillis, nowMillis,
                ))
            }
            db.planDao().insert(PlanEntity(
                id = planId, status = "ACTIVE", startEpochDay = startEpochDay, durationWeeks = 12,
                bmrKcal = targets.bmrKcal, tdeeKcal = targets.tdeeKcal, deficitKcal = targets.deficitKcal,
                targetKcal = targets.kcal, proteinG = targets.proteinG, fatG = targets.fatG, carbsG = targets.carbsG,
                formulaVersion = targets.formulaVersion, parentPlanId = null, createdAtMillis = nowMillis,
                updatedAtMillis = nowMillis, effectiveFromEpochDay = startEpochDay,
            ))
            metaDao.put(MetaEntity("goal_weight_kg", input.goalWeightKg.toString()))
            null
        }
        if (error == null && name.isNotBlank()) settings.saveDisplayName(name)
        return error
    }

    /** 结束当前计划，按当前档案和最新体重从今天重新生成 12 周计划；历史日志保留。 */
    suspend fun resetPlan(today: LocalDate, nowMillis: Long): String? = db.withTransaction {
        val saved = db.screeningDao().get() ?: return@withTransaction "请先完成健康筛查。"
        val screening = com.joont.loseweight.domain.rules.SavedScreening(
            saved.status.let { runCatching { ScreeningStatus.valueOf(it) }.getOrDefault(ScreeningStatus.NOT_STARTED) },
            saved.reasonCodes.split(",").filter { it.isNotBlank() }, saved.rulesVersion, saved.completedAtMillis,
        ).toResultOrNull()
        if (!ScreeningRules.canGeneratePlan(screening)) return@withTransaction "健康筛查未通过，不能重新生成减脂计划。"
        val old = db.planDao().getActive() ?: return@withTransaction "当前没有可重置的计划。"
        val profile = db.profileDao().get() ?: return@withTransaction "还没有身体档案，不能重新计算计划。"
        val input = planInputForReset(profile, db.weightDao().getLatest()?.weightKg)
            ?: return@withTransaction "身体档案信息不完整，请先调整档案。"
        val outcome = EnergyPlanCalculator.evaluate(input, screeningPassed = true)
        val targets = (outcome as? PlanOutcome.Eligible)?.targets
            ?: return@withTransaction (outcome as PlanOutcome.Rejected).message
        if (db.planDao().updateStatusIfCurrent(old.id, "ACTIVE", "SUPERSEDED", nowMillis) != 1) {
            return@withTransaction "当前计划状态已变化，请重试。"
        }
            db.profileDao().save(profile.copy(startWeightKg = input.weightKg, updatedAtMillis = nowMillis))
            db.planDao().insert(PlanEntity(
                id = UUID.randomUUID().toString(),
                status = "ACTIVE",
                startEpochDay = today.toEpochDay(),
                durationWeeks = 12,
                bmrKcal = targets.bmrKcal,
                tdeeKcal = targets.tdeeKcal,
                deficitKcal = targets.deficitKcal,
                targetKcal = targets.kcal,
                proteinG = targets.proteinG,
                fatG = targets.fatG,
                carbsG = targets.carbsG,
                formulaVersion = targets.formulaVersion,
                parentPlanId = old.id,
                createdAtMillis = nowMillis,
                updatedAtMillis = nowMillis,
                effectiveFromEpochDay = today.toEpochDay(),
            ))
            metaDao.put(MetaEntity("goal_weight_kg", input.goalWeightKg.toString()))
        null
    }

    /** 修改档案后重新估算；若预算改变，旧 ACTIVE 结束并插入从明天生效的新计划。 */
    suspend fun revisePlan(
        input: PlanInput,
        targets: DailyTargets,
        today: LocalDate,
        nowMillis: Long,
        confirmedAnomaly: Boolean = false,
    ): String? {
        return db.withTransaction {
            val saved = db.screeningDao().get() ?: return@withTransaction "请先完成健康筛查。"
            val screening = com.joont.loseweight.domain.rules.SavedScreening(
                saved.status.let { runCatching { ScreeningStatus.valueOf(it) }.getOrDefault(ScreeningStatus.NOT_STARTED) },
                saved.reasonCodes.split(",").filter { it.isNotBlank() }, saved.rulesVersion, saved.completedAtMillis,
            ).toResultOrNull()
            if (!ScreeningRules.canGeneratePlan(screening)) return@withTransaction "健康筛查未通过，不能重新计算计划。"
            val outcome = EnergyPlanCalculator.evaluate(input, screeningPassed = true)
            val eligible = outcome as? PlanOutcome.Eligible
                ?: return@withTransaction (outcome as PlanOutcome.Rejected).message
            if (eligible.targets != targets) return@withTransaction "预算与当前档案不一致，请重新评估。"
            val old = db.planDao().getActive() ?: return@withTransaction "当前没有可调整的计划。"
            val effective = maxOf(today.toEpochDay() + 1, old.effectiveFromEpochDay)
            val latest = db.weightDao().getLatest()
            val incoming = com.joont.loseweight.domain.rules.NutritionCalculator.round1(input.weightKg)
            val changesWeight = latest == null ||
                com.joont.loseweight.domain.rules.NutritionCalculator.round1(latest.weightKg) != incoming
            if (changesWeight && !confirmedAnomaly) {
                val existingToday = db.weightDao().getByDay(today.toEpochDay())
                val previous = db.weightDao().getAll()
                    .filter { it.id != existingToday?.id }
                    .maxByOrNull { it.epochDay }
                if (WeightTrendCalculator.needsAnomalyConfirmation(incoming, previous?.weightKg, previous == null)) {
                    return@withTransaction "这次体重与最近记录相差超过 3 kg。请确认是真实读数后再保存。"
                }
            }
            val targetsChanged = old.targetKcal != targets.kcal || old.proteinG != targets.proteinG ||
                old.fatG != targets.fatG || old.carbsG != targets.carbsG ||
                old.formulaVersion != targets.formulaVersion
            if (targetsChanged && db.planDao().updateStatusIfCurrent(old.id, "ACTIVE", "SUPERSEDED", nowMillis) != 1) {
                return@withTransaction "当前生效计划已变化，请重新查看后再试。"
            }
            db.profileDao().save(UserProfileEntity(
                1, input.age, input.heightCm, input.sex.name, input.activity.name,
                input.weightKg, input.goalWeightKg, nowMillis,
            ))
            // 档案里改了当前体重时同步到今天的体重记录，趋势图与档案值保持一致；
            // 未改体重则不新增，避免只改年龄/目标也凭空生成一条记录。
            if (changesWeight) {
                saveWeight(today.toEpochDay(), input.weightKg, nowMillis, confirmedAnomaly = true)
            }
            if (!targetsChanged) return@withTransaction null
            db.planDao().insert(PlanEntity(
                UUID.randomUUID().toString(), "ACTIVE", old.startEpochDay, old.durationWeeks,
                targets.bmrKcal, targets.tdeeKcal, targets.deficitKcal, targets.kcal, targets.proteinG,
                targets.fatG, targets.carbsG, targets.formulaVersion, old.id, nowMillis, nowMillis, effective,
            ))
            null
        }
    }

    suspend fun addFoodEntry(
        entryId: String,
        foodId: String,
        grams: Double,
        meal: String,
        day: Long,
        nowMillis: Long,
        portionLabel: String?,
        loggedAtMillis: Long = nowMillis,
    ): String? {
        if (!grams.isFinite() || grams !in 1.0..2000.0) return "份量需在 1–2000 克之间。"
        val item = db.foodDao().getItem(foodId) ?: return "食物不存在或已下架。"
        if (item.isArchived) return "该食物已归档，不能再添加。"
        val kcal = com.joont.loseweight.domain.rules.NutritionCalculator.forEntry(
            item.kcalPer100g, item.proteinPer100g, item.fatPer100g, item.carbsPer100g, grams,
        )
        db.foodEntryDao().upsert(FoodEntryEntity(
            entryId, day, meal, item.id, item.name, grams, kcal.kcal,
            kcal.proteinG, kcal.fatG, kcal.carbsG, portionLabel, null, loggedAtMillis, nowMillis, nowMillis,
            source = item.source,
        ))
        return null
    }

    /** 多项食物一次写入；先全部校验，再在同一事务内保存，避免只加入一部分。 */
    suspend fun addFoodEntries(
        entryIds: List<String>,
        items: List<FoodBatchItem>,
        meal: String,
        day: Long,
        nowMillis: Long,
        loggedAtMillis: Long = nowMillis,
    ): String? {
        if (items.isEmpty()) return "请至少选择一种食物。"
        if (entryIds.size != items.size) return "记录参数不完整，请重试。"
        if (MealType.entries.none { it.name == meal }) return "请选择要放进哪一餐。"
        val entities = ArrayList<FoodEntryEntity>(items.size)
        for ((index, draft) in items.withIndex()) {
            if (!draft.grams.isFinite() || draft.grams !in 1.0..2000.0) return "第 ${index + 1} 项份量需在 1–2000 克之间。"
            val item = db.foodDao().getItem(draft.foodId) ?: return "有食物不存在或已下架，请重新选择。"
            if (item.isArchived) return "“${item.name}”已归档，不能再添加。"
            val kcal = com.joont.loseweight.domain.rules.NutritionCalculator.forEntry(
                item.kcalPer100g, item.proteinPer100g, item.fatPer100g, item.carbsPer100g, draft.grams,
            )
            entities += FoodEntryEntity(
                entryIds[index], day, meal, item.id, item.name, draft.grams, kcal.kcal,
                kcal.proteinG, kcal.fatG, kcal.carbsG, draft.portionLabel, null, loggedAtMillis, nowMillis, nowMillis,
                source = item.source,
            )
        }
        db.withTransaction { db.foodEntryDao().upsertAll(entities) }
        return null
    }
    suspend fun addCustomFood(draft: CustomFoodDraft, nowMillis: Long): String? {
        val values = when (val validation = CustomFoodRules.validate(draft)) {
            is CustomFoodValidation.Invalid -> return validation.message
            is CustomFoodValidation.Valid -> validation.values
        }
        var error: String? = null
        db.withTransaction {
            if (db.foodDao().findAvailableByName(values.name) != null) {
                error = "已有同名食物，可以直接搜索使用。"
                return@withTransaction
            }
            val foodId = "user_${UUID.randomUUID()}"
            db.foodDao().upsertItems(listOf(FoodItemEntity(
                id = foodId, name = values.name, aliases = "", category = "OTHER",
                kcalPer100g = values.kcalPer100g, proteinPer100g = values.proteinPer100g,
                fatPer100g = values.fatPer100g, carbsPer100g = values.carbsPer100g,
                isBuiltin = false, isArchived = false, source = "user_input", sourceVersion = "manual-v1",
                createdAtMillis = nowMillis, updatedAtMillis = nowMillis,
                icon = values.icon.name,
            )))
            db.foodDao().upsertPortions(listOf(FoodPortionEntity(
                id = "user_portion_${UUID.randomUUID()}", foodId = foodId, label = values.portionLabel,
                grams = values.portionGrams, sortOrder = 0, isDefault = true,
            )))
        }
        return error
    }
    /** 修改任意可用的本机食物；内置条目修改后转为用户维护，之后升级食物库不再覆盖。 */
    suspend fun updateCustomFood(foodId: String, draft: CustomFoodDraft, nowMillis: Long): String? {
        val values = when (val validation = CustomFoodRules.validate(draft)) {
            is CustomFoodValidation.Invalid -> return validation.message
            is CustomFoodValidation.Valid -> validation.values
        }
        var error: String? = null
        db.withTransaction {
            val existing = db.foodDao().getItem(foodId)
            if (existing == null || existing.isArchived) {
                error = "这条食物已不存在或已归档，无法编辑。"
                return@withTransaction
            }
            val duplicate = db.foodDao().findAvailableByName(values.name)
            if (duplicate != null && duplicate.id != foodId) {
                error = "已有同名食物，可以直接搜索使用。"
                return@withTransaction
            }
            db.foodDao().upsertItems(listOf(existing.copy(
                name = values.name,
                kcalPer100g = values.kcalPer100g,
                proteinPer100g = values.proteinPer100g,
                fatPer100g = values.fatPer100g,
                carbsPer100g = values.carbsPer100g,
                isBuiltin = false,
                updatedAtMillis = nowMillis,
                icon = values.icon.name,
            )))
            val portions = db.foodDao().portionsFor(foodId)
            val defaultPortion = portions.firstOrNull { it.isDefault } ?: portions.firstOrNull()
            val updatedPortion = (defaultPortion ?: FoodPortionEntity(
                id = "user_portion_${UUID.randomUUID()}",
                foodId = foodId,
                label = values.portionLabel,
                grams = values.portionGrams,
                sortOrder = 0,
                isDefault = true,
            )).copy(label = values.portionLabel, grams = values.portionGrams, isDefault = true)
            db.foodDao().upsertPortions(listOf(updatedPortion))
        }
        return error
    }
    suspend fun deleteFoodEntry(id: String) = db.foodEntryDao().deleteById(id)
    suspend fun deleteFoodEntries(ids: List<String>) {
        if (ids.isEmpty()) return
        db.withTransaction { db.foodEntryDao().deleteByIds(ids) }
    }
    suspend fun updateFoodEntry(
        id: String,
        grams: Double,
        meal: String,
        nowMillis: Long,
        epochDay: Long? = null,
        loggedAtMillis: Long? = null,
    ): String? {
        val existing = db.foodEntryDao().getById(id) ?: return "这条记录已不存在，可能已被删除。"
        val edit = if (existing.foodId == null) {
            when (val result = FoodEntryEditRules.evaluateFromRecordedSnapshot(
                meal, grams, existing.grams, existing.portionLabel,
                NutritionSnapshot(existing.kcal, existing.proteinG, existing.fatG, existing.carbsG),
            )) {
                is FoodEntryEditValidation.Invalid -> return result.message
                is FoodEntryEditValidation.Valid -> result
            }
        } else {
            val item = db.foodDao().getItem(existing.foodId)
                ?: return "原始食物资料已不可用，无法重算；可以删除后重新记录。"
            when (val result = FoodEntryEditRules.evaluate(
                meal, grams, existing.grams, existing.portionLabel,
                item.kcalPer100g, item.proteinPer100g, item.fatPer100g, item.carbsPer100g,
            )) {
                is FoodEntryEditValidation.Invalid -> return result.message
                is FoodEntryEditValidation.Valid -> result
            }
        }
        val targetDay = epochDay ?: existing.loggedEpochDay
        val targetLoggedAt = loggedAtMillis ?: existing.loggedAtMillis
        if (edit.mealType.name == existing.mealType && grams == existing.grams &&
            targetDay == existing.loggedEpochDay && targetLoggedAt == existing.loggedAtMillis
        ) {
            return null
        }
        val changed = db.foodEntryDao().updateEntry(
            id = id, loggedEpochDay = targetDay, loggedAtMillis = targetLoggedAt,
            mealType = edit.mealType.name, grams = grams, kcal = edit.snapshot.kcal,
            proteinG = edit.snapshot.proteinG, fatG = edit.snapshot.fatG, carbsG = edit.snapshot.carbsG,
            portionLabel = edit.portionLabel, updatedAtMillis = nowMillis,
        )
        return if (changed == 0) "这条记录已不存在，可能已被删除。" else null
    }
    suspend fun toggleFavorite(foodId: String, nowMillis: Long) {
        if (foodId in db.foodDao().favoriteIds()) db.foodDao().removeFavorite(foodId)
        else db.foodDao().addFavorite(com.joont.loseweight.data.local.FavoriteFoodEntity(foodId, nowMillis))
    }

    suspend fun addWater(day: Long, amountMl: Int, nowMillis: Long, loggedAtMillis: Long = nowMillis) {
        if (amountMl !in 50..1000) return
        db.bodyMetricDao().insertWater(com.joont.loseweight.data.local.WaterEntryEntity(UUID.randomUUID().toString(), day, amountMl, loggedAtMillis))
    }
    suspend fun updateWater(id: String, day: Long, amountMl: Int, loggedAtMillis: Long): String? {
        if (amountMl !in 50..1000) return "饮水量需在 50–1000 毫升之间。"
        val changed = db.bodyMetricDao().updateWater(id, day, amountMl, loggedAtMillis)
        return if (changed == 0) "这条饮水记录已不存在，可能已被删除。" else null
    }
    suspend fun deleteWater(id: String): String? {
        val existing = db.bodyMetricDao().getWaterById(id) ?: return "这条饮水记录已不存在，可能已被删除。"
        db.bodyMetricDao().deleteWater(existing)
        return null
    }
    suspend fun removeLastWaterToday(day: Long) {
        db.bodyMetricDao().getWaterRange(day, day).lastOrNull()?.let { db.bodyMetricDao().deleteWater(it) }
    }
    suspend fun saveSteps(day: Long, steps: Int, nowMillis: Long) {
        db.bodyMetricDao().upsertSteps(DailyStepsEntity(day, steps.coerceIn(0, 200000), "manual", nowMillis))
    }
    /** 修改已有步数记录的日期：原日期清空，目标日期沿用原记录标识并写为新值。 */
    suspend fun moveSteps(fromDay: Long, toDay: Long, steps: Int, nowMillis: Long): String? {
        if (steps !in 0..200000) return "步数需在 0–200000 步之间。"
        if (fromDay == toDay) {
            saveSteps(toDay, steps, nowMillis)
            return null
        }
        return db.withTransaction {
            db.bodyMetricDao().getStepsByDay(fromDay) ?: return@withTransaction "原步数记录不存在。"
            if (db.bodyMetricDao().getStepsByDay(toDay) != null) {
                return@withTransaction "这一天已有步数记录，请直接编辑那一条。"
            }
            db.bodyMetricDao().deleteStepsByDay(fromDay)
            db.bodyMetricDao().upsertSteps(DailyStepsEntity(toDay, steps, "manual", nowMillis))
            null
        }
    }

    /**
     * 把设备开机累计步数折算成当天步数并落库，来源标记为 system。
     * 当天已有 manual 记录时保留手动值不覆盖，作为读不到传感器时的降级；
     * 但基线仍持续推进，保证之后切回自动计步时折算连续。
     */
    suspend fun syncSystemSteps(epochDay: Long, totalSteps: Float, nowMillis: Long) = withContext(Dispatchers.IO) {
        val previous = stepCounterStore.currentBaseline()
        val result = SystemStepCalculator.dailySteps(StepCounterReading(epochDay, totalSteps), previous) ?: return@withContext
        // 读数未变时基线不变，跳过写入，避免传感器高频发射反复读写。
        if (result.baseline != previous) stepCounterStore.saveBaseline(result.baseline)
        val existing = db.bodyMetricDao().observeSteps(epochDay, epochDay).first().firstOrNull()
        if (existing != null && existing.source == "manual") return@withContext
        if (existing != null && existing.source == "system" && existing.steps == result.stepsToday) return@withContext
        db.bodyMetricDao().upsertSteps(DailyStepsEntity(epochDay, result.stepsToday, "system", nowMillis))
    }

    /** 每天一条体重记录；同一天再次记录会更新，并保留原 id。 */
    suspend fun saveWeight(
        day: Long,
        kg: Double,
        nowMillis: Long,
        note: String? = null,
        confirmedAnomaly: Boolean = false,
        measuredAtMillis: Long = nowMillis,
    ): String? {
        if (!kg.isFinite() || kg !in 20.0..300.0) return "体重需在 20–300 kg 之间。"
        val rounded = com.joont.loseweight.domain.rules.NutritionCalculator.round1(kg)
        val existing = db.weightDao().getByDay(day)
        val changed = existing == null ||
            com.joont.loseweight.domain.rules.NutritionCalculator.round1(existing.weightKg) != rounded
        if (!confirmedAnomaly && changed) {
            val previous = db.weightDao().getAll()
                .filter { it.id != existing?.id }
                .maxByOrNull { it.epochDay }
            if (WeightTrendCalculator.needsAnomalyConfirmation(rounded, previous?.weightKg, previous == null)) {
                return "这次体重与最近记录相差超过 3 kg。请确认是真实读数后再保存。"
            }
        }
        db.weightDao().upsert(com.joont.loseweight.data.local.WeightEntryEntity(
            existing?.id ?: UUID.randomUUID().toString(), day, rounded, measuredAtMillis, cleanNote(note),
            existing?.createdAtMillis ?: nowMillis, nowMillis,
        ))
        return null
    }
    suspend fun updateWeight(
        id: String,
        day: Long,
        kg: Double,
        nowMillis: Long,
        note: String?,
        confirmedAnomaly: Boolean,
        measuredAtMillis: Long,
    ): String? {
        if (!kg.isFinite() || kg !in 20.0..300.0) return "体重需在 20–300 kg 之间。"
        val existing = db.weightDao().getById(id) ?: return "这条体重记录已不存在，可能已被删除。"
        val targetOnDay = db.weightDao().getByDay(day)
        if (targetOnDay != null && targetOnDay.id != id) return "这一天已有体重记录，请直接编辑那一条。"
        val rounded = com.joont.loseweight.domain.rules.NutritionCalculator.round1(kg)
        val changed = existing.epochDay != day ||
            com.joont.loseweight.domain.rules.NutritionCalculator.round1(existing.weightKg) != rounded
        if (!confirmedAnomaly && changed) {
            val previous = db.weightDao().getAll()
                .filter { it.id != id }
                .maxByOrNull { it.epochDay }
            if (WeightTrendCalculator.needsAnomalyConfirmation(rounded, previous?.weightKg, previous == null)) {
                return "这次体重与最近记录相差超过 3 kg。请确认是真实读数后再保存。"
            }
        }
        db.weightDao().upsert(existing.copy(
            epochDay = day,
            weightKg = rounded,
            measuredAtMillis = measuredAtMillis,
            note = cleanNote(note),
            updatedAtMillis = nowMillis,
        ))
        return null
    }
    suspend fun deleteWeight(id: String) = db.weightDao().deleteById(id)
    suspend fun saveWaist(day: Long, cm: Double, nowMillis: Long): String? {
        if (!cm.isFinite() || cm !in 30.0..250.0) return "腰围需在 30–250 cm 之间。"
        val existing = db.bodyMetricDao().getWaistByDay(day)
        db.bodyMetricDao().upsertWaist(com.joont.loseweight.data.local.WaistEntryEntity(
            existing?.id ?: UUID.randomUUID().toString(), day, com.joont.loseweight.domain.rules.NutritionCalculator.round1(cm),
            existing?.createdAtMillis ?: nowMillis, nowMillis,
        ))
        return null
    }
    suspend fun updateWaist(id: String, day: Long, cm: Double, nowMillis: Long): String? {
        if (!cm.isFinite() || cm !in 30.0..250.0) return "腰围需在 30–250 cm 之间。"
        val existing = db.bodyMetricDao().getWaistById(id) ?: return "这条腰围记录已不存在，可能已被删除。"
        val targetOnDay = db.bodyMetricDao().getWaistByDay(day)
        if (targetOnDay != null && targetOnDay.id != id) return "这一天已有腰围记录，请直接编辑那一条。"
        db.bodyMetricDao().upsertWaist(existing.copy(
            epochDay = day,
            waistCm = com.joont.loseweight.domain.rules.NutritionCalculator.round1(cm),
            updatedAtMillis = nowMillis,
        ))
        return null
    }
    suspend fun deleteWaist(id: String) = db.bodyMetricDao().deleteWaistById(id)

    suspend fun addExercise(
        typeId: String,
        durationMin: Int,
        intensity: ExerciseIntensity,
        day: Long,
        nowMillis: Long,
        manualKcal: Int? = null,
        note: String? = null,
        strengthCompleted: Boolean = false,
        loggedAtMillis: Long = nowMillis,
    ): String? {
        if (durationMin !in 1..1440) return "运动时长需在 1–1440 分钟之间。"
        val type = db.exerciseDao().getType(typeId) ?: return "运动类型不存在。"
        val weight = db.weightDao().getLatest()?.weightKg ?: db.profileDao().get()?.startWeightKg
        if (manualKcal == null && weight == null) return "请先记录一次体重，或手动填写运动消耗。"
        if (manualKcal != null && manualKcal !in 1..3000) return "手动消耗需在 1–3000 kcal 之间。"
        val usesManual = manualKcal != null || type.met <= 0.0
        val measuredWeight = weight ?: if (manualKcal != null) null else return "请先记录一次体重，才能估算运动消耗。"
        val kcal = manualKcal ?: ExerciseCalculator.estimateKcal(type.met, measuredWeight ?: return "请先记录一次体重，才能估算运动消耗。", durationMin)
        db.exerciseDao().upsert(ExerciseEntryEntity(
            UUID.randomUUID().toString(), day, type.id, type.name, durationMin, intensity.name,
            if (usesManual) 0.0 else type.met, if (usesManual) 0.0 else (measuredWeight ?: 0.0), kcal,
            type.id == "strength" && strengthCompleted, cleanNote(note), loggedAtMillis, nowMillis, nowMillis,
        ))
        return null
    }
    suspend fun deleteExercise(id: String) = db.exerciseDao().deleteById(id)

    suspend fun updateExercise(
        id: String,
        typeId: String,
        durationMin: Int,
        intensity: ExerciseIntensity,
        manualKcal: Int? = null,
        note: String? = null,
        strengthCompleted: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        epochDay: Long? = null,
        loggedAtMillis: Long? = null,
    ): String? {
        val old = db.exerciseDao().getById(id) ?: return "没有找到这条运动记录。"
        if (durationMin !in 1..1440) return "运动时长需在 1–1440 分钟之间。"
        val type = db.exerciseDao().getType(typeId) ?: return "运动类型不存在。"
        val weight = if (old.met != 0.0) old.weightSnapshotKg else db.weightDao().getLatest()?.weightKg ?: db.profileDao().get()?.startWeightKg
        if (manualKcal == null && (weight == null || weight <= 0.0)) return "请先记录一次体重，或手动填写运动消耗。"
        if (manualKcal != null && manualKcal !in 1..3000) return "手动消耗需在 1–3000 kcal 之间。"
        val usesManual = manualKcal != null || type.met <= 0.0
        if (usesManual && manualKcal == null) return "这类运动请手动填写消耗。"
        val kcal = if (usesManual) manualKcal ?: return "请填写运动消耗。" else ExerciseCalculator.estimateKcal(type.met, weight ?: return "请先记录一次体重。", durationMin)
        db.exerciseDao().upsert(old.copy(
            loggedEpochDay = epochDay ?: old.loggedEpochDay,
            loggedAtMillis = loggedAtMillis ?: old.loggedAtMillis,
            exerciseTypeId = type.id, nameSnapshot = type.name, durationMin = durationMin, intensity = intensity.name,
            met = if (usesManual) 0.0 else type.met, weightSnapshotKg = if (usesManual) 0.0 else (weight ?: 0.0),
            kcalEstimated = kcal, isStrength = type.id == "strength" && strengthCompleted,
            note = cleanNote(note), updatedAtMillis = nowMillis,
        ))
        return null
    }

    /**
     * 每次到期评估只留一条台账；观察/建议冻结后不因同一天的再次打开被覆盖。
     * 返回实际落库的 id 与状态，界面以它为准决定是否能采纳或拒绝。
     */
    suspend fun recordReview(advice: ReviewAdvice, plan: PlanEntity, today: LocalDate, nowMillis: Long): ReviewSaveResult = db.withTransaction {
        val dao = db.planAdjustmentDao()
        dao.pendingForPlan(plan.id)?.let { return@withTransaction ReviewSaveResult(it.id, it.status) }
        dao.reviewForPlanOnDay(plan.id, today.toEpochDay())?.let { return@withTransaction ReviewSaveResult(it.id, it.status) }
        val actionable = advice.proposal != null && (advice.code == RuleCode.TOO_FAST || advice.code == RuleCode.PLATEAU_CONFIRMED)
        val status = if (actionable) "PROPOSED" else "OBSERVED"
        val id = UUID.randomUUID().toString()
        val evidence: JsonObject = buildJsonObject {
            put("effectiveDietDays", advice.evidence.effectiveDietDays)
            put("proteinTargetDays", advice.evidence.proteinTargetDays)
            put("requiredProteinTargetDays", advice.evidence.requiredProteinTargetDays)
            put("recentWeightReadings", advice.evidence.recentWeightReadings)
            put("priorWeightReadings", advice.evidence.priorWeightReadings)
            put("averageKcal", advice.evidence.averageKcal)
            put("averageProteinG", advice.evidence.averageProteinG)
            put("exerciseSessions", advice.evidence.exerciseSessions)
            put("exerciseMinutes", advice.evidence.exerciseMinutes)
            put("weeklyChangePercent", advice.evidence.weeklyChangePercent)
            put("weeklyChangeKg", advice.evidence.weeklyChangeKg)
            put("recentAverageWeightKg", advice.evidence.recentAverageWeightKg)
            put("priorAverageWeightKg", advice.evidence.priorAverageWeightKg)
            advice.proposal?.let { put("proposedTargetKcal", it.newTargetKcal) }
            put("currentTargetKcal", plan.targetKcal)
        }
        dao.save(PlanAdjustmentEntity(
            id, plan.id, null, today.toEpochDay(), advice.code.name,
            advice.title + "：" + advice.detail, advice.proposal?.deltaKcal ?: 0, evidence.toString(), status,
            advice.proposal?.alternativeActivity, nowMillis, null,
        ))
        ReviewSaveResult(id, status)
    }

    suspend fun skipAdjustment(recordId: String, currentPlan: PlanEntity, nowMillis: Long): String? = db.withTransaction {
        val rec = db.planAdjustmentDao().getById(recordId) ?: return@withTransaction "没有找到这次回顾记录。"
        if (rec.status != "PROPOSED") return@withTransaction "这条建议已经处理过了。"
        if (rec.fromPlanId != currentPlan.id || db.planDao().getActive()?.id != currentPlan.id) {
            return@withTransaction "计划已经变化，请重新查看阶段回顾。"
        }
        if (db.planAdjustmentDao().decideIfCurrent(recordId, "PROPOSED", "SKIPPED", null, null, nowMillis) != 1) {
            return@withTransaction "这条建议已经处理过了。"
        }
        null
    }

    /** 用户明确接受后才创建新 ACTIVE 计划；旧计划留作历史。台账必须仍为同计划的待决建议。 */
    suspend fun acceptAdjustment(recordId: String, advice: ReviewAdvice, currentPlan: PlanEntity, profile: UserProfileEntity, today: LocalDate, nowMillis: Long): String? = try {
        db.withTransaction {
            val record = db.planAdjustmentDao().getById(recordId) ?: return@withTransaction "没有找到这次回顾记录。"
            if (record.status != "PROPOSED") return@withTransaction "这条建议已经处理过了。"
            if (record.fromPlanId != currentPlan.id) return@withTransaction "计划已经变化，请重新查看阶段回顾。"
            if (record.ruleCode != advice.code.name || advice.proposal == null || record.deltaKcal != advice.proposal.deltaKcal) {
                return@withTransaction "建议内容与记录不一致，请重新查看阶段回顾。"
            }
            val active = db.planDao().getActive()
            if (active == null || active.id != currentPlan.id || active.status != "ACTIVE") {
                return@withTransaction "当前生效计划已变化，请重新查看阶段回顾。"
            }
            val savedProfile = db.profileDao().get() ?: profile
            val floor = if (savedProfile.sexForEnergy == EnergySex.MALE.name) 1500 else 1200
            val latestWeightKg = db.weightDao().getLatest()?.weightKg ?: savedProfile.startWeightKg
            val bmiUnderweight = WeightTrendCalculator.isUnderweight(
                WeightTrendCalculator.bmi(latestWeightKg, savedProfile.heightCm),
            )
            val decision = PlanAdjustmentPolicy.accept(
                advice, today, active.targetKcal, floor, savedProfile.currentWeightGoalKg, bmiUnderweight,
            )
            if (decision !is PlanAdjustmentPolicy.Decision.Accepted) {
                return@withTransaction (decision as PlanAdjustmentPolicy.Decision.Rejected).reason
            }
            val proposal = advice.proposal ?: return@withTransaction "没有可采用的调整。"
            val newId = UUID.randomUUID().toString()
            val evidence: JsonObject = buildJsonObject {
                put("effectiveDietDays", advice.evidence.effectiveDietDays)
                put("proteinTargetDays", advice.evidence.proteinTargetDays)
                put("exerciseMinutes", advice.evidence.exerciseMinutes)
                put("averageKcal", advice.evidence.averageKcal)
                put("averageProteinG", advice.evidence.averageProteinG)
                put("weeklyChangePercent", advice.evidence.weeklyChangePercent)
            }
            if (db.planDao().updateStatusIfCurrent(active.id, "ACTIVE", "SUPERSEDED", nowMillis) != 1) {
                return@withTransaction "当前生效计划已变化，请重新查看阶段回顾。"
            }
            if (db.planAdjustmentDao().decideIfCurrent(recordId, "PROPOSED", "ACCEPTED", newId, null, nowMillis) != 1) {
                throw AdjustmentStateConflictException()
            }
            db.planDao().insert(PlanEntity(
                newId, "ACTIVE", active.startEpochDay, active.durationWeeks,
                active.bmrKcal, active.tdeeKcal, active.tdeeKcal - decision.newTargetKcal,
                decision.newTargetKcal, decision.newProteinG, decision.newFatG, decision.newCarbsG,
                active.formulaVersion, active.id, nowMillis, nowMillis, decision.effectiveFromEpochDay,
            ))
            null
        }
    } catch (_: AdjustmentStateConflictException) {
        "这条建议已经处理过或计划已变化。"
    }

    suspend fun saveDisplayName(name: String) = settings.saveDisplayName(name)
    private fun cleanNote(note: String?): String? = note?.trim()?.take(200)?.ifBlank { null }
    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        reminderScheduler.cancelAll()
        db.clearAllTables()
        runCatching { aiPhotoPreviewStore.clear() }
        settings.replaceAll(AppPreferences())
        stepCounterStore.clear()
        aiKeyVault.clear()
        initialize()
    }

    companion object { const val SEED_VERSION_KEY = "seed_food_version" }
}
