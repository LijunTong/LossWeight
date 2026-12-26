package com.joont.loseweight.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.joont.loseweight.BuildConfig
import com.joont.loseweight.R
import com.joont.loseweight.data.backup.BackupCodec
import com.joont.loseweight.data.ThemeMode
import com.joont.loseweight.data.ThemePalette
import com.joont.loseweight.data.local.ExerciseEntryEntity
import com.joont.loseweight.data.local.FoodEntryEntity
import com.joont.loseweight.data.local.FoodWithPortions
import com.joont.loseweight.data.local.DailyStepsEntity
import com.joont.loseweight.data.local.PlanEntity
import com.joont.loseweight.data.local.WaistEntryEntity
import com.joont.loseweight.data.local.WaterEntryEntity
import com.joont.loseweight.data.local.WeightEntryEntity
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.model.FoodIcon
import com.joont.loseweight.domain.review.RuleCode
import com.joont.loseweight.domain.suggestion.DailySuggestion
import com.joont.loseweight.domain.rules.ExerciseCalculator
import com.joont.loseweight.domain.rules.DailyAverageCalculator
import com.joont.loseweight.domain.rules.DailyBudgetRules
import com.joont.loseweight.domain.rules.EnergyPlanCalculator
import com.joont.loseweight.domain.rules.PlanOutlook
import com.joont.loseweight.domain.rules.PlanOutlookCalculator
import com.joont.loseweight.domain.rules.PlanPhaseCalculator
import com.joont.loseweight.domain.rules.RecordTimeRules
import com.joont.loseweight.domain.rules.WeightGoalProgress
import com.joont.loseweight.domain.rules.WeightReading
import com.joont.loseweight.domain.rules.WeightTrendCalculator
import com.joont.loseweight.ui.theme.*
import com.joont.loseweight.ui.ai.AiAssistantScreen
import com.joont.loseweight.ui.ai.AiAssistantViewModel
import com.joont.loseweight.ui.ai.AiMark
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private val SlidingTabSpring = spring<Dp>(dampingRatio = 0.72f, stiffness = 340f)

/** 下拉刷新的触发距离：112.dp 高于系统默认 80.dp，同时比 240.dp 更容易触发。 */
private val RefreshThreshold = 112.dp
/** 下拉进度达到该比例才显示进度圈，避免轻拉就出现“正在刷新”的观感。 */
private const val RefreshIndicatorMinFraction = 0.65f

enum class MainTab(val label: String) {
    TODAY("今日"), RECORD("记录"), TREND("趋势"), ME("我的"),
}

private data class DeleteRequest(val title: String, val message: String, val onConfirm: () -> Unit)

private data class MainSnackbarMessage(
    val text: String,
    val canUndoWater: Boolean,
    val canUndoFood: Boolean,
    val today: LocalDate,
)

internal enum class MeSub(val title: String) {
    GOALS("日常目标"), APPEARANCE("显示与配色"), PROFILE("个人档案"),
    DATA("数据"), REMINDERS("通知提醒"), PLAN("计划详情"), DIAGNOSTICS("系统日志"),
}

/** 主界面之上的页面栈：每层只负责回到自己的上一层，底层始终是四个主 tab。 */
internal sealed interface MainRoute {
    data object Home : MainRoute
    data object Ai : MainRoute
    data object PlanSetup : MainRoute
    data object Rescreen : MainRoute
    data class Info(val doc: InfoDoc) : MainRoute
    data class MeSection(val sub: MeSub) : MainRoute
    data object Suggestions : MainRoute
    data object Review : MainRoute
    data class Food(val meal: String? = null) : MainRoute
}

internal fun foodEntryRoute(meal: MealType?): MainRoute.Food = MainRoute.Food(meal?.name)

private fun MainRoute.encode(): String = when (this) {
    MainRoute.Home -> "home"
    MainRoute.Ai -> "ai"
    MainRoute.PlanSetup -> "planSetup"
    MainRoute.Rescreen -> "rescreen"
    MainRoute.Suggestions -> "suggestions"
    MainRoute.Review -> "review"
    is MainRoute.Food -> "food:${meal.orEmpty()}"
    is MainRoute.Info -> "info:${doc.name}"
    is MainRoute.MeSection -> "me:${sub.name}"
}

private fun decodeMainRoute(raw: String): MainRoute? = when {
    raw == "home" -> MainRoute.Home
    raw == "ai" -> MainRoute.Ai
    raw == "planSetup" -> MainRoute.PlanSetup
    raw == "rescreen" -> MainRoute.Rescreen
    raw == "suggestions" -> MainRoute.Suggestions
    raw == "review" -> MainRoute.Review
    raw.startsWith("food:") -> MainRoute.Food(
        raw.removePrefix("food:").takeIf { meal -> MealType.entries.any { it.name == meal } },
    )
    raw.startsWith("info:") -> runCatching { MainRoute.Info(InfoDoc.valueOf(raw.removePrefix("info:"))) }.getOrNull()
    raw.startsWith("me:") -> runCatching { MainRoute.MeSection(MeSub.valueOf(raw.removePrefix("me:"))) }.getOrNull()
    else -> null
}

private fun MainRoute.stateKey(): String = encode()

private val MainRouteSaver = listSaver<AppBackStack<MainRoute>, String>(
    save = { stack -> stack.entries.map { it.encode() } },
    restore = { saved ->
        val routes = saved.mapNotNull(::decodeMainRoute)
        if (routes.isEmpty() || routes.first() != MainRoute.Home) {
            AppBackStack(listOf(MainRoute.Home))
        } else {
            AppBackStack(routes)
        }
    },
)

@Composable
fun MainScreen(
    s: AppUiState,
    vm: LoseWeightViewModel,
    aiVm: AiAssistantViewModel,
    onRequestStepPermission: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.TODAY) }
    var selectedEpochDay by rememberSaveable { mutableLongStateOf(s.today.toEpochDay()) }
    var showRecordMenu by rememberSaveable { mutableStateOf(false) }
    var weightDialogDay by remember { mutableStateOf<LocalDate?>(null) }
    var exerciseDialogDay by remember { mutableStateOf<LocalDate?>(null) }
    var stepsDialogDay by remember { mutableStateOf<LocalDate?>(null) }
    var waterDialogDay by remember { mutableStateOf<LocalDate?>(null) }
    var editingWater by remember { mutableStateOf<WaterEntryEntity?>(null) }
    var foodEntryDay by remember { mutableStateOf<LocalDate?>(null) }
    var showWaterServing by remember { mutableStateOf(false) }
    var promptedUpdateVersion by rememberSaveable { mutableStateOf<String?>(null) }
    val saveableStates = rememberSaveableStateHolder()
    val overlayStates = rememberSaveableStateHolder()
    var routeStack by rememberSaveable(stateSaver = MainRouteSaver) {
        mutableStateOf(AppBackStack(listOf<MainRoute>(MainRoute.Home)))
    }
    val route = routeStack.current
    val pushRoute: (MainRoute) -> Unit = { routeStack = routeStack.push(it) }
    val popRoute: () -> Unit = { routeStack = routeStack.pop() }
    val pagerState = rememberPagerState(initialPage = tab.ordinal, pageCount = { MainTab.entries.size })
    LaunchedEffect(tab) {
        if (pagerState.currentPage != tab.ordinal) {
            pagerState.animateScrollToPage(tab.ordinal)
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val visibleTab = MainTab.entries[page]
            if (tab != visibleTab) {
                tab = visibleTab
                showRecordMenu = false
            }
        }
    }
    var pendingDelete by remember { mutableStateOf<DeleteRequest?>(null) }
    var editingFood by remember { mutableStateOf<FoodEntryEntity?>(null) }
    var editingExercise by remember { mutableStateOf<ExerciseEntryEntity?>(null) }
    var focusAiComposer by rememberSaveable { mutableStateOf(false) }
    val infoSnackbar = remember { SnackbarHostState() }
    var isRefreshing by remember { mutableStateOf(false) }
    val pullState = rememberPullToRefreshState()
    val refreshScope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as? Activity
    val exitBackGuard = remember { ExitBackGuard() }
    var exitReminderVisible by remember { mutableStateOf(false) }
    var exitReminderSequence by remember { mutableIntStateOf(0) }
    val mainPageActive = route == MainRoute.Home
    LaunchedEffect(mainPageActive) {
        if (!mainPageActive) {
            exitBackGuard.reset()
            exitReminderSequence = 0
            exitReminderVisible = false
        }
    }
    if (mainPageActive) {
        key(tab) {
            SnackbarMessageEffect(
                snackbarHostState = infoSnackbar,
                message = s.message?.let { MainSnackbarMessage(it, s.canUndoWater, s.canUndoFood, s.today) },
                onConsume = vm::clearMessage,
            ) { notice ->
                val result = infoSnackbar.showSnackbar(
                    message = notice.text,
                    actionLabel = if (notice.canUndoWater || notice.canUndoFood) "撤回" else null,
                    duration = if (notice.canUndoWater || notice.canUndoFood) SnackbarDuration.Long else SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    when {
                        notice.canUndoFood -> vm.undoFoodAdd()
                        notice.canUndoWater -> vm.undoWater(notice.today)
                    }
                }
            }
        }
    }
    // 首次进入主界面检查一次；之后每次回到前台按节流规则刷新。
    LaunchedEffect(Unit) { vm.checkForUpdate() }
    LaunchedEffect(Unit) { vm.refreshToday() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            vm.refreshToday()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.checkForUpdate() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.refreshToday()
    }
    var lastKnownTodayEpochDay by rememberSaveable { mutableLongStateOf(s.today.toEpochDay()) }
    LaunchedEffect(s.today) {
        val newToday = s.today.toEpochDay()
        if (selectedEpochDay == lastKnownTodayEpochDay) selectedEpochDay = newToday
        lastKnownTodayEpochDay = newToday
    }
    LaunchedEffect(route, s.updateCheck.release?.version) {
        if (route is MainRoute.Info && route.doc == InfoDoc.ABOUT) {
            s.updateCheck.release?.version?.let { promptedUpdateVersion = it }
        }
    }
    LaunchedEffect(s.plans, s.adjustments, s.loading, s.manualOnly, s.today) { vm.refreshReviewDue() }
    if (route != MainRoute.Home) {
        overlayStates.SaveableStateProvider(route.stateKey()) {
            when (val currentRoute = route) {
                MainRoute.Home -> Unit
                MainRoute.Ai -> AiAssistantScreen(
                    s,
                    aiVm,
                    focusComposerOnOpen = focusAiComposer,
                    onFocusComposerHandled = { focusAiComposer = false },
                    onBack = {
                        focusAiComposer = false
                        popRoute()
                    },
                )
                MainRoute.PlanSetup -> Box(Modifier.fillMaxSize()) {
                    OnboardingRoot(vm, onFinished = popRoute, onCancel = popRoute)
                    Text(
                        "取消",
                        color = Amber,
                        style = AppText.Title,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 8.dp, end = 20.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = popRoute)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                MainRoute.Rescreen -> RescreenScreen(s, vm) {
                    tab = MainTab.ME
                    popRoute()
                }
                is MainRoute.Info -> InfoScreen(
                    currentRoute.doc,
                    onBack = popRoute,
                    updateCheck = s.updateCheck,
                    updateWork = s.updateWork,
                    onCheckUpdate = { vm.checkForUpdate(force = true) },
                    refreshUpdateOnOpen = true,
                    onDownloadUpdate = { vm.enqueueUpdateDownload() },
                    onCancelDownload = { vm.clearUpdateWork() },
                    onInstallUpdate = {
                        s.updateWork.localPath?.let { path -> launchUpdateInstall(context, path, vm) }
                    },
                )
                is MainRoute.MeSection -> MeSubScreen(
                    s, vm, currentRoute.sub,
                    onBack = popRoute,
                    onReview = { pushRoute(MainRoute.Review) },
                )
                MainRoute.Suggestions -> SuggestionScreen(
                    s,
                    plan = s.planFor(),
                    onBack = popRoute,
                    onAskAi = { prompt ->
                        aiVm.updateInput(prompt)
                        focusAiComposer = true
                        pushRoute(MainRoute.Ai)
                    },
                )
                MainRoute.Review -> ReviewScreen(s, vm, onClose = popRoute)
                is MainRoute.Food -> AddFoodPage(
                    s,
                    vm,
                    foodEntryDay ?: s.today,
                    initialMeal = currentRoute.meal?.let { name -> MealType.entries.firstOrNull { it.name == name } },
                    onDismiss = {
                        popRoute()
                        foodEntryDay = null
                    },
                    onAiEstimate = { prompt ->
                        aiVm.updateInput(prompt)
                        focusAiComposer = false
                        foodEntryDay = null
                        routeStack = routeStack.pop().push(MainRoute.Ai)
                    },
                    onOpenAi = {
                        focusAiComposer = true
                        foodEntryDay = null
                        routeStack = routeStack.pop().push(MainRoute.Ai)
                    },
                )
            }
        }
        return
    }
    val plan = s.planFor()
    val todayEpochDay = s.today.toEpochDay()
    val entriesToday = remember(s.entries, todayEpochDay) { s.entries.filter { it.loggedEpochDay == todayEpochDay } }
    val waterToday = remember(s.water, todayEpochDay) { s.water.filter { it.epochDay == todayEpochDay }.sumOf { it.amountMl } }
    val exercisesToday = remember(s.exercises, todayEpochDay) { s.exercises.filter { it.loggedEpochDay == todayEpochDay } }
    val selectedIsToday = selectedEpochDay == s.today.toEpochDay()
    val selectedEntries = remember(s.entries, selectedEpochDay) { s.entries.filter { it.loggedEpochDay == selectedEpochDay } }
    val selectedWaterEntries = remember(s.water, selectedEpochDay) {
        s.water.filter { it.epochDay == selectedEpochDay }.sortedBy { it.loggedAtMillis }
    }
    val selectedWater = remember(selectedWaterEntries) { selectedWaterEntries.sumOf { it.amountMl } }
    val selectedExercises = remember(s.exercises, selectedEpochDay) { s.exercises.filter { it.loggedEpochDay == selectedEpochDay } }
    val selectedSteps = remember(s.steps, selectedEpochDay) { s.steps.firstOrNull { it.epochDay == selectedEpochDay }?.steps ?: 0 }
    val selectedDate = remember(selectedEpochDay) { LocalDate.ofEpochDay(selectedEpochDay) }
    val openReview = { pushRoute(MainRoute.Review) }
    fun requestFoodDelete(id: String) {
        val entry = s.entries.firstOrNull { it.id == id } ?: return
        pendingDelete = DeleteRequest(
            title = "删除这条饮食记录？",
            message = "将删除「${entry.nameSnapshot}」这条记录，今日摄入与营养汇总会随之更新。删除后无法恢复。",
            onConfirm = { vm.deleteFood(id) },
        )
    }
    fun requestWaterDelete(id: String) {
        val entry = s.water.firstOrNull { it.id == id } ?: return
        pendingDelete = DeleteRequest(
            title = "删除这条饮水记录？",
            message = "将删除 ${RecordTimeRules.clockText(entry.loggedAtMillis)} 的 ${entry.amountMl} ml 饮水记录，当日饮水与趋势汇总会随之更新。删除后无法恢复。",
            onConfirm = { vm.deleteWater(id) },
        )
    }
    fun requestFoodEdit(id: String) {
        editingFood = s.entries.firstOrNull { it.id == id }
    }
    fun requestExerciseDelete(id: String) {
        val entry = s.exercises.firstOrNull { it.id == id } ?: return
        pendingDelete = DeleteRequest(
            title = "删除这条运动记录？",
            message = "将删除「${entry.nameSnapshot}」的 ${entry.durationMin} 分钟记录，今日运动摘要会随之更新。运动消耗不计入摄入预算，删除后无法恢复。",
            onConfirm = { vm.deleteExercise(id) },
        )
    }
    fun refreshContent() {
        if (isRefreshing) return
        isRefreshing = true
        if (tab == MainTab.RECORD) selectedEpochDay = s.today.toEpochDay()
        vm.refreshToday()
        vm.refreshReviewDue()
        refreshScope.launch {
            delay(320)
            vm.notifyUser("已更新到最新")
            isRefreshing = false
        }
    }
    val availableUpdate = s.updateCheck.release
    val hasOpenOverlay = showRecordMenu || editingFood != null || weightDialogDay != null ||
        exerciseDialogDay != null || stepsDialogDay != null || waterDialogDay != null || editingWater != null ||
        editingExercise != null || pendingDelete != null || showWaterServing ||
        (availableUpdate != null && availableUpdate.version != promptedUpdateVersion)
    BackHandler(enabled = mainPageActive && !hasOpenOverlay) {
        if (exitBackGuard.onBack(SystemClock.elapsedRealtime())) {
            exitReminderVisible = false
            activity?.finish()
        } else {
            exitReminderSequence += 1
        }
    }
    LaunchedEffect(hasOpenOverlay, exitReminderSequence) {
        if (hasOpenOverlay) {
            exitBackGuard.reset()
            exitReminderSequence = 0
            exitReminderVisible = false
        } else if (exitReminderSequence > 0) {
            exitReminderVisible = true
            delay(ExitBackGuard.WindowMillis)
            exitReminderVisible = false
        }
    }
    Scaffold(
        containerColor = Bg,
        contentWindowInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout),
        snackbarHost = {
            Box(Modifier.fillMaxSize()) {
                SnackbarHost(
                    infoSnackbar,
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
                ) { data ->
                    Snackbar(data, containerColor = BrandSurface, contentColor = OnBrand, shape = RoundedCornerShape(16.dp))
                }
                if (exitReminderVisible) {
                    Snackbar(
                        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp).padding(horizontal = 20.dp),
                        containerColor = BrandSurface,
                        contentColor = OnBrand,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(stringResource(R.string.exit_back_hint))
                    }
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            Box(
                Modifier.fillMaxSize().pullToRefresh(
                    isRefreshing = isRefreshing,
                    onRefresh = ::refreshContent,
                    state = pullState,
                    threshold = RefreshThreshold,
                ),
            ) {
                if (isRefreshing || pullState.distanceFraction >= RefreshIndicatorMinFraction) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.TopCenter).size(28.dp),
                        color = Amber,
                        trackColor = AccentSoft,
                    )
                }
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !showRecordMenu,
                    modifier = Modifier.fillMaxSize()
                        .then(if (showRecordMenu) Modifier.clearAndSetSemantics {} else Modifier),
                ) { page ->
                    val currentTab = MainTab.entries[page]
                    saveableStates.SaveableStateProvider(currentTab.name) {
                        when (currentTab) {
                            MainTab.TODAY -> TodayScreen(
                                s,
                                plan,
                                entriesToday,
                                waterToday,
                                exercisesToday,
                                onRecord = { tab = MainTab.RECORD },
                                onCreatePlan = { pushRoute(MainRoute.PlanSetup) },
                                onSteps = { stepsDialogDay = s.today },
                                onAi = {
                                    focusAiComposer = false
                                    pushRoute(MainRoute.Ai)
                                },
                                onMeal = { meal ->
                                    foodEntryDay = s.today
                                    pushRoute(MainRoute.Food(meal.name))
                                },
                                onSuggestion = { pushRoute(MainRoute.Suggestions) },
                                onBackup = { pushRoute(MainRoute.MeSection(MeSub.DATA)) },
                                onDismissBackupReminder = { vm.dismissBackupReminder() },
                            )
                            MainTab.RECORD -> RecordScreen(
                                s, plan, selectedEntries, selectedWater, selectedExercises, s.foods,
                                isToday = selectedIsToday,
                                selectedEpochDay = selectedEpochDay,
                                waterEntries = selectedWaterEntries,
                                stepCount = selectedSteps,
                                onDateSelected = { selectedEpochDay = it },
                                onFood = { meal ->
                                    foodEntryDay = selectedDate
                                    pushRoute(foodEntryRoute(meal))
                                },
                                onExercise = { exerciseDialogDay = selectedDate },
                                onAddWater = { waterDialogDay = selectedDate },
                                onEditWater = { editingWater = it },
                                onWater = { vm.addWater(s.today, s.prefs.waterServingMl) },
                                onUndoWater = { vm.undoWater(s.today) },
                                onEditWaterServing = { showWaterServing = true },
                                onSteps = { stepsDialogDay = selectedDate },
                                onBody = { weightDialogDay = selectedDate },
                                onEditFood = ::requestFoodEdit,
                                onEditExercise = { id -> editingExercise = s.exercises.firstOrNull { it.id == id } },
                            )
        MainTab.TREND -> TrendScreen(s, onWeight = { weightDialogDay = s.today }, onEditBodyDate = { weightDialogDay = it })
                            MainTab.ME -> MeScreen(
                                s,
                                plan,
                                vm,
                                onReview = openReview,
                                onRedoScreening = { pushRoute(MainRoute.Rescreen) },
                                onInfo = { doc -> pushRoute(MainRoute.Info(doc)) },
                                onSub = { pushRoute(MainRoute.MeSection(it)) },
                            )
                        }
                    }
                }
            }
            RecordQuickMenu(
                visible = showRecordMenu,
                onDismiss = { showRecordMenu = false },
                onFood = { showRecordMenu = false; foodEntryDay = s.today; pushRoute(MainRoute.Food()) },
                onAi = {
                    showRecordMenu = false
                    focusAiComposer = false
                    pushRoute(MainRoute.Ai)
                },
                onWater = { showRecordMenu = false; vm.addWater(s.today, s.prefs.waterServingMl) },
                onWeight = { showRecordMenu = false; weightDialogDay = s.today },
                onExercise = { showRecordMenu = false; exerciseDialogDay = s.today },
            )
            RootPageFooter(
                tab = tab,
                isAddExpanded = showRecordMenu,
                onTab = { tab = it; showRecordMenu = false },
                onAdd = { showRecordMenu = !showRecordMenu },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
    if (availableUpdate != null && availableUpdate.version != promptedUpdateVersion) {
        AlertDialog(
            onDismissRequest = { promptedUpdateVersion = availableUpdate.version },
            title = {
                Text("有新版本 ${availableUpdate.version}", color = Ink, style = AppText.Title, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text("可以在「版本与许可」查看更新说明并下载。", color = Muted, style = AppText.Body)
            },
            confirmButton = {
                ActionButton("去看看", {
                    promptedUpdateVersion = availableUpdate.version
                    pushRoute(MainRoute.Info(InfoDoc.ABOUT))
                })
            },
            dismissButton = {
                ActionButton("稍后", { promptedUpdateVersion = availableUpdate.version }, filled = false)
            },
            containerColor = Paper,
        )
    }
    editingFood?.let { entry ->
        EditFoodLogDialog(
            s, entry, vm,
            onDismiss = { editingFood = null },
            onDelete = { editingFood = null; requestFoodDelete(entry.id) },
        )
    }
    weightDialogDay?.let { day -> WeightDialog(s, vm, day) { weightDialogDay = null } }
    exerciseDialogDay?.let { day -> ExerciseDialog(s, vm, day, onDismiss = { exerciseDialogDay = null }) }
    if (showWaterServing) WaterServingDialog(s.prefs.waterServingMl, onDismiss = { showWaterServing = false }) { ml ->
        vm.saveWaterServing(ml)
        showWaterServing = false
    }
    stepsDialogDay?.let { day ->
        StepsDialog(
            s = s,
            day = day,
            onDismiss = { stepsDialogDay = null },
            onRequestAutoSteps = onRequestStepPermission,
            onRetryAutoSteps = vm::retryAutoSteps,
            onSave = { pickedDay, value -> vm.saveSteps(pickedDay, value) },
            onMove = { from, to, value -> vm.moveSteps(from, to, value) },
        )
    }
    waterDialogDay?.let { day ->
        WaterLogDialog(s, vm, day, onDismiss = { waterDialogDay = null })
    }
    editingWater?.let { entry ->
        WaterLogDialog(
            s, vm, LocalDate.ofEpochDay(entry.epochDay),
            onDismiss = { editingWater = null },
            existing = entry,
            onDelete = {
                val id = entry.id
                editingWater = null
                requestWaterDelete(id)
            },
        )
    }
    editingExercise?.let { entry ->
        ExerciseDialog(
            s, vm, s.today,
            existing = entry,
            onDismiss = { editingExercise = null },
            onDelete = { editingExercise = null; requestExerciseDelete(entry.id) },
        )
    }
    pendingDelete?.let { request ->
        DeleteConfirmDialog(request.title, request.message, onDismiss = { pendingDelete = null }) {
            request.onConfirm()
            pendingDelete = null
        }
    }
}

@Composable
private fun RootPageFooter(
    tab: MainTab,
    isAddExpanded: Boolean,
    onTab: (MainTab) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.fillMaxWidth().navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, bottom = 10.dp),
    ) {
        val shape = RoundedCornerShape(50)
        val navHeight = if (LocalDensity.current.fontScale >= 1.4f) 68.dp else Dimens.FloatingNavHeight
        Box(
            Modifier.fillMaxWidth().height(navHeight)
                .softShadow(shape, 26.dp)
                .clip(shape)
                .background(Paper.copy(alpha = .97f))
                .border(1.dp, Line, shape),
        ) {
            val slots = listOf(MainTab.TODAY, MainTab.RECORD, null, MainTab.TREND, MainTab.ME)
            Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                slots.forEach { item ->
                    if (item == null) Spacer(Modifier.weight(1f))
                    else BottomItem(item, tab == item, { onTab(item) }, Modifier.weight(1f))
                }
            }
        }
        val circle = CircleShape
        val rotation by animateFloatAsState(if (isAddExpanded) 45f else 0f, tween(180), label = "addRotation")
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = (-12).dp).size(48.dp)
                .softShadow(circle, 18.dp)
                .clip(circle).background(Amber)
                .border(2.dp, Bg, circle)
                .clickable(role = Role.Button, onClick = onAdd)
                .semantics { contentDescription = if (isAddExpanded) "收起添加记录菜单" else "添加记录" },
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(AppGlyph.PLUS, AmberInk, Modifier.size(22.dp).rotate(rotation), 2.2.dp)
        }
    }
}

@Composable
private fun BottomItem(item: MainTab, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val tint by animateColorAsState(if (isSelected) Amber else Muted, tween(220), label = "tabTint")
    val fill by animateFloatAsState(if (isSelected) 1f else 0f, tween(220), label = "tabFill")
    Column(
        modifier.fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { selected = isSelected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        NavGlyphIcon(item, tint, Modifier.size(22.dp), if (isSelected) 1.9f else 1.6f, fill)
        Spacer(Modifier.height(1.dp))
        Text(
            item.label, color = tint, fontSize = 11.sp, lineHeight = 12.sp, letterSpacing = .3.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun NavGlyphIcon(
    tab: MainTab,
    tint: Color,
    modifier: Modifier = Modifier,
    strokeDp: Float = 1.6f,
    fillFraction: Float = 0f,
) {
    val surface = Paper
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = strokeDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun path(vararg points: Float, close: Boolean = false) = Path().apply {
            moveTo(u * points[0], u * points[1])
            for (i in 2 until points.size step 2) lineTo(u * points[i], u * points[i + 1])
            if (close) close()
        }
        when (tab) {
            MainTab.TODAY -> {
                drawPath(path(4.2f, 10.8f, 12f, 3.9f, 19.8f, 10.8f, 18.4f, 20f, 5.6f, 20f, close = true), tint, alpha = fillFraction)
                drawRoundRect(
                    surface, topLeft = Offset(u * 10f, u * 14.4f), size = Size(u * 4f, u * 5.2f),
                    cornerRadius = CornerRadius(u * 1f, u * 1f), alpha = fillFraction,
                )
                drawPath(path(4.5f, 10.6f, 12f, 4.2f, 19.5f, 10.6f), tint, style = stroke)
                drawPath(path(6f, 9.4f, 6f, 19.6f, 18f, 19.6f, 18f, 9.4f), tint, style = stroke)
                drawPath(path(10f, 19.6f, 10f, 14.4f, 14f, 14.4f, 14f, 19.6f), tint, style = stroke)
            }
            MainTab.RECORD -> {
                val detailColor = lerp(tint, surface, fillFraction)
                drawRoundRect(
                    tint, topLeft = Offset(u * 4.5f, u * 3.5f), size = Size(u * 15f, u * 17f),
                    cornerRadius = CornerRadius(u * 3f, u * 3f), alpha = fillFraction,
                )
                drawRoundRect(
                    tint, topLeft = Offset(u * 4.5f, u * 3.5f), size = Size(u * 15f, u * 17f),
                    cornerRadius = CornerRadius(u * 3f, u * 3f), style = stroke,
                )
                drawCircle(detailColor, u * 1.1f, Offset(u * 9f, u * 9f))
                drawCircle(detailColor, u * 1.1f, Offset(u * 9f, u * 13f))
                drawLine(detailColor, Offset(u * 12f, u * 9f), Offset(u * 16f, u * 9f), stroke.width, StrokeCap.Round)
                drawLine(detailColor, Offset(u * 12f, u * 13f), Offset(u * 16f, u * 13f), stroke.width, StrokeCap.Round)
                drawLine(detailColor, Offset(u * 8.5f, u * 17f), Offset(u * 14.5f, u * 17f), stroke.width, StrokeCap.Round)
            }
            MainTab.TREND -> {
                drawPath(path(4f, 18.5f, 9.4f, 13f, 12.9f, 16f, 20f, 8.2f), tint, style = stroke)
                drawPath(path(15.4f, 8.2f, 20f, 8.2f, 20f, 12.8f), tint, style = stroke)
                drawCircle(tint, u * 1.6f, Offset(u * 12.9f, u * 16f))
                drawPath(
                    path(15.4f, 8.2f, 20f, 8.2f, 20f, 12.8f, close = true), tint, alpha = fillFraction,
                )
                drawPath(
                    path(4f, 18.5f, 9.4f, 13f, 12.9f, 16f, 20f, 8.2f), tint,
                    style = Stroke(width = stroke.width + 1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    alpha = fillFraction,
                )
            }
            MainTab.ME -> {
                drawCircle(tint, u * 3.4f, Offset(u * 12f, u * 8f))
                val shoulders = Path().apply {
                    moveTo(u * 5f, u * 19.8f)
                    cubicTo(u * 5.6f, u * 16.2f, u * 8.5f, u * 14.2f, u * 12f, u * 14.2f)
                    cubicTo(u * 15.5f, u * 14.2f, u * 18.4f, u * 16.2f, u * 19f, u * 19.8f)
                }
                drawPath(shoulders, tint, style = stroke)
                val shouldersFilled = Path().apply {
                    moveTo(u * 5f, u * 20f)
                    cubicTo(u * 5.6f, u * 16.2f, u * 8.5f, u * 14.2f, u * 12f, u * 14.2f)
                    cubicTo(u * 15.5f, u * 14.2f, u * 18.4f, u * 16.2f, u * 19f, u * 20f)
                    close()
                }
                drawPath(shouldersFilled, tint, alpha = fillFraction)
            }
        }
    }
}

@Composable
private fun GreetingHeader(name: String, today: LocalDate, onAi: () -> Unit) {
    val greeting = when (LocalTime.now().hour) { in 5..10 -> "早上好"; in 11..17 -> "下午好"; else -> "晚上好" }
    val dateLine = "${today.monthValue} 月 ${today.dayOfMonth} 日 · " + if (name.isBlank()) greeting else "$greeting，$name"
    RootPageHeader(
        title = "今日",
        subtitle = dateLine,
        action = { AiHintButton(onAi) },
    )
}

/** 右上角 AI 入口：短暂呼吸几次的光晕与缩放，提示这里可以点，停住后不持续重绘。 */
@Composable
private fun AiHintButton(onAi: () -> Unit) {
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        repeat(3) {
            pulse.animateTo(1f, tween(1200, easing = FastOutSlowInEasing))
            pulse.animateTo(0f, tween(1400, easing = FastOutSlowInEasing))
        }
    }
    val glow = pulse.value
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onAi)
            .semantics { contentDescription = "问 AI" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(46.dp).graphicsLayer {
                val scale = 0.88f + 0.18f * glow
                scaleX = scale
                scaleY = scale
                alpha = 0.10f + 0.24f * glow
            }.background(Amber, CircleShape),
        )
        Box(
            Modifier.size(40.dp).graphicsLayer {
                val scale = 0.94f + 0.08f * glow
                scaleX = scale
                scaleY = scale
            }.softShadow(CircleShape, 10.dp).clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AiMark(size = 40.dp, highlighted = true)
        }
    }
}

@Composable
private fun WeekStrip(s: AppUiState, selectedEpochDay: Long, onSelect: (Long) -> Unit) {
    // 滚动显示最近 7 天（含今天），跨周也不会漏掉昨天的数据。
    val start = s.today.minusDays(6)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp)) {
        for (i in 0..6) {
            val day = start.plusDays(i.toLong())
            val epoch = day.toEpochDay()
            val isToday = day == s.today
            val isSelected = epoch == selectedEpochDay
            val logged = s.entries.any { it.loggedEpochDay == epoch } || s.weights.any { it.epochDay == epoch } || s.water.any { it.epochDay == epoch } || s.exercises.any { it.loggedEpochDay == epoch }
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { onSelect(epoch) }
                    .semantics(mergeDescendants = true) { selected = isSelected; role = Role.Tab }
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("一二三四五六日"[day.dayOfWeek.value - 1].toString(), style = AppText.Label, color = if (isSelected || isToday) Amber else Muted, fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal)
                Spacer(Modifier.height(4.dp))
                Box(Modifier.size(width = 30.dp, height = 34.dp).clip(RoundedCornerShape(11.dp)).background(if (isSelected) Amber else Color.Transparent), contentAlignment = Alignment.Center) {
                    Text(day.dayOfMonth.toString(), style = AppText.Subtitle, fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium, color = if (isSelected) AmberInk else if (isToday) Amber else InkSoft)
                }
                Spacer(Modifier.height(3.dp))
                Box(Modifier.size(3.dp).clip(CircleShape).background(if (logged) (if (isSelected) Lime else if (isToday) Amber else ApricotStrong) else Color.Transparent))
            }
        }
    }
}

@Composable
private fun TodayScreen(
    s: AppUiState,
    plan: PlanEntity?,
    entries: List<FoodEntryEntity>,
    water: Int,
    exercises: List<ExerciseEntryEntity>,
    onRecord: () -> Unit,
    onCreatePlan: () -> Unit,
    onSteps: () -> Unit,
    onAi: () -> Unit,
    onMeal: (MealType) -> Unit,
    onSuggestion: () -> Unit,
    onBackup: () -> Unit,
    onDismissBackupReminder: () -> Unit,
) {
    val consumed = entries.sumOf { it.kcal }
    val name = s.prefs.displayName
    val steps = s.steps.firstOrNull { it.epochDay == s.today.toEpochDay() }?.steps ?: 0
    val exerciseMinutes = exercises.sumOf { it.durationMin }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, bottom = Dimens.FloatingNavClearance)) {
        GreetingHeader(name, s.today, onAi)
        if (!s.prefs.backupReminderDismissed) {
            Spacer(Modifier.height(10.dp))
            SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Text("给记录留一份备份", color = Ink, style = AppText.Body, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("记录只保存在这台手机里。花一分钟导出一次本地备份，换手机或误删时还能找回来。", color = Muted, style = AppText.Subtitle)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactButton("去备份", onBackup, Modifier.weight(1f), filled = true, fillWidth = true)
                    CompactButton("不再提醒", onDismissBackupReminder, Modifier.weight(1f), fillWidth = true)
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        if (plan == null) {
            PageSectionHeader("今日预算")
            Spacer(Modifier.height(4.dp))
            SoftCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandWordmark(size = 30.dp)
                    Spacer(Modifier.width(9.dp))
                    Text("仅记录模式", color = Amber, style = AppText.Body, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.defaultMinSize(minWidth = Dimens.TouchMin, minHeight = Dimens.TouchMin)
                            .clickable(onClick = onCreatePlan),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("创建计划", color = Amber, style = AppText.Label, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("今天已记录 $consumed kcal · ${entries.size} 条", color = Muted, style = AppText.Body)
            }
        } else {
            BudgetCard(s, plan, entries, consumed)
        }
        Spacer(Modifier.height(12.dp))
        val suggestions = todaySuggestions(s, plan)
        if (suggestions.isNotEmpty()) {
            PageSectionHeader(
                stringResource(R.string.suggestion_section_title),
                action = "查看今日建议",
                onAction = onSuggestion,
                actionGlyph = AppGlyph.CHEVRON_RIGHT,
                actionTint = Faint,
                actionStrokeWidth = 2.dp,
            )
            Spacer(Modifier.height(4.dp))
            TodaySuggestionCard(suggestions, onSuggestion)
            Spacer(Modifier.height(12.dp))
        }
        PageSectionHeader(
            "今日记录",
            action = "全部记录",
            onAction = onRecord,
            actionGlyph = AppGlyph.CHEVRON_RIGHT,
            actionTint = Faint,
            actionStrokeWidth = 2.dp,
        )
        Spacer(Modifier.height(4.dp))
        TodayMealStrip(entries, onMeal)
        Spacer(Modifier.height(14.dp))
        PageSectionHeader("今天的节奏", meta = "记一点，就很好")
        Spacer(Modifier.height(6.dp))
        TodayRhythm(
            waterMl = water,
            waterGoalMl = s.prefs.waterGoalMl,
            steps = steps,
            stepGoal = s.prefs.stepGoal,
            exerciseMinutes = exerciseMinutes,
            exerciseGoalMinutes = s.prefs.exerciseGoalMinutes,
            onRecord = onRecord,
            onSteps = onSteps,
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun TodayMealStrip(entries: List<FoodEntryEntity>, onMeal: (MealType) -> Unit) {
    val grouped = entries.groupBy { it.mealType }
    val meals = TodayMealDisplayOrder.map { meal -> meal to grouped[meal.name].orEmpty().sumOf { it.kcal } }
    SoftCard(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            meals.forEachIndexed { index, (meal, kcal) ->
                if (index > 0) {
                    Box(Modifier.width(1.dp).height(34.dp).background(Line))
                }
                Column(
                    Modifier.weight(1f).heightIn(min = 58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onMeal(meal) }
                        .semantics(mergeDescendants = true) {}
                        .padding(horizontal = 2.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(meal.label, color = Ink, style = AppText.Subtitle, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    if (kcal > 0) {
                        Text(
                            "${formatKcal(kcal)} kcal",
                            color = Amber,
                            style = AppText.Caption,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Text("还没记", color = Muted, style = AppText.Caption, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

internal val TodayMealDisplayOrder = listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK)

@Composable
private fun TodayRhythm(
    waterMl: Int,
    waterGoalMl: Int,
    steps: Int,
    stepGoal: Int,
    exerciseMinutes: Int,
    exerciseGoalMinutes: Int,
    onRecord: () -> Unit,
    onSteps: () -> Unit,
) {
    val largeText = LocalDensity.current.fontScale >= 1.25f
    val waterGoal = waterGoalMl.coerceAtLeast(1)
    val stepsGoal = stepGoal.coerceAtLeast(1)
    val exerciseGoal = exerciseGoalMinutes.coerceAtLeast(1)
    val waterPercent = rhythmPercent(waterMl, waterGoal)
    val stepsPercent = rhythmPercent(steps, stepsGoal)
    val waterCaption = if (waterMl >= waterGoal) {
        "$waterPercent% · 今天喝够了"
    } else {
        "$waterPercent% · 再喝 ${formatKcal(waterGoal - waterMl)} ml"
    }
    val stepsCaption = if (steps >= stepsGoal) {
        "$stepsPercent% · 已达标"
    } else {
        "$stepsPercent% · 还差 ${formatKcal(stepsGoal - steps)} 步"
    }
    val exerciseCaption = when {
        exerciseMinutes <= 0 -> "散散步、伸伸腰，动一动就算数"
        exerciseMinutes >= exerciseGoal -> "今天动了 $exerciseMinutes 分钟 · 已达标"
        else -> "今天动了 $exerciseMinutes 分钟 · 还差 ${exerciseGoal - exerciseMinutes} 分钟"
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (largeText) {
            RhythmSmallCard(
                modifier = Modifier.fillMaxWidth(), glyph = AppGlyph.DROP, glyphTint = MistInk, badgeColor = InfoSoft,
                title = "饮水", value = formatKcal(waterMl), goal = "/ ${formatKcal(waterGoal)} ml",
                caption = waterCaption, fraction = waterMl.toFloat() / waterGoal, stacked = true, onClick = onRecord,
            )
            RhythmSmallCard(
                modifier = Modifier.fillMaxWidth(), glyph = AppGlyph.WALK, glyphTint = WarmInk, badgeColor = WarmSoft,
                title = "步数", value = formatKcal(steps), goal = "/ ${formatKcal(stepsGoal)} 步",
                caption = stepsCaption, fraction = steps.toFloat() / stepsGoal, stacked = true, onClick = onSteps,
            )
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                RhythmSmallCard(
                    modifier = Modifier.weight(1f), glyph = AppGlyph.DROP, glyphTint = MistInk, badgeColor = InfoSoft,
                    title = "饮水", value = formatKcal(waterMl), goal = "/ ${formatKcal(waterGoal)} ml",
                    caption = waterCaption, fraction = waterMl.toFloat() / waterGoal, stacked = false, onClick = onRecord,
                )
                RhythmSmallCard(
                    modifier = Modifier.weight(1f), glyph = AppGlyph.WALK, glyphTint = WarmInk, badgeColor = WarmSoft,
                    title = "步数", value = formatKcal(steps), goal = "/ ${formatKcal(stepsGoal)} 步",
                    caption = stepsCaption, fraction = steps.toFloat() / stepsGoal, stacked = false, onClick = onSteps,
                )
            }
        }
        RhythmExerciseCard(
            exerciseMinutes = exerciseMinutes,
            fraction = exerciseMinutes.toFloat() / exerciseGoal,
            caption = exerciseCaption,
            onClick = onRecord,
        )
    }
}

internal fun rhythmPercent(value: Int, goal: Int): Int =
    (value.coerceAtLeast(0).toDouble() / goal.coerceAtLeast(1) * 100).roundToInt()

@Composable
private fun RhythmSmallCard(
    glyph: AppGlyph,
    glyphTint: Color,
    badgeColor: Color,
    title: String,
    value: String,
    goal: String,
    caption: String,
    fraction: Float,
    stacked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SoftCard(
        modifier = modifier.heightIn(min = 142.dp),
        shape = RoundedCornerShape(18.dp),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(badgeColor),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(glyph, glyphTint, Modifier.size(18.dp), strokeWidth = 2.dp)
            }
            Spacer(Modifier.width(7.dp))
            Text(title, color = Ink, style = AppText.Subtitle, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            AppIcon(AppGlyph.CHEVRON_RIGHT, Faint, Modifier.size(16.dp), 2.dp)
        }
        Spacer(Modifier.height(11.dp))
        if (stacked) {
            Text(value, color = Ink, fontFamily = DisplayFont, fontSize = 25.sp, lineHeight = 29.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(1.dp))
            Text(goal, color = Muted, style = AppText.Label)
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, color = Ink, fontFamily = DisplayFont, fontSize = 25.sp, lineHeight = 29.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(5.dp))
                Text(goal, color = Muted, style = AppText.Micro, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        TodayProgressLine(fraction, Amber)
        Spacer(Modifier.height(7.dp))
        Text(caption, color = Muted, style = AppText.Caption)
    }
}

@Composable
private fun RhythmExerciseCard(
    exerciseMinutes: Int,
    fraction: Float,
    caption: String,
    onClick: () -> Unit,
) {
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(SuccessSoft),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(AppGlyph.EXERCISE, SageDeep, Modifier.size(18.dp), strokeWidth = 2.dp)
            }
            Spacer(Modifier.width(7.dp))
            Text("运动", color = Ink, style = AppText.Subtitle, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (exerciseMinutes > 0) {
                Text("$exerciseMinutes 分钟", color = Ink, style = AppText.Label, fontWeight = FontWeight.SemiBold)
            } else {
                Text("还没记", color = Muted, style = AppText.Label)
            }
            Spacer(Modifier.width(8.dp))
            AppIcon(AppGlyph.CHEVRON_RIGHT, Faint, Modifier.size(16.dp), 2.dp)
        }
        Spacer(Modifier.height(10.dp))
        TodayProgressLine(fraction, Amber)
        Spacer(Modifier.height(8.dp))
        Text(caption, color = Muted, style = AppText.Caption)
    }
}

@Composable
private fun TodayProgressLine(fraction: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Line)) {
        if (fraction > 0f) {
            Box(
                Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                    .clip(RoundedCornerShape(50)).background(color),
            )
        }
    }
}

@Composable
private fun BudgetCard(
    s: AppUiState,
    plan: PlanEntity,
    entries: List<FoodEntryEntity>,
    consumed: Int,
) {
    val week = PlanPhaseCalculator.weekFor(plan.startEpochDay, s.today.toEpochDay())
    val phaseLabel = PlanPhaseCalculator.phaseForWeek(week)?.label
    val finished = PlanPhaseCalculator.isFinished(plan.startEpochDay, s.today.toEpochDay())
    val stageLabel = when {
        finished -> "12 周计划已走完"
        phaseLabel != null -> "第 $week 周 · $phaseLabel"
        else -> "第 $week 周"
    }
    val mainMealCount = entries.map { it.mealType }
        .filter { it in setOf(MealType.BREAKFAST.name, MealType.LUNCH.name, MealType.DINNER.name) }
        .toSet().size
    val intake = todayIntakeStatus(plan.targetKcal, consumed, entries.size, mainMealCount)
    Column(Modifier.fillMaxWidth()) {
        PageSectionHeader("今日预算", meta = stageLabel)
        Spacer(Modifier.height(4.dp))
        SoftCard(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = AccentSoft,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        ) {
            val comparableBudget = intake.budget
            if (comparableBudget != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                formatKcal(comparableBudget.remainingKcal),
                                color = if (comparableBudget.overKcal != null) Amber else Ink, fontFamily = DisplayFont, fontSize = 56.sp,
                                lineHeight = 60.sp, fontWeight = FontWeight.Normal,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("kcal 剩余", color = Muted, style = AppText.Label, modifier = Modifier.padding(bottom = 12.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "已摄入 ${formatKcal(consumed)} / 目标 ${formatKcal(plan.targetKcal)}",
                            color = Muted, style = AppText.Label,
                        )
                        comparableBudget.overKcal?.let { overKcal ->
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "已超出 ${formatKcal(overKcal)} kcal",
                                color = Amber,
                                style = AppText.Label,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    BudgetRing(
                        proteinG = entries.sumOf { it.proteinG },
                        carbsG = entries.sumOf { it.carbsG },
                        fatG = entries.sumOf { it.fatG },
                        proteinTargetG = plan.proteinG.toDouble(),
                        carbsTargetG = plan.carbsG.toDouble(),
                        fatTargetG = plan.fatG.toDouble(),
                        targetKcal = plan.targetKcal,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    MacroMeter("蛋白质", entries.sumOf { it.proteinG }, plan.proteinG.toDouble(), Protein, Modifier.weight(1f))
                    MacroMeter("碳水", entries.sumOf { it.carbsG }, plan.carbsG.toDouble(), LimeStrong, Modifier.weight(1f))
                    MacroMeter("脂肪", entries.sumOf { it.fatG }, plan.fatG.toDouble(), Fat, Modifier.weight(1f))
                }
            } else {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            formatKcal(intake.recordedKcal),
                            color = Ink, fontFamily = DisplayFont, fontSize = 56.sp,
                            lineHeight = 60.sp, fontWeight = FontWeight.Normal,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("kcal 已记录", color = Muted, style = AppText.Label, modifier = Modifier.padding(bottom = 12.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (intake.stage == DailyBudgetRules.IntakeStage.NO_FOOD_RECORD) {
                            "今天还没有饮食记录"
                        } else {
                            "这是目前记下的部分，不是全天总量"
                        },
                        color = InkSoft, style = AppText.Body,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "暂不估算全天热量 · 今日预算目标 ${formatKcal(plan.targetKcal)} kcal",
                        color = Muted, style = AppText.Label,
                    )
                    if (entries.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Line.copy(alpha = 0.55f)))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "已记录营养素：蛋白质 ${"%.0f".format(Locale.US, entries.sumOf { it.proteinG })} g · " +
                                "碳水 ${"%.0f".format(Locale.US, entries.sumOf { it.carbsG })} g · " +
                                "脂肪 ${"%.0f".format(Locale.US, entries.sumOf { it.fatG })} g",
                            color = Muted, style = AppText.Caption,
                        )
                    }
                }
            }
        }
    }
}

internal typealias TodayBudgetDisplay = DailyBudgetRules.BudgetDisplay

internal fun todayBudgetDisplay(targetKcal: Int, consumedKcal: Int): TodayBudgetDisplay =
    DailyBudgetRules.display(targetKcal, consumedKcal)

internal fun todayIntakeStatus(
    targetKcal: Int,
    consumedKcal: Int,
    foodEntryCount: Int,
    loggedMainMealCount: Int,
): DailyBudgetRules.IntakeStatus =
    DailyBudgetRules.intakeStatus(targetKcal, consumedKcal, foodEntryCount, loggedMainMealCount)

/** 圆环分三个等宽槽位，各槽的填充只取决于对应营养素完成了自身目标的多少。 */
internal fun budgetRingFillFractions(
    proteinG: Double,
    carbsG: Double,
    fatG: Double,
    proteinTargetG: Double,
    carbsTargetG: Double,
    fatTargetG: Double,
): List<Float> = listOf(
    ringFillFraction(proteinG, proteinTargetG),
    ringFillFraction(carbsG, carbsTargetG),
    ringFillFraction(fatG, fatTargetG),
)

private fun ringFillFraction(consumedG: Double, targetG: Double): Float =
    if (targetG <= 0.0) 0f else (consumedG / targetG).toFloat().coerceIn(0f, 1f)

@Composable
private fun BudgetRing(
    proteinG: Double,
    carbsG: Double,
    fatG: Double,
    proteinTargetG: Double,
    carbsTargetG: Double,
    fatTargetG: Double,
    targetKcal: Int,
) {
    val target = targetKcal.coerceAtLeast(1).toFloat()
    val total = ((proteinG * 4) + (carbsG * 4) + (fatG * 9)).toFloat()
    val used = (total / target).coerceIn(0f, 1f)
    val percent = ((used * 100f) + .5f).toInt()
    SegmentedRing(
        slotFractions = List(3) { 1f / 3f },
        fillFractions = budgetRingFillFractions(
            proteinG, carbsG, fatG,
            proteinTargetG, carbsTargetG, fatTargetG,
        ),
        colors = listOf(Protein, LimeStrong, Fat),
        modifier = Modifier.size(92.dp),
        strokeWidth = 7.dp,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$percent%", color = Ink, fontFamily = DisplayFont, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Text("摄入", color = Muted, style = AppText.Micro)
        }
    }
}

@Composable
private fun MacroMeter(label: String, value: Double, target: Double, color: Color, modifier: Modifier = Modifier) {
    val fraction = (value / target.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    Column(modifier) {
        Text(label, color = Muted, style = AppText.Caption, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(
            "${"%.0f".format(Locale.US, value)} / ${target.toInt()}",
            color = Ink,
            style = AppText.Caption,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)).background(Line)) {
            if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
        }
    }
}

private val RecordMetricRingSize = 68.dp
private val RecordMetricRingStroke = 5.dp
private val RecordMetricRingInset = 5.dp
private val RecordMetricCardHeight = 148.dp

/** 记录页顶部四指标：比例型用圆环，构成型用分段条，体重只显示所选日期当天记录；图形始终与数字并列。 */
@Composable
private fun RecordMetricsGrid(
    s: AppUiState,
    plan: PlanEntity?,
    entries: List<FoodEntryEntity>,
    water: Int,
    exercises: List<ExerciseEntryEntity>,
    isToday: Boolean,
    selectedEpochDay: Long,
) {
    val consumed = entries.sumOf { it.kcal }
    val exerciseMinutes = exercises.sumOf { it.durationMin }
    val recordedWeight = s.weights.firstOrNull { it.epochDay == selectedEpochDay }?.weightKg
    val target = plan?.targetKcal
    val waterGoal = s.prefs.waterGoalMl
    RecordStatusBand(
        consumed = consumed,
        target = target,
        water = water,
        waterGoal = waterGoal,
        exerciseMinutes = exerciseMinutes,
        hasExercise = exercises.isNotEmpty(),
        weightKg = recordedWeight,
    )
}

private data class RecordStatusItem(val label: String, val value: String, val recorded: Boolean, val reached: Boolean)

/** 记录状态带：空圈 = 还没记，琥珀勾 = 已记录，绿勾 = 已达标。 */
@Composable
private fun RecordStatusBand(
    consumed: Int,
    target: Int?,
    water: Int,
    waterGoal: Int,
    exerciseMinutes: Int,
    hasExercise: Boolean,
    weightKg: Double?,
) {
    val largeText = LocalDensity.current.fontScale >= 1.4f
    val items = listOf(
        RecordStatusItem(
            "饮食", if (target != null) "${formatKcal(consumed)} / ${formatKcal(target)}" else formatKcal(consumed),
            recorded = consumed > 0, reached = target != null && consumed >= target,
        ),
        RecordStatusItem("饮水", "$water / $waterGoal", recorded = water > 0, reached = waterGoal > 0 && water >= waterGoal),
        RecordStatusItem("运动", "$exerciseMinutes 分", recorded = hasExercise, reached = exerciseMinutes >= 30),
        RecordStatusItem("体重", weightKg?.let { "%.1f".format(Locale.US, it) } ?: "未称", recorded = weightKg != null, reached = weightKg != null),
    )
    SoftCard(
        Modifier.fillMaxWidth(),
        shape = AppShapes.Card,
        contentPadding = PaddingValues(vertical = if (largeText) 8.dp else 13.dp),
    ) {
        if (largeText) {
            Column(Modifier.fillMaxWidth()) {
                items.chunked(2).forEachIndexed { rowIndex, row ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        row.forEach { item ->
                            RecordStatusCell(item, Modifier.weight(1f), allowWrap = true)
                        }
                    }
                    if (rowIndex == 0) HairlineDivider(Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                items.forEachIndexed { index, item ->
                    if (index > 0) Box(Modifier.width(1.dp).height(40.dp).background(Line))
                    RecordStatusCell(item, Modifier.weight(1f), allowWrap = false)
                }
            }
        }
    }
}

@Composable
private fun RecordStatusCell(item: RecordStatusItem, modifier: Modifier = Modifier, allowWrap: Boolean) {
    Column(modifier.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).then(
                when {
                    item.reached -> Modifier.background(SageTint)
                    item.recorded -> Modifier.background(Amber)
                    else -> Modifier.border(1.5.dp, Line, CircleShape)
                },
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (item.recorded) AppIcon(AppGlyph.CHECK, if (item.reached) Bg else AmberInk, Modifier.size(13.dp), 2.4.dp)
        }
        Spacer(Modifier.height(5.dp))
        Text(
            item.label,
            color = InkSoft,
            style = AppText.Micro,
            fontWeight = FontWeight.SemiBold,
            maxLines = if (allowWrap) 2 else 1,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(1.dp))
        Text(
            item.value,
            color = if (item.recorded) Ink else Muted,
            style = AppText.Micro,
            maxLines = if (allowWrap) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MiniProgressRing(
    fraction: Float,
    track: Color,
    progress: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = RecordMetricRingStroke.toPx(), cap = StrokeCap.Round)
            val inset = RecordMetricRingInset.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(track, -90f, 360f, false, topLeft = Offset(inset, inset), size = arcSize, style = stroke)
            if (fraction > 0f) {
                drawArc(progress, -90f, 360f * fraction.coerceIn(0f, 1f), false, topLeft = Offset(inset, inset), size = arcSize, style = stroke)
            }
        }
        Box(Modifier.matchParentSize().padding(horizontal = 9.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun ExerciseSegmentBar(durations: List<Int>, modifier: Modifier = Modifier) {
    val trackColor = SurfaceSink
    val segmentColors = listOf(ApricotStrong, Amber, MistStrong, ButterInk)
    Canvas(modifier) {
        val radius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        drawRoundRect(trackColor, topLeft = Offset.Zero, size = size, cornerRadius = radius)
        val total = durations.sum().toFloat().coerceAtLeast(1f)
        var x = 0f
        durations.forEachIndexed { index, minutes ->
            if (minutes <= 0) return@forEachIndexed
            val width = size.width * minutes / total
            drawRoundRect(
                segmentColors[index % segmentColors.size],
                topLeft = Offset(x, 0f), size = Size(width, size.height), cornerRadius = radius,
            )
            x += width
        }
    }
}

@Composable
private fun MealLedger(
    entries: List<FoodEntryEntity>,
    foods: List<FoodWithPortions>,
    onEdit: ((String) -> Unit)?,
    onAdd: ((MealType?) -> Unit)?,
) {
    val grouped = entries.groupBy { it.mealType }
    val iconsByFoodId = remember(foods) { foods.associate { it.food.id to FoodIcon.fromStored(it.food.icon) } }
    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
        if (entries.isEmpty()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("还没有饮食记录", color = Muted, style = AppText.Body, modifier = Modifier.weight(1f))
                if (onAdd != null) {
                    Box(
                        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(RoundedCornerShape(12.dp)).clickable { onAdd(null) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("记一餐", color = Amber, style = AppText.Label, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        MealType.entries.forEachIndexed { index, meal ->
            val list = grouped[meal.name].orEmpty()
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(meal.label, color = Ink, fontWeight = FontWeight.SemiBold, style = AppText.Label)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (list.isEmpty()) "还没记" else "${list.size} 条 · ${list.sumOf { it.kcal }} kcal",
                    color = Muted, style = AppText.Caption,
                    modifier = Modifier.weight(1f),
                )
                if (onAdd != null) {
                    Box(Modifier.size(Dimens.TouchMin).clickable { onAdd(meal) }, contentAlignment = Alignment.Center) {
                        Text("＋", color = Amber, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            list.forEach { e ->
                key(e.id) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = onEdit != null, role = Role.Button) { onEdit?.invoke(e.id) }
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FoodIconTile(
                            icon = e.foodId?.let { iconsByFoodId[it] } ?: FoodIcon.DEFAULT,
                            tileSize = 30.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.nameSnapshot, color = InkSoft, fontWeight = FontWeight.Medium, style = AppText.Body, modifier = Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(1.dp))
                            val gramsText = if (e.grams == e.grams.toInt().toDouble()) e.grams.toInt().toString() else "%.1f".format(Locale.US, e.grams)
                            Text(
                                "$gramsText g${e.portionLabel?.let { " · $it" } ?: ""} · 蛋白 ${"%.1f".format(Locale.US, e.proteinG)} g",
                                color = Muted, style = AppText.Label, lineHeight = 16.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("${e.kcal} kcal", color = InkSoft, style = AppText.Label)
                    }
                }
            }
            if (index != MealType.entries.lastIndex) HairlineDivider()
        }
    }
}

/** 饮水：把目标按每杯切成小段，满一段就是一杯。 */
@Composable
private fun WaterSegments(water: Int, serving: Int, goal: Int) {
    if (serving <= 0 || goal <= 0) return
    val cups = (goal + serving - 1) / serving
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(cups) { index ->
            val filled = water >= (index + 1) * serving
            val partial = !filled && water > index * serving
            Box(
                Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(4.dp)).background(
                    when {
                        filled -> MistStrong
                        partial -> MistStrong.copy(alpha = .45f)
                        else -> MistStrong.copy(alpha = .15f)
                    },
                ),
            )
        }
    }
}

@Composable
private fun RecordScreen(
    s: AppUiState,
    plan: PlanEntity?,
    entries: List<FoodEntryEntity>,
    water: Int,
    exercises: List<ExerciseEntryEntity>,
    foods: List<FoodWithPortions>,
    isToday: Boolean,
    selectedEpochDay: Long,
    waterEntries: List<WaterEntryEntity>,
    stepCount: Int,
    onDateSelected: (Long) -> Unit,
    onFood: (MealType?) -> Unit,
    onExercise: () -> Unit,
    onAddWater: () -> Unit,
    onEditWater: (WaterEntryEntity) -> Unit,
    onWater: () -> Unit,
    onUndoWater: () -> Unit,
    onEditWaterServing: () -> Unit,
    onSteps: () -> Unit,
    onBody: () -> Unit,
    onEditFood: (String) -> Unit,
    onEditExercise: (String) -> Unit,
) {
    val largeText = LocalDensity.current.fontScale >= 1.4f
    val selectedDate = LocalDate.ofEpochDay(selectedEpochDay)
    var showDatePicker by remember { mutableStateOf(false) }
    val selectedWeight = s.weights.firstOrNull { it.epochDay == selectedEpochDay }
    val selectedWaist = s.waist.firstOrNull { it.epochDay == selectedEpochDay }
    val stepsRecorded = s.steps.any { it.epochDay == selectedEpochDay }
    val bodyMeta = buildList {
        selectedWeight?.let { add("体重 ${"%.1f".format(Locale.US, it.weightKg)} kg") }
        selectedWaist?.let { add("腰围 ${"%.1f".format(Locale.US, it.waistCm)} cm") }
    }.joinToString(" · ").takeIf { it.isNotBlank() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, bottom = Dimens.FloatingNavClearance)) {
        RootPageHeader(
            "记录",
            subtitle = "${selectedDate.cnMonthDay()} · ${if (isToday) "今天" else "回看"}",
            action = {
                Box(
                    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { showDatePicker = true }.padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("选日期", color = Amber, style = AppText.Label, fontWeight = FontWeight.SemiBold)
                }
            },
        )
        WeekStrip(s, selectedEpochDay, onDateSelected)
        Spacer(Modifier.height(2.dp))
        RecordMetricsGrid(s, plan, entries, water, exercises, isToday, selectedEpochDay)
        Spacer(Modifier.height(12.dp))
        PageSectionHeader("饮食明细", meta = "${entries.size} 条")
        Spacer(Modifier.height(4.dp))
        MealLedger(entries, foods, onEdit = onEditFood, onAdd = onFood)
        Spacer(Modifier.height(14.dp))
        PageSectionHeader(
            "饮水",
            meta = "已喝 $water / ${s.prefs.waterGoalMl} ml",
            action = "补录",
            onAction = onAddWater,
            actionGlyph = AppGlyph.PLUS,
        )
        Spacer(Modifier.height(4.dp))
        SoftCard(Modifier.fillMaxWidth()) {
            WaterSegments(water = water, serving = s.prefs.waterServingMl, goal = s.prefs.waterGoalMl)
            Spacer(Modifier.height(10.dp))
            if (isToday) {
                if (largeText) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactButton(
                            "${s.prefs.waterServingMl} ml 喝水",
                            onWater,
                            leadingGlyph = AppGlyph.PLUS,
                            filled = true,
                            fillWidth = true,
                        )
                        if (water > 0) CompactButton("撤回", onUndoWater, fillWidth = true)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CompactButton("${s.prefs.waterServingMl} ml 喝水", onWater, modifier = Modifier.weight(1f), leadingGlyph = AppGlyph.PLUS, filled = true, fillWidth = true)
                        if (water > 0) CompactButton("撤回", onUndoWater, modifier = Modifier.weight(1f), fillWidth = true)
                    }
                }
                Spacer(Modifier.height(7.dp))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isToday) "每杯 ${s.prefs.waterServingMl} ml，点一下记一杯；也可补录其他时间。"
                    else "可补录或修改这一天的饮水。",
                    color = Muted, style = AppText.Caption, modifier = Modifier.weight(1f),
                )
                if (isToday) {
                    Box(
                        Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button, onClick = onEditWaterServing).padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("改杯量", color = Amber, style = AppText.Label, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (waterEntries.isNotEmpty()) {
                HairlineDivider(Modifier.padding(vertical = 8.dp))
                waterEntries.forEachIndexed { index, entry ->
                    key(entry.id) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) { onEditWater(entry) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                RecordTimeRules.clockText(entry.loggedAtMillis),
                                color = Muted, style = AppText.Label, modifier = Modifier.width(52.dp),
                            )
                            Text(
                                "${entry.amountMl} ml",
                                color = InkSoft, style = AppText.Body, fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            Text("修改", color = Amber, style = AppText.Label, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (index != waterEntries.lastIndex) HairlineDivider()
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        PageSectionHeader(
            "运动",
            meta = if (exercises.isNotEmpty()) "${exercises.size} 条" else null,
            action = "添加",
            onAction = onExercise,
            actionGlyph = AppGlyph.PLUS,
        )
        Spacer(Modifier.height(4.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
            if (exercises.isEmpty()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("还没有运动记录", color = Muted, style = AppText.Body)
                }
            } else {
                exercises.forEachIndexed { index, e ->
                    key(e.id) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) { onEditExercise(e.id) }
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(AccentSoft), contentAlignment = Alignment.Center) {
                                Text(e.nameSnapshot.take(1), color = Amber, style = AppText.Label, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(e.nameSnapshot, color = InkSoft, fontWeight = FontWeight.Medium, style = AppText.Body)
                                Text(
                                    "${e.durationMin} 分钟 · ${RecordTimeRules.clockText(e.loggedAtMillis)}",
                                    color = Muted, style = AppText.Caption,
                                )
                            }
                            Text("${e.kcalEstimated} kcal", color = InkSoft, style = AppText.Label)
                        }
                    }
                    if (index != exercises.lastIndex) HairlineDivider()
                }
            }
            if (exercises.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("消耗仅作估算，不回补预算。", color = Muted, style = AppText.Caption)
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        PageSectionHeader(
            "步数",
            meta = if (stepsRecorded) "$stepCount 步" else null,
            action = if (stepsRecorded) "修改" else "记录",
            onAction = onSteps,
            actionGlyph = AppGlyph.PLUS,
        )
        Spacer(Modifier.height(4.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onSteps() }
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (stepsRecorded) "$stepCount 步" else "还没有步数记录",
                        color = if (stepsRecorded) InkSoft else Muted,
                        fontWeight = if (stepsRecorded) FontWeight.Medium else FontWeight.Normal,
                        style = AppText.Body,
                    )
                    Text("步数只作活动记录，不加回摄入预算。", color = Muted, style = AppText.Caption)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        PageSectionHeader(
            "身体记录",
            meta = bodyMeta,
            action = if (selectedWeight != null || selectedWaist != null) "修改" else "记录",
            onAction = onBody,
            actionGlyph = AppGlyph.PLUS,
        )
        Spacer(Modifier.height(4.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onBody() }
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            selectedWeight != null && selectedWaist != null ->
                                "体重 ${"%.1f".format(Locale.US, selectedWeight.weightKg)} kg · 腰围 ${"%.1f".format(Locale.US, selectedWaist.waistCm)} cm"
                            selectedWeight != null -> "体重 ${"%.1f".format(Locale.US, selectedWeight.weightKg)} kg"
                            selectedWaist != null -> "腰围 ${"%.1f".format(Locale.US, selectedWaist.waistCm)} cm"
                            else -> "还没有体重或腰围记录"
                        },
                        color = if (selectedWeight != null || selectedWaist != null) InkSoft else Muted,
                        fontWeight = if (selectedWeight != null || selectedWaist != null) FontWeight.Medium else FontWeight.Normal,
                        style = AppText.Body,
                    )
                    Text("可补录或修改这一天的体重、腰围与备注。", color = Muted, style = AppText.Caption)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
    if (showDatePicker) {
        RecordDatePickerDialog(
            initial = selectedDate,
            today = s.today,
            onDismiss = { showDatePicker = false },
            onPick = { picked ->
                showDatePicker = false
                onDateSelected(picked.toEpochDay())
            },
        )
    }
}

@Composable
private fun TrendScreen(
    s: AppUiState,
    onWeight: () -> Unit,
    onEditBodyDate: (LocalDate) -> Unit,
) {
    var rangeDays by rememberSaveable { mutableIntStateOf(7) }
    var showAllRecords by rememberSaveable { mutableStateOf(false) }
    var chartRangeDays by rememberSaveable { mutableIntStateOf(7) }
    var movementRangeDays by rememberSaveable { mutableIntStateOf(7) }
    val todayEpoch = s.today.toEpochDay()
    val latest = s.weights.lastOrNull()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, bottom = Dimens.FloatingNavClearance)) {
        RootPageHeader(
            "趋势",
            subtitle = "有没有在变，一眼看清",
            action = {
                CompactButton("记体重", onWeight, leadingGlyph = AppGlyph.SCALE, compact = true, filled = true)
            },
        )
        val profile = s.profile
        val goalKg = profile?.currentWeightGoalKg
        val activePlan = s.planFor()
        val goalProgress = if (profile != null && goalKg != null && latest != null) {
            WeightTrendCalculator.goalProgress(profile.startWeightKg, latest.weightKg, goalKg)
        } else null
        val planOutlook = if (profile != null && activePlan != null) {
            PlanOutlookCalculator.forDeficit(profile.startWeightKg, goalKg ?: profile.currentWeightGoalKg, activePlan.deficitKcal)
        } else null
        PageSectionHeader("目标进度", meta = trendGoalMeta(s.planFor(), s.today))
        Spacer(Modifier.height(4.dp))
        GoalProgressCard(latest, goalKg, goalProgress, planOutlook)
        Spacer(Modifier.height(14.dp))
        PageSectionHeader(
            "体重趋势",
            trailing = { TrendRangePicker("体重范围", rangeDays) { rangeDays = it } },
        )
        Spacer(Modifier.height(4.dp))
        SoftCard(Modifier.fillMaxWidth()) {
            val visibleCount = s.weights.count { it.epochDay in (todayEpoch - rangeDays + 1)..todayEpoch }
            Text(
                "最近 $rangeDays 天 · $visibleCount 次称重",
                color = Muted,
                style = AppText.Caption,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            AnimatedContent(
                targetState = rangeDays,
                transitionSpec = {
                    val enteringFromRight = targetState > initialState
                    (slideInHorizontally(tween(260)) { width -> if (enteringFromRight) width / 7 else -width / 7 } + fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(tween(190)) { width -> if (enteringFromRight) -width / 9 else width / 9 } + fadeOut(tween(150)),
                        )
                },
                label = "trendRangeChart",
            ) { days ->
                val visibleWeights = s.weights.filter { it.epochDay in (todayEpoch - days + 1)..todayEpoch }
                if (visibleWeights.size < 2) {
                    Box(Modifier.fillMaxWidth().height(132.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("再称一次，就能连成趋势线", color = InkSoft, style = AppText.Label, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(2.dp))
                            Text("尽量在同一时间、同样条件下称", color = Muted, style = AppText.Caption)
                        }
                    }
                } else {
                    val movingAverages = WeightTrendCalculator.movingAverageAtReadings(
                        visibleWeights.map { WeightReading(it.epochDay, it.weightKg) },
                    )
                    WeightChart(
                        visibleWeights,
                        todayEpoch,
                        days,
                        s.profile?.currentWeightGoalKg,
                        Modifier.fillMaxWidth(),
                        movingAverages = movingAverages,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val accent = Amber
                val dot = ApricotStrong
                Canvas(Modifier.width(12.dp).height(7.dp)) {
                    val y = size.height / 2
                    drawLine(accent, Offset(0f, y), Offset(size.width, y), 1.8.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(dot, 2.4.dp.toPx(), Offset(size.width / 2, y))
                }
                Spacer(Modifier.width(4.dp))
                Text("称重记录", color = Muted, style = AppText.Caption, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                val averageColor = MistInk
                Canvas(Modifier.width(12.dp).height(7.dp)) {
                    val y = size.height / 2
                    drawLine(averageColor, Offset(0f, y), Offset(size.width, y), 1.8.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(averageColor, 2.dp.toPx(), Offset(size.width / 2, y))
                }
                Spacer(Modifier.width(4.dp))
                Text("平均线", color = Muted, style = AppText.Caption, maxLines = 1)
                val goal = s.profile?.currentWeightGoalKg
                if (goal != null && goal.isFinite()) {
                    Spacer(Modifier.width(8.dp))
                    val targetColor = ApricotStrong
                    Canvas(Modifier.width(12.dp).height(7.dp)) {
                        val y = size.height / 2
                        drawLine(
                            targetColor, Offset(0f, y), Offset(size.width, y), 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("目标 ${"%.1f".format(Locale.US, goal)}", color = Muted, style = AppText.Caption, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        PageSectionHeader(
            "行为记录",
            trailing = { TrendRangePicker("行为记录范围", chartRangeDays) { chartRangeDays = it } },
        )
        Spacer(Modifier.height(4.dp))
        val chartEpochs = (todayEpoch - chartRangeDays + 1)..todayEpoch
        val intakeByDay = remember(s.entries, chartRangeDays, todayEpoch) {
            s.entries.groupBy { it.loggedEpochDay }.mapValues { (_, list) -> list.sumOf { it.kcal } }
        }
        val burnByDay = remember(s.exercises) {
            s.exercises.groupBy { it.loggedEpochDay }.mapValues { (_, list) -> list.sumOf { it.kcalEstimated } }
        }
        val waterByDay = remember(s.water, chartRangeDays, todayEpoch) {
            s.water.groupBy { it.epochDay }.mapValues { (_, list) -> list.sumOf { it.amountMl } }
        }
        val dayLabels = if (chartRangeDays <= 7) chartEpochs.map { epoch ->
            "一二三四五六日"[LocalDate.ofEpochDay(epoch).dayOfWeek.value - 1].toString()
        } else emptyList()
        val intakeValues = chartEpochs.map { (intakeByDay[it] ?: 0).toFloat() }
        val waterValues = chartEpochs.map { (waterByDay[it] ?: 0).toFloat() }
        val budgetKcal = activePlan?.targetKcal?.toFloat() ?: 2000f
        val waterGoalMl = s.prefs.waterGoalMl.toFloat()
        val intakeAverage = DailyAverageCalculator.forRange(intakeByDay, chartEpochs)
        val waterAverage = DailyAverageCalculator.forRange(waterByDay, chartEpochs)
        val intakeAverageText = trendIntakeAverageText(intakeAverage, budgetKcal.toInt())
        val waterAverageText = trendWaterAverageText(waterAverage, waterGoalMl.toInt())
        SoftCard(Modifier.fillMaxWidth()) {
            Text("最近 $chartRangeDays 天", color = Muted, style = AppText.Caption)
            Spacer(Modifier.height(12.dp))
            WeekMetricBlock(
                title = "摄入",
                meta = intakeAverageText,
                values = intakeValues,
                maxValue = maxOf(budgetKcal, intakeValues.max()),
                barColor = Amber,
                overMaxColor = ApricotStrong,
                goalValue = budgetKcal,
                labels = dayLabels,
            )
            HairlineDivider(Modifier.padding(vertical = 12.dp))
            WeekMetricBlock(
                title = "饮水",
                meta = waterAverageText,
                values = waterValues,
                maxValue = maxOf(waterGoalMl, waterValues.max()),
                barColor = MistInk,
                goalValue = waterGoalMl,
                labels = dayLabels,
            )
        }
        Spacer(Modifier.height(14.dp))
        PageSectionHeader(
            "运动与步数",
            trailing = { TrendRangePicker("运动与步数范围", movementRangeDays) { movementRangeDays = it } },
        )
        Spacer(Modifier.height(4.dp))
        val movementEpochs = (todayEpoch - movementRangeDays + 1)..todayEpoch
        val movementDayLabels = if (movementRangeDays <= 7) movementEpochs.map { epoch ->
            "一二三四五六日"[LocalDate.ofEpochDay(epoch).dayOfWeek.value - 1].toString()
        } else emptyList()
        val burnValues = movementEpochs.map { (burnByDay[it] ?: 0).toFloat() }
        val stepsByDay = remember(s.steps) { s.steps.associate { it.epochDay to it.steps } }
        val stepsValues = movementEpochs.map { (stepsByDay[it] ?: 0).toFloat() }
        val hasSteps = s.steps.any { it.epochDay in movementEpochs }
        val stepsTotal = movementEpochs.sumOf { (stepsByDay[it] ?: 0).toLong() }
        SoftCard(Modifier.fillMaxWidth()) {
            Text("最近 $movementRangeDays 天", color = Muted, style = AppText.Caption)
            Spacer(Modifier.height(12.dp))
            WeekMetricBlock(
                title = "运动",
                meta = if (burnValues.any { it > 0f }) "共 ${burnValues.sum().toInt()} kcal" else "还没有运动记录",
                values = burnValues,
                maxValue = maxOf(1f, burnValues.max() * 1.12f),
                barColor = Amber,
                labels = movementDayLabels,
            )
            HairlineDivider(Modifier.padding(vertical = 12.dp))
            WeekMetricBlock(
                title = "步数",
                meta = if (hasSteps) "共 $stepsTotal 步" else "还没有步数记录",
                values = stepsValues,
                maxValue = maxOf(1f, stepsValues.max() * 1.12f),
                barColor = MistInk,
                labels = movementDayLabels,
            )
        }
        Spacer(Modifier.height(16.dp))
        val totalRecords = s.weights.size + s.waist.size
        PageSectionHeader(
            "身体记录",
            meta = if (totalRecords > 0) "共 $totalRecords 条" else null,
        )
        Spacer(Modifier.height(6.dp))
        val bodyRecords = remember(s.weights, s.waist) {
            buildList<BodyRecordItem> {
                s.weights.forEach { add(BodyRecordItem.Weight(it)) }
                s.waist.forEach { add(BodyRecordItem.Waist(it)) }
            }.sortedWith(
                compareByDescending<BodyRecordItem> { it.epochDay }
                    .thenBy { if (it is BodyRecordItem.Weight) 0 else 1 },
            )
        }
        val visibleRecords = if (showAllRecords) bodyRecords else bodyRecords.take(10)
        if (bodyRecords.isEmpty()) {
            InfoCard("还没有身体记录", "点右上角体重图标可一起记下体重和腰围。每周 1–3 次、相近条件下的读数，比每天盯着数字更有参考意义。")
        } else {
            SoftCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(0.dp),
            ) {
                visibleRecords.forEachIndexed { index, record ->
                    key(record.id) {
                        val date = LocalDate.ofEpochDay(record.epochDay)
                        val isWeight = record is BodyRecordItem.Weight
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) { onEditBodyDate(date) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(AppGlyph.SCALE, if (isWeight) Amber else MistInk, Modifier.size(24.dp), 1.8.dp)
                            Spacer(Modifier.width(10.dp))
                            when (record) {
                                is BodyRecordItem.Weight -> Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "%.1f".format(Locale.US, record.entry.weightKg),
                                        color = Ink,
                                        fontFamily = UiFont,
                                        style = AppText.Emphasis.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text("kg", color = Muted, style = AppText.Caption, modifier = Modifier.padding(start = 3.dp))
                                }
                                is BodyRecordItem.Waist -> Text(
                                    "腰围 ${trimOneDecimal(record.entry.waistCm)} cm",
                                    color = MistInk,
                                    fontFamily = UiFont,
                                    style = AppText.Emphasis.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                date.cnMonthDay(),
                                color = if (record.epochDay == todayEpoch) Amber else Muted,
                                style = AppText.Caption,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        if (index < visibleRecords.lastIndex) HairlineDivider()
                    }
                }
            }
            if (bodyRecords.size > 10) {
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                        .clickable { showAllRecords = !showAllRecords }.padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (showAllRecords) "收起" else "查看全部 ${bodyRecords.size} 条",
                        color = Amber, style = AppText.Label, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

private sealed interface BodyRecordItem {
    val id: String
    val epochDay: Long

    data class Weight(val entry: WeightEntryEntity) : BodyRecordItem {
        override val id: String get() = entry.id
        override val epochDay: Long get() = entry.epochDay
    }

    data class Waist(val entry: WaistEntryEntity) : BodyRecordItem {
        override val id: String get() = entry.id
        override val epochDay: Long get() = entry.epochDay
    }
}

@Composable
private fun WeekMetricBlock(
    title: String,
    meta: String,
    values: List<Float>,
    maxValue: Float,
    barColor: Color,
    labels: List<String>,
    goalValue: Float? = null,
    overMaxColor: Color? = null,
    todayIndex: Int = values.lastIndex,
) {
    val targetColor = ApricotStrong
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Ink, style = AppText.Label, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Text(meta, color = Muted, style = AppText.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.height(8.dp))
    val gap = when {
        values.size <= 7 -> 6.dp
        values.size <= 31 -> 2.dp
        else -> .5.dp
    }
    Box(Modifier.fillMaxWidth().height(56.dp)) {
        val scaleMax = if (goalValue != null) maxOf(maxValue, goalValue) * 1.06f else maxValue
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            values.forEachIndexed { index, value ->
                val fraction = if (scaleMax > 0f) (value / scaleMax).coerceIn(0f, 1f) else 0f
                val isOver = goalValue != null && value > goalValue
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                    if (fraction > 0f) {
                        Box(
                            Modifier.widthIn(max = 16.dp).fillMaxWidth().fillMaxHeight(fraction).clip(RoundedCornerShape(50))
                                .background(
                                    when {
                                        isOver && overMaxColor != null -> overMaxColor
                                        index == todayIndex -> barColor
                                        index > todayIndex -> barColor.copy(alpha = .2f)
                                        else -> barColor.copy(alpha = .45f)
                                    },
                                ),
                        )
                    } else {
                        Box(
                            Modifier.widthIn(max = 16.dp).fillMaxWidth().height(2.dp).clip(RoundedCornerShape(50))
                                .background(if (index > todayIndex) Faint.copy(alpha = .25f) else Faint.copy(alpha = .5f)),
                        )
                    }
                }
            }
        }
        if (goalValue != null && scaleMax > 0f) {
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height * (1f - (goalValue / scaleMax).coerceIn(0f, 1f))
                drawLine(
                    targetColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                )
            }
        }
    }
    if (labels.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            labels.forEachIndexed { index, label ->
                Text(
                    label,
                    color = when {
                        index == todayIndex -> InkSoft
                            else -> Muted
                    },
                    style = AppText.Micro,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun trimOneDecimal(value: Double): String = "%.1f".format(Locale.US, value).removeSuffix(".0")

@Composable
private fun GoalProgressCard(
    latest: WeightEntryEntity?,
    goalKg: Double?,
    progress: WeightGoalProgress?,
    outlook: PlanOutlook? = null,
) {
    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Hero) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                latest?.let { "%.1f".format(Locale.US, it.weightKg) } ?: "—",
                color = Ink, fontFamily = DisplayFont, fontSize = 38.sp, lineHeight = 40.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp,
            )
            Spacer(Modifier.width(4.dp))
            Text("kg 当前", color = Muted, style = AppText.Caption, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 5.dp))
            Spacer(Modifier.weight(1f))
            if (goalKg != null && goalKg.isFinite()) {
                Text(
                    "目标 ${"%.1f".format(Locale.US, goalKg)}",
                    color = Amber, style = AppText.Label, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }
        }
        if (progress != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(50)).background(SurfaceSoft)) {
                    if (progress.fraction > 0f) {
                        Box(
                            Modifier.fillMaxWidth(progress.fraction).fillMaxHeight().clip(RoundedCornerShape(50))
                                .background(if (progress.isReached) LimeStrong else Amber),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "${(progress.fraction.coerceIn(0f, 1f) * 100).roundToInt()}%",
                    color = Muted, style = AppText.Micro, fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val startCopy = if (progress.lostKg >= 0) {
                    "起点 ${"%.1f".format(Locale.US, progress.startKg)} kg · 已减 ${"%.1f".format(Locale.US, progress.lostKg)} kg"
                } else {
                    "起点 ${"%.1f".format(Locale.US, progress.startKg)} kg · 较起点 +${"%.1f".format(Locale.US, -progress.lostKg)} kg"
                }
                Text(startCopy, color = Muted, style = AppText.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(
                    if (progress.isReached) "已达成" else "还需 ${"%.1f".format(Locale.US, progress.remainingKg)} kg",
                    color = if (progress.isReached) Amber else InkSoft, style = AppText.Caption, fontWeight = FontWeight.SemiBold,
                )
            }
        } else if (goalKg == null) {
            Spacer(Modifier.height(6.dp))
            Text("在「我的」里设置目标体重后，这里会显示进度。", color = Muted, style = AppText.Caption)
        } else if (latest == null) {
            Spacer(Modifier.height(6.dp))
            Text("记下第一次体重，就能看到离目标还有多远。", color = Muted, style = AppText.Caption)
        }
        if (outlook != null && progress?.isReached != true) {
            Spacer(Modifier.height(7.dp))
            Text(planOutlookCompact(outlook), color = Muted, style = AppText.Caption)
        }
    }
}

private fun trendGoalMeta(plan: PlanEntity?, today: LocalDate): String {
    if (plan == null) return "仅记录模式"
    val todayEpoch = today.toEpochDay()
    val week = PlanPhaseCalculator.weekFor(plan.startEpochDay, todayEpoch)
    return if (PlanPhaseCalculator.isFinished(plan.startEpochDay, todayEpoch)) {
        "12 周计划已走完"
    } else {
        PlanPhaseCalculator.phaseForWeek(week)?.let { phase -> "第 $week 周 · ${phase.label}" } ?: "第 $week 周"
    }
}

@Composable
private fun TrendRangePicker(label: String, selectedDays: Int, onSelect: (Int) -> Unit) {
    Row {
        listOf(7, 30, 90).forEach { days ->
            val selected = days == selectedDays
            Box(
                Modifier.width(48.dp).height(48.dp).clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Tab) { onSelect(days) }
                    .semantics {
                        this.selected = selected
                        contentDescription = "$label $days 天"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$days",
                    color = if (selected) Amber else Muted,
                    style = AppText.Label,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun WeightChart(
    weights: List<WeightEntryEntity>,
    todayEpoch: Long,
    rangeDays: Int,
    targetWeightKg: Double?,
    modifier: Modifier,
    movingAverages: List<WeightReading> = emptyList(),
) {
    if (weights.isEmpty()) {
        Box(modifier.height(160.dp).clip(RoundedCornerShape(16.dp)).background(SurfaceSoft.copy(alpha = .55f)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(Paper), contentAlignment = Alignment.Center) {
                    AppIcon(AppGlyph.TREND, Amber, Modifier.size(19.dp), 1.7.dp)
                }
                Spacer(Modifier.height(8.dp))
                Text("记下第一笔体重，曲线会从这里开始。", color = Muted, style = AppText.Label)
            }
        }
        return
    }
    val sorted = weights.sortedBy { it.epochDay }
    val rawMin = sorted.minOf { it.weightKg }
    val rawMax = sorted.maxOf { it.weightKg }
    val lo0 = minOf(rawMin, targetWeightKg ?: Double.MAX_VALUE)
    val hi0 = maxOf(rawMax, targetWeightKg ?: -Double.MAX_VALUE)
    val pad = max(0.35, (hi0 - lo0) * 0.22)
    val lo = lo0 - pad; val hi = hi0 + pad
    val startEpoch = todayEpoch - rangeDays + 1
    val endEpoch = max(todayEpoch, sorted.maxOf { it.epochDay })
    val yOf = { v: Double -> ((hi - v) / (hi - lo)).toFloat() }
    val chartDescription = "体重趋势图，近 $rangeDays 天共 ${sorted.size} 次称重。" +
        "原始读数最低 ${"%.1f".format(Locale.US, rawMin)} 千克，最高 ${"%.1f".format(Locale.US, rawMax)} 千克。" +
        (if (movingAverages.size >= 2) "同时显示 7 日均线。" else "") +
        (targetWeightKg?.let { "目标体重 ${"%.1f".format(Locale.US, it)} 千克，图中虚线为参考线。" } ?: "")
    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(37.dp).height(150.dp), verticalArrangement = Arrangement.SpaceBetween) {
                listOf(hi, (hi + lo) / 2, lo).forEach { v ->
                    Text("%.1f".format(Locale.US, v), color = Muted, style = AppText.Caption)
                }
            }
            val gridColor = Line
            val lineColor = Amber
            val dotHalo = Paper
            val dotColor = ApricotStrong
            val dotCore = LimeStrong
            val averageColor = MistInk
            Canvas(Modifier.weight(1f).height(150.dp).semantics { contentDescription = chartDescription }) {
                val w = size.width; val h = size.height
                val topPad = 6.dp.toPx(); val bottomPad = 8.dp.toPx()
                val drawH = h - topPad - bottomPad
                fun xy(epoch: Long, value: Double): Offset {
                    val xf = ((epoch - startEpoch).toFloat() / (endEpoch - startEpoch).coerceAtLeast(1L)).coerceIn(0f, 1f)
                    return Offset(w * xf, topPad + yOf(value) * drawH)
                }
                for (i in 0..2) {
                    val y = topPad + drawH * i / 2f
                    drawLine(
                        gridColor.copy(alpha = .9f), Offset(0f, y), Offset(w, y), 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())),
                    )
                }
                if (targetWeightKg != null && targetWeightKg.isFinite()) {
                    val y = topPad + yOf(targetWeightKg) * drawH
                    drawLine(
                        dotColor.copy(alpha = .85f), Offset(0f, y), Offset(w, y), 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())),
                    )
                }
                val pts = sorted.map { xy(it.epochDay, it.weightKg) }
                if (movingAverages.size >= 2) {
                    val averagePts = movingAverages.map { xy(it.epochDay, it.weightKg) }
                    drawPath(
                        smoothPath(averagePts),
                        color = averageColor,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    averagePts.forEach { p -> drawCircle(averageColor, 2.dp.toPx(), p) }
                }
                if (pts.size >= 2) {
                    val path = smoothPath(pts)
                    val area = Path().apply {
                        addPath(path); lineTo(pts.last().x, h - bottomPad); lineTo(pts.first().x, h - bottomPad); close()
                    }
                    drawPath(area, Brush.verticalGradient(listOf(lineColor.copy(alpha = .18f), Color.Transparent), startY = topPad, endY = h - bottomPad), style = Fill)
                    drawPath(path, lineColor, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                pts.forEach { p ->
                    drawCircle(dotHalo, 3.6.dp.toPx(), p)
                    drawCircle(dotColor, 2.4.dp.toPx(), p)
                }
                sorted.lastOrNull()?.let { last ->
                    val p = xy(last.epochDay, last.weightKg)
                    drawCircle(dotHalo, 5.dp.toPx(), p)
                    drawCircle(dotColor, 3.4.dp.toPx(), p)
                    drawCircle(dotCore, 1.2.dp.toPx(), p)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(start = 37.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val startDate = LocalDate.ofEpochDay(startEpoch)
            val midDate = LocalDate.ofEpochDay((startEpoch + endEpoch) / 2)
            listOf("${startDate.monthValue}/${startDate.dayOfMonth}", "${midDate.monthValue}/${midDate.dayOfMonth}", "今天").forEach {
                Text(it, color = Muted, style = AppText.Caption)
            }
        }
    }
}

private fun smoothPath(pts: List<Offset>): Path {
    val path = Path()
    if (pts.isEmpty()) return path
    path.moveTo(pts.first().x, pts.first().y)
    if (pts.size == 1) return path
    for (i in 0 until pts.size - 1) {
        val p0 = pts[if (i == 0) 0 else i - 1]
        val p1 = pts[i]
        val p2 = pts[i + 1]
        val p3 = pts[if (i + 2 >= pts.size) pts.lastIndex else i + 2]
        val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f)
        val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f)
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
    return path
}

@Composable
private fun MeScreen(s: AppUiState, plan: PlanEntity?, vm: LoseWeightViewModel, onReview: () -> Unit, onRedoScreening: () -> Unit, onInfo: (InfoDoc) -> Unit, onSub: (MeSub) -> Unit) {
    val profile = s.profile
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, bottom = Dimens.FloatingNavClearance)) {
        RootPageHeader("我的", subtitle = "计划、目标与设置")
        PageSectionHeader("我的档案")
        Spacer(Modifier.height(4.dp))
        MeRecordCard(
            s = s,
            plan = plan,
            onReview = onReview,
            onPlanDetail = { onSub(MeSub.PLAN) },
            onRedoScreening = onRedoScreening,
        )
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
            if (profile != null) {
                InfoLinkRow("个人档案", AppGlyph.PROFILE, "称呼、身高、体重、目标与活动量") {
                    onSub(MeSub.PROFILE)
                }
                HairlineDivider()
            }
            InfoLinkRow("重新健康筛查", AppGlyph.SHIELD, "身体状态或用药情况变化时更新") {
                onRedoScreening()
            }
        }
        Spacer(Modifier.height(16.dp))
        PageSectionHeader("目标与偏好")
        Spacer(Modifier.height(4.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
            InfoLinkRow(
                "饮水、步数与运动",
                AppGlyph.HABITS,
                "${s.prefs.waterGoalMl} ml 水 · ${s.prefs.stepGoal} 步 · ${s.prefs.exerciseGoalMinutes} 分钟运动",
            ) { onSub(MeSub.GOALS) }
            HairlineDivider()
            InfoLinkRow(
                "显示与配色",
                AppGlyph.SUN,
                "当前：${ThemeMode.label(s.prefs.themeMode)} · ${ThemePalette.label(s.prefs.themePalette)}",
            ) { onSub(MeSub.APPEARANCE) }
            HairlineDivider()
            InfoLinkRow("通知提醒", AppGlyph.BELL, "本机提醒开关与时间") { onSub(MeSub.REMINDERS) }
        }
        Spacer(Modifier.height(16.dp))
        PageSectionHeader("数据与应用")
        Spacer(Modifier.height(4.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
            InfoLinkRow("备份与恢复", AppGlyph.EXPORT, "本地备份，不上传") { onSub(MeSub.DATA) }
            HairlineDivider()
            InfoLinkRow(
                stringResource(R.string.diagnostic_log_title),
                AppGlyph.INFO,
                stringResource(R.string.diagnostic_log_entry_summary),
                trailingText = stringResource(
                    R.string.diagnostic_log_days,
                    s.prefs.diagnosticLogRetentionDays,
                ),
            ) { onSub(MeSub.DIAGNOSTICS) }
            HairlineDivider()
            InfoLinkRow("隐私政策", AppGlyph.LOCK) { onInfo(InfoDoc.PRIVACY) }
            HairlineDivider()
            InfoLinkRow("用户须知", AppGlyph.SHIELD) { onInfo(InfoDoc.NOTICE) }
            HairlineDivider()
            val newRelease = s.updateCheck.release
            InfoLinkRow(
                "版本与许可",
                AppGlyph.LICENSE,
                if (newRelease != null) "当前版本 ${BuildConfig.VERSION_NAME} · 可更新到 ${newRelease.version}" else "当前版本 ${BuildConfig.VERSION_NAME}",
                trailingText = if (newRelease != null) "有更新" else null,
            ) { onInfo(InfoDoc.ABOUT) }
        }
        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun MeSubScreen(s: AppUiState, vm: LoseWeightViewModel, sub: MeSub, onBack: () -> Unit, onReview: () -> Unit) {
    BackHandler(onBack = onBack)
    val snackbar = remember { SnackbarHostState() }
    SnackbarMessageEffect(snackbar, s.message, vm::clearMessage) { message ->
        snackbar.showSnackbar(message)
    }
    Box(Modifier.fillMaxSize()) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .verticalScroll(rememberScrollState()).padding(bottom = AppSpacing.DetailBottom),
            ) {
                DetailPageHeader(
                    if (sub == MeSub.DIAGNOSTICS) stringResource(R.string.diagnostic_log_title) else sub.title,
                    onBack,
                )
                Column(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.PageHorizontal)) {
                    Spacer(Modifier.height(16.dp))
                    when (sub) {
                    MeSub.GOALS -> GoalsSettingsContent(s, vm)
                    MeSub.APPEARANCE -> AppearanceSettingsContent(s, vm)
                    MeSub.PROFILE -> ProfileEditContent(s, vm)
                    MeSub.PLAN -> PlanDetailScreen(s, vm, onReview)
                MeSub.DATA -> {
                    var clearAsk by remember { mutableStateOf(false) }
                    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
                        if (uri != null) vm.exportBackup(uri)
                    }
                    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
                        if (uri != null) vm.exportCsv(uri)
                    }
                    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                        if (uri != null) vm.pickBackup(uri)
                    }
                    PageSectionHeader("备份与恢复")
                    Spacer(Modifier.height(6.dp))
                    SoftCard(Modifier.fillMaxWidth()) {
                        Text("完整备份包含档案、计划、记录与设置；恢复前会校验文件并显示内容摘要。数据只保存在这台手机上。", color = Muted, style = AppText.Subtitle)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            CompactButton("导出备份", { exportLauncher.launch(vm.suggestedBackupFileName()) }, Modifier.weight(1f), filled = true, fillWidth = true)
                            CompactButton("从备份恢复", { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, Modifier.weight(1f), fillWidth = true)
                        }
                        if (s.backupBusy) { Spacer(Modifier.height(8.dp)); Text("正在处理文件，请稍候…", color = Muted, style = AppText.Subtitle) }
                    }
                    Spacer(Modifier.height(12.dp))
                    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("导出明细 CSV", color = Ink, style = AppText.Body, fontWeight = FontWeight.Medium)
                                Text("饮食 / 运动 / 体重 / 腰围，打包成 ZIP", color = Muted, style = AppText.Caption)
                            }
                            Spacer(Modifier.width(8.dp))
                            val csvEnabled = !s.backupBusy && !s.loading
                            Box(
                                Modifier.defaultMinSize(minWidth = Dimens.TouchMin, minHeight = Dimens.TouchMin)
                                    .clickable(enabled = csvEnabled) { csvLauncher.launch(vm.suggestedCsvFileName()) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    Modifier.height(Dimens.CompactPillHeight).clip(RoundedCornerShape(9.dp))
                                        .background(if (csvEnabled) Amber else SurfaceSink).padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("导出", color = if (csvEnabled) AmberInk else Muted, style = AppText.Label, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        HairlineDivider()
                        Text("明细包未加密，只用于自行分析，不能导回恢复。", color = Muted, style = AppText.Caption, modifier = Modifier.padding(vertical = 9.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 4.dp).clickable { clearAsk = true },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("清空全部本地数据", color = Danger, style = AppText.Body, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("食物营养值来自可追溯的公开数据，部分菜品为配方估算值，尚未经营养专业人员复核，不能代替权威食物成分表。", color = Muted, style = AppText.Caption)
                    if (clearAsk) AlertDialog(
                        onDismissRequest = { clearAsk = false }, containerColor = Paper, shape = RoundedCornerShape(20.dp),
                        title = { Text("清空全部本地数据？", style = MaterialTheme.typography.headlineMedium, color = Ink) },
                        text = { Text("所有饮食、运动、体重、档案与设置都会被清空，且无法撤销。", color = InkSoft) },
                        confirmButton = { ActionButton("确认清空", { clearAsk = false; vm.clearAll() }, danger = true) },
                        dismissButton = { ActionButton("先不清空", { clearAsk = false }, filled = false) },
                    )
                    s.pendingRestore?.let { pending ->
                        val preview = BackupCodec.preview(pending)
                        AlertDialog(
                            onDismissRequest = { vm.cancelRestore() }, containerColor = Paper, shape = RoundedCornerShape(20.dp),
                            title = { Text("恢复这份备份？", style = MaterialTheme.typography.headlineMedium, color = Ink) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("导出于 ${formatBackupTime(pending.exportedAt)} · 应用版本 ${pending.appVersion}", style = MaterialTheme.typography.bodyMedium)
                                    Text("包含 ${preview.foodEntryCount} 条饮食、${preview.exerciseEntryCount} 条运动、${preview.weightEntryCount} 条体重记录${if (preview.hasProfile) "，以及身体档案、计划与设置。" else "，以及设置。"}")
                                    Text("恢复会覆盖本机当前的全部本地数据，且无法撤销。内置食物与运动目录会保留，提醒会在恢复后重建。", color = Danger)
                                }
                            },
                            confirmButton = { ActionButton("覆盖并恢复", { vm.confirmRestore() }, enabled = !s.backupBusy) },
                            dismissButton = { ActionButton("先不恢复", { vm.cancelRestore() }, enabled = !s.backupBusy, filled = false) },
                        )
                    }
                }
                MeSub.REMINDERS -> {
                    var timeKind by remember { mutableStateOf<String?>(null) }
                    var pendingEnable by remember { mutableStateOf<String?>(null) }
                    val context = LocalContext.current
                    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                        val kind = pendingEnable
                        pendingEnable = null
                        if (granted && kind != null) {
                            if (kind == "WEEKLY") vm.saveWeeklyReview(true) else vm.saveReminder(kind, true, s.prefs.reminderMinutes(kind))
                        } else if (!granted) {
                            vm.notifyUser("未获得通知权限，提醒保持关闭。可在系统设置中允许通知。")
                        }
                    }
                    fun enableReminder(kind: String) {
                        val granted = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            if (kind == "WEEKLY") vm.saveWeeklyReview(true) else vm.saveReminder(kind, true, s.prefs.reminderMinutes(kind))
                        } else {
                            pendingEnable = kind
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    PageSectionHeader("用餐提醒")
                    Spacer(Modifier.height(6.dp))
                    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
                        ReminderRow("早餐", AppGlyph.SUN, Butter.copy(alpha = .62f), ApricotInk, s.prefs.breakfastEnabled, s.prefs.breakfastMinutes, { if (it) enableReminder("BREAKFAST") else vm.saveReminder("BREAKFAST", false, s.prefs.breakfastMinutes) }, { timeKind = "BREAKFAST" })
                        HairlineDivider()
                        ReminderRow("午餐", AppGlyph.MEAL, AccentSoft, Amber, s.prefs.lunchEnabled, s.prefs.lunchMinutes, { if (it) enableReminder("LUNCH") else vm.saveReminder("LUNCH", false, s.prefs.lunchMinutes) }, { timeKind = "LUNCH" })
                        HairlineDivider()
                        ReminderRow("晚餐", AppGlyph.MEAL, Mist, MistInk, s.prefs.dinnerEnabled, s.prefs.dinnerMinutes, { if (it) enableReminder("DINNER") else vm.saveReminder("DINNER", false, s.prefs.dinnerMinutes) }, { timeKind = "DINNER" })
                    }
                    Spacer(Modifier.height(12.dp))
                    PageSectionHeader("日常与每周")
                    Spacer(Modifier.height(6.dp))
                    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
                        ReminderRow("称重", AppGlyph.SCALE, ApricotSoft, ApricotInk, s.prefs.weightEnabled, s.prefs.weightMinutes, { if (it) enableReminder("WEIGHT") else vm.saveReminder("WEIGHT", false, s.prefs.weightMinutes) }, { timeKind = "WEIGHT" })
                        HairlineDivider()
                        ReminderRow("喝水", AppGlyph.DROP, Mist, MistInk, s.prefs.waterEnabled, s.prefs.waterMinutes, { if (it) enableReminder("WATER") else vm.saveReminder("WATER", false, s.prefs.waterMinutes) }, { timeKind = "WATER" })
                        HairlineDivider()
                        ReminderRow("腰围（周日）", AppGlyph.SCALE, Mist, MistInk, s.prefs.waistEnabled, s.prefs.waistMinutes, { if (it) enableReminder("WAIST") else vm.saveReminder("WAIST", false, s.prefs.waistMinutes) }, { timeKind = "WAIST" })
                        HairlineDivider()
                        ReminderRow("周回顾", AppGlyph.CALENDAR, AccentSoft, Amber, s.prefs.weeklyReviewEnabled, null, { if (it) enableReminder("WEEKLY") else vm.saveWeeklyReview(false) }, null)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("提醒由系统在本机调度，省电模式下可能有延迟。首次默认关闭，22:00–08:00 不安排提醒。腰围提醒固定周日，可修改到白天时间。", color = Muted, style = AppText.Subtitle, modifier = Modifier.padding(horizontal = 4.dp))
                    if (timeKind != null) {
                        val kind = timeKind!!
                        TimeDialog(minutesToClock(s.prefs.reminderMinutes(kind)), onDismiss = { timeKind = null }, onSave = { v -> timeKind = null; vm.saveReminder(kind, s.prefs.isReminderEnabled(kind), v) })
                    }
                }
                MeSub.DIAGNOSTICS -> DiagnosticLogSettings(
                    retentionDays = s.prefs.diagnosticLogRetentionDays,
                    busy = s.diagnosticBusy,
                    suggestedFileName = vm.suggestedDiagnosticLogFileName(),
                    onRetentionChange = vm::setDiagnosticLogRetention,
                    onExport = vm::exportDiagnosticLogs,
                )
                }
            }
            }
        }
        SnackbarHost(
            snackbar,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
        ) { data ->
            Snackbar(
                data,
                containerColor = BrandSurface,
                contentColor = OnBrand,
                shape = RoundedCornerShape(16.dp),
            )
        }
    }
}

@Composable
private fun GoalsSettingsContent(s: AppUiState, vm: LoseWeightViewModel) {
    var waterGoal by remember(s.prefs.waterGoalMl) { mutableStateOf(s.prefs.waterGoalMl.toString()) }
    var waterServing by remember(s.prefs.waterServingMl) { mutableStateOf(s.prefs.waterServingMl.toString()) }
    var stepGoal by remember(s.prefs.stepGoal) { mutableStateOf(s.prefs.stepGoal.toString()) }
    var exerciseGoal by remember(s.prefs.exerciseGoalMinutes) { mutableStateOf(s.prefs.exerciseGoalMinutes.toString()) }
    val waterInt = waterGoal.toIntOrNull()
    val servingInt = waterServing.toIntOrNull()
    val stepInt = stepGoal.toIntOrNull()
    val exerciseInt = exerciseGoal.toIntOrNull()
    val goalsValid = waterInt != null && waterInt in 500..5000 &&
        servingInt != null && servingInt in 50..1000 &&
        stepInt != null && stepInt in 1000..50000 &&
        exerciseInt != null && exerciseInt in 5..300
    PageSectionHeader("适合你的节奏")
    Spacer(Modifier.height(6.dp))
    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Hero) {
        Text("先定一个能坚持的量，之后随时可以调整。", color = Muted, style = AppText.Caption)
        Spacer(Modifier.height(14.dp))
        QingheField(
            value = waterGoal,
            onValueChange = { waterGoal = it.filter(Char::isDigit).take(4) },
            label = "每日饮水",
            modifier = Modifier.fillMaxWidth(),
            keyboardType = KeyboardType.Number,
            suffix = "ml",
            helperText = "每日饮水总目标",
        )
        Spacer(Modifier.height(8.dp))
        QingheField(
            value = waterServing,
            onValueChange = { waterServing = it.filter(Char::isDigit).take(4) },
            label = "每杯水量",
            modifier = Modifier.fillMaxWidth(),
            keyboardType = KeyboardType.Number,
            suffix = "ml",
            helperText = "250 / 300 / 500 ml 常用，也可填 50–1000",
        )
        Spacer(Modifier.height(8.dp))
        QingheField(
            value = stepGoal,
            onValueChange = { stepGoal = it.filter(Char::isDigit).take(5) },
            label = "每日步数",
            modifier = Modifier.fillMaxWidth(),
            keyboardType = KeyboardType.Number,
            suffix = "步",
            helperText = "只作为活动目标，不折成热量",
        )
        Spacer(Modifier.height(8.dp))
        QingheField(
            value = exerciseGoal,
            onValueChange = { exerciseGoal = it.filter(Char::isDigit).take(3) },
            label = "每日运动",
            modifier = Modifier.fillMaxWidth(),
            keyboardType = KeyboardType.Number,
            suffix = "分钟",
            helperText = "按时长计，不折成热量",
        )
        if (!goalsValid) {
            Spacer(Modifier.height(6.dp))
            Text(
                "请填写：饮水目标 500–5000 ml，每杯 50–1000 ml，步数 1000–50000，运动 5–300 分钟。",
                color = ApricotInk, fontSize = 12.sp, lineHeight = 18.sp,
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    PrimaryButton("保存目标", {
        if (waterInt != null && servingInt != null && stepInt != null && exerciseInt != null) {
            vm.saveGoals(waterInt, stepInt, exerciseInt, servingInt)
        }
    }, enabled = goalsValid)
    Spacer(Modifier.height(8.dp))
    Text(
        "修改只影响之后的目标显示，不会改写已经记录的饮水、步数和运动。",
        color = Muted, style = AppText.Caption, modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun AppearanceSettingsContent(s: AppUiState, vm: LoseWeightViewModel) {
    val systemDark = isSystemInDarkTheme()
    val previewDark = when (s.prefs.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        else -> systemDark
    }
    val persistedCustom = ThemePalette.customArgb(s.prefs.themePalette)
    var draftCustom by rememberSaveable { mutableIntStateOf(persistedCustom ?: ThemePalette.DEFAULT_CUSTOM_ARGB) }
    SoftCard(
        Modifier.fillMaxWidth(),
        shape = AppShapes.Card,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("显示模式", color = InkSoft, style = AppText.Label, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        SegmentedSelector(
            options = ThemeMode.all,
            selected = s.prefs.themeMode,
            onSelect = { vm.setThemeMode(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { ThemeMode.label(it) },
        )
        Spacer(Modifier.height(12.dp))
        Text("配色主题", color = InkSoft, style = AppText.Label, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        AppearancePaletteGrid(
            selected = s.prefs.themePalette,
            dark = previewDark,
            customArgb = draftCustom,
            onSelect = { vm.setThemePalette(it) },
            onSelectCustom = {
                if (!ThemePalette.isCustom(s.prefs.themePalette)) {
                    val seed = persistedCustom ?: (lwColors(s.prefs.themePalette, previewDark).accent.toArgb() and 0xFFFFFF)
                    draftCustom = seed
                    vm.setThemePalette(ThemePalette.encodeCustom(seed))
                }
            },
        )
        if (ThemePalette.isCustom(s.prefs.themePalette)) {
            Spacer(Modifier.height(10.dp))
            CustomAccentEditor(
                initialArgb = draftCustom,
                dark = previewDark,
                onPreview = { draftCustom = it },
                onCommit = { vm.setThemePalette(ThemePalette.encodeCustom(it)) },
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "选择适合你的显示方式和配色，更改会立刻生效。",
        color = Muted, style = AppText.Caption, modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun PlanDetailScreen(s: AppUiState, vm: LoseWeightViewModel, onReview: () -> Unit) {
    var confirmReset by remember { mutableStateOf(false) }
    var resetBusy by remember { mutableStateOf(false) }
    val plan = s.planFor()
    if (plan == null) {
        InfoCard("还没有进行中的计划", "先完成筛查并生成计划，或从「我的」重新开始。")
        return
    }
    val weeklyFocus = remember(s) { vm.weeklyFocus() }
    val profile = s.profile
    val latest = s.weights.lastOrNull()
    val todayEpoch = s.today.toEpochDay()
    val day = (todayEpoch - plan.startEpochDay + 1).coerceIn(1, 84)
    val week = PlanPhaseCalculator.weekFor(plan.startEpochDay, todayEpoch)
    val phase = PlanPhaseCalculator.phaseForWeek(week)
    val currentWeek = week.coerceIn(1, 12)
    val progress = if (profile != null && latest != null) {
        WeightTrendCalculator.goalProgress(profile.startWeightKg, latest.weightKg, profile.currentWeightGoalKg)
    } else null
    val outlook = profile?.let {
        PlanOutlookCalculator.forDeficit(it.startWeightKg, it.currentWeightGoalKg, plan.deficitKcal)
    }

    PageSectionHeader("当前计划", meta = "第 $week 周" + (phase?.let { " · ${it.label}" } ?: ""))
    Spacer(Modifier.height(6.dp))
    SoftCard(Modifier.fillMaxWidth()) {
        Text("12 周温和计划", color = Ink, fontFamily = DisplayFont, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$day", color = Ink, fontFamily = DisplayFont, fontSize = 32.sp, lineHeight = 34.sp, fontWeight = FontWeight.Medium)
            Text(" / 84 天", color = Muted, style = AppText.Caption, modifier = Modifier.padding(bottom = 4.dp))
            Spacer(Modifier.weight(1f))
            Text("还剩 ${84 - day} 天", color = Muted, style = AppText.Caption, modifier = Modifier.padding(bottom = 4.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(12) { index ->
                val color = when {
                    index + 1 < currentWeek -> Amber
                    index + 1 == currentWeek -> LimeStrong
                    else -> SurfaceSoft
                }
                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)).background(color))
            }
        }
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("适应 1–2", color = if (currentWeek <= 2) InkSoft else Muted, style = AppText.Micro)
            Text("稳走 3–8", color = if (currentWeek in 3..8) InkSoft else Muted, style = AppText.Micro)
            Text("巩固 9–12", color = if (currentWeek >= 9) InkSoft else Muted, style = AppText.Micro)
        }
    }

    weeklyFocus?.let { focus ->
        Spacer(Modifier.height(12.dp))
        PageSectionHeader(
            "本周重点",
            trailing = { TinyTag("不调预算", SurfaceSoft, Muted) },
        )
        Spacer(Modifier.height(6.dp))
        SoftCard(Modifier.fillMaxWidth()) {
            Text(focus.title, color = Ink, style = AppText.Subtitle, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(focus.action, color = InkSoft, style = AppText.Body)
            Spacer(Modifier.height(10.dp))
            HairlineDivider()
            Spacer(Modifier.height(8.dp))
            Text("为什么是它", color = Muted, style = AppText.Caption, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(focus.reason, color = Muted, style = AppText.Caption)
        }
    }

    if (outlook != null) {
        Spacer(Modifier.height(12.dp))
        PageSectionHeader("12 周估算", meta = "不是保证")
        Spacer(Modifier.height(6.dp))
        SoftCard(Modifier.fillMaxWidth()) {
            PlanOutlookDetails(outlook)
        }
    }

    Spacer(Modifier.height(12.dp))
    PageSectionHeader("体重进度", meta = if (progress?.isReached == true) "已达成" else "按最新称重")
    Spacer(Modifier.height(6.dp))
    SoftCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            PlanWeightColumn("起点", progress?.startKg ?: profile?.startWeightKg, false, Modifier.weight(1f))
            Text("→", color = Faint, style = AppText.Label, modifier = Modifier.padding(bottom = 7.dp))
            PlanWeightColumn("当前", latest?.weightKg, true, Modifier.weight(1f))
            Text("→", color = Faint, style = AppText.Label, modifier = Modifier.padding(bottom = 7.dp))
            PlanWeightColumn("目标", profile?.currentWeightGoalKg, false, Modifier.weight(1f))
        }
        if (progress != null) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(SurfaceSoft)) {
                if (progress.fraction > 0f) {
                    Box(
                        Modifier.fillMaxWidth(progress.fraction).fillMaxHeight()
                            .clip(RoundedCornerShape(50)).background(if (progress.isReached) LimeStrong else Amber),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "起点 ${"%.1f".format(Locale.US, progress.startKg)} kg · " + if (progress.lostKg >= 0) {
                        "已减 ${"%.1f".format(Locale.US, progress.lostKg)} kg"
                    } else {
                        "较起点 +${"%.1f".format(Locale.US, -progress.lostKg)} kg"
                    },
                    color = Muted, style = AppText.Caption, modifier = Modifier.weight(1f),
                )
                Text(
                    if (progress.isReached) "已达成" else "还需 ${"%.1f".format(Locale.US, progress.remainingKg)} kg",
                    color = if (progress.isReached) Amber else InkSoft, style = AppText.Caption, fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            Spacer(Modifier.height(5.dp))
            Text("记一次体重、设置目标体重后，这里会显示进度。", color = Muted, style = AppText.Caption)
        }
    }

    Spacer(Modifier.height(12.dp))
    PageSectionHeader("每日目标", meta = "来自计划")
    Spacer(Modifier.height(6.dp))
    SoftCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${plan.targetKcal}", color = Amber, fontFamily = DisplayFont, fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium)
            Text(" kcal / 天", color = Muted, style = AppText.Caption, modifier = Modifier.padding(bottom = 4.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PlanMacroChip("蛋白 ${plan.proteinG} g", AccentSoft)
            PlanMacroChip("脂肪 ${plan.fatG} g", SurfaceSoft)
            PlanMacroChip("碳水 ${plan.carbsG} g", SurfaceSoft)
        }
        Spacer(Modifier.height(10.dp))
        HairlineDivider()
        Spacer(Modifier.height(8.dp))
        Text(
            "饮水 ${s.prefs.waterGoalMl} ml · 步数 ${s.prefs.stepGoal} 步 · 运动 ${s.prefs.exerciseGoalMinutes} 分钟",
            color = InkSoft, style = AppText.Caption,
        )
        Spacer(Modifier.height(4.dp))
        Text("运动单独记录，消耗不会加回今天的摄入预算。", color = Muted, style = AppText.Caption)
    }

    Spacer(Modifier.height(12.dp))
    PageSectionHeader("计算依据")
    Spacer(Modifier.height(6.dp))
    SoftCard(Modifier.fillMaxWidth()) {
        PlanFactRow("基础代谢", "%.0f kcal".format(Locale.US, plan.bmrKcal))
        HairlineDivider()
        PlanFactRow("日常消耗", "%.0f kcal".format(Locale.US, plan.tdeeKcal))
        HairlineDivider()
        PlanFactRow("每日缺口", "%.0f kcal".format(Locale.US, plan.deficitKcal))
        Spacer(Modifier.height(6.dp))
        Text(
            "按轻量活动估算 · ${plan.formulaVersion}。数字是估算，不是处方；不舒服时以身体感受为先。",
            color = Muted, style = AppText.Caption,
        )
    }

    val recentAdjustments = s.adjustments.sortedByDescending { it.createdAtMillis }.take(2)
    if (recentAdjustments.isNotEmpty()) {
        Spacer(Modifier.height(18.dp))
        PageSectionHeader("调整记录", meta = "共 ${s.adjustments.size} 条")
        Spacer(Modifier.height(6.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = PaddingValues(0.dp)) {
            recentAdjustments.forEachIndexed { index, record ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            record.recommendation, color = Ink, style = AppText.Label, fontWeight = FontWeight.SemiBold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(6.dp))
                        TinyTag(
                            adjustmentStatusLabel(record.status),
                            if (record.status == "ACCEPTED") AccentSoft else SurfaceSoft,
                            if (record.status == "ACCEPTED") Amber else Muted,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "${LocalDate.ofEpochDay(record.evaluatedOnEpochDay).cnMonthDay()} · ${ruleLabel(record.ruleCode)}" +
                            if (record.deltaKcal != 0) " · ${if (record.deltaKcal > 0) "+" else ""}${record.deltaKcal} kcal" else "",
                        color = Muted, style = AppText.Caption,
                    )
                }
                if (index < recentAdjustments.lastIndex) HairlineDivider()
            }
        }
    }

    Spacer(Modifier.height(18.dp))
    PageSectionHeader("重新开始计划")
    Spacer(Modifier.height(6.dp))
    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Standard) {
        Text(
            "将结束当前计划，按当前身体档案和最新体重从今天重新生成 12 周计划。历史饮食、体重和运动记录都会保留。",
            color = Muted,
            style = AppText.Caption,
        )
        Spacer(Modifier.height(12.dp))
        ActionButton(
            if (resetBusy) "正在重置…" else "从今天重置计划",
            { confirmReset = true },
            enabled = !resetBusy,
            filled = false,
        )
    }

    DetailActionFooter("阶段回顾", onReview)
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Paper,
            title = { Text("从今天重置计划？", color = Ink, style = AppText.Emphasis, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "当前 12 周进度会结束，并从今天重新计算每日目标。已有记录不会删除。",
                    color = InkSoft,
                    style = AppText.Body,
                )
            },
            confirmButton = {
                ActionButton(
                    "确认重置",
                    {
                        confirmReset = false
                        resetBusy = true
                        vm.resetPlan { resetBusy = false }
                    },
                    filled = true,
                )
            },
            dismissButton = {
                ActionButton("先不重置", { confirmReset = false }, filled = false)
            },
        )
    }
}

@Composable
private fun PlanWeightColumn(label: String, value: Double?, highlight: Boolean, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Muted, style = AppText.Micro)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value?.let { "%.1f".format(Locale.US, it) } ?: "—",
                color = if (highlight) Amber else Ink,
                fontFamily = DisplayFont,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
            )
            Text("kg", color = Muted, style = AppText.Micro, modifier = Modifier.padding(start = 1.dp, bottom = 2.dp))
        }
    }
}

@Composable
private fun PlanMacroChip(text: String, background: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(background).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(text, color = InkSoft, style = AppText.Caption, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PlanFactRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, style = AppText.Caption, modifier = Modifier.weight(1f))
        Text(value, color = Ink, style = AppText.Label, fontWeight = FontWeight.SemiBold)
    }
}

private fun adjustmentStatusLabel(status: String): String = when (status) {
    "PROPOSED" -> "待决定"
    "ACCEPTED" -> "已采纳"
    "SKIPPED" -> "本期不调"
    "OBSERVED" -> "已观察"
    "MANUAL" -> "记录模式"
    else -> status
}

private fun ruleLabel(code: String): String {
    val rule = RuleCode.entries.firstOrNull { it.name == code } ?: return code
    return when (rule) {
        RuleCode.UNDERWEIGHT -> "BMI 偏低"
        RuleCode.TOO_EARLY -> "时间还短"
        RuleCode.INSUFFICIENT_DATA -> "记录不足"
        RuleCode.ON_TRACK -> "进展正常"
        RuleCode.TOO_FAST -> "下降偏快"
        RuleCode.PLATEAU_WATCH -> "平台期观察"
        RuleCode.PLATEAU_CONFIRMED -> "平台期确认"
        RuleCode.PROTEIN_FIRST -> "优先补蛋白"
        RuleCode.INCREASE_ACTIVITY -> "增加活动"
        RuleCode.NEEDS_PROFESSIONAL -> "建议咨询专业人员"
    }
}

internal fun launchUpdateInstall(context: Context, path: String, vm: LoseWeightViewModel) {
    val file = File(path)
    if (!file.exists()) {
        vm.notifyUser("安装包已被清理，请在版本页重新下载。")
        vm.clearUpdateWork()
        return
    }
    if (!context.packageManager.canRequestPackageInstalls()) {
        vm.notifyUser("请先允许本应用安装未知应用。")
        runCatching {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${BuildConfig.APPLICATION_ID}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        return
    }
    val uri = runCatching { FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file) }.getOrNull()
    if (uri == null) {
        vm.notifyUser("无法读取安装包，请到发布页手动下载。")
        return
    }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure { vm.notifyUser("无法打开安装界面，请到发布页手动下载。") }
}

@Composable
private fun InfoLinkRow(title: String, glyph: AppGlyph, subtitle: String? = null, trailingText: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(glyph, Amber, Modifier.size(18.dp), 1.8.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, style = AppText.Body, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = Muted, style = AppText.Caption)
        }
        Spacer(Modifier.width(8.dp))
        if (trailingText != null) {
            Text(trailingText, color = Amber, style = AppText.Label, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.width(3.dp))
        }
        AppIcon(AppGlyph.CHEVRON_RIGHT, Faint, Modifier.size(14.dp), 2.dp)
    }
}

@Composable
private fun AppearancePaletteGrid(
    selected: String,
    dark: Boolean,
    customArgb: Int,
    onSelect: (String) -> Unit,
    onSelectCustom: () -> Unit,
) {
    val customPalette = ThemePalette.encodeCustom(customArgb)
    val options = ThemePalette.presets + customPalette
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { palette ->
                    AppearancePaletteOption(
                        palette = palette,
                        selected = selected == palette,
                        dark = dark,
                        onClick = { if (ThemePalette.isCustom(palette)) onSelectCustom() else onSelect(palette) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomAccentEditor(
    initialArgb: Int,
    dark: Boolean,
    onPreview: (Int) -> Unit,
    onCommit: (Int) -> Unit,
) {
    val initialHsl = remember { accentSeedHsl(initialArgb) }
    var hueDegrees by rememberSaveable { mutableFloatStateOf(initialHsl.hue * 360f) }
    var saturation by rememberSaveable { mutableFloatStateOf(max(initialHsl.saturation, 0.22f)) }
    var lightness by rememberSaveable { mutableFloatStateOf(initialHsl.lightness) }
    var currentArgb by rememberSaveable { mutableIntStateOf(initialArgb) }
    var hexText by rememberSaveable { mutableStateOf(ThemePalette.hex(initialArgb)) }
    val lightnessRange = if (dark) 0.55f..0.92f else 0.10f..0.42f
    val preview = lwColors(ThemePalette.encodeCustom(currentArgb), dark)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(10.dp)).background(preview.accent)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("#${ThemePalette.hex(currentArgb)}", color = preview.onAccent, style = AppText.Caption, fontWeight = FontWeight.SemiBold)
            }
            Box(
                Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(10.dp)).background(preview.accentSoft)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("强调文字预览", color = preview.accent, style = AppText.Caption, fontWeight = FontWeight.SemiBold)
            }
        }
        Text("自定义主色", color = InkSoft, style = AppText.Label, fontWeight = FontWeight.SemiBold)
        QingheField(
            value = hexText,
            onValueChange = { raw ->
                val clean = raw.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
                hexText = clean
                if (clean.length == 6) {
                    val argb = clean.toInt(16)
                    val parsed = accentSeedHsl(argb)
                    hueDegrees = parsed.hue * 360f
                    saturation = max(parsed.saturation, 0.22f)
                    lightness = parsed.lightness
                    currentArgb = argb
                    onPreview(argb)
                    onCommit(argb)
                }
            },
            label = "自定义色值（HEX）",
            placeholder = "例如 5C6BC0",
            modifier = Modifier.fillMaxWidth(),
            leading = { Text("#", color = Muted, style = AppText.Body) },
            helperText = if (hexText.length == 6) "已按这个色值生成配色。" else "输入 6 位 HEX，例如 5C6BC0。",
        )
        SliderRow(
            label = "色相",
            valueText = "${hueDegrees.roundToInt()}°",
            value = hueDegrees.coerceIn(0f, 360f),
            range = 0f..360f,
            accent = preview.accent,
            onChange = {
                hueDegrees = it
                currentArgb = accentSeedArgb(it / 360f, saturation, lightness)
                hexText = ThemePalette.hex(currentArgb)
                onPreview(currentArgb)
            },
            onFinished = { onCommit(currentArgb) },
        )
        SliderRow(
            label = "明暗",
            valueText = if (dark) "偏深" else "偏浅",
            value = lightness.coerceIn(lightnessRange.start, lightnessRange.endInclusive),
            range = lightnessRange,
            accent = preview.accent,
            onChange = {
                lightness = it
                currentArgb = accentSeedArgb(hueDegrees / 360f, saturation, lightness)
                hexText = ThemePalette.hex(currentArgb)
                onPreview(currentArgb)
            },
            onFinished = { onCommit(currentArgb) },
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = InkSoft, style = AppText.Label, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(valueText, color = Muted, style = AppText.Caption)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onFinished,
            valueRange = range,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Line),
        )
    }
}

@Composable
private fun AppearancePaletteOption(
    palette: String,
    selected: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preview = lwColors(palette, dark)
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.heightIn(min = 48.dp).clip(shape)
            .background(if (selected) AccentSoft else SurfaceSoft)
            .border(1.dp, if (selected) Amber.copy(alpha = .5f) else Line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(preview.bg)
                .border(1.dp, preview.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                AppIcon(AppGlyph.CHECK, preview.accent, Modifier.size(14.dp), 2.1.dp)
            } else {
                Box(Modifier.size(11.dp).clip(CircleShape).background(preview.accent))
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            ThemePalette.label(palette),
            color = if (selected) Ink else InkSoft,
            style = AppText.Label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun MeRecordCard(
    s: AppUiState,
    plan: PlanEntity?,
    onReview: () -> Unit,
    onPlanDetail: () -> Unit,
    onRedoScreening: () -> Unit,
) {
    val profile = s.profile
    val latest = s.weights.lastOrNull()
    val todayEpoch = s.today.toEpochDay()
    val goalProgress = if (profile != null && latest != null) {
        WeightTrendCalculator.goalProgress(profile.startWeightKg, latest.weightKg, profile.currentWeightGoalKg)
    } else null
    val planDay = plan?.let { (todayEpoch - it.startEpochDay + 1).coerceIn(1, 84) }
    val planOutlook = if (profile != null && plan != null) {
        PlanOutlookCalculator.forDeficit(profile.startWeightKg, profile.currentWeightGoalKg, plan.deficitKcal)
    } else null
    val planWeek = plan?.let { PlanPhaseCalculator.weekFor(it.startEpochDay, todayEpoch) }
    val weekStart = s.today.minusDays(s.today.dayOfWeek.value - 1L).toEpochDay()
    val weekTrackedDays = buildSet {
        s.entries.forEach { if (it.loggedEpochDay in weekStart..todayEpoch) add(it.loggedEpochDay) }
        s.weights.forEach { if (it.epochDay in weekStart..todayEpoch) add(it.epochDay) }
        s.exercises.forEach { if (it.loggedEpochDay in weekStart..todayEpoch) add(it.loggedEpochDay) }
        s.water.forEach { if (it.epochDay in weekStart..todayEpoch) add(it.epochDay) }
        s.steps.forEach { if (it.epochDay in weekStart..todayEpoch) add(it.epochDay) }
    }.size
    val weekExerciseCount = s.exercises.count { it.loggedEpochDay in weekStart..todayEpoch }
    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Hero) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            UserAvatar(s.prefs.displayName)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    s.prefs.displayName.ifBlank { "我的记录" },
                    color = Ink, style = AppText.Emphasis, fontFamily = DisplayFont, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (profile == null) "只记录，不生成减脂计划"
                    else "${profile.heightCm.toTrimmed()} cm · 目标 ${profile.currentWeightGoalKg.toTrimmed()} kg",
                    color = Muted, style = AppText.Caption,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (plan != null && planDay != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SurfaceSoft)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("当前体重", color = Muted, style = AppText.Caption)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            latest?.let { "%.1f".format(Locale.US, it.weightKg) } ?: "—",
                            color = Ink, fontFamily = DisplayFont, fontSize = 24.sp, lineHeight = 27.sp, fontWeight = FontWeight.Medium,
                        )
                        if (latest != null) {
                            Text("kg", color = Muted, style = AppText.Caption, modifier = Modifier.padding(start = 3.dp, bottom = 3.dp))
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when {
                            goalProgress == null -> "目标 ${profile?.currentWeightGoalKg?.toTrimmed() ?: "未设置"} kg"
                            goalProgress.isReached -> "体重目标已达成"
                            else -> "距目标 ${"%.1f".format(Locale.US, goalProgress.remainingKg)} kg"
                        },
                        color = Muted,
                        style = AppText.Caption,
                        maxLines = 2,
                    )
                }
                VerticalHairline()
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("本周记录", color = Muted, style = AppText.Caption)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "$weekTrackedDays",
                            color = Ink, fontFamily = DisplayFont, fontSize = 24.sp, lineHeight = 27.sp, fontWeight = FontWeight.Medium,
                        )
                        Text("天", color = Muted, style = AppText.Caption, modifier = Modifier.padding(start = 3.dp, bottom = 3.dp))
                    }
                    Spacer(Modifier.height(2.dp))
                    Text("运动 $weekExerciseCount 次", color = Muted, style = AppText.Caption)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("12 周计划", color = Ink, style = AppText.Label, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(
                    "第 ${planWeek ?: 1} 周 · 还剩 ${84 - planDay} 天",
                    color = Muted,
                    style = AppText.Caption,
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Line)) {
                Box(
                    Modifier.fillMaxWidth((planDay / 84f).coerceIn(0f, 1f)).fillMaxHeight()
                        .clip(RoundedCornerShape(50)).background(Amber),
                )
            }
            if (planOutlook != null && goalProgress?.isReached != true) {
                Spacer(Modifier.height(7.dp))
                Text(planOutlookCompact(planOutlook), color = Muted, style = AppText.Caption)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactButton("计划详情", onPlanDetail, Modifier.weight(1f), filled = true, fillWidth = true)
                CompactButton("阶段回顾", onReview, Modifier.weight(1f), fillWidth = true)
            }
        } else {
            SoftCard(
                Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = SurfaceSoft.copy(alpha = .55f),
                contentPadding = PaddingValues(14.dp),
            ) {
                Text(if (profile == null) "先记录，慢慢了解自己" else "你的 12 周计划还在等你", color = Ink, style = AppText.Title, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(
                    if (profile == null) "这里会一直为你保留每天的小变化。" else "准备好后，从阶段回顾开始看看自己的节奏。",
                    color = Muted, style = AppText.Subtitle,
                )
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton(if (profile == null) "重新筛查" else "开始阶段回顾", if (profile == null) onRedoScreening else onReview)
        }
    }
}

@Composable
private fun VerticalHairline() {
    Box(Modifier.width(1.dp).height(44.dp).background(Line.copy(alpha = .7f)))
}

@Composable
private fun HairlineDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Hairline))
}

@Composable
private fun ReminderRow(label: String, glyph: AppGlyph, tintBg: Color, tint: Color, enabled: Boolean, minutes: Int?, onToggle: (Boolean) -> Unit, onTime: (() -> Unit)?) {
    val description = when (label) {
        "早餐" -> ""
        "午餐" -> ""
        "晚餐" -> ""
        "称重" -> "每周 1–3 次，选相近的时间"
        "喝水" -> "慢慢喝，不用等口渴"
        "腰围（周日）" -> "每周日最多一次，按你的节奏"
        else -> "每 14 天邀请你看一次阶段回顾"
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(glyph, tint, Modifier.size(18.dp), 1.8.dp)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Ink, fontWeight = FontWeight.Medium, style = AppText.Body)
                if (minutes != null) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.height(48.dp).noRippleClickable(enabled = onTime != null) { onTime?.invoke() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.height(24.dp).clip(RoundedCornerShape(7.dp))
                                .border(1.dp, if (enabled) Amber.copy(alpha = .45f) else Line, RoundedCornerShape(7.dp))
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(minutesToClock(minutes), color = if (enabled) Amber else Muted, style = AppText.Micro, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
            if (description.isNotBlank()) {
                Text(description, color = Muted, style = AppText.Caption)
            }
        }
        CompactSwitch(enabled, onToggle)
    }
}

/** 小号开关：视觉 34×20dp，外层 48dp 保留触控范围。 */
@Composable
internal fun CompactSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(44.dp).toggleable(value = checked, role = Role.Switch, indication = null, interactionSource = interaction, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        val thumbOffset by animateDpAsState(if (checked) 17.dp else 3.dp, label = "compactSwitchThumb")
        Box(Modifier.size(34.dp, 20.dp).clip(RoundedCornerShape(50)).background(if (checked) Amber else SurfaceSink)) {
            Box(Modifier.offset(x = thumbOffset, y = 3.dp).size(14.dp).clip(CircleShape).background(if (checked) AmberInk else Paper))
        }
    }
}

private fun Double.toTrimmed(): String = if (this == toLong().toDouble()) toLong().toString() else "%.1f".format(Locale.US, this)
