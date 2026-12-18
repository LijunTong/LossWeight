package com.joont.loseweight.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.joont.loseweight.BuildConfig
import com.joont.loseweight.data.backup.BackupCodec
import com.joont.loseweight.data.local.ExerciseEntryEntity
import com.joont.loseweight.data.local.FoodEntryEntity
import com.joont.loseweight.data.local.PlanEntity
import com.joont.loseweight.data.local.WeightEntryEntity
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.review.RuleCode
import com.joont.loseweight.domain.rules.ExerciseCalculator
import com.joont.loseweight.domain.rules.EnergyPlanCalculator
import com.joont.loseweight.domain.rules.NextMealAdvisor
import com.joont.loseweight.domain.rules.PlanPhaseCalculator
import com.joont.loseweight.domain.rules.WeightGoalProgress
import com.joont.loseweight.domain.rules.WeightTrendCalculator
import com.joont.loseweight.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

private val SlidingTabSpring = spring<Dp>(dampingRatio = 0.72f, stiffness = 340f)

/** 下拉刷新的触发距离：Material3 默认 80.dp 太灵敏；240.dp 需明显下拉才触发，避免滑动误刷。 */
private val RefreshThreshold = 240.dp
/** 下拉进度达到该比例才显示进度圈，避免轻拉就出现"正在刷新"的观感。 */
private const val RefreshIndicatorMinFraction = 0.5f

enum class MainTab(val label: String) {
    TODAY("今日"), RECORD("记录"), TREND("趋势"), ME("我的"),
}

private data class DeleteRequest(val title: String, val message: String, val onConfirm: () -> Unit)

private enum class MeSub(val title: String) {
    DATA("数据"), PRIVACY("隐私提醒"), PLAN("计划详情"),
}

@Composable
fun MainScreen(s: AppUiState, vm: LoseWeightViewModel) {
    var tab by rememberSaveable { mutableStateOf(MainTab.TODAY) }
    var selectedEpochDay by rememberSaveable { mutableLongStateOf(s.today.toEpochDay()) }
    var showRecordMenu by rememberSaveable { mutableStateOf(false) }
    var showFood by remember { mutableStateOf(false) }
    var foodMeal by remember { mutableStateOf<MealType?>(null) }
    var weightDialogDay by remember { mutableStateOf<LocalDate?>(null) }
    var showExercise by remember { mutableStateOf(false) }
    var showSteps by remember { mutableStateOf(false) }
    var showReview by remember { mutableStateOf(false) }
    var reviewFromTab by rememberSaveable { mutableStateOf(MainTab.TODAY) }
    var redoScreening by remember { mutableStateOf(false) }
    var showPlanSetup by remember { mutableStateOf(false) }
    var infoDoc by remember { mutableStateOf<InfoDoc?>(null) }
    var meSub by remember { mutableStateOf<MeSub?>(null) }
    var pendingDelete by remember { mutableStateOf<DeleteRequest?>(null) }
    var editingFood by remember { mutableStateOf<FoodEntryEntity?>(null) }
    var editingExercise by remember { mutableStateOf<ExerciseEntryEntity?>(null) }
    val infoSnackbar = remember { SnackbarHostState() }
    val undoSnackbar = remember { SnackbarHostState() }
    var isRefreshing by remember { mutableStateOf(false) }
    val pullState = rememberPullToRefreshState()
    val refreshScope = rememberCoroutineScope()
    LaunchedEffect(s.message, s.canUndoWater) {
        val message = s.message ?: return@LaunchedEffect
        if (s.canUndoWater) {
            val result = undoSnackbar.showSnackbar(message = message, actionLabel = "撤回")
            if (result == SnackbarResult.ActionPerformed) vm.undoWater(s.today)
        } else {
            infoSnackbar.showSnackbar(message = message)
        }
        vm.clearMessage()
    }
    LaunchedEffect(s.plans, s.adjustments, s.loading, s.manualOnly, s.today) { vm.refreshReviewDue() }
    if (showPlanSetup) {
        Box(Modifier.fillMaxSize()) {
            OnboardingRoot(vm, onFinished = { showPlanSetup = false })
            Text(
                "取消",
                color = Green700,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 20.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showPlanSetup = false }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        return
    }
    if (redoScreening) {
        RescreenScreen(s, vm) { redoScreening = false; tab = MainTab.ME }
        return
    }
    infoDoc?.let { doc ->
        InfoScreen(doc) { infoDoc = null }
        return
    }
    meSub?.let { sub ->
        MeSubScreen(
            s, vm, sub,
            onBack = { meSub = null },
            onReview = {
                meSub = null
                reviewFromTab = MainTab.ME
                showReview = true
            },
        )
        return
    }
    if (showReview) {
        ReviewScreen(s, vm) {
            showReview = false
            tab = reviewFromTab
        }
        return
    }
    val plan = s.planFor()
    val entriesToday = s.entries.filter { it.loggedEpochDay == s.today.toEpochDay() }
    val waterToday = s.water.filter { it.epochDay == s.today.toEpochDay() }.sumOf { it.amountMl }
    val exercisesToday = s.exercises.filter { it.loggedEpochDay == s.today.toEpochDay() }
    val selectedIsToday = selectedEpochDay == s.today.toEpochDay()
    val selectedEntries = s.entries.filter { it.loggedEpochDay == selectedEpochDay }
    val selectedWater = s.water.filter { it.epochDay == selectedEpochDay }.sumOf { it.amountMl }
    val selectedExercises = s.exercises.filter { it.loggedEpochDay == selectedEpochDay }
    val openReview = { reviewFromTab = tab; showReview = true }
    fun requestFoodDelete(id: String) {
        val entry = s.entries.firstOrNull { it.id == id } ?: return
        pendingDelete = DeleteRequest(
            title = "删除这条饮食记录？",
            message = "将删除「${entry.nameSnapshot}」这条记录，今日摄入与营养汇总会随之更新。删除后无法恢复。",
            onConfirm = { vm.deleteFood(id) },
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
    fun requestWeightDelete(id: String) {
        val entry = s.weights.firstOrNull { it.id == id } ?: return
        val date = LocalDate.ofEpochDay(entry.epochDay).cnMonthDay()
        pendingDelete = DeleteRequest(
            title = "删除这条体重记录？",
            message = "将删除 $date 的 ${"%.1f".format(Locale.US, entry.weightKg)} kg 记录，趋势曲线与摘要会重新计算。删除后无法恢复。",
            onConfirm = { vm.deleteWeight(id) },
        )
    }
    fun requestWaistDelete(id: String) {
        val entry = s.waist.firstOrNull { it.id == id } ?: return
        val date = LocalDate.ofEpochDay(entry.epochDay).cnMonthDay()
        pendingDelete = DeleteRequest(
            title = "删除这条腰围记录？",
            message = "将删除 $date 的 ${"%.1f".format(Locale.US, entry.waistCm)} cm 记录，腰围摘要会随之更新。删除后无法恢复。",
            onConfirm = { vm.deleteWaist(id) },
        )
    }
    fun refreshContent() {
        if (isRefreshing) return
        isRefreshing = true
        vm.refreshToday()
        vm.refreshReviewDue()
        refreshScope.launch {
            delay(320)
            vm.notifyUser("已更新到最新")
            isRefreshing = false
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
                    Snackbar(data, containerColor = Green900, contentColor = Color.White, shape = RoundedCornerShape(16.dp))
                }
                SnackbarHost(
                    undoSnackbar,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Dimens.FloatingNavClearance).navigationBarsPadding(),
                ) { data ->
                    Snackbar(data, containerColor = Green900, contentColor = Color.White, actionColor = Lime, shape = RoundedCornerShape(16.dp))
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
                        color = Green700,
                        trackColor = Green100,
                    )
                }
                Box(Modifier.fillMaxSize().then(if (showRecordMenu) Modifier.clearAndSetSemantics {} else Modifier)) {
                    AnimatedContent(
                        targetState = tab,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            val forward = targetState.ordinal > initialState.ordinal
                            (slideInHorizontally(tween(280)) { width -> if (forward) width / 7 else -width / 7 } + fadeIn(tween(230)))
                                .togetherWith(
                                    slideOutHorizontally(tween(210)) { width -> if (forward) -width / 11 else width / 11 } + fadeOut(tween(150)),
                                )
                        },
                        label = "mainTab",
                    ) { currentTab ->
                        when (currentTab) {
                            MainTab.TODAY -> TodayScreen(s, plan, entriesToday, waterToday, exercisesToday, onFood = { meal -> foodMeal = meal; showFood = true }, onRecord = { tab = MainTab.RECORD }, onCreatePlan = { showPlanSetup = true })
                            MainTab.RECORD -> RecordScreen(s, plan, selectedEntries, selectedWater, selectedExercises, isToday = selectedIsToday, selectedEpochDay = selectedEpochDay, onDateSelected = { selectedEpochDay = it }, onFood = { foodMeal = null; showFood = true }, onExercise = { showExercise = true }, onWater = { vm.addWater(s.today, s.prefs.waterServingMl) }, onUndoWater = { vm.undoWater(s.today) }, onEditFood = ::requestFoodEdit, onDeleteFood = ::requestFoodDelete, onDeleteExercise = ::requestExerciseDelete, onEditExercise = { id -> editingExercise = s.exercises.firstOrNull { it.id == id } })
                            MainTab.TREND -> TrendScreen(s, onWeight = { weightDialogDay = s.today }, onEditBodyDate = { weightDialogDay = it }, onDeleteWeight = ::requestWeightDelete, onDeleteWaist = ::requestWaistDelete, onRecord = { tab = MainTab.RECORD })
                            MainTab.ME -> MeScreen(s, plan, vm, onReview = openReview, onRedoScreening = { redoScreening = true }, onInfo = { infoDoc = it }, onSub = { meSub = it })
                        }
                    }
                }
            }
            RecordQuickMenu(
                visible = showRecordMenu,
                onDismiss = { showRecordMenu = false },
                onFood = { showRecordMenu = false; foodMeal = null; showFood = true },
                onWater = { showRecordMenu = false; vm.addWater(s.today, s.prefs.waterServingMl) },
                onWeight = { showRecordMenu = false; weightDialogDay = s.today },
                onExercise = { showRecordMenu = false; showExercise = true },
            )
            QingheBottomBar(
                tab = tab,
                isAddExpanded = showRecordMenu,
                onTab = { tab = it; showRecordMenu = false },
                onAdd = { showRecordMenu = !showRecordMenu },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
    if (showFood) AddFoodDialog(s, vm, s.today, initialMeal = foodMeal) { showFood = false; foodMeal = null }
    editingFood?.let { entry -> EditFoodLogDialog(s, entry, vm) { editingFood = null } }
    weightDialogDay?.let { day -> WeightDialog(s, vm, day) { weightDialogDay = null } }
    if (showExercise) ExerciseDialog(s, vm, s.today) { showExercise = false }
    if (showSteps) StepsDialog(s, s.today, onDismiss = { showSteps = false }) { vm.saveSteps(s.today, it) }
    editingExercise?.let { entry -> ExerciseDialog(s, vm, s.today, existing = entry) { editingExercise = null } }
    pendingDelete?.let { request ->
        DeleteConfirmDialog(request.title, request.message, onDismiss = { pendingDelete = null }) {
            request.onConfirm()
            pendingDelete = null
        }
    }
}

@Composable
private fun QingheBottomBar(
    tab: MainTab,
    isAddExpanded: Boolean,
    onTab: (MainTab) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.fillMaxWidth().navigationBarsPadding()
            .padding(start = Dimens.FloatingNavSideInset, end = Dimens.FloatingNavSideInset, bottom = Dimens.FloatingNavBottomGap),
    ) {
        val shape = AppShapes.FloatingNav
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(Dimens.FloatingNavHeight)
                .softShadow(shape, 20.dp)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .99f), Paper.copy(alpha = .975f))))
                .border(1.dp, Color.White.copy(alpha = .92f), shape),
        ) {
            val slots = listOf(MainTab.TODAY, MainTab.RECORD, null, MainTab.TREND, MainTab.ME)
            val slotWidth = (maxWidth - 12.dp) / slots.size
            val selectedSlot = slots.indexOf(tab)
            val indicatorX by animateDpAsState(
                targetValue = slotWidth * selectedSlot,
                animationSpec = SlidingTabSpring,
                label = "tabIndicatorX",
            )
            val indicatorColor by animateColorAsState(navTone(tab).indicator, tween(300), label = "tabIndicatorColor")
            val indicatorWidth = 32.dp
            val indicatorHeight = 24.dp
            Box(
                Modifier.align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            6.dp.roundToPx() + indicatorX.roundToPx() + ((slotWidth - indicatorWidth) / 2).roundToPx(),
                            9.dp.roundToPx(),
                        )
                    }
                    .size(indicatorWidth, indicatorHeight).clip(AppShapes.FloatingNavIndicator)
                    .background(Brush.verticalGradient(listOf(indicatorColor.copy(alpha = .98f), indicatorColor.copy(alpha = .72f)))),
            )
            Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                slots.forEach { item ->
                    if (item == null) Spacer(Modifier.weight(1f))
                    else BottomItem(item, tab == item, { onTab(item) }, Modifier.weight(1f))
                }
            }
        }
        val circle = CircleShape
        val rotation by animateFloatAsState(if (isAddExpanded) 45f else 0f, tween(180), label = "addRotation")
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = -Dimens.FloatingNavPlusOverhang).size(Dimens.FloatingNavPlusSize).softShadow(circle, 12.dp)
                .clip(circle).background(Brush.linearGradient(listOf(Green700, Green950)))
                .border(2.dp, Bg, circle)
                .clickable(role = Role.Button, onClick = onAdd)
                .semantics { contentDescription = if (isAddExpanded) "收起添加记录菜单" else "添加记录" },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize().padding(3.dp).clip(circle).background(Color.White.copy(alpha = .04f)))
            AppIcon(AppGlyph.PLUS, Color.White, Modifier.size(24.dp).rotate(rotation), 2.2.dp)
        }
    }
}

@Composable
private fun BottomItem(item: MainTab, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val tone = navTone(item)
    val tint by animateColorAsState(if (isSelected) tone.icon else InkSoft, tween(220), label = "tabTint")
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
        NavGlyphIcon(item, tint, Modifier.size(22.dp), if (isSelected) 2.15f else 1.9f)
        Spacer(Modifier.height(2.dp))
        Text(item.label, fontSize = 12.sp, lineHeight = 13.sp, color = tint, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
    }
}

private data class NavTone(val icon: Color, val indicator: Color)

private fun navTone(tab: MainTab): NavTone = when (tab) {
    MainTab.TODAY -> NavTone(Green800, Green100)
    MainTab.RECORD -> NavTone(ApricotInk, ApricotSoft)
    MainTab.TREND -> NavTone(MistInk, Mist)
    MainTab.ME -> NavTone(ButterInk, Butter)
}

@Composable
private fun NavGlyphIcon(tab: MainTab, tint: Color, modifier: Modifier = Modifier, strokeDp: Float = 1.9f) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = strokeDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (tab) {
            MainTab.TODAY -> {
                val roof = Path().apply {
                    moveTo(u * 3f, u * 11.1f); lineTo(u * 12f, u * 3f); lineTo(u * 21f, u * 11.1f)
                }
                drawPath(roof, tint, style = stroke)
                val walls = Path().apply {
                    moveTo(u * 5.2f, u * 9.6f); lineTo(u * 5.2f, u * 20f); lineTo(u * 18.8f, u * 20f); lineTo(u * 18.8f, u * 9.6f)
                }
                drawPath(walls, tint, style = stroke)
                val door = Path().apply {
                    moveTo(u * 9.6f, u * 20f); lineTo(u * 9.6f, u * 14.2f); lineTo(u * 14.4f, u * 14.2f); lineTo(u * 14.4f, u * 20f)
                }
                drawPath(door, tint, style = stroke)
            }
            MainTab.RECORD -> {
                drawRoundRect(
                    tint, topLeft = Offset(u * 3.8f, u * 2.6f), size = Size(u * 16.4f, u * 18.2f),
                    cornerRadius = CornerRadius(u * 3.4f, u * 3.4f), style = stroke,
                )
                drawLine(tint, Offset(u * 8.5f, u * 7.6f), Offset(u * 15.5f, u * 7.6f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(u * 8.5f, u * 11.6f), Offset(u * 15.5f, u * 11.6f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(u * 8.5f, u * 15.6f), Offset(u * 12.7f, u * 15.6f), stroke.width, StrokeCap.Round)
            }
            MainTab.TREND -> {
                val line = Path().apply {
                    moveTo(u * 3.2f, u * 19.6f); lineTo(u * 8.5f, u * 14.6f); lineTo(u * 12.1f, u * 17.6f); lineTo(u * 20.6f, u * 6.2f)
                }
                drawPath(line, tint, style = stroke)
                drawCircle(tint, u * 1.35f, Offset(u * 8.5f, u * 14.6f))
                drawCircle(tint, u * 1.35f, Offset(u * 12.1f, u * 17.6f))
                val tip = Path().apply {
                    moveTo(u * 16.4f, u * 6.2f); lineTo(u * 20.6f, u * 6.2f); lineTo(u * 20.6f, u * 10.4f)
                }
                drawPath(tip, tint, style = stroke)
            }
            MainTab.ME -> {
                drawCircle(tint, u * 3.4f, Offset(u * 12f, u * 7.5f), style = stroke)
                val shoulders = Path().apply {
                    moveTo(u * 3.9f, u * 20.4f)
                    cubicTo(u * 3.9f, u * 16.5f, u * 7.8f, u * 14.2f, u * 12f, u * 14.2f)
                    cubicTo(u * 16.2f, u * 14.2f, u * 20.1f, u * 16.5f, u * 20.1f, u * 20.4f)
                }
                drawPath(shoulders, tint, style = stroke)
            }
        }
    }
}

@Composable
private fun PageHeader(title: String, subtitle: String? = null, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = Ink)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = Muted, fontSize = 10.sp)
            }
        }
        action?.invoke()
    }
}

@Composable
private fun GreetingHeader(name: String, today: LocalDate) {
    val greeting = when (LocalTime.now().hour) { in 5..10 -> "早上好"; in 11..17 -> "下午好"; else -> "晚上好" }
    val weekday = "一二三四五六日"[today.dayOfWeek.value - 1]
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp)) {
        Text(
            "${today.monthValue} 月 ${today.dayOfMonth} 日 · 周$weekday",
            color = Muted, fontSize = 10.sp, lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (name.isBlank()) greeting else "$greeting，$name",
            color = Ink, fontFamily = DisplayFont, fontSize = 26.sp, lineHeight = 31.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(3.dp))
        Text("今天，也好好吃饭。", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun WeekStrip(s: AppUiState, selectedEpochDay: Long, onSelect: (Long) -> Unit) {
    val start = s.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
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
                Text("一二三四五六日"[i].toString(), fontSize = 10.sp, color = if (isSelected || isToday) Green700 else Muted, fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal)
                Spacer(Modifier.height(4.dp))
                Box(Modifier.size(width = 30.dp, height = 34.dp).clip(RoundedCornerShape(11.dp)).background(if (isSelected) Green700 else Color.Transparent), contentAlignment = Alignment.Center) {
                    Text(day.dayOfMonth.toString(), fontSize = 12.sp, fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium, color = if (isSelected) Color.White else if (isToday) Green700 else InkSoft)
                }
                Spacer(Modifier.height(3.dp))
                Box(Modifier.size(3.dp).clip(CircleShape).background(if (logged) (if (isSelected) Lime else if (isToday) Green600 else ApricotStrong) else Color.Transparent))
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
    onFood: (MealType) -> Unit,
    onRecord: () -> Unit,
    onCreatePlan: () -> Unit,
) {
    val consumed = entries.sumOf { it.kcal }
    val name = s.prefs.displayName
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = Dimens.FloatingNavClearance)) {
        GreetingHeader(name, s.today)
        if (plan == null) {
            SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandWordmark(size = 30.dp)
                    Spacer(Modifier.width(9.dp))
                    Text("仅记录模式", color = Green700, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("创建计划", color = Green700, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onCreatePlan))
                }
                Spacer(Modifier.height(10.dp))
                Text("今天已记录 $consumed kcal · ${entries.size} 条", color = Muted, fontSize = 11.sp)
            }
        } else {
            BudgetCard(s, plan, entries, consumed)
            Spacer(Modifier.height(9.dp))
            NextMealCard(plan, entries, consumed, onFood)
        }
        Spacer(Modifier.height(9.dp))
        TodayGoalCard(s, plan, entries, water, exercises, onRecord)
        Spacer(Modifier.height(9.dp))
        MealOverviewCard(entries, onFood, onRecord)
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun TodayGoalCard(
    s: AppUiState,
    plan: PlanEntity?,
    entries: List<FoodEntryEntity>,
    water: Int,
    exercises: List<ExerciseEntryEntity>,
    onRecord: () -> Unit,
) {
    val consumed = entries.sumOf { it.kcal }
    val proteinG = entries.sumOf { it.proteinG }
    val steps = s.steps.firstOrNull { it.epochDay == s.today.toEpochDay() }?.steps ?: 0
    val exerciseMinutes = exercises.sumOf { it.durationMin }
    val weekStart = s.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val recordedDays = (0..6).count { offset ->
        val epochDay = weekStart.plusDays(offset.toLong()).toEpochDay()
        s.entries.any { it.loggedEpochDay == epochDay } ||
            s.weights.any { it.epochDay == epochDay } ||
            s.water.any { it.epochDay == epochDay } ||
            s.exercises.any { it.loggedEpochDay == epochDay }
    }
    val todayWeight = s.weights.firstOrNull { it.epochDay == s.today.toEpochDay() }
    val weightCopy = when {
        todayWeight != null -> "今天已称 ${"%.1f".format(Locale.US, todayWeight.weightKg)} kg"
        else -> s.weights.lastOrNull()?.let { "最近 ${"%.1f".format(Locale.US, it.weightKg)} kg · 今天还没称" } ?: "还没有称重"
    }
    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(horizontal = 15.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("今日目标", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("本周 $recordedDays 天有记录", color = Muted, fontSize = 10.5.sp)
        }
        GoalRow(
            label = "热量",
            value = if (plan == null) "${formatKcal(consumed)} kcal" else formatKcal(consumed),
            target = plan?.let { " / ${formatKcal(it.targetKcal)} kcal" },
            fraction = plan?.let { consumed.toFloat() / it.targetKcal.coerceAtLeast(1) },
            color = Green700,
        )
        GoalRow(
            label = "蛋白质",
            value = if (plan == null) "${"%.1f".format(Locale.US, proteinG)} g" else "%.1f".format(Locale.US, proteinG),
            target = plan?.let { " / ${it.proteinG} g" },
            fraction = plan?.let { proteinG.toFloat() / it.proteinG.coerceAtLeast(1) },
            color = Protein,
        )
        GoalRow(
            label = "饮水",
            value = "$water",
            target = " / ${s.prefs.waterGoalMl} ml",
            fraction = if (s.prefs.waterGoalMl > 0) water.toFloat() / s.prefs.waterGoalMl else null,
            color = MistStrong,
        )
        GoalRow(
            label = "步数",
            value = "$steps",
            target = " / ${s.prefs.stepGoal} 步",
            fraction = if (s.prefs.stepGoal > 0) steps.toFloat() / s.prefs.stepGoal else null,
            color = LimeStrong,
        )
        GoalRow(
            label = "运动",
            value = if (exerciseMinutes > 0) "$exerciseMinutes 分钟" else "还没运动",
            target = " · 不回补预算",
            fraction = null,
            color = Green700,
        )
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(weightCopy, color = Muted, fontSize = 9.5.sp, modifier = Modifier.weight(1f))
            Row(
                Modifier.height(48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onRecord).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("去记录", color = Green700, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(3.dp))
                AppIcon(AppGlyph.ARROW_RIGHT, Green700, Modifier.size(12.dp), 1.9.dp)
            }
        }
    }
}

@Composable
private fun GoalRow(label: String, value: String, target: String?, fraction: Float?, color: Color) {
    Column(Modifier.fillMaxWidth().padding(top = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Muted, fontSize = 10.5.sp)
            Spacer(Modifier.weight(1f))
            Text(value, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (target != null) Text(target, color = Muted, fontSize = 9.5.sp)
        }
        if (fraction != null) {
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(SurfaceSoft)) {
                if (fraction > 0f) {
                    Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
                }
            }
        }
    }
}

@Composable
private fun MealOverviewCard(entries: List<FoodEntryEntity>, onFood: (MealType) -> Unit, onRecord: () -> Unit) {
    val grouped = entries.groupBy { it.mealType }
    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(horizontal = 15.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("四餐概览", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Row(
                Modifier.height(48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onRecord).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("查看今日记录", color = Green700, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(3.dp))
                AppIcon(AppGlyph.ARROW_RIGHT, Green700, Modifier.size(12.dp), 1.9.dp)
            }
        }
        MealType.entries.forEachIndexed { index, meal ->
            val items = grouped[meal.name].orEmpty()
            if (index > 0) HairlineDivider()
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(meal.label, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                Text(
                    if (items.isEmpty()) "未记录" else "${items.size} 种",
                    color = if (items.isEmpty()) Faint else Muted, fontSize = 10.sp, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (items.isEmpty()) "—" else "${items.sumOf { it.kcal }} kcal",
                    color = if (items.isEmpty()) Faint else InkSoft, fontSize = 10.5.sp, fontWeight = FontWeight.Medium,
                )
                Box(Modifier.size(48.dp).clickable { onFood(meal) }, contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(24.dp).clip(RoundedCornerShape(7.dp))
                            .background(if (items.isEmpty()) SurfaceSoft else Green50),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(AppGlyph.PLUS, if (items.isEmpty()) Faint else Green700, Modifier.size(13.dp), 2.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetCard(s: AppUiState, plan: PlanEntity, entries: List<FoodEntryEntity>, consumed: Int) {
    val week = PlanPhaseCalculator.weekFor(plan.startEpochDay, s.today.toEpochDay())
    val phaseLabel = PlanPhaseCalculator.phaseForWeek(week)?.label
    val finished = PlanPhaseCalculator.isFinished(plan.startEpochDay, s.today.toEpochDay())
    val stageLabel = when {
        finished -> "12 周计划已走完"
        phaseLabel != null -> "第 $week 周 · $phaseLabel"
        else -> "第 $week 周"
    }
    val remaining = plan.targetKcal - consumed
    val usedFraction = consumed.toFloat() / plan.targetKcal.coerceAtLeast(1)
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.fillMaxWidth().softShadow(shape, 14.dp).clip(shape)
            .background(Brush.linearGradient(listOf(Green950, Green900, Color(0xFF1D5848)))),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = .035f), size.width * .48f, Offset(size.width * .96f, size.height * .12f))
            drawCircle(Color.White.copy(alpha = .028f), size.width * .35f, Offset(size.width * .02f, size.height * 1.02f))
            drawCircle(Color.White.copy(alpha = .022f), size.width * .22f, Offset(size.width * .80f, size.height * .96f))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("今日预算", color = Color.White.copy(alpha = .9f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .5.sp)
                Spacer(Modifier.weight(1f))
                TinyTag(stageLabel, Color.White.copy(alpha = .10f), Lime)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            formatKcal(if (remaining >= 0) remaining else -remaining),
                            color = Color.White, fontFamily = DisplayFont, fontSize = 36.sp,
                            lineHeight = 38.sp, fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("kcal", color = Color.White.copy(alpha = .62f), fontSize = 10.sp, modifier = Modifier.padding(bottom = 5.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (remaining >= 0) "还能吃 · 已摄入 ${formatKcal(consumed)} / 目标 ${formatKcal(plan.targetKcal)}"
                        else "已超出 · 已摄入 ${formatKcal(consumed)} / 目标 ${formatKcal(plan.targetKcal)}",
                        color = Color.White.copy(alpha = .62f), fontSize = 10.sp, lineHeight = 14.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                BudgetRing(usedFraction)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                MacroMeter("蛋白质", entries.sumOf { it.proteinG }, plan.proteinG.toDouble(), Protein, Modifier.weight(1f))
                MacroMeter("碳水", entries.sumOf { it.carbsG }, plan.carbsG.toDouble(), LimeStrong, Modifier.weight(1f))
                MacroMeter("脂肪", entries.sumOf { it.fatG }, plan.fatG.toDouble(), Fat, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NextMealCard(plan: PlanEntity, entries: List<FoodEntryEntity>, consumed: Int, onFood: (MealType) -> Unit) {
    val suggestion = NextMealAdvisor.advise(
        targetKcal = plan.targetKcal,
        consumedKcal = consumed,
        targetProteinG = plan.proteinG,
        consumedProteinG = entries.sumOf { it.proteinG },
    )
    val nextMeal = when (LocalTime.now().hour) {
        in 4..9 -> MealType.BREAKFAST
        in 10..14 -> MealType.LUNCH
        in 15..20 -> MealType.DINNER
        else -> MealType.SNACK
    }
    val meta = listOfNotNull(
        suggestion.estimatedKcal?.let { "约 ${it.first}–${it.last} kcal" },
        suggestion.estimatedProteinG?.let { "蛋白 ${it.first}–${it.last} g" },
    ).joinToString(" · ")
    val pairingHint = suggestion.detail.substringBefore("。").trim()
    val hintLine = listOfNotNull(pairingHint.takeIf { it.isNotEmpty() }?.plus("。"), meta.takeIf { it.isNotEmpty() }).joinToString(" ")
    SoftCard(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper,
        onClick = { onFood(nextMeal) },
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(ApricotSoft), contentAlignment = Alignment.Center) {
                Text(nextMeal.label.take(1), color = ApricotInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text("下一顿 · ${nextMeal.label}", color = Green700, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .5.sp)
                Spacer(Modifier.height(2.dp))
                Text(suggestion.title, color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (hintLine.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(hintLine, color = Muted, fontSize = 9.5.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(8.dp))
            AppIcon(AppGlyph.ARROW_RIGHT, Faint, Modifier.size(14.dp), 1.9.dp)
        }
    }
}

@Composable
private fun BudgetRing(fraction: Float) {
    val percent = ((fraction.coerceAtLeast(0f) * 100f) + .5f).toInt()
    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            drawArc(Color.White.copy(alpha = .14f), -90f, 360f, false, style = stroke)
            if (fraction > 0f) drawArc(LimeStrong, -90f, 360f * fraction.coerceIn(0f, 1f), false, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$percent%", color = Color.White, fontFamily = DisplayFont, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text("已用", color = Color.White.copy(alpha = .6f), fontSize = 8.sp)
        }
    }
}

@Composable
private fun MacroMeter(label: String, value: Double, target: Double, color: Color, modifier: Modifier = Modifier) {
    val fraction = (value / target.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White.copy(alpha = .68f), fontSize = 9.sp, maxLines = 1)
            Spacer(Modifier.weight(1f))
            Text("${"%.0f".format(Locale.US, value)} / ${target.toInt()}", color = Color.White.copy(alpha = .92f), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Spacer(Modifier.height(3.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .13f))) {
            if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
        }
    }
}

private val RecordMetricSegmentColors = listOf(ApricotStrong, Green700, MistStrong, ButterInk)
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
    val exerciseKcal = exercises.sumOf { it.kcalEstimated }
    val recordedWeight = s.weights.firstOrNull { it.epochDay == selectedEpochDay }?.weightKg
    val previousWeight = s.weights.filter { it.epochDay < selectedEpochDay }.maxByOrNull { it.epochDay }?.weightKg
    val weightDelta = if (recordedWeight != null && previousWeight != null) recordedWeight - previousWeight else null
    val target = plan?.targetKcal
    val remainingKcal = target?.let { it - consumed }
    val waterGoal = s.prefs.waterGoalMl
    val kcalFooter = remainingKcal?.let { remaining ->
        if (remaining >= 0) "还可吃 ${formatKcal(remaining)} kcal" else "已超出 ${formatKcal(-remaining)} kcal"
    }
    val waterFooter = if (waterGoal <= 0) null else if (water < waterGoal) "还差 ${waterGoal - water} ml" else "已达标"
    val exerciseFooter = if (exercises.isEmpty()) null else "$exerciseKcal kcal · 不回补"
    val weightFooter = when {
        recordedWeight == null -> null
        weightDelta == null -> "首次记录"
        weightDelta >= 0 -> "较上次 +${"%.1f".format(Locale.US, weightDelta)} kg"
        else -> "较上次 −${"%.1f".format(Locale.US, -weightDelta)} kg"
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            RecordMetricCard(
                "摄入", Modifier.weight(1f),
                headerTrailing = if (target != null) "目标 ${formatKcal(target)}" else "仅记录模式",
                footer = kcalFooter,
            ) {
                MiniProgressRing(
                    fraction = if (target != null && target > 0) consumed.toFloat() / target else 0f,
                    track = Green100,
                    progress = Green600,
                    modifier = Modifier.size(RecordMetricRingSize),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatKcal(consumed), color = Ink, fontFamily = DisplayFont, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        Text("kcal", color = Muted, fontSize = 7.5.sp, lineHeight = 9.sp)
                    }
                }
            }
            RecordMetricCard(
                "饮水", Modifier.weight(1f),
                headerTrailing = "目标 ${formatKcal(waterGoal)}",
                footer = waterFooter,
            ) {
                MiniProgressRing(
                    fraction = if (waterGoal > 0) water.toFloat() / waterGoal else 0f,
                    track = Mist,
                    progress = MistStrong,
                    modifier = Modifier.size(RecordMetricRingSize),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatKcal(water), color = Ink, fontFamily = DisplayFont, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        Text("ml", color = Muted, fontSize = 7.5.sp, lineHeight = 9.sp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            RecordMetricCard(
                "运动", Modifier.weight(1f),
                headerTrailing = if (isToday) "今天" else "当日",
                footer = exerciseFooter,
            ) {
                if (exercises.isEmpty()) {
                    Text("暂无记录", color = Muted, fontSize = 10.5.sp)
                } else {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("$exerciseMinutes", color = Ink, fontFamily = DisplayFont, fontSize = 22.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
                            Text("分钟", color = Muted, fontSize = 8.sp, modifier = Modifier.padding(start = 2.dp, bottom = 2.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        ExerciseSegmentBar(exercises.map { it.durationMin }, Modifier.fillMaxWidth().height(5.dp))
                    }
                }
            }
            RecordMetricCard(
                "体重", Modifier.weight(1f),
                headerTrailing = LocalDate.ofEpochDay(selectedEpochDay).let { "${it.monthValue}/${it.dayOfMonth}" },
                footer = weightFooter,
            ) {
                if (recordedWeight == null) {
                    Text("暂无记录", color = Muted, fontSize = 10.5.sp)
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("%.1f".format(Locale.US, recordedWeight), color = Ink, fontFamily = DisplayFont, fontSize = 23.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        Text("kg", color = Muted, fontSize = 8.sp, modifier = Modifier.padding(start = 2.dp, bottom = 2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordMetricCard(
    label: String,
    modifier: Modifier = Modifier,
    headerTrailing: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    SoftCard(modifier = modifier.height(RecordMetricCardHeight), shape = RoundedCornerShape(18.dp), color = Paper, contentPadding = PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = InkSoft, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
            if (headerTrailing != null) {
                Spacer(Modifier.width(4.dp))
                Text(headerTrailing, color = Muted, fontSize = 9.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                content()
            }
        }
        if (footer != null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(footer, color = Muted, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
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
    Canvas(modifier) {
        val radius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        drawRoundRect(SurfaceSink, topLeft = Offset.Zero, size = size, cornerRadius = radius)
        val total = durations.sum().toFloat().coerceAtLeast(1f)
        var x = 0f
        durations.forEachIndexed { index, minutes ->
            if (minutes <= 0) return@forEachIndexed
            val width = size.width * minutes / total
            drawRoundRect(
                RecordMetricSegmentColors[index % RecordMetricSegmentColors.size],
                topLeft = Offset(x, 0f), size = Size(width, size.height), cornerRadius = radius,
            )
            x += width
        }
    }
}

@Composable
private fun MealLedger(
    entries: List<FoodEntryEntity>,
    managing: Boolean,
    onEdit: ((String) -> Unit)?,
    onDelete: ((String) -> Unit)?,
    onAdd: (() -> Unit)?,
) {
    val grouped = entries.groupBy { it.mealType }
    val meals = MealType.entries.filter { grouped[it.name].orEmpty().isNotEmpty() }
    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
        if (meals.isEmpty()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("还没有饮食记录", color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                if (onAdd != null) {
                    Box(
                        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onAdd),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("记一餐", color = Green700, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        meals.forEachIndexed { index, meal ->
            val list = grouped[meal.name].orEmpty()
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(meal.label, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp, modifier = Modifier.width(30.dp))
                Text(
                    list.joinToString("、") { it.nameSnapshot },
                    color = Muted, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Text("${list.sumOf { it.kcal }} kcal", color = InkSoft, fontSize = 10.sp, fontWeight = FontWeight.Medium)
            }
            if (managing) {
                list.forEach { e ->
                    key(e.id) {
                        MealEntryRow(
                            e, compact = true,
                            onManageEdit = onEdit?.let { edit -> { edit(e.id) } },
                            onManageDelete = onDelete?.let { delete -> { delete(e.id) } },
                        )
                    }
                }
            }
            if (index != meals.lastIndex) HairlineDivider()
        }
    }
}

@Composable
private fun MealEntryRow(
    e: FoodEntryEntity,
    compact: Boolean,
    onManageDelete: (() -> Unit)?,
    onManageEdit: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = if (compact) 1.dp else 3.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.nameSnapshot, color = InkSoft, fontWeight = FontWeight.Medium, fontSize = 11.5.sp)
                Spacer(Modifier.height(1.dp))
                Text("${if (e.grams == e.grams.toInt().toDouble()) e.grams.toInt().toString() else "%.1f".format(Locale.US, e.grams)} g${e.portionLabel?.let { " · $it" } ?: ""} · 蛋白 ${"%.1f".format(Locale.US, e.proteinG)} g", color = Muted, fontSize = 10.sp)
            }
            Text("${e.kcal} kcal", color = InkSoft, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }
        if (onManageEdit != null || onManageDelete != null) {
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (onManageEdit != null) CompactButton("编辑", onClick = onManageEdit)
                if (onManageDelete != null) {
                    if (onManageEdit != null) Spacer(Modifier.width(2.dp))
                    DangerCompactButton("删除", onClick = onManageDelete)
                }
            }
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
    isToday: Boolean,
    selectedEpochDay: Long,
    onDateSelected: (Long) -> Unit,
    onFood: () -> Unit,
    onExercise: () -> Unit,
    onWater: () -> Unit,
    onUndoWater: () -> Unit,
    onEditFood: (String) -> Unit,
    onDeleteFood: (String) -> Unit,
    onDeleteExercise: (String) -> Unit,
    onEditExercise: (String) -> Unit,
) {
    var managingFood by rememberSaveable { mutableStateOf(false) }
    var managingExercise by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(entries.isEmpty()) { if (entries.isEmpty()) managingFood = false }
    LaunchedEffect(exercises.isEmpty()) { if (exercises.isEmpty()) managingExercise = false }
    val selectedDate = LocalDate.ofEpochDay(selectedEpochDay)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = Dimens.FloatingNavClearance)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("记录", style = MaterialTheme.typography.headlineMedium, color = Ink)
                Spacer(Modifier.height(2.dp))
                Text("${selectedDate.cnMonthDay()} · ${if (isToday) "今天" else "回看"}", color = Muted, fontSize = 10.sp)
            }
        }
        WeekStrip(s, selectedEpochDay, onDateSelected)
        Spacer(Modifier.height(2.dp))
        RecordMetricsGrid(s, plan, entries, water, exercises, isToday, selectedEpochDay)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("饮食明细", color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
            Text("${entries.size} 条", color = Muted, fontSize = 9.sp)
            Spacer(Modifier.weight(1f))
            if (entries.isNotEmpty()) ManageToggle(managingFood, onClick = { managingFood = !managingFood })
        }
        Spacer(Modifier.height(2.dp))
        MealLedger(entries, managingFood, onEditFood, onDeleteFood, onAdd = if (isToday) onFood else null)
        Spacer(Modifier.height(11.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("饮水", color = Ink, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                Spacer(Modifier.weight(1f))
                Text("每杯 ${s.prefs.waterServingMl} ml", color = Muted, fontSize = 9.5.sp)
            }
            Spacer(Modifier.height(9.dp))
            if (isToday) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CompactButton("${s.prefs.waterServingMl} ml 喝水", onWater, modifier = Modifier.weight(1f), leadingGlyph = AppGlyph.PLUS, filled = true)
                    if (water > 0) CompactButton("撤回", onUndoWater, modifier = Modifier.width(86.dp))
                }
                Spacer(Modifier.height(7.dp))
            }
            Text(
                if (isToday) "总量在上面的指标卡里，这里只放下一步动作。" else "只能记录今天的饮水；总量在上面的指标卡里。",
                color = Muted, fontSize = 9.5.sp, lineHeight = 14.sp,
            )
        }
        Spacer(Modifier.height(11.dp))
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("运动", color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            if (exercises.isNotEmpty()) ManageToggle(managingExercise, onClick = { managingExercise = !managingExercise })
            if (isToday) {
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onExercise),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("＋ 添加", color = Green700, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
            if (exercises.isEmpty()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("还没有运动记录", color = Muted, fontSize = 11.sp)
                }
            } else {
                exercises.forEachIndexed { index, e ->
                    key(e.id) {
                        SwipeRevealDeleteRow(
                            onDelete = { onDeleteExercise(e.id) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !managingExercise,
                        ) {
                            Row(
                                Modifier.fillMaxWidth().clickable(enabled = !managingExercise) { onEditExercise(e.id) }.padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(Green50), contentAlignment = Alignment.Center) {
                                    Text(e.nameSnapshot.take(1), color = Green700, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(e.nameSnapshot, color = InkSoft, fontWeight = FontWeight.Medium, fontSize = 11.sp)
                                    Text("${e.durationMin} 分钟", color = Muted, fontSize = 9.5.sp)
                                }
                                if (!managingExercise) Text("${e.kcalEstimated} kcal", color = InkSoft, fontSize = 10.sp)
                                if (managingExercise) {
                                    CompactButton("编辑", { onEditExercise(e.id) })
                                    Spacer(Modifier.width(4.dp))
                                    DangerCompactButton("删除", onClick = { onDeleteExercise(e.id) })
                                }
                            }
                        }
                    }
                    if (index != exercises.lastIndex) HairlineDivider()
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("消耗仅作估算，不回补预算。", color = Muted, fontSize = 9.5.sp)
            Spacer(Modifier.height(2.dp))
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun TrendScreen(
    s: AppUiState,
    onWeight: () -> Unit,
    onEditBodyDate: (LocalDate) -> Unit,
    onDeleteWeight: (String) -> Unit,
    onDeleteWaist: (String) -> Unit,
    onRecord: () -> Unit,
) {
    var rangeDays by rememberSaveable { mutableIntStateOf(30) }
    var managingRecords by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(s.weights.isEmpty() && s.waist.isEmpty()) { if (s.weights.isEmpty() && s.waist.isEmpty()) managingRecords = false }
    val todayEpoch = s.today.toEpochDay()
    val latest = s.weights.lastOrNull()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = Dimens.FloatingNavClearance)) {
        PageHeader("趋势", "有没有在变，一眼看清", action = { IconCircleButton(AppGlyph.PLUS, "记录体重", onWeight) })
        val profile = s.profile
        val goalKg = profile?.currentWeightGoalKg
        val goalProgress = if (profile != null && goalKg != null && latest != null) {
            WeightTrendCalculator.goalProgress(profile.startWeightKg, latest.weightKg, goalKg)
        } else null
        GoalProgressCard(s.planFor(), s.today, latest, goalKg, goalProgress)
        Spacer(Modifier.height(12.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(16.dp)) {
            val visibleCount = s.weights.count { it.epochDay in (todayEpoch - rangeDays + 1)..todayEpoch }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("体重趋势", color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text("最近 $rangeDays 天 · $visibleCount 次称重", color = Muted, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TrendRangePicker(rangeDays) { rangeDays = it }
            }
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
                WeightChart(visibleWeights, todayEpoch, days, s.profile?.currentWeightGoalKg, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().padding(start = 37.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.width(12.dp).height(7.dp)) {
                    val y = size.height / 2
                    drawLine(Green700, Offset(0f, y), Offset(size.width, y), 1.8.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(ApricotStrong, 2.4.dp.toPx(), Offset(size.width / 2, y))
                }
                Spacer(Modifier.width(4.dp))
                Text("称重记录", color = Muted, fontSize = 9.sp, maxLines = 1)
                val goal = s.profile?.currentWeightGoalKg
                if (goal != null && goal.isFinite()) {
                    Spacer(Modifier.width(8.dp))
                    Canvas(Modifier.width(12.dp).height(7.dp)) {
                        val y = size.height / 2
                        drawLine(
                            ApricotStrong, Offset(0f, y), Offset(size.width, y), 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("目标 ${"%.1f".format(Locale.US, goal)}", color = Muted, fontSize = 9.sp, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val weekExercises = s.exercises.filter { it.loggedEpochDay in (todayEpoch - 6)..todayEpoch }
        val weekSteps = s.steps.filter { it.epochDay in (todayEpoch - 6)..todayEpoch }
        val averageSteps = if (weekSteps.isEmpty()) null else weekSteps.sumOf { it.steps } / weekSteps.size
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(Green600))
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text("本周活动", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(1.dp))
                Text(
                    when {
                        weekExercises.isEmpty() && weekSteps.isEmpty() -> "还没有运动或步数记录"
                        else -> buildString {
                            if (weekExercises.isNotEmpty()) append("运动 ${weekExercises.size} 次 · ${weekExercises.sumOf { it.durationMin }} 分钟")
                            if (averageSteps != null) {
                                if (isNotEmpty()) append(" · ")
                                append("步数日均 $averageSteps")
                            }
                            append(" · 不回补预算")
                        }
                    },
                    color = Muted, fontSize = 9.5.sp, lineHeight = 14.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier.height(48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onRecord).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("记录", color = Green700, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(3.dp))
                AppIcon(AppGlyph.ARROW_RIGHT, Green700, Modifier.size(12.dp), 1.8.dp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("身体记录", color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            val totalRecords = s.weights.size + s.waist.size
            if (totalRecords > 0) {
                Text("共 $totalRecords 条", color = Muted, fontSize = 9.sp)
                Spacer(Modifier.width(2.dp))
                ManageToggle(managingRecords, onClick = { managingRecords = !managingRecords })
            }
        }
        Spacer(Modifier.height(6.dp))
        val weightByDay = s.weights.associateBy { it.epochDay }
        val waistByDay = s.waist.associateBy { it.epochDay }
        val sortedWeights = s.weights.sortedBy { it.epochDay }
        val previousWeightByDay = sortedWeights.mapIndexed { index, entry -> entry.epochDay to sortedWeights.getOrNull(index - 1) }.toMap()
        val recordDays = (weightByDay.keys + waistByDay.keys).sortedDescending().take(10)
        if (recordDays.isEmpty()) {
            InfoCard("还没有身体记录", "点右上角 + 可一起记下体重和腰围。每周 1–3 次、相近条件下的读数，比每天盯着数字更有参考意义。")
        } else {
            SoftCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(0.dp),
            ) {
                recordDays.forEachIndexed { index, day ->
                    key(day) {
                        val w = weightByDay[day]
                        val waist = waistByDay[day]
                        val actions = buildList {
                            add(SwipeRevealAction("编辑", { onEditBodyDate(LocalDate.ofEpochDay(day)) }, danger = false))
                            if (w != null) add(SwipeRevealAction("删体重", { onDeleteWeight(w.id) }))
                            if (waist != null) add(SwipeRevealAction("删腰围", { onDeleteWaist(waist.id) }))
                        }
                        SwipeRevealDeleteRow(
                            onDelete = {
                                if (w != null) onDeleteWeight(w.id) else if (waist != null) onDeleteWaist(waist.id)
                            },
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = Color.Transparent,
                            elevated = false,
                            enabled = !managingRecords,
                            forceRevealed = managingRecords,
                            revealActions = actions,
                        ) {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    LocalDate.ofEpochDay(day).cnMonthDay(),
                                    color = if (day == todayEpoch) Green700 else Ink,
                                    fontWeight = if (day == todayEpoch) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.width(54.dp),
                                )
                                if (w != null) {
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text("%.1f".format(Locale.US, w.weightKg), color = Ink, fontFamily = DisplayFont, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                        Text("kg", color = Muted, fontSize = 8.sp, modifier = Modifier.padding(start = 1.dp, bottom = 2.dp))
                                    }
                                    val previous = previousWeightByDay[day]
                                    if (previous != null) {
                                        Spacer(Modifier.width(6.dp))
                                        WeightDeltaChip(w.weightKg - previous.weightKg)
                                    }
                                } else if (waist != null) {
                                    Text("腰围 ${trimOneDecimal(waist.waistCm)}", color = MistInk, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                                }
                                Spacer(Modifier.weight(1f))
                                if (w != null && waist != null) WaistChip(waist.waistCm)
                            }
                        }
                        if (index < recordDays.lastIndex) HairlineDivider()
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun WeightDeltaChip(deltaKg: Double) {
    if (abs(deltaKg) < 0.05) return
    val isDown = deltaKg < 0
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (isDown) Green50 else ApricotSoft)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            "${if (isDown) "↓" else "↑"} ${"%.1f".format(Locale.US, abs(deltaKg))}",
            color = if (isDown) Green700 else ApricotInk,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun WaistChip(waistCm: Double) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(Mist).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text("腰围 ${trimOneDecimal(waistCm)}", color = MistInk, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun trimOneDecimal(value: Double): String = "%.1f".format(Locale.US, value).removeSuffix(".0")

@Composable
private fun GoalProgressCard(
    plan: PlanEntity?,
    today: LocalDate,
    latest: WeightEntryEntity?,
    goalKg: Double?,
    progress: WeightGoalProgress?,
) {
    val weekLabel = plan?.let {
        val todayEpoch = today.toEpochDay()
        val week = PlanPhaseCalculator.weekFor(it.startEpochDay, todayEpoch)
        if (PlanPhaseCalculator.isFinished(it.startEpochDay, todayEpoch)) {
            "12 周计划已走完"
        } else {
            PlanPhaseCalculator.phaseForWeek(week)?.let { phase -> "第 $week 周 · ${phase.label}" } ?: "第 $week 周"
        }
    }
    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("目标进度", color = InkSoft, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp)
            Spacer(Modifier.weight(1f))
            Text(weekLabel ?: "仅记录模式", color = Muted, fontSize = 9.5.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                latest?.let { "%.1f".format(Locale.US, it.weightKg) } ?: "—",
                color = Ink, fontFamily = DisplayFont, fontSize = 38.sp, lineHeight = 40.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp,
            )
            Spacer(Modifier.width(4.dp))
            Text("kg 当前", color = Muted, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 5.dp))
            Spacer(Modifier.weight(1f))
            if (goalKg != null && goalKg.isFinite()) {
                Text(
                    "目标 ${"%.1f".format(Locale.US, goalKg)}",
                    color = Green700, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }
        }
        if (progress != null) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(SurfaceSoft)) {
                if (progress.fraction > 0f) {
                    Box(
                        Modifier.fillMaxWidth(progress.fraction).fillMaxHeight().clip(RoundedCornerShape(50))
                            .background(if (progress.isReached) LimeStrong else Green700),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val startCopy = if (progress.lostKg >= 0) {
                    "起点 ${"%.1f".format(Locale.US, progress.startKg)} kg · 已减 ${"%.1f".format(Locale.US, progress.lostKg)} kg"
                } else {
                    "起点 ${"%.1f".format(Locale.US, progress.startKg)} kg · 较起点 +${"%.1f".format(Locale.US, -progress.lostKg)} kg"
                }
                Text(startCopy, color = Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(
                    if (progress.isReached) "已达成" else "还需 ${"%.1f".format(Locale.US, progress.remainingKg)} kg",
                    color = if (progress.isReached) Green700 else InkSoft, fontSize = 9.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        } else if (goalKg == null) {
            Spacer(Modifier.height(6.dp))
            Text("在「我的」里设置目标体重后，这里会显示进度。", color = Muted, fontSize = 9.5.sp)
        } else if (latest == null) {
            Spacer(Modifier.height(6.dp))
            Text("记下第一次体重，就能看到离目标还有多远。", color = Muted, fontSize = 9.5.sp)
        }
    }
}

@Composable
private fun TrendRangePicker(selectedDays: Int, onSelect: (Int) -> Unit) {
    Row {
        listOf(7, 30, 90).forEach { days ->
            val selected = days == selectedDays
            Box(
                Modifier.width(48.dp).height(48.dp).clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Tab) { onSelect(days) }
                    .semantics { this.selected = selected },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$days",
                    color = if (selected) Green700 else Muted,
                    fontSize = 10.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun WeightChart(weights: List<WeightEntryEntity>, todayEpoch: Long, rangeDays: Int, targetWeightKg: Double?, modifier: Modifier) {
    if (weights.isEmpty()) {
        Box(modifier.height(160.dp).clip(RoundedCornerShape(16.dp)).background(SurfaceSoft.copy(alpha = .55f)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(Paper), contentAlignment = Alignment.Center) {
                    AppIcon(AppGlyph.TREND, Green600, Modifier.size(19.dp), 1.7.dp)
                }
                Spacer(Modifier.height(8.dp))
                Text("记下第一笔体重，曲线会从这里开始。", color = Muted, fontSize = 10.sp)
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
        (targetWeightKg?.let { "目标体重 ${"%.1f".format(Locale.US, it)} 千克，图中虚线为参考线。" } ?: "")
    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(37.dp).height(150.dp), verticalArrangement = Arrangement.SpaceBetween) {
                listOf(hi, (hi + lo) / 2, lo).forEach { v ->
                    Text("%.1f".format(Locale.US, v), color = Faint, fontSize = 9.sp, lineHeight = 9.sp)
                }
            }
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
                        Line.copy(alpha = .9f), Offset(0f, y), Offset(w, y), 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())),
                    )
                }
                if (targetWeightKg != null && targetWeightKg.isFinite()) {
                    val y = topPad + yOf(targetWeightKg) * drawH
                    drawLine(
                        ApricotStrong.copy(alpha = .85f), Offset(0f, y), Offset(w, y), 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())),
                    )
                }
                val pts = sorted.map { xy(it.epochDay, it.weightKg) }
                if (pts.size >= 2) {
                    val path = smoothPath(pts)
                    val area = Path().apply {
                        addPath(path); lineTo(pts.last().x, h - bottomPad); lineTo(pts.first().x, h - bottomPad); close()
                    }
                    drawPath(area, Brush.verticalGradient(listOf(Green600.copy(alpha = .18f), Color.Transparent), startY = topPad, endY = h - bottomPad), style = Fill)
                    drawPath(path, Green700, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                pts.forEach { p ->
                    drawCircle(Paper, 3.6.dp.toPx(), p)
                    drawCircle(ApricotStrong, 2.4.dp.toPx(), p)
                }
                sorted.lastOrNull()?.let { last ->
                    val p = xy(last.epochDay, last.weightKg)
                    drawCircle(Paper, 5.dp.toPx(), p)
                    drawCircle(ApricotStrong, 3.4.dp.toPx(), p)
                    drawCircle(LimeStrong, 1.2.dp.toPx(), p)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(start = 37.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val startDate = LocalDate.ofEpochDay(startEpoch)
            val midDate = LocalDate.ofEpochDay((startEpoch + endEpoch) / 2)
            listOf("${startDate.monthValue}/${startDate.dayOfMonth}", "${midDate.monthValue}/${midDate.dayOfMonth}", "今天").forEach {
                Text(it, color = Faint, fontSize = 9.sp)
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
    var editProfile by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val profile = s.profile
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = Dimens.FloatingNavClearance)) {
        PageHeader("我的", "计划、目标与设置")
        MeRecordCard(
            s = s,
            plan = plan,
            onReview = onReview,
            onPlanDetail = { onSub(MeSub.PLAN) },
            onEditName = { editName = true },
            onRedoScreening = onRedoScreening,
        )
        Spacer(Modifier.height(14.dp))
        var editingGoals by remember { mutableStateOf(false) }
        var waterGoal by remember(s.prefs.waterGoalMl) { mutableStateOf(s.prefs.waterGoalMl.toString()) }
        var stepGoal by remember(s.prefs.stepGoal) { mutableStateOf(s.prefs.stepGoal.toString()) }
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
            MeCardHeader("日常目标", if (editingGoals) "收起" else "调整") { editingGoals = !editingGoals }
            if (!editingGoals) {
                InfoLinkRow("饮水", AppGlyph.DROP, "按杯记录，默认 250 ml", trailingText = "${s.prefs.waterGoalMl} ml") { editingGoals = true }
                HairlineDivider()
                InfoLinkRow("步数", AppGlyph.TREND, "只作为活动目标，不折成热量", trailingText = "${s.prefs.stepGoal} 步") { editingGoals = true }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QingheField(waterGoal, { waterGoal = it.filter(Char::isDigit).take(4) }, "饮水 ml", Modifier.weight(1f), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    QingheField(stepGoal, { stepGoal = it.filter(Char::isDigit).take(5) }, "每日步数", Modifier.weight(1f), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                }
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    "保存目标",
                    onClick = {
                        vm.saveGoals(waterGoal.toIntOrNull() ?: s.prefs.waterGoalMl, stepGoal.toIntOrNull() ?: s.prefs.stepGoal)
                        editingGoals = false
                    },
                    leadingGlyph = AppGlyph.CHECK,
                )
                Spacer(Modifier.height(4.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
            MeCardHeader("数据与提醒")
            InfoLinkRow("备份与恢复", AppGlyph.EXPORT, "本地备份，不上传") { onSub(MeSub.DATA) }
            HairlineDivider()
            InfoLinkRow("导出明细", AppGlyph.IMPORT, "饮食 / 体重 / 腰围 / 饮水") { onSub(MeSub.DATA) }
            HairlineDivider()
            InfoLinkRow("隐私提醒", AppGlyph.BELL, "本机提醒开关与时间") { onSub(MeSub.PRIVACY) }
        }
        Spacer(Modifier.height(14.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
            MeCardHeader("关于与隐私")
            InfoLinkRow("隐私政策", AppGlyph.LOCK) { onInfo(InfoDoc.PRIVACY) }
            HairlineDivider()
            InfoLinkRow("用户须知", AppGlyph.SHIELD) { onInfo(InfoDoc.NOTICE) }
            HairlineDivider()
            InfoLinkRow(
                title = if (s.updateCheck.checking) "正在检查更新…" else "检查更新",
                glyph = AppGlyph.IMPORT,
                onClick = { if (!s.updateCheck.checking) vm.checkForUpdate() },
                subtitle = "当前版本 ${BuildConfig.VERSION_NAME}",
            )
            HairlineDivider()
            InfoLinkRow("版本与许可", AppGlyph.INFO) { onInfo(InfoDoc.ABOUT) }
        }
        Spacer(Modifier.height(14.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
            MeCardHeader("档案与筛查")
            InfoLinkRow("调整档案", AppGlyph.INFO, "年龄、身高、目标体重") { editProfile = true }
            HairlineDivider()
            InfoLinkRow("重新筛查", AppGlyph.SHIELD, "重新回答健康问题") { onRedoScreening() }
        }
        val work = s.updateWork
        if (work.enqueued) {
            Spacer(Modifier.height(10.dp))
            SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Paper, contentPadding = PaddingValues(16.dp)) {
                Text(
                    if (work.localPath != null) "更新已下载" else if (work.failed) "下载失败" else if (work.running) "正在后台下载更新…" else "更新正在排队…",
                    color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (if (work.localPath != null) 100 else work.progress) / 100f },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = Green700,
                    trackColor = ApricotSoft,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (work.localPath != null) "点按安装，或等待完成通知。" else if (work.failed) "可稍后重新检查更新。" else "已下载 ${work.progress}% · 可以离开此页，下载会继续。",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
                )
                if (work.localPath != null) {
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { launchUpdateInstall(context, work.localPath, vm) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("安装更新")
                    }
                }
                if (work.failed) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { vm.clearUpdateWork() }) { Text("知道了", color = Muted) }
                }
            }
        }
        Spacer(Modifier.height(26.dp))
    }
    if (editName) NameDialog(s.prefs.displayName) { editName = false; vm.saveName(it) }
    if (editProfile && profile != null) ProfileEditDialog(s, onCancel = { editProfile = false }) { input, targets -> editProfile = false; vm.reviseProfile(input, targets) }
    val updateRelease = s.updateCheck.release
    if (updateRelease != null) AlertDialog(
        onDismissRequest = { vm.dismissUpdate() }, containerColor = Paper, shape = RoundedCornerShape(20.dp),
        title = { Text("发现新版本", style = MaterialTheme.typography.headlineMedium, color = Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("当前 ${BuildConfig.VERSION_NAME} → ${updateRelease.version}", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (updateRelease.notes.isNotBlank()) {
                    Text(updateRelease.notes, color = InkSoft, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
                }
                if (updateRelease.apkUrl != null) {
                    Text("会在后台下载安装包；完成后点通知即可安装，不会上传任何健康数据。", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                } else {
                    Text("这次发布没有匹配的安装包，将打开 GitHub 发布页由你选择。", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
        },
        confirmButton = {
            if (updateRelease.apkUrl != null) {
                TextButton(onClick = { vm.enqueueUpdateDownload() }) { Text("后台下载", color = Green700, fontWeight = FontWeight.SemiBold) }
            } else {
                TextButton(onClick = {
                    vm.dismissUpdate()
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updateRelease.releaseUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.onFailure { vm.notifyUser("无法打开浏览器，请手动访问项目的 GitHub 发布页。") }
                }) { Text("前往下载", color = Green700, fontWeight = FontWeight.SemiBold) }
            }
        },
        dismissButton = {
            Row {
                if (updateRelease.apkUrl != null) {
                    TextButton(onClick = {
                        vm.dismissUpdate()
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updateRelease.releaseUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.onFailure { vm.notifyUser("无法打开浏览器，请手动访问项目的 GitHub 发布页。") }
                    }) { Text("浏览器下载", color = Muted) }
                }
                TextButton(onClick = { vm.dismissUpdate() }) { Text("稍后再说", color = Muted) }
            }
        },
    )
}

@Composable
private fun MeSubScreen(s: AppUiState, vm: LoseWeightViewModel, sub: MeSub, onBack: () -> Unit, onReview: () -> Unit) {
    BackHandler(onBack = onBack)
    Surface(Modifier.fillMaxSize(), color = Bg) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconCircleButton(AppGlyph.ARROW_BACK, "返回", onBack, background = Paper, tint = Ink)
                Spacer(Modifier.width(12.dp))
                Text(sub.title, style = MaterialTheme.typography.headlineMedium, color = Ink, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
            when (sub) {
                MeSub.PLAN -> PlanDetailScreen(s, onReview)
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
                    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Paper, contentPadding = PaddingValues(16.dp)) {
                        Text("备份与恢复", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("导出的完整备份包含档案、计划、记录与设置；恢复前会校验文件并显示内容摘要。数据只保存在这台手机上，请把备份文件像健康记录一样妥善保管。", color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            PrimaryButton("导出备份", onClick = { exportLauncher.launch(vm.suggestedBackupFileName()) }, modifier = Modifier.weight(1f), enabled = !s.backupBusy && !s.loading, trailingArrow = false, leadingGlyph = AppGlyph.EXPORT)
                            SecondaryButton("从备份恢复", onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, modifier = Modifier.weight(1f), enabled = !s.backupBusy && !s.loading, leadingGlyph = AppGlyph.IMPORT)
                        }
                        Spacer(Modifier.height(9.dp))
                        SecondaryButton("导出明细 CSV", onClick = { csvLauncher.launch(vm.suggestedCsvFileName()) }, modifier = Modifier.fillMaxWidth(), enabled = !s.backupBusy && !s.loading, leadingGlyph = AppGlyph.EXPORT)
                        Spacer(Modifier.height(7.dp))
                        Text("明细包未加密，内含饮食、运动、体重、腰围四份带中文表头的表格，只用于自行分析，不能导回恢复。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        if (s.backupBusy) { Spacer(Modifier.height(8.dp)); Text("正在处理文件，请稍候…", color = Muted, fontSize = 12.sp) }
                        Spacer(Modifier.height(13.dp))
                        Box(
                            Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp)).background(DangerSoft.copy(alpha = .55f)).clickable { clearAsk = true },
                            contentAlignment = Alignment.Center,
                        ) { Text("清空全部本地数据", color = Danger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                        Spacer(Modifier.height(10.dp))
                        Text("食物营养值来自可追溯的公开数据，部分菜品为配方估算值，尚未经营养专业人员复核，不能代替权威食物成分表。", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    if (clearAsk) AlertDialog(
                        onDismissRequest = { clearAsk = false }, containerColor = Paper, shape = RoundedCornerShape(20.dp),
                        title = { Text("清空全部本地数据？", style = MaterialTheme.typography.headlineMedium, color = Ink) },
                        text = { Text("所有饮食、运动、体重、档案与设置都会被清空，且无法撤销。", color = InkSoft) },
                        confirmButton = { TextButton(onClick = { clearAsk = false; vm.clearAll() }) { Text("确认清空", color = Danger, fontWeight = FontWeight.SemiBold) } },
                        dismissButton = { TextButton(onClick = { clearAsk = false }) { Text("先不清空", color = Muted) } },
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
                            confirmButton = { TextButton(onClick = { vm.confirmRestore() }, enabled = !s.backupBusy) { Text("覆盖并恢复", color = Green700, fontWeight = FontWeight.SemiBold) } },
                            dismissButton = { TextButton(onClick = { vm.cancelRestore() }, enabled = !s.backupBusy) { Text("先不恢复", color = Muted) } },
                        )
                    }
                }
                MeSub.PRIVACY -> {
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
                    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Paper, contentPadding = PaddingValues(horizontal = 15.dp, vertical = 6.dp)) {
                        ReminderRow("早餐", AppGlyph.SUN, Butter.copy(alpha = .62f), ApricotInk, s.prefs.breakfastEnabled, s.prefs.breakfastMinutes, { if (it) enableReminder("BREAKFAST") else vm.saveReminder("BREAKFAST", false, s.prefs.breakfastMinutes) }, { timeKind = "BREAKFAST" })
                        HairlineDivider()
                        ReminderRow("午餐", AppGlyph.MEAL, Green100, Green700, s.prefs.lunchEnabled, s.prefs.lunchMinutes, { if (it) enableReminder("LUNCH") else vm.saveReminder("LUNCH", false, s.prefs.lunchMinutes) }, { timeKind = "LUNCH" })
                        HairlineDivider()
                        ReminderRow("晚餐", AppGlyph.MEAL, Mist, MistInk, s.prefs.dinnerEnabled, s.prefs.dinnerMinutes, { if (it) enableReminder("DINNER") else vm.saveReminder("DINNER", false, s.prefs.dinnerMinutes) }, { timeKind = "DINNER" })
                        HairlineDivider()
                        ReminderRow("称重", AppGlyph.SCALE, ApricotSoft, ApricotInk, s.prefs.weightEnabled, s.prefs.weightMinutes, { if (it) enableReminder("WEIGHT") else vm.saveReminder("WEIGHT", false, s.prefs.weightMinutes) }, { timeKind = "WEIGHT" })
                        HairlineDivider()
                        ReminderRow("喝水", AppGlyph.DROP, Mist, MistInk, s.prefs.waterEnabled, s.prefs.waterMinutes, { if (it) enableReminder("WATER") else vm.saveReminder("WATER", false, s.prefs.waterMinutes) }, { timeKind = "WATER" })
                        HairlineDivider()
                        ReminderRow("腰围（周日）", AppGlyph.SCALE, Mist, MistInk, s.prefs.waistEnabled, s.prefs.waistMinutes, { if (it) enableReminder("WAIST") else vm.saveReminder("WAIST", false, s.prefs.waistMinutes) }, { timeKind = "WAIST" })
                        HairlineDivider()
                        ReminderRow("周回顾", AppGlyph.CALENDAR, Green50, Green700, s.prefs.weeklyReviewEnabled, null, { if (it) enableReminder("WEEKLY") else vm.saveWeeklyReview(false) }, null)
                        Spacer(Modifier.height(4.dp))
                        Text("提醒由系统在本机调度，省电模式下可能有延迟。首次默认关闭，22:00–08:00 不安排提醒。腰围提醒固定周日，可修改到白天时间。", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                        Spacer(Modifier.height(9.dp))
                    }
                    if (timeKind != null) {
                        val kind = timeKind!!
                        TimeDialog(minutesToClock(s.prefs.reminderMinutes(kind)), onDismiss = { timeKind = null }, onSave = { v -> timeKind = null; vm.saveReminder(kind, s.prefs.isReminderEnabled(kind), v) })
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanDetailScreen(s: AppUiState, onReview: () -> Unit) {
    val plan = s.planFor()
    if (plan == null) {
        InfoCard("还没有进行中的计划", "先完成筛查并生成计划，或从「我的」重新开始。")
        return
    }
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

    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("当前计划", color = InkSoft, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp)
            Spacer(Modifier.weight(1f))
            TinyTag("第 $week 周" + (phase?.let { " · ${it.label}" } ?: ""), Green50, Green800)
        }
        Spacer(Modifier.height(6.dp))
        Text("12 周温和计划", color = Ink, fontFamily = DisplayFont, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$day", color = Ink, fontFamily = DisplayFont, fontSize = 32.sp, lineHeight = 34.sp, fontWeight = FontWeight.Medium)
            Text(" / 84 天", color = Muted, fontSize = 9.5.sp, modifier = Modifier.padding(bottom = 4.dp))
            Spacer(Modifier.weight(1f))
            Text("还剩 ${84 - day} 天", color = Muted, fontSize = 9.5.sp, modifier = Modifier.padding(bottom = 4.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(12) { index ->
                val color = when {
                    index + 1 < currentWeek -> Green700
                    index + 1 == currentWeek -> LimeStrong
                    else -> SurfaceSoft
                }
                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)).background(color))
            }
        }
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("适应 1–2", color = if (currentWeek <= 2) InkSoft else Muted, fontSize = 8.5.sp)
            Text("稳走 3–8", color = if (currentWeek in 3..8) InkSoft else Muted, fontSize = 8.5.sp)
            Text("巩固 9–12", color = if (currentWeek >= 9) InkSoft else Muted, fontSize = 8.5.sp)
        }
    }

    Spacer(Modifier.height(12.dp))
    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("体重进度", color = InkSoft, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp)
            Spacer(Modifier.weight(1f))
            Text(if (progress?.isReached == true) "已达成" else "按最新称重", color = Muted, fontSize = 9.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            PlanWeightColumn("起点", progress?.startKg ?: profile?.startWeightKg, false, Modifier.weight(1f))
            Text("→", color = Faint, fontSize = 10.sp, modifier = Modifier.padding(bottom = 7.dp))
            PlanWeightColumn("当前", latest?.weightKg, true, Modifier.weight(1f))
            Text("→", color = Faint, fontSize = 10.sp, modifier = Modifier.padding(bottom = 7.dp))
            PlanWeightColumn("目标", profile?.currentWeightGoalKg, false, Modifier.weight(1f))
        }
        if (progress != null) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(SurfaceSoft)) {
                if (progress.fraction > 0f) {
                    Box(
                        Modifier.fillMaxWidth(progress.fraction).fillMaxHeight()
                            .clip(RoundedCornerShape(50)).background(if (progress.isReached) LimeStrong else Green700),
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
                    color = Muted, fontSize = 9.sp, modifier = Modifier.weight(1f),
                )
                Text(
                    if (progress.isReached) "已达成" else "还需 ${"%.1f".format(Locale.US, progress.remainingKg)} kg",
                    color = if (progress.isReached) Green700 else InkSoft, fontSize = 9.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            Spacer(Modifier.height(5.dp))
            Text("记一次体重、设置目标体重后，这里会显示进度。", color = Muted, fontSize = 9.sp)
        }
    }

    Spacer(Modifier.height(12.dp))
    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("每日目标", color = InkSoft, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp)
            Spacer(Modifier.weight(1f))
            Text("来自计划", color = Muted, fontSize = 9.sp)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${plan.targetKcal}", color = Green800, fontFamily = DisplayFont, fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium)
            Text(" kcal / 天", color = Muted, fontSize = 9.5.sp, modifier = Modifier.padding(bottom = 4.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PlanMacroChip("蛋白 ${plan.proteinG} g", Green50)
            PlanMacroChip("脂肪 ${plan.fatG} g", SurfaceSoft)
            PlanMacroChip("碳水 ${plan.carbsG} g", SurfaceSoft)
        }
        Spacer(Modifier.height(10.dp))
        HairlineDivider()
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("饮水 ${s.prefs.waterGoalMl} ml", color = InkSoft, fontSize = 9.5.sp, modifier = Modifier.weight(1f))
            Text("步数 ${s.prefs.stepGoal} 步", color = InkSoft, fontSize = 9.5.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text("运动单独记录，消耗不会加回今天的摄入预算。", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
    }

    Spacer(Modifier.height(12.dp))
    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(16.dp)) {
        Text("计算依据", color = InkSoft, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp)
        Spacer(Modifier.height(4.dp))
        PlanFactRow("基础代谢", "%.0f kcal".format(Locale.US, plan.bmrKcal))
        HairlineDivider()
        PlanFactRow("日常消耗", "%.0f kcal".format(Locale.US, plan.tdeeKcal))
        HairlineDivider()
        PlanFactRow("每日缺口", "%.0f kcal".format(Locale.US, plan.deficitKcal))
        Spacer(Modifier.height(6.dp))
        Text(
            "按轻量活动估算 · ${plan.formulaVersion}。数字是估算，不是处方；不舒服时以身体感受为先。",
            color = Muted, fontSize = 9.sp, lineHeight = 13.sp,
        )
    }

    val recentAdjustments = s.adjustments.sortedByDescending { it.createdAtMillis }.take(2)
    if (recentAdjustments.isNotEmpty()) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("调整记录", color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("共 ${s.adjustments.size} 条", color = Muted, fontSize = 9.sp)
        }
        Spacer(Modifier.height(6.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(0.dp)) {
            recentAdjustments.forEachIndexed { index, record ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            record.recommendation, color = Ink, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(6.dp))
                        TinyTag(
                            adjustmentStatusLabel(record.status),
                            if (record.status == "ACCEPTED") Green50 else SurfaceSoft,
                            if (record.status == "ACCEPTED") Green800 else Muted,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "${LocalDate.ofEpochDay(record.evaluatedOnEpochDay).cnMonthDay()} · ${ruleLabel(record.ruleCode)}" +
                            if (record.deltaKcal != 0) " · ${if (record.deltaKcal > 0) "+" else ""}${record.deltaKcal} kcal" else "",
                        color = Muted, fontSize = 9.sp,
                    )
                }
                if (index < recentAdjustments.lastIndex) HairlineDivider()
            }
        }
    }

    Spacer(Modifier.height(18.dp))
    PrimaryButton("本周回顾", onReview)
}

@Composable
private fun PlanWeightColumn(label: String, value: Double?, highlight: Boolean, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Muted, fontSize = 8.5.sp)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value?.let { "%.1f".format(Locale.US, it) } ?: "—",
                color = if (highlight) Green700 else Ink,
                fontFamily = DisplayFont,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
            )
            Text("kg", color = Muted, fontSize = 8.sp, modifier = Modifier.padding(start = 1.dp, bottom = 2.dp))
        }
    }
}

@Composable
private fun PlanMacroChip(text: String, background: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(background).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(text, color = InkSoft, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PlanFactRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontSize = 9.5.sp, modifier = Modifier.weight(1f))
        Text(value, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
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
    val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", File(path))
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
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(Green50), contentAlignment = Alignment.Center) {
            AppIcon(glyph, Green700, Modifier.size(16.dp), 1.8.dp)
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
        }
        if (trailingText != null) {
            Text(trailingText, color = Green800, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(3.dp))
        }
        AppIcon(AppGlyph.ARROW_RIGHT, Muted, Modifier.size(12.dp), 1.8.dp)
    }
}

@Composable
private fun MeCardHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        if (action != null && onAction != null) {
            Box(
                Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onAction),
                contentAlignment = Alignment.Center,
            ) { Text(action, color = Green700, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun MeRecordCard(
    s: AppUiState,
    plan: PlanEntity?,
    onReview: () -> Unit,
    onPlanDetail: () -> Unit,
    onEditName: () -> Unit,
    onRedoScreening: () -> Unit,
) {
    val profile = s.profile
    val latest = s.weights.lastOrNull()
    val todayEpoch = s.today.toEpochDay()
    val goalProgress = if (profile != null && latest != null) {
        WeightTrendCalculator.goalProgress(profile.startWeightKg, latest.weightKg, profile.currentWeightGoalKg)
    } else null
    val planDay = plan?.let { (todayEpoch - it.startEpochDay + 1).coerceIn(1, 84) }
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
    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Green900, contentPadding = PaddingValues(15.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Lime),
                contentAlignment = Alignment.Center,
            ) {
                val initial = s.prefs.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "我"
                Text(initial, color = Green900, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        s.prefs.displayName.ifBlank { "我的记录" },
                        color = Paper, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClick = onEditName)
                            .semantics { contentDescription = "修改称呼" },
                        contentAlignment = Alignment.Center,
                    ) { Text("改名", color = Lime, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold) }
                }
                Text(
                    if (profile == null) "只记录，不生成减脂计划"
                    else "${profile.ageYears} 岁 · ${profile.heightCm.toTrimmed()} cm · 目标 ${profile.currentWeightGoalKg.toTrimmed()} kg",
                    color = Lime.copy(alpha = .72f), fontSize = 10.sp, lineHeight = 14.sp,
                )
            }
            if (planWeek != null) {
                Spacer(Modifier.width(4.dp))
                TinyTag("第 $planWeek 周", Color.White.copy(alpha = .14f), Lime)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (plan != null && planDay != null) {
            MePlanProgressRow(
                "时间", "$planDay / 84 天", planDay / 84f, "还剩 ${84 - planDay} 天",
                onDark = true,
            )
            MePlanProgressRow(
                "体重",
                latest?.let { "${"%.1f".format(Locale.US, it.weightKg)} kg" } ?: "还没有称重",
                goalProgress?.fraction ?: 0f,
                when {
                    goalProgress == null -> "目标 ${profile?.currentWeightGoalKg?.toTrimmed() ?: "未设置"} kg"
                    goalProgress.isReached -> "已达成"
                    else -> "已减 ${"%.1f".format(Locale.US, goalProgress.lostKg)} · 还需 ${"%.1f".format(Locale.US, goalProgress.remainingKg)}"
                },
                showBar = false,
                onDark = true,
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("本周", color = Lime.copy(alpha = .7f), fontSize = 9.5.sp, modifier = Modifier.width(30.dp))
                Text("记录 $weekTrackedDays 天", color = Paper, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("运动 $weekExerciseCount 次", color = Lime.copy(alpha = .65f), fontSize = 9.5.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MeActionButton("计划详情", onPlanDetail, Modifier.weight(1f), primary = true)
                MeActionButton("本周回顾", onReview, Modifier.weight(1f), primary = false)
            }
        } else {
            SoftCard(
                Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = Color.White.copy(alpha = .08f),
                contentPadding = PaddingValues(14.dp),
            ) {
                Text(if (profile == null) "先记录，慢慢了解自己" else "你的 12 周计划还在等你", color = Paper, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(
                    if (profile == null) "这里会一直为你保留每天的小变化。" else "准备好后，从每周回顾开始看看自己的节奏。",
                    color = Lime.copy(alpha = .72f), fontSize = 12.sp, lineHeight = 17.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            MeActionButton(if (profile == null) "重新筛查" else "开始本周回顾", if (profile == null) onRedoScreening else onReview, Modifier.fillMaxWidth(), primary = true)
        }
    }
}

@Composable
private fun MeActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean) {
    Box(
        modifier.defaultMinSize(minWidth = Dimens.TouchMin, minHeight = Dimens.TouchMin)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.fillMaxWidth().height(Dimens.CompactHeight).clip(AppShapes.Compact)
                .background(if (primary) Lime else Color.Transparent)
                .border(1.dp, if (primary) Color.Transparent else Paper.copy(alpha = .35f), AppShapes.Compact),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text, color = if (primary) Green900 else Paper,
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1,
            )
        }
    }
}

@Composable
private fun MePlanProgressRow(label: String, value: String, fraction: Float, trailing: String, showBar: Boolean = true, onDark: Boolean = false) {
    val labelColor = if (onDark) Lime.copy(alpha = .7f) else Muted
    val valueColor = if (onDark) Paper else Ink
    val trailingColor = if (onDark) Lime.copy(alpha = .62f) else Muted
    val trackColor = if (onDark) Color.White.copy(alpha = .14f) else SurfaceSoft
    val fillColor = if (onDark) Lime else Green700
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = labelColor, fontSize = 9.5.sp, modifier = Modifier.width(30.dp))
        Text(value, color = valueColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        if (showBar) {
            Box(Modifier.weight(1f).padding(horizontal = 8.dp).height(3.dp).clip(RoundedCornerShape(50)).background(trackColor)) {
                if (fraction > 0f) {
                    Box(
                        Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                            .clip(RoundedCornerShape(50)).background(fillColor),
                    )
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        Text(trailing, color = trailingColor, fontSize = 9.sp, maxLines = 1)
    }
}

@Composable
private fun HairlineDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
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
        else -> "每 14 天邀请你看一次本周回顾"
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(tintBg), contentAlignment = Alignment.Center) {
            AppIcon(glyph, tint, Modifier.size(20.dp), 1.8.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                if (minutes != null) {
                    Spacer(Modifier.width(7.dp))
                    Box(
                        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clip(RoundedCornerShape(10.dp)).background(if (enabled) Green50 else SurfaceSink)
                            .clickable(enabled = onTime != null) { onTime?.invoke() }.padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(minutesToClock(minutes), color = if (enabled) Green800 else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
            if (description.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(description, color = Muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(6.dp))
        Switch(
            checked = enabled, onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = Green700,
                uncheckedThumbColor = Color.White, uncheckedTrackColor = Color(0xFFD3DCD2), uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

private fun Double.toTrimmed(): String = if (this == toLong().toDouble()) toLong().toString() else "%.1f".format(Locale.US, this)
