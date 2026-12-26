package com.joont.loseweight.ui

import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.joont.loseweight.data.AppPreferences
import com.joont.loseweight.data.FoodBatchItem
import com.joont.loseweight.data.HealthRepository
import com.joont.loseweight.data.PRIVACY_VERSION
import com.joont.loseweight.data.SettingsStore
import com.joont.loseweight.data.SavedMealCombo
import com.joont.loseweight.data.SavedMealItem
import com.joont.loseweight.data.MAX_MEAL_COMBO_ITEMS
import com.joont.loseweight.data.StepSensorSource
import com.joont.loseweight.data.USER_NOTICE_VERSION
import com.joont.loseweight.data.backup.BackupCodec
import com.joont.loseweight.data.backup.BackupEnvelope
import com.joont.loseweight.data.backup.BackupParseResult
import com.joont.loseweight.data.diagnostics.DiagnosticLogArea
import com.joont.loseweight.data.diagnostics.DiagnosticLogCode
import com.joont.loseweight.data.diagnostics.DiagnosticLogLevel
import com.joont.loseweight.data.diagnostics.DiagnosticLogStage
import com.joont.loseweight.data.diagnostics.DiagnosticLogStore
import com.joont.loseweight.data.update.UpdateWorkController
import com.joont.loseweight.data.update.UpdateWorkState
import com.joont.loseweight.data.local.ExerciseCatalogEntity
import com.joont.loseweight.data.local.DailyStepsEntity
import com.joont.loseweight.data.local.ExerciseEntryEntity
import com.joont.loseweight.data.local.FoodEntryEntity
import com.joont.loseweight.data.local.FoodWithPortions
import com.joont.loseweight.data.local.PlanAdjustmentEntity
import com.joont.loseweight.data.local.PlanEntity
import com.joont.loseweight.data.local.ScreeningStateEntity
import com.joont.loseweight.data.local.UserProfileEntity
import com.joont.loseweight.data.local.WeightEntryEntity
import com.joont.loseweight.data.local.WaistEntryEntity
import com.joont.loseweight.data.local.WaterEntryEntity
import com.joont.loseweight.domain.model.EnergySex
import com.joont.loseweight.domain.model.ExerciseIntensity
import com.joont.loseweight.domain.model.FoodUsageSummary
import com.joont.loseweight.domain.model.PlanInput
import com.joont.loseweight.domain.review.AdjustmentProposal
import com.joont.loseweight.domain.review.ReviewAdvice
import com.joont.loseweight.domain.review.ReviewEvidence
import com.joont.loseweight.domain.review.ReviewExerciseLog
import com.joont.loseweight.domain.review.ReviewInput
import com.joont.loseweight.domain.review.ReviewMealLog
import com.joont.loseweight.domain.review.RuleCode
import com.joont.loseweight.domain.review.WeeklyFocus
import com.joont.loseweight.domain.review.WeeklyFocusRules
import com.joont.loseweight.domain.review.WeeklyReviewEvaluator
import com.joont.loseweight.domain.review.WeeklyBehaviorSummary
import com.joont.loseweight.domain.reminder.ReminderSchedule
import com.joont.loseweight.domain.rules.CustomFoodDraft
import com.joont.loseweight.domain.rules.PlanPhaseCalculator
import com.joont.loseweight.domain.rules.SavedScreening
import com.joont.loseweight.domain.rules.ScreeningResult
import com.joont.loseweight.domain.rules.WeightReading
import com.joont.loseweight.domain.rules.WeightTrendCalculator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import com.joont.loseweight.domain.update.LatestRelease
import com.joont.loseweight.domain.update.UpdateCheckResult
import com.joont.loseweight.domain.update.UpdateCheckPolicy
import com.joont.loseweight.domain.update.UpdateRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

data class ReviewSession(
    val advice: ReviewAdvice,
    val recordId: String?,
    val status: String,
    val evaluatedOnEpochDay: Long,
)

data class UpdateUiState(
    val checking: Boolean = false,
    val release: LatestRelease? = null,
    val upToDate: Boolean = false,
    val failed: Boolean = false,
)

data class AppUiState(
    val loading: Boolean = true,
    val consent: com.joont.loseweight.data.local.ConsentStateEntity? = null,
    val screening: ScreeningStateEntity? = null,
    val profile: UserProfileEntity? = null,
    val plans: List<PlanEntity> = emptyList(),
    val adjustments: List<PlanAdjustmentEntity> = emptyList(),
    val foods: List<FoodWithPortions> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val foodUsage: List<FoodUsageSummary> = emptyList(),
    val entries: List<FoodEntryEntity> = emptyList(),
    val exercises: List<ExerciseEntryEntity> = emptyList(),
    val catalog: List<ExerciseCatalogEntity> = emptyList(),
    val weights: List<WeightEntryEntity> = emptyList(),
    val waist: List<WaistEntryEntity> = emptyList(),
    val water: List<WaterEntryEntity> = emptyList(),
    val steps: List<DailyStepsEntity> = emptyList(),
    val stepSensorAvailable: Boolean = false,
    val stepAuto: Boolean = false,
    val stepPermissionDenied: Boolean = false,
    val prefs: AppPreferences = AppPreferences(),
    val today: LocalDate = LocalDate.now(),
    val message: String? = null,
    val canUndoWater: Boolean = false,
    val canUndoFood: Boolean = false,
    val reviewSession: ReviewSession? = null,
    val reviewBusy: Boolean = false,
    val reviewDue: Boolean = false,
    val reviewMessage: String? = null,
    val backupBusy: Boolean = false,
    val diagnosticBusy: Boolean = false,
    val pendingRestore: BackupEnvelope? = null,
    val updateCheck: UpdateUiState = UpdateUiState(),
    val updateWork: UpdateWorkState = UpdateWorkState(),
    val updateInstallEvent: String? = null,
) {
    val screeningResultOrNull: ScreeningResult?
        get() {
            val s = screening ?: return null
            val status = runCatching { com.joont.loseweight.domain.rules.ScreeningStatus.valueOf(s.status) }.getOrNull() ?: return null
            return SavedScreening(status, s.reasonCodes.split(",").filter { it.isNotBlank() }, s.rulesVersion, s.completedAtMillis).toResultOrNull()
        }
    val hasCurrentConsent: Boolean
        get() = consent?.privacyPolicyVersion == PRIVACY_VERSION &&
            consent.userNoticeVersion == USER_NOTICE_VERSION
    val needsOnboarding: Boolean get() = !hasCurrentConsent || screening == null || (profile == null && !manualOnly)
    val manualOnly: Boolean get() = screeningResultOrNull?.status == com.joont.loseweight.domain.rules.ScreeningStatus.MANUAL_ONLY
    /** 当日计划始终取最新 ACTIVE：新计划一旦生成即供今天使用，旧计划不再造成当日空窗。 */
    fun planFor(day: LocalDate = today): PlanEntity? =
        plans.filter { it.status == "ACTIVE" }
            .maxWithOrNull(compareBy<PlanEntity> { it.effectiveFromEpochDay }.thenBy { it.updatedAtMillis }.thenBy { it.createdAtMillis })
}

class LoseWeightViewModel(
    private val repo: HealthRepository,
    private val updateRepo: UpdateRepository,
    private val updateWorkController: UpdateWorkController,
    private val stepSensorSource: StepSensorSource,
    private val diagnostics: DiagnosticLogStore,
) : ViewModel() {
    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state
    private val io = viewModelScope
    private var stepSensorJob: Job? = null
    private var lastUpdateCheckStartedAtMillis: Long? = null
    private var pendingFoodUndoIds: List<String> = emptyList()

    private fun log(
        level: DiagnosticLogLevel,
        area: DiagnosticLogArea,
        code: DiagnosticLogCode,
        stage: DiagnosticLogStage,
        detail: String? = null,
        error: Throwable? = null,
    ) {
        io.launch {
            diagnostics.record(level, area, code, stage, detail, error)
        }
    }

    init {
        io.launch {
            try {
                diagnostics.pruneExpired()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // 日志清理失败不阻断主流程启动。
            }
            try {
                repo.initialize()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogArea.APP,
                    DiagnosticLogCode.APP_INIT_FAILED,
                    DiagnosticLogStage.APP_INIT,
                    error = error,
                )
                _state.update { it.copy(loading = false, message = "本地数据初始化失败，请重试。", canUndoWater = false, canUndoFood = false) }
            }
            _state.update { it.copy(loading = false) }
            launch { repo.consentFlow.collect { v -> _state.update { it.copy(consent = v) } } }
            launch { repo.screeningFlow.collect { v -> _state.update { it.copy(screening = v) } } }
            launch { repo.profileFlow.collect { v -> _state.update { it.copy(profile = v) } } }
            launch { repo.plansFlow.collect { v -> _state.update { it.copy(plans = v) } } }
            launch { repo.adjustmentsFlow.collect { v -> _state.update { it.copy(adjustments = v) } } }
            launch { repo.foodsFlow.collect { v -> _state.update { it.copy(foods = v) } } }
            launch { repo.favoritesFlow.collect { v -> _state.update { it.copy(favorites = v.map { f -> f.foodId }.toSet()) } } }
            launch { repo.foodUsageFlow.collect { v -> _state.update { it.copy(foodUsage = v) } } }
            launch { repo.entriesFlow.collect { v -> _state.update { it.copy(entries = v) } } }
            launch { repo.exercisesFlow.collect { v -> _state.update { it.copy(exercises = v) } } }
            launch { repo.catalogFlow.collect { v -> _state.update { it.copy(catalog = v) } } }
            launch { repo.weightsFlow.collect { v -> _state.update { it.copy(weights = v) } } }
            launch { repo.waistFlow.collect { v -> _state.update { it.copy(waist = v) } } }
            launch { repo.waterFlow.collect { v -> _state.update { it.copy(water = v) } } }
            launch { repo.stepsFlow.collect { v -> _state.update { it.copy(steps = v) } } }
            launch { repo.settings.preferences.collect { v -> _state.update { it.copy(prefs = v) } } }
            launch {
                updateWorkController.state.collect { work ->
                    _state.update { s ->
                        val firstSuccess = work.localPath != null && s.updateWork.localPath == null
                        s.copy(
                            updateWork = work,
                            updateInstallEvent = if (firstSuccess) work.localPath else s.updateInstallEvent,
                        )
                    }
                }
            }
        }
        val available = stepSensorSource.isAvailable
        val auto = stepSensorSource.canAutoCount()
        _state.update { it.copy(stepSensorAvailable = available, stepAuto = auto) }
        if (auto) startStepSync()
    }

    private fun startStepSync() {
        if (stepSensorJob?.isActive == true) return
        stepSensorJob = io.launch {
            stepSensorSource.cumulativeSteps().collect { total ->
                val day = LocalDate.now().toEpochDay()
                runCatching { repo.syncSystemSteps(day, total, System.currentTimeMillis()) }
            }
        }
    }

    /** MainActivity 在 ACTIVITY_RECOGNITION 权限结果回调里调用；授予后开始自动计步。 */
    fun onStepPermissionResult(granted: Boolean) {
        val auto = granted && stepSensorSource.isAvailable
        _state.update {
            it.copy(
                stepAuto = auto,
                stepPermissionDenied = !granted && it.stepSensorAvailable,
                message = if (granted) it.message else "未开启自动计步，仍可手动填写步数。",
                canUndoWater = false,
                canUndoFood = false,
            )
        }
        if (auto) startStepSync()
    }

    /** 已授权但尚未收到传感器读数时，重新注册监听；不改动手动值或步数规则。 */
    fun retryAutoSteps() {
        if (!stepSensorSource.canAutoCount()) return
        stepSensorJob?.cancel()
        stepSensorJob = null
        _state.update { it.copy(stepAuto = true, stepPermissionDenied = false) }
        startStepSync()
    }

    private fun now() = System.currentTimeMillis()
    private fun act(
        success: String = "已记录",
        canUndo: Boolean = false,
        foodUndoIds: List<String> = emptyList(),
        failureCode: DiagnosticLogCode = DiagnosticLogCode.DATA_WRITE_FAILED,
        failureArea: DiagnosticLogArea = DiagnosticLogArea.DATA,
        failureStage: DiagnosticLogStage = DiagnosticLogStage.DATA_WRITE,
        block: suspend () -> String?,
    ): Unit {
        io.launch {
            val err = try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    failureArea,
                    failureCode,
                    failureStage,
                    error = error,
                )
                "保存失败，请稍后重试。"
            }
            pendingFoodUndoIds = if (err == null) foodUndoIds else emptyList()
            _state.update {
                it.copy(
                    message = err ?: success,
                    canUndoWater = err == null && canUndo,
                    canUndoFood = err == null && foodUndoIds.isNotEmpty(),
                )
            }
        }
    }
    fun clearMessage() {
        _state.update { it.copy(message = null, canUndoWater = false, canUndoFood = false) }
    }
    fun refreshToday() {
        val today = LocalDate.now()
        _state.update { if (it.today == today) it else it.copy(today = today) }
    }
    fun acceptConsent() = act("已了解，开始设置") { repo.acceptConsent(now()); null }
    fun saveScreening(result: ScreeningResult) = act("筛查结果已保存") { repo.saveScreening(result, now()); null }
    fun enterManualOnly(success: String = "已进入仅记录模式") = act(success) { if (repo.enterManualOnly(now())) null else "筛查状态已变化，请重新筛查。" }
    fun createPlan(
        input: PlanInput,
        targets: com.joont.loseweight.domain.model.DailyTargets,
        name: String,
        success: String = "你的 12 周计划已生成",
    ) = act(success) { repo.createInitialPlan(input, name, targets, _state.value.today.toEpochDay(), now()) }
    fun resetPlan(onResult: (String?) -> Unit = {}) {
        io.launch {
            val error = try {
                repo.resetPlan(_state.value.today, now())
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogArea.DATA,
                    DiagnosticLogCode.PLAN_RESET_FAILED,
                    DiagnosticLogStage.PLAN_RESET,
                    error = error,
                )
                "计划重置失败，请稍后重试。"
            }
            _state.update {
                it.copy(
                    message = error ?: "计划已从今天重新计算，当前为第 1 周",
                    canUndoWater = false,
                    canUndoFood = false,
                )
            }
            onResult(error)
        }
    }
    fun reviseProfile(
        input: PlanInput,
        targets: com.joont.loseweight.domain.model.DailyTargets,
        confirmedAnomaly: Boolean = false,
    ) = act("档案已更新") {
        repo.revisePlan(input, targets, _state.value.today, now(), confirmedAnomaly)
    }

    fun addFood(foodId: String, grams: Double, meal: String, label: String?, day: LocalDate, loggedAtMillis: Long = now()): Unit {
        val entryId = UUID.randomUUID().toString()
        act("已记入摄入", foodUndoIds = listOf(entryId)) {
            repo.addFoodEntry(entryId, foodId, grams, meal, day.toEpochDay(), now(), label, loggedAtMillis)
        }
    }
    fun addFoods(items: List<FoodBatchItem>, meal: String, day: LocalDate, loggedAtMillis: Long = now()): Unit {
        val entryIds = items.map { UUID.randomUUID().toString() }
        act("已将 ${items.size} 种食物记入摄入", foodUndoIds = entryIds) {
            repo.addFoodEntries(entryIds, items, meal, day.toEpochDay(), now(), loggedAtMillis)
        }
    }
    fun undoFoodAdd() {
        val ids = pendingFoodUndoIds
        if (ids.isEmpty()) return
        pendingFoodUndoIds = emptyList()
        act(if (ids.size == 1) "已撤回刚才这条记录" else "已撤回刚才这 ${ids.size} 条记录") {
            repo.deleteFoodEntries(ids)
            null
        }
    }
    fun deleteFood(id: String) = act("已删除这条记录") { repo.deleteFoodEntry(id); null }
    fun updateFood(id: String, grams: Double, meal: String, day: LocalDate? = null, loggedAtMillis: Long? = null) =
        act("已更新这条记录") { repo.updateFoodEntry(id, grams, meal, now(), day?.toEpochDay(), loggedAtMillis) }
    fun toggleFavorite(foodId: String) = act("收藏已更新") { repo.toggleFavorite(foodId, now()); null }
    fun saveMealCombo(name: String, items: List<SavedMealItem>) = act("已保存为我的组合") {
        val cleanName = name.trim().take(30)
        if (cleanName.isBlank() || items.isEmpty()) return@act "请填写组合名称并至少选一种食物。"
        val combo = SavedMealCombo(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            items = items.take(MAX_MEAL_COMBO_ITEMS).map {
                it.copy(
                    name = it.name.trim().take(60),
                    portionLabel = it.portionLabel?.trim()?.take(20)?.takeIf(String::isNotBlank),
                )
            },
        )
        repo.settings.saveMealCombos(listOf(combo) + _state.value.prefs.mealCombos.filterNot { it.name == cleanName }.take(29))
        null
    }
    fun deleteMealCombo(id: String) = act("组合已删除") {
        repo.settings.saveMealCombos(_state.value.prefs.mealCombos.filterNot { it.id == id })
        null
    }
    fun renameMealCombo(id: String, name: String) = act("组合已改名") {
        val cleanName = name.trim().take(30)
        if (cleanName.isBlank()) return@act "请填写组合名称。"
        val current = _state.value.prefs.mealCombos
        if (current.none { it.id == id }) return@act "这个组合已经不在了。"
        repo.settings.saveMealCombos(
            current.filterNot { it.name == cleanName }.map { if (it.id == id) it.copy(name = cleanName) else it },
        )
        null
    }
    fun addCustomFood(draft: CustomFoodDraft) = act("自定义食物已保存在本机") { repo.addCustomFood(draft, now()) }
    fun updateCustomFood(foodId: String, draft: CustomFoodDraft) = act("食物已更新，之后按新营养记录") {
        repo.updateCustomFood(foodId, draft, now())
    }
    fun addWater(day: LocalDate, ml: Int) = act("已记下 $ml ml 水", canUndo = true) { repo.addWater(day.toEpochDay(), ml, now()); null }
    fun addWaterAt(day: LocalDate, ml: Int, loggedAtMillis: Long) =
        act("已记下 $ml ml 水") { repo.addWater(day.toEpochDay(), ml, now(), loggedAtMillis); null }
    fun undoWater(day: LocalDate) = act("已撤回最近一杯") { repo.removeLastWaterToday(day.toEpochDay()); null }
    fun updateWater(id: String, day: LocalDate, ml: Int, loggedAtMillis: Long) =
        act("饮水记录已更新") { repo.updateWater(id, day.toEpochDay(), ml, loggedAtMillis) }
    fun deleteWater(id: String) = act("已删除这条饮水记录") { repo.deleteWater(id) }
    fun saveSteps(day: LocalDate, steps: Int) = act("步数已更新") { repo.saveSteps(day.toEpochDay(), steps, now()); null }
    fun moveSteps(from: LocalDate, to: LocalDate, steps: Int) =
        act("步数已更新") { repo.moveSteps(from.toEpochDay(), to.toEpochDay(), steps, now()) }
    fun saveWeight(
        day: LocalDate,
        kg: Double,
        note: String? = null,
        confirmedAnomaly: Boolean = false,
        measuredAtMillis: Long = now(),
    ) = act("体重已记录") { repo.saveWeight(day.toEpochDay(), kg, now(), note, confirmedAnomaly, measuredAtMillis) }
    fun updateWeight(
        id: String,
        day: LocalDate,
        kg: Double,
        note: String? = null,
        confirmedAnomaly: Boolean = false,
        measuredAtMillis: Long = now(),
    ) = act("体重记录已更新") {
        repo.updateWeight(id, day.toEpochDay(), kg, now(), note, confirmedAnomaly, measuredAtMillis)
    }
    fun deleteWeight(id: String) = act("已删除这条体重记录") { repo.deleteWeight(id); null }
    fun saveWaist(day: LocalDate, cm: Double) = act("腰围已记录") { repo.saveWaist(day.toEpochDay(), cm, now()) }
    fun updateWaist(id: String, day: LocalDate, cm: Double) =
        act("腰围记录已更新") { repo.updateWaist(id, day.toEpochDay(), cm, now()) }
    fun deleteWaist(id: String) = act("已删除这条腰围记录") { repo.deleteWaist(id); null }
    fun addExercise(
        typeId: String,
        minutes: Int,
        intensity: ExerciseIntensity,
        day: LocalDate,
        manualKcal: Int? = null,
        note: String? = null,
        strengthCompleted: Boolean = false,
        loggedAtMillis: Long = now(),
    ) = act("运动已记录") { repo.addExercise(typeId, minutes, intensity, day.toEpochDay(), now(), manualKcal, note, strengthCompleted, loggedAtMillis) }
    fun deleteExercise(id: String) = act("已删除这条运动记录") { repo.deleteExercise(id); null }
    fun updateExercise(
        id: String,
        typeId: String,
        minutes: Int,
        intensity: ExerciseIntensity,
        manualKcal: Int? = null,
        note: String? = null,
        strengthCompleted: Boolean = false,
        day: LocalDate? = null,
        loggedAtMillis: Long? = null,
    ) = act("已更新这条运动记录") {
        repo.updateExercise(id, typeId, minutes, intensity, manualKcal, note, strengthCompleted, now(), day?.toEpochDay(), loggedAtMillis)
    }

    fun saveName(name: String) = act("称呼已保存") { repo.saveDisplayName(name); null }
    fun notifyUser(message: String) = _state.update { it.copy(message = message, canUndoWater = false, canUndoFood = false) }
    fun checkForUpdate(force: Boolean = false) {
        if (_state.value.updateCheck.checking) return
        val startedAtMillis = SystemClock.elapsedRealtime()
        if (!UpdateCheckPolicy.shouldCheck(lastUpdateCheckStartedAtMillis, startedAtMillis, force)) return
        lastUpdateCheckStartedAtMillis = startedAtMillis
        _state.update { it.copy(updateCheck = UpdateUiState(checking = true)) }
        io.launch {
            var failedWithException = false
            val result = try {
                updateRepo.checkForUpdate()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failedWithException = true
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogArea.UPDATE,
                    DiagnosticLogCode.UPDATE_CHECK_FAILED,
                    DiagnosticLogStage.UPDATE_CHECK,
                    error = e,
                )
                UpdateCheckResult.Unavailable
            }
            when (result) {
                is UpdateCheckResult.Available -> _state.update { it.copy(updateCheck = UpdateUiState(release = result.release)) }
                UpdateCheckResult.UpToDate -> _state.update { it.copy(updateCheck = UpdateUiState(upToDate = true)) }
                UpdateCheckResult.Unavailable -> {
                    if (!failedWithException) {
                        log(
                            DiagnosticLogLevel.WARN,
                            DiagnosticLogArea.UPDATE,
                            DiagnosticLogCode.UPDATE_CHECK_FAILED,
                            DiagnosticLogStage.UPDATE_CHECK,
                            "UNAVAILABLE",
                        )
                    }
                    _state.update { it.copy(updateCheck = UpdateUiState(failed = true)) }
                }
            }
        }
    }
    fun dismissUpdate() = _state.update { it.copy(updateCheck = UpdateUiState()) }
    fun enqueueUpdateDownload() {
        val release = _state.value.updateCheck.release ?: return
        val url = release.apkUrl ?: return
        val sha256 = release.apkSha256 ?: return
        updateWorkController.enqueue(url, release.version, sha256)
    }
    fun consumeInstallEvent() = _state.update { it.copy(updateInstallEvent = null) }
    fun clearUpdateWork() {
        val downloadedPath = _state.value.updateWork.localPath
        updateWorkController.cancel()
        _state.update { it.copy(updateWork = UpdateWorkState()) }
        if (downloadedPath != null) {
            io.launch { runCatching { java.io.File(downloadedPath).delete() } }
        }
    }
    fun saveReminder(kind: String, enabled: Boolean, minutes: Int) = act(
        "提醒设置已保存",
        failureCode = DiagnosticLogCode.REMINDER_SYNC_FAILED,
        failureArea = DiagnosticLogArea.DATA,
        failureStage = DiagnosticLogStage.REMINDER_SYNC,
    ) {
        if (!ReminderSchedule.isAllowed(minutes)) return@act "提醒时间需在 08:00–22:00 之间，以免打扰休息。"
        repo.settings.saveReminder(kind, enabled, minutes)
        repo.syncReminders()
        null
    }
    suspend fun enableOnboardingReminders(kinds: Set<String>): com.joont.loseweight.data.reminder.OnboardingReminderOutcome = withContext(Dispatchers.IO) {
        try {
            repo.enableOnboardingReminders(kinds)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            log(
                DiagnosticLogLevel.ERROR,
                DiagnosticLogArea.DATA,
                DiagnosticLogCode.REMINDER_SYNC_FAILED,
                DiagnosticLogStage.REMINDER_SYNC,
                error = error,
            )
            com.joont.loseweight.data.reminder.OnboardingReminderOutcome.FAILED
        }
    }
    fun saveWeeklyReview(enabled: Boolean) = act(
        "回顾提醒已更新",
        failureCode = DiagnosticLogCode.REMINDER_SYNC_FAILED,
        failureArea = DiagnosticLogArea.DATA,
        failureStage = DiagnosticLogStage.REMINDER_SYNC,
    ) {
        repo.settings.saveWeeklyReview(enabled)
        repo.syncReminders()
        null
    }
    fun saveGoals(water: Int, steps: Int, exerciseMinutes: Int, waterServingMl: Int) = act("目标已更新") {
        repo.settings.saveGoals(water, steps, exerciseMinutes, waterServingMl)
        null
    }
    fun saveWaterServing(ml: Int) = act("之后每杯按 $ml ml 记") {
        repo.settings.saveWaterServing(ml)
        null
    }
    fun setThemeMode(mode: String) = io.launch { repo.settings.saveThemeMode(mode) }
    fun setThemePalette(palette: String) = io.launch { repo.settings.saveThemePalette(palette) }
    fun setFoodCategory(category: String?) = io.launch { repo.settings.saveFoodCategory(category) }
    fun clearAll() = act(
        "数据已清空，可重新开始",
        failureCode = DiagnosticLogCode.APP_DATA_CLEAR_FAILED,
        failureArea = DiagnosticLogArea.APP,
        failureStage = DiagnosticLogStage.DATA_WRITE,
    ) { repo.clearAllData(); null }
    fun suggestedBackupFileName(): String = repo.backup.suggestedFileName()
    fun suggestedCsvFileName(): String = repo.backup.suggestedCsvFileName()
    fun suggestedDiagnosticLogFileName(): String = diagnostics.suggestedFileName()

    fun setDiagnosticLogRetention(days: Int) {
        io.launch {
            val error = try {
                diagnostics.setRetentionDays(days)
                null
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogArea.DIAGNOSTICS,
                    DiagnosticLogCode.LOG_RETENTION_SAVE_FAILED,
                    DiagnosticLogStage.LOG_SETTINGS,
                    error = error,
                )
                "日志保存期限未更新，请重试。"
            }
            if (error != null) _state.update { it.copy(message = error, canUndoWater = false, canUndoFood = false) }
        }
    }

    fun exportDiagnosticLogs(uri: Uri) {
        if (_state.value.diagnosticBusy) return
        _state.update { it.copy(diagnosticBusy = true) }
        io.launch {
            val error = diagnostics.export(uri)
            if (error != null) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogArea.DIAGNOSTICS,
                    DiagnosticLogCode.LOG_EXPORT_FAILED,
                    DiagnosticLogStage.LOG_EXPORT,
                    error,
                )
            }
            _state.update {
                it.copy(
                    diagnosticBusy = false,
                    message = error ?: "系统日志已导出，请妥善保管这个未加密文件。",
                    canUndoWater = false,
                    canUndoFood = false,
                )
            }
        }
    }

    fun exportCsv(uri: Uri) {
        if (_state.value.backupBusy) return
        _state.update { it.copy(backupBusy = true) }
        io.launch {
            var cause: Throwable? = null
            val error = try {
                repo.backup.writeCsvBundleTo(uri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cause = e
                "CSV 导出未完成，请稍后重试；本地记录未受影响。"
            }
            if (error != null) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogArea.BACKUP,
                    DiagnosticLogCode.CSV_EXPORT_FAILED,
                    DiagnosticLogStage.CSV_EXPORT,
                    error,
                    cause,
                )
            }
            _state.update {
                it.copy(backupBusy = false, message = error ?: "明细已导出，请妥善保管这个未加密的压缩包。", canUndoWater = false, canUndoFood = false)
            }
        }
    }
    fun exportBackup(uri: Uri) {
        if (_state.value.backupBusy) return
        _state.update { it.copy(backupBusy = true) }
        io.launch {
            var cause: Throwable? = null
            val error = try {
                val writeError = repo.backup.writeBackupTo(uri)
                if (writeError == null) {
                    try {
                        repo.settings.dismissBackupReminder()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        // 文件已经导出成功；提醒状态写入失败不该误报导出失败。
                    }
                }
                writeError
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                cause = error
                "导出未完成，请稍后重试；本地记录未受影响。"
            }
            if (error != null) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogArea.BACKUP,
                    DiagnosticLogCode.BACKUP_EXPORT_FAILED,
                    DiagnosticLogStage.BACKUP_EXPORT,
                    error,
                    cause,
                )
            }
            _state.update { it.copy(backupBusy = false, message = error ?: "备份已导出，请妥善保管这个文件。", canUndoWater = false, canUndoFood = false) }
        }
    }
    fun dismissBackupReminder() {
        io.launch { repo.settings.dismissBackupReminder() }
    }
    fun pickBackup(uri: Uri) {
        if (_state.value.backupBusy) return
        _state.update { it.copy(backupBusy = true) }
        io.launch {
            var cause: Throwable? = null
            val result = try {
                repo.backup.readAndDecode(uri)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                cause = error
                BackupParseResult.Failure("无法读取备份文件，未导入。")
            }
            when (result) {
                is BackupParseResult.Success -> _state.update { it.copy(backupBusy = false, pendingRestore = result.envelope, message = null, canUndoWater = false, canUndoFood = false) }
                is BackupParseResult.Failure -> {
                    log(
                        DiagnosticLogLevel.WARN,
                        DiagnosticLogArea.BACKUP,
                        DiagnosticLogCode.BACKUP_IMPORT_FAILED,
                        DiagnosticLogStage.BACKUP_IMPORT,
                        result.message,
                        cause,
                    )
                    _state.update { it.copy(backupBusy = false, message = result.message, canUndoWater = false, canUndoFood = false) }
                }
            }
        }
    }
    fun cancelRestore() {
        if (!_state.value.backupBusy) _state.update { it.copy(pendingRestore = null) }
    }
    fun confirmRestore() {
        val s = _state.value
        val envelope = s.pendingRestore ?: return
        if (s.backupBusy) return
        _state.update { it.copy(backupBusy = true) }
        io.launch {
            var cause: Throwable? = null
            val error = try {
                repo.backup.restore(envelope)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                cause = error
                "恢复失败，本地数据已保留。请稍后重试。"
            }
            if (error != null) {
                log(
                    DiagnosticLogLevel.ERROR,
                    DiagnosticLogArea.BACKUP,
                    DiagnosticLogCode.BACKUP_RESTORE_FAILED,
                    DiagnosticLogStage.BACKUP_RESTORE,
                    error,
                    cause,
                )
            }
            if (error == null) {
                try {
                    repo.syncReminders()
                } catch (syncError: CancellationException) {
                    throw syncError
                } catch (syncError: Exception) {
                    log(
                        DiagnosticLogLevel.ERROR,
                        DiagnosticLogArea.DATA,
                        DiagnosticLogCode.REMINDER_SYNC_FAILED,
                        DiagnosticLogStage.REMINDER_SYNC,
                        error = syncError,
                    )
                }
            }
            _state.update { it.copy(backupBusy = false, pendingRestore = null, message = error ?: "备份已恢复，已回到这台手机。", canUndoWater = false, canUndoFood = false) }
        }
    }

    private fun reviewInput(s: AppUiState, plan: PlanEntity, onDate: LocalDate, previous: PlanAdjustmentEntity? = null): ReviewInput {
        val end = onDate.toEpochDay()
        val logs = s.entries.filter { it.loggedEpochDay in (end - 13)..end }.map {
            ReviewMealLog(it.loggedEpochDay, runCatching { com.joont.loseweight.domain.model.MealType.valueOf(it.mealType) }.getOrDefault(com.joont.loseweight.domain.model.MealType.SNACK), it.kcal, it.proteinG)
        }
        val weights = s.weights.filter { it.epochDay in (end - 13)..end }.map { WeightReading(it.epochDay, it.weightKg) }
        val exercises = s.exercises.filter { it.loggedEpochDay in (end - 13)..end }.map { ReviewExerciseLog(it.loggedEpochDay, it.durationMin) }
        val weightForBmi = s.weights.filter { it.epochDay <= end }.maxByOrNull { it.epochDay }?.weightKg
            ?: s.profile?.startWeightKg
        val bmiUnderweight = s.profile?.heightCm?.let { height ->
            weightForBmi?.let { WeightTrendCalculator.isUnderweight(WeightTrendCalculator.bmi(it, height)) } ?: false
        } ?: false
        return ReviewInput(
            evaluationDate = onDate, planStartDate = LocalDate.ofEpochDay(plan.effectiveFromEpochDay), currentTargetKcal = plan.targetKcal,
            currentProteinTargetG = plan.proteinG, floorKcal = if (s.profile?.sexForEnergy == EnergySex.MALE.name) 1500 else 1200,
            mealLogs = logs, weightReadings = weights, exerciseLogs = exercises,
            previousTooFast = previous?.ruleCode == RuleCode.TOO_FAST.name,
            plateauWatchActive = previous?.ruleCode in setOf(RuleCode.PLATEAU_WATCH.name, RuleCode.PROTEIN_FIRST.name),
            bmiUnderweight = bmiUnderweight,
        )
    }

    /** 到期判断的唯一入口：首期满足 14 天；采纳后从新计划生效日起冷却 14 天；数据不足 3 天后可再评估，其余观察或拒绝 14 天。 */
    private fun isReviewDue(s: AppUiState, plan: PlanEntity): Boolean {
        if (s.manualOnly) return false
        val today = s.today.toEpochDay()
        if (WeeklyReviewEvaluator.planDaysCompleted(LocalDate.ofEpochDay(plan.effectiveFromEpochDay), s.today) < WeeklyReviewEvaluator.WINDOW_DAYS) return false
        if (s.adjustments.any { it.status == "PROPOSED" && it.fromPlanId == plan.id }) return true
        val lastAccepted = s.adjustments.filter { it.status == "ACCEPTED" }.maxByOrNull { it.decidedAtMillis ?: it.createdAtMillis }
        if (lastAccepted != null) {
            val effective = s.plans.firstOrNull { it.id == lastAccepted.toPlanId }?.effectiveFromEpochDay ?: (lastAccepted.evaluatedOnEpochDay + 1)
            if (today < effective + WeeklyReviewEvaluator.WINDOW_DAYS) return false
        }
        val lastObservation = s.adjustments.filter { it.fromPlanId == plan.id && it.status in setOf("OBSERVED", "SKIPPED") }.maxByOrNull { it.evaluatedOnEpochDay }
        if (lastObservation != null) {
            val evaluatedOn = LocalDate.ofEpochDay(lastObservation.evaluatedOnEpochDay)
            val rule = runCatching { RuleCode.valueOf(lastObservation.ruleCode) }.getOrNull()
            val eligibleOn = rule?.let { WeeklyReviewEvaluator.nextReviewEligibleOn(evaluatedOn, it) }
                ?: evaluatedOn.plusDays(WeeklyReviewEvaluator.WINDOW_DAYS)
            if (s.today < eligibleOn) return false
        }
        return true
    }

    fun refreshReviewDue() {
        val s = _state.value
        if (s.loading) return
        val plan = s.planFor()
        _state.update { it.copy(reviewDue = plan != null && isReviewDue(it, plan)) }
    }

    private fun adviceFromRecord(rec: PlanAdjustmentEntity, plan: PlanEntity): ReviewAdvice? = runCatching {
        val root = org.json.JSONObject(rec.evidenceJson)
        fun nullableDouble(key: String): Double? = if (!root.has(key) || root.isNull(key)) null else root.optDouble(key)
        fun nullableInt(key: String): Int? = if (!root.has(key) || root.isNull(key)) null else root.optInt(key)
        val evidence = ReviewEvidence(
            effectiveDietDays = root.optInt("effectiveDietDays"),
            proteinTargetDays = root.optInt("proteinTargetDays"),
            recentWeightReadings = root.optInt("recentWeightReadings"),
            priorWeightReadings = root.optInt("priorWeightReadings"),
            averageKcal = nullableInt("averageKcal"), averageProteinG = nullableDouble("averageProteinG"),
            exerciseSessions = root.optInt("exerciseSessions"), exerciseMinutes = root.optInt("exerciseMinutes"),
            weeklyChangePercent = nullableDouble("weeklyChangePercent"), weeklyChangeKg = nullableDouble("weeklyChangeKg"),
            recentAverageWeightKg = nullableDouble("recentAverageWeightKg"), priorAverageWeightKg = nullableDouble("priorAverageWeightKg"),
            requiredProteinTargetDays = root.optInt("requiredProteinTargetDays"),
        )
        val parts = rec.recommendation.split("：", limit = 2)
        val code = RuleCode.valueOf(rec.ruleCode)
        val oldTarget = root.optInt("currentTargetKcal", plan.targetKcal)
        val proposal = if (rec.deltaKcal != 0 && rec.status != "OBSERVED") {
            AdjustmentProposal(root.optInt("proposedTargetKcal", oldTarget + rec.deltaKcal), rec.deltaKcal, explanation = parts.getOrElse(1) { rec.recommendation })
        } else if (code == RuleCode.INCREASE_ACTIVITY) {
            AdjustmentProposal(oldTarget, 0, rec.userNote, parts.getOrElse(1) { rec.recommendation })
        } else null
        ReviewAdvice(code, parts.first(), parts.getOrElse(1) { "" }, evidence, proposal)
    }.getOrNull()

    /**
     * 手动打开随时可看行为回顾；只有到期才把评估写入台账。
     * 待决建议保持原样，直到用户采纳或选择暂不调整。
     */
    fun openReview() {
        if (_state.value.reviewBusy) return
        _state.update { it.copy(reviewBusy = true, reviewMessage = null, reviewSession = null) }
        io.launch {
            val s = _state.value
            val plan = s.planFor()
            if (plan == null) {
                if (s.manualOnly) {
                    val manualAdvice = ReviewAdvice(
                        RuleCode.INSUFFICIENT_DATA, "记录本身就有意义",
                        "记录模式不设置热量目标，也不给出增减建议。你只是在看见自己的节奏。",
                        ReviewEvidence(
                            effectiveDietDays = 0, proteinTargetDays = 0, recentWeightReadings = 0,
                            priorWeightReadings = 0, averageKcal = null, averageProteinG = null,
                            exerciseSessions = 0, exerciseMinutes = 0, weeklyChangePercent = null,
                        ),
                    )
                    _state.update { it.copy(reviewBusy = false, reviewSession = ReviewSession(manualAdvice, null, "MANUAL", s.today.toEpochDay())) }
                } else {
                    _state.update { it.copy(reviewBusy = false, reviewMessage = "还没有可回顾的计划，完成筛查与计划设置后再来看看。") }
                }
                return@launch
            }
            val today = s.today
            val existing = s.adjustments.firstOrNull { it.status == "PROPOSED" && it.fromPlanId == plan.id }
                ?: s.adjustments.firstOrNull { it.fromPlanId == plan.id && it.evaluatedOnEpochDay == today.toEpochDay() }
            val storedAdvice = existing?.let { adviceFromRecord(it, plan) }
            val prior = s.adjustments.filter { it.fromPlanId == plan.id && it.status in setOf("OBSERVED", "SKIPPED") }.maxByOrNull { it.evaluatedOnEpochDay }
            val currentAdvice = WeeklyReviewEvaluator.evaluate(reviewInput(s, plan, today, prior))
            if (currentAdvice.code == RuleCode.UNDERWEIGHT) {
                val lowRecord = existing?.takeIf { it.ruleCode == RuleCode.UNDERWEIGHT.name }
                val advice = if (lowRecord != null) storedAdvice ?: currentAdvice else currentAdvice
                var recordId = lowRecord?.id
                val hasPending = s.adjustments.any { it.status == "PROPOSED" && it.fromPlanId == plan.id }
                if (isReviewDue(s, plan) && !hasPending) {
                    val saved = runCatching { repo.recordReview(advice, plan, today, now()) }.getOrNull()
                    recordId = saved?.id ?: recordId
                }
                _state.update {
                    it.copy(
                        reviewBusy = false,
                        reviewSession = ReviewSession(advice, recordId, "OBSERVED", today.toEpochDay()),
                        reviewMessage = null,
                    )
                }
                refreshReviewDue()
                return@launch
            }
            if (existing != null && storedAdvice != null) {
                _state.update { it.copy(reviewBusy = false, reviewSession = ReviewSession(storedAdvice, existing.id, existing.status, existing.evaluatedOnEpochDay)) }
                refreshReviewDue()
                return@launch
            }
            val advice = currentAdvice
            if (isReviewDue(s, plan)) {
                val saved = runCatching { repo.recordReview(advice, plan, today, now()) }.getOrNull()
                if (saved != null) {
                    _state.update { it.copy(reviewBusy = false, reviewSession = ReviewSession(advice, saved.id, saved.status, today.toEpochDay())) }
                } else {
                    _state.update { it.copy(reviewBusy = false, reviewMessage = "这次回顾暂时没能保存，请稍后再试。") }
                }
            } else {
                _state.update { it.copy(reviewBusy = false, reviewSession = ReviewSession(advice, null, "PREVIEW", today.toEpochDay())) }
            }
        }
    }

    fun clearReviewNotice() = _state.update { it.copy(reviewMessage = null) }

    /** 行为回顾可任选过去某一周；只读日志，不生成或修改目标。 */
    fun weeklyBehavior(onDate: LocalDate): WeeklyBehaviorSummary? {
        val s = _state.value
        if (s.manualOnly) return null
        val plan = s.planFor() ?: return null
        return WeeklyReviewEvaluator.behaviorSummary(reviewInput(s, plan, onDate))
    }

    /** 这一周先做的一件小事：只看阶段与最近 7 天的记录，不修改预算。 */
    fun weeklyFocus(onDate: LocalDate = _state.value.today): WeeklyFocus? {
        val s = _state.value
        val plan = s.planFor() ?: return null
        if (s.manualOnly) return null
        val todayEpochDay = onDate.toEpochDay()
        val week = PlanPhaseCalculator.weekFor(plan.startEpochDay, todayEpochDay)
        return WeeklyFocusRules.evaluate(
            phase = PlanPhaseCalculator.phaseForWeek(week),
            finished = PlanPhaseCalculator.isFinished(plan.startEpochDay, todayEpochDay),
            summary = weeklyBehavior(onDate),
        )
    }

    private fun decideReview(accept: Boolean) {
        val session = _state.value.reviewSession ?: return
        if (_state.value.reviewBusy || session.status != "PROPOSED") return
        val id = session.recordId ?: return
        _state.update { it.copy(reviewBusy = true, reviewMessage = null) }
        io.launch {
            val s = _state.value
            val plan = s.planFor()
            val profile = s.profile
            val error = if (plan == null || profile == null) "未找到当前计划或身体档案。" else runCatching {
                if (accept) repo.acceptAdjustment(id, session.advice, plan, profile, s.today, now()) else repo.skipAdjustment(id, plan, now())
            }.getOrElse { "保存失败，请稍后重试。" }
            _state.update {
                if (error == null) it.copy(
                    reviewBusy = false,
                    reviewSession = session.copy(status = if (accept) "ACCEPTED" else "SKIPPED"),
                    reviewDue = false,
                    reviewMessage = if (accept) "已采用建议，新预算从今天开始生效。" else if (session.advice.code == RuleCode.INSUFFICIENT_DATA) "已保持当前计划，3 天后可以再回顾一次。" else "已保持当前计划，未来 14 天内不会再重复提醒这条建议。",
                ) else it.copy(reviewBusy = false, reviewMessage = error)
            }
        }
    }
    fun acceptReview() = decideReview(true)
    fun skipReview() = decideReview(false)

    class Factory(
        private val repo: HealthRepository,
        private val updateRepo: UpdateRepository,
        private val updateWorkController: UpdateWorkController,
        private val stepSensorSource: StepSensorSource,
        private val diagnostics: DiagnosticLogStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LoseWeightViewModel(repo, updateRepo, updateWorkController, stepSensorSource, diagnostics) as T
    }
}

fun formatKcal(value: Int): String = java.text.NumberFormat.getIntegerInstance(java.util.Locale.CHINA).format(value)
fun LocalDate.cnMonthDay(): String = "${monthValue}月${dayOfMonth}日"
fun minutesToClock(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)
fun clockToMinutes(text: String): Int? {
    val parts = text.split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}
fun formatBackupTime(iso: String): String = runCatching {
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(iso))
}.getOrDefault(iso)
