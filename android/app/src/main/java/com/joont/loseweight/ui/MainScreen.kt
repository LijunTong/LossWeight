package com.joont.loseweight.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.joont.loseweight.domain.rules.WalkingKcalCalculator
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

enum class MainTab(val label: String) {
    TODAY("今日"), RECORD("记录"), TREND("趋势"), ME("我的"),
}

private data class DeleteRequest(val title: String, val message: String, val onConfirm: () -> Unit)

private data class RangeTone(val indicator: Color, val text: Color)

private fun rangeTone(days: Int): RangeTone = when (days) {
    7 -> RangeTone(Green100, Green800)
    30 -> RangeTone(Paper, Ink)
    90 -> RangeTone(Mist, MistInk)
    else -> RangeTone(Paper, Ink)
}

@Composable
fun MainScreen(s: AppUiState, vm: LoseWeightViewModel) {
    var tab by rememberSaveable { mutableStateOf(MainTab.TODAY) }
    var showRecordMenu by rememberSaveable { mutableStateOf(false) }
    var showFood by remember { mutableStateOf(false) }
    var showWeight by remember { mutableStateOf(false) }
    var showExercise by remember { mutableStateOf(false) }
    var showSteps by remember { mutableStateOf(false) }
    var showReview by remember { mutableStateOf(false) }
    var reviewFromTab by rememberSaveable { mutableStateOf(MainTab.TODAY) }
    var redoScreening by remember { mutableStateOf(false) }
    var infoDoc by remember { mutableStateOf<InfoDoc?>(null) }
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
    if (redoScreening) {
        RescreenScreen(s, vm) { redoScreening = false; tab = MainTab.ME }
        return
    }
    infoDoc?.let { doc ->
        InfoScreen(doc) { infoDoc = null }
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
            message = "将删除「${entry.nameSnapshot}」的 ${entry.durationMin} 分钟记录，今日运动摘要会随之更新。运动消耗不计入餐盘预算，删除后无法恢复。",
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
        contentWindowInsets = WindowInsets.statusBars,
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
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = ::refreshContent,
                state = pullState,
                modifier = Modifier.fillMaxSize(),
                indicator = {
                    if (isRefreshing || pullState.distanceFraction > 0f) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.TopCenter).size(28.dp),
                            color = Green700,
                            trackColor = Green100,
                        )
                    }
                },
            ) {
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
                            MainTab.TODAY -> TodayScreen(s, plan, entriesToday, waterToday, exercisesToday, onFood = { showFood = true }, onWeight = { showWeight = true }, onExercise = { showExercise = true }, onSteps = { showSteps = true }, onWater = { vm.addWater(s.today, s.prefs.waterServingMl) }, onRecord = { tab = MainTab.RECORD })
                            MainTab.RECORD -> RecordScreen(s, plan, entriesToday, waterToday, exercisesToday, onFood = { showFood = true }, onExercise = { showExercise = true }, onWater = { vm.addWater(s.today, s.prefs.waterServingMl) }, onUndoWater = { vm.undoWater(s.today) }, onEditFood = ::requestFoodEdit, onDeleteFood = ::requestFoodDelete, onDeleteExercise = ::requestExerciseDelete, onEditExercise = { id -> editingExercise = s.exercises.firstOrNull { it.id == id } })
                            MainTab.TREND -> TrendScreen(s, onWeight = { showWeight = true }, onReview = openReview, onDeleteWeight = ::requestWeightDelete, onDeleteWaist = ::requestWaistDelete)
                            MainTab.ME -> MeScreen(s, plan, vm, onReview = openReview, onRedoScreening = { redoScreening = true }, onInfo = { infoDoc = it })
                        }
                    }
                }
            }
            RecordQuickMenu(
                visible = showRecordMenu,
                onDismiss = { showRecordMenu = false },
                onFood = { showRecordMenu = false; showFood = true },
                onWater = { showRecordMenu = false; vm.addWater(s.today, s.prefs.waterServingMl) },
                onWeight = { showRecordMenu = false; showWeight = true },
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
    if (showFood) AddFoodDialog(s, vm, s.today) { showFood = false }
    editingFood?.let { entry -> EditFoodLogDialog(s, entry, vm) { editingFood = null } }
    if (showWeight) WeightDialog(s, vm, s.today) { showWeight = false }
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
                .softShadow(shape, 14.dp)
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
            Box(
                Modifier.align(Alignment.CenterStart)
                    .offset { IntOffset(6.dp.roundToPx() + indicatorX.roundToPx(), 0) }
                    .padding(vertical = 4.dp).width(slotWidth).fillMaxHeight().clip(AppShapes.FloatingNavIndicator)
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
private fun PageHeader(kicker: String, title: String, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (kicker.isNotBlank()) {
                LabelText(kicker)
                Spacer(Modifier.height(5.dp))
            }
            Text(title, style = MaterialTheme.typography.headlineLarge, color = Ink)
        }
        action?.invoke()
    }
}

@Composable
private fun GreetingHeader(name: String, today: LocalDate) {
    val greeting = when (LocalTime.now().hour) { in 5..10 -> "早上好"; in 11..17 -> "下午好"; else -> "晚上好" }
    val weekday = "一二三四五六日"[today.dayOfWeek.value - 1]
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp)) {
        val prefix = if (name.isBlank()) greeting else "$greeting，$name"
        Text(
            "$prefix · ${today.monthValue}月${today.dayOfMonth}日 周$weekday",
            color = Muted, fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(5.dp))
        Text("今天，也好好吃饭。", style = MaterialTheme.typography.headlineLarge, color = Ink, fontSize = 33.sp, lineHeight = 43.sp)
    }
}

@Composable
private fun WeekStrip(s: AppUiState) {
    val start = s.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val todayEpoch = s.today.toEpochDay()
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp)) {
        for (i in 0..6) {
            val day = start.plusDays(i.toLong())
            val epoch = day.toEpochDay()
            val isToday = day == s.today
            val logged = s.entries.any { it.loggedEpochDay == epoch } || s.weights.any { it.epochDay == epoch } || s.water.any { it.epochDay == epoch } || s.exercises.any { it.loggedEpochDay == epoch }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("一二三四五六日"[i].toString(), fontSize = 12.sp, color = if (isToday) Green700 else Muted, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal)
                Spacer(Modifier.height(7.dp))
                Box(Modifier.size(35.dp).clip(CircleShape).background(if (isToday) Green800 else Color.Transparent), contentAlignment = Alignment.Center) {
                    Text(day.dayOfMonth.toString(), fontSize = 14.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium, color = if (isToday) Color.White else Ink)
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.size(4.dp).clip(CircleShape).background(if (logged) (if (isToday) Green700 else ApricotStrong) else Color.Transparent))
            }
        }
    }
}

/** 今日活动摘要：运动消耗恒显示；走路消耗需同时有步数与有效体重，否则隐藏。均不回补餐盘。 */
private data class ActivityBurn(val exerciseKcal: Int, val walkingKcal: Int?)

private fun activityBurn(s: AppUiState, exercises: List<ExerciseEntryEntity>): ActivityBurn {
    val exerciseKcal = exercises.sumOf { it.kcalEstimated }
    val steps = s.steps.firstOrNull { it.epochDay == s.today.toEpochDay() }?.steps ?: 0
    val weightKg = s.weights.lastOrNull()?.weightKg
    val walkingKcal = if (steps > 0 && weightKg != null && weightKg.isFinite() && weightKg > 0) {
        WalkingKcalCalculator.estimateKcal(steps, weightKg)
    } else null
    return ActivityBurn(exerciseKcal, walkingKcal)
}

/** 运动与走路两个并列摘要；走路无体重/步数时不显示，绝不宣称回补。 */
private fun activityBurnSummary(burn: ActivityBurn): String = buildString {
    append("运动 ${burn.exerciseKcal} kcal")
    if (burn.walkingKcal != null) append(" · 走路估算 ${burn.walkingKcal} kcal")
    append(" · 不加回餐盘")
}

@Composable
private fun TodayScreen(
    s: AppUiState,
    plan: PlanEntity?,
    entries: List<FoodEntryEntity>,
    water: Int,
    exercises: List<ExerciseEntryEntity>,
    onFood: () -> Unit,
    onWeight: () -> Unit,
    onExercise: () -> Unit,
    onSteps: () -> Unit,
    onWater: () -> Unit,
    onRecord: () -> Unit,
) {
    val consumed = entries.sumOf { it.kcal }
    val name = s.prefs.displayName
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = Dimens.FloatingNavClearance)) {
        GreetingHeader(name, s.today)
        WeekStrip(s)
        if (plan == null) {
            SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LeafBadge(size = 30.dp)
                    Spacer(Modifier.width(9.dp))
                    Text("仅记录模式", color = Green700, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(s.today.cnMonthDay(), color = Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
                Text("不计算缺口，\n只把吃过的、身体的感受记下来。", color = Ink, style = MaterialTheme.typography.titleLarge, lineHeight = 29.sp)
                Spacer(Modifier.height(12.dp))
                Text("今天已记录 $consumed kcal · ${entries.size} 条", color = Muted, fontSize = 13.sp)
            }
        } else {
            BudgetCard(s, plan, entries, consumed)
            Spacer(Modifier.height(12.dp))
            NextMealCard(plan, entries, consumed)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            QuickCard("记一餐", "搜食物", AppGlyph.MEAL, Green50, Green700, onFood, Modifier.weight(1f))
            QuickCard("喝杯水", "$water/${s.prefs.waterGoalMl}ml", AppGlyph.DROP, Mist.copy(alpha = .72f), MistInk, onWater, Modifier.weight(1f))
            QuickCard("称体重", s.weights.lastOrNull()?.let { "${"%.1f".format(Locale.US, it.weightKg)} kg" } ?: "还没记录", AppGlyph.SCALE, ApricotSoft.copy(alpha = .82f), ApricotInk, onWeight, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        SoftCard(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = SurfaceSoft.copy(alpha = .88f),
            onClick = onExercise, contentPadding = PaddingValues(horizontal = 13.dp, vertical = 11.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Mist.copy(alpha = .85f)), contentAlignment = Alignment.Center) {
                    AppIcon(AppGlyph.EXERCISE, MistInk, Modifier.size(18.dp), 1.8.dp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("今天动一动了吗？", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(Modifier.height(1.dp))
                    Text(activityBurnSummary(activityBurn(s, exercises)), color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.width(6.dp))
                TinyTag(if (exercises.isEmpty()) "＋ 记录" else "已记 ${exercises.size} 项", Green800, Color.White)
            }
        }
        Spacer(Modifier.height(20.dp))
        val stepEntry = s.steps.firstOrNull { it.epochDay == s.today.toEpochDay() }
        val stepsToday = stepEntry?.steps
        val stepSourceTag = when {
            stepEntry?.source == "system" -> " · 自动"
            stepEntry?.source == "manual" -> " · 手动"
            s.stepAuto -> " · 正在读取设备计步"
            else -> " · 手动填写"
        }
        SoftCard(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = SurfaceSoft.copy(alpha = .88f),
            onClick = onSteps, contentPadding = PaddingValues(horizontal = 13.dp, vertical = 11.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Green50), contentAlignment = Alignment.Center) {
                    AppIcon(AppGlyph.JOURNAL, Green700, Modifier.size(18.dp), 1.8.dp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("今日步数", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(Modifier.height(1.dp))
                    Text(if (stepsToday == null) "还没有记录$stepSourceTag" else "$stepsToday / ${s.prefs.stepGoal} 步$stepSourceTag", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.width(6.dp))
                TinyTag(if (stepsToday == null) "＋ 记录" else "修改", Green800, Color.White)
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("今天的餐盘", style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.weight(1f))
            Row(
                Modifier.height(48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onRecord).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("今日记录", color = Green700, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(4.dp))
                AppIcon(AppGlyph.ARROW_RIGHT, Green700, Modifier.size(15.dp), 1.9.dp)
            }
        }
        Spacer(Modifier.height(6.dp))
        if (entries.isEmpty()) EmptyMealCard(onFood) else MealList(entries, onAdd = null, onDelete = null, showEmptyMeals = false)
        Spacer(Modifier.height(24.dp))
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
    val remaining = (plan.targetKcal - consumed).coerceAtLeast(0)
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
        Column(Modifier.fillMaxWidth().padding(horizontal = 19.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(AppGlyph.LEAF, Lime, Modifier.size(16.dp), 1.8.dp)
                Spacer(Modifier.width(6.dp))
                Text("今日餐盘预算", color = Color.White.copy(alpha = .9f), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .3.sp)
                Spacer(Modifier.weight(1f))
                TinyTag(if (plan.effectiveFromEpochDay > s.today.toEpochDay()) "新预算明天生效" else stageLabel, Color.White.copy(alpha = .10f), Lime)
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CalorieRing(remaining = remaining, consumed = consumed, target = plan.targetKcal)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("已摄入", color = Color.White.copy(alpha = .62f), fontSize = 12.sp, lineHeight = 16.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(formatKcal(consumed), color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.4).sp)
                        Spacer(Modifier.width(4.dp))
                        Text("千卡", color = Color.White.copy(alpha = .62f), fontSize = 12.sp, modifier = Modifier.padding(bottom = 3.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("每日目标", color = Color.White.copy(alpha = .62f), fontSize = 12.sp, lineHeight = 16.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(formatKcal(plan.targetKcal), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(4.dp))
                        Text("千卡", color = Color.White.copy(alpha = .62f), fontSize = 12.sp, modifier = Modifier.padding(bottom = 2.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .12f)))
                    val budgetNote = when {
                        consumed > plan.targetKcal -> "今天先到这里，下一餐慢慢来。明天继续就好。"
                        remaining > 0 -> null
                        else -> "刚刚好到达今日预算，\n不用再勉强自己吃。"
                    }
                    if (budgetNote != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(budgetNote, color = Lime.copy(alpha = .9f), fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
            }
            Spacer(Modifier.height(15.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MacroMeter("蛋白质", entries.sumOf { it.proteinG }, plan.proteinG.toDouble(), Protein, Modifier.weight(1f))
                MacroMeter("碳水", entries.sumOf { it.carbsG }, plan.carbsG.toDouble(), LimeStrong, Modifier.weight(1f))
                MacroMeter("脂肪", entries.sumOf { it.fatG }, plan.fatG.toDouble(), Fat, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NextMealCard(plan: PlanEntity, entries: List<FoodEntryEntity>, consumed: Int) {
    val suggestion = NextMealAdvisor.advise(
        targetKcal = plan.targetKcal,
        consumedKcal = consumed,
        targetProteinG = plan.proteinG,
        consumedProteinG = entries.sumOf { it.proteinG },
    )
    SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = SurfaceSoft.copy(alpha = .92f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("下一顿怎么吃", color = Green700, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .5.sp)
                Spacer(Modifier.height(3.dp))
                Text(suggestion.title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            if (suggestion.estimatedKcal != null) {
                TinyTag("约 ${suggestion.estimatedKcal.first}–${suggestion.estimatedKcal.last} kcal", Green50, Green700)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(suggestion.detail, color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
        if (suggestion.estimatedProteinG != null && suggestion.estimatedKcal != null) {
            Spacer(Modifier.height(4.dp))
            Text("蛋白质估算 ${suggestion.estimatedProteinG.first}–${suggestion.estimatedProteinG.last} g · 只是方向参考，按饥饱调整", color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun CalorieRing(remaining: Int, consumed: Int, target: Int) {
    val fraction = (consumed.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            drawArc(Color.White.copy(alpha = .12f), -90f, 360f, false, style = stroke)
            if (fraction > 0f) drawArc(LimeStrong, -90f, 360f * fraction, false, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("还可摄入", color = Color.White.copy(alpha = .62f), fontSize = 12.sp, lineHeight = 15.sp)
            Spacer(Modifier.height(1.dp))
            Text(formatKcal(remaining), color = Color.White, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.8).sp)
            Text("千卡", color = Lime, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun MacroMeter(label: String, value: Double, target: Double, color: Color, modifier: Modifier = Modifier) {
    val fraction = (value / target.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(4.dp))
            Text(label, color = Color.White.copy(alpha = .68f), fontSize = 12.sp, maxLines = 1)
        }
        Spacer(Modifier.height(3.dp))
        Text("${"%.1f".format(Locale.US, value)} / ${target.toInt()} g", color = Color.White.copy(alpha = .92f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .13f))) {
            if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
        }
    }
}

@Composable
private fun QuickCard(title: String, sub: String, glyph: AppGlyph, background: Color, accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SoftCard(modifier = modifier.height(74.dp), shape = RoundedCornerShape(20.dp), color = background, onClick = onClick, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(11.dp)).background(Paper.copy(alpha = .68f)), contentAlignment = Alignment.Center) {
                AppIcon(glyph, accent, Modifier.size(18.dp), 1.8.dp)
            }
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(sub, color = accent, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun EmptyMealCard(onFood: () -> Unit) {
    SoftCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Paper, onClick = onFood, contentPadding = PaddingValues(24.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(Green50), contentAlignment = Alignment.Center) {
                AppIcon(AppGlyph.MEAL, Green700, Modifier.size(28.dp), 1.7.dp)
            }
            Spacer(Modifier.height(11.dp))
            Text("餐盘还是空的", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            Text("记下第一餐，从熟悉的家常味道开始。", color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            TinyTag("＋ 记一餐", Green800, Color.White)
        }
    }
}

private data class MealTone(val glyph: AppGlyph, val background: Color, val foreground: Color, val label: String)

private fun toneFor(mealName: String, fallback: String?): MealTone = when (mealName) {
    "BREAKFAST" -> MealTone(AppGlyph.SUN, Butter.copy(alpha = .62f), ApricotInk, "早餐")
    "LUNCH" -> MealTone(AppGlyph.MEAL, Green100, Green700, "午餐")
    "DINNER" -> MealTone(AppGlyph.MEAL, Mist, MistInk, "晚餐")
    else -> MealTone(AppGlyph.APPLE, ApricotSoft, ApricotInk, fallback ?: "加餐")
}

@Composable
private fun MealList(
    entries: List<FoodEntryEntity>,
    onAdd: (() -> Unit)?,
    onDelete: ((String) -> Unit)?,
    showEmptyMeals: Boolean,
    managing: Boolean = false,
    onEdit: ((String) -> Unit)? = null,
) {
    val grouped = entries.groupBy { it.mealType }
    val groups: List<Pair<String, List<FoodEntryEntity>>> = if (showEmptyMeals) {
        MealType.entries.map { it.name to grouped[it.name].orEmpty() }
    } else {
        grouped.entries.map { it.key to it.value }.sortedBy { pair -> listOf("BREAKFAST", "LUNCH", "DINNER", "SNACK").indexOf(pair.first).let { if (it < 0) 4 else it } }
    }
    groups.forEach { (mealName, list) ->
        val enumLabel = MealType.entries.firstOrNull { it.name == mealName }?.label
        val tone = toneFor(mealName, enumLabel)
        val label = if (mealName == "BREAKFAST" || mealName == "LUNCH" || mealName == "DINNER") tone.label else enumLabel ?: "加餐"
        val cardModifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
        if (list.isEmpty()) {
            SoftCard(
                modifier = cardModifier, shape = RoundedCornerShape(16.dp), color = Paper.copy(alpha = .68f),
                onClick = onAdd, contentPadding = PaddingValues(horizontal = 15.dp, vertical = 13.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MealGlyph(tone, 38.dp)
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(label, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                        Text("还没有记录", color = Muted, fontSize = 12.sp)
                    }
                    if (onAdd != null) Text("＋ 添加", color = Green700, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
            return@forEach
        }
        SoftCard(modifier = cardModifier, shape = RoundedCornerShape(16.dp), color = Paper, contentPadding = PaddingValues(horizontal = 15.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MealGlyph(tone, 42.dp)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.width(5.dp))
                        Text("· ${list.size} 种", color = Muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(list.joinToString(" · ") { it.nameSnapshot }, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${list.sumOf { it.kcal }}", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("kcal", color = Muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
            Spacer(Modifier.height(4.dp))
            list.forEach { e ->
                if (onDelete == null) {
                    MealEntryRow(e, compact = false, onManageDelete = null)
                } else {
                    key(e.id) {
                        SwipeRevealDeleteRow(
                            onDelete = { onDelete(e.id) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !managing,
                        ) {
                            MealEntryRow(
                                e, compact = true,
                                onManageEdit = if (managing && onEdit != null) ({ onEdit(e.id) }) else null,
                                onManageDelete = if (managing) ({ onDelete(e.id) }) else null,
                            )
                        }
                    }
                }
            }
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
                Text(e.nameSnapshot, color = InkSoft, fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
                Spacer(Modifier.height(1.dp))
                Text("${if (e.grams == e.grams.toInt().toDouble()) e.grams.toInt().toString() else "%.1f".format(Locale.US, e.grams)} g${e.portionLabel?.let { " · $it" } ?: ""} · 蛋白 ${"%.1f".format(Locale.US, e.proteinG)} g", color = Muted, fontSize = 12.sp)
            }
            Text("${e.kcal} kcal", color = InkSoft, fontSize = 12.sp, fontWeight = FontWeight.Medium)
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
private fun MealGlyph(tone: MealTone, size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(tone.background), contentAlignment = Alignment.Center) {
        AppIcon(tone.glyph, tone.foreground, Modifier.size(size * .52f), 1.8.dp)
    }
}

@Composable
private fun RecordScreen(
    s: AppUiState,
    plan: PlanEntity?,
    entries: List<FoodEntryEntity>,
    water: Int,
    exercises: List<ExerciseEntryEntity>,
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
    val consumed = entries.sumOf { it.kcal }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = Dimens.FloatingNavClearance)) {
        PageHeader("", "今日记录")
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LightCalorieRing(consumed, plan?.targetKcal)
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    DietFigure("已摄入", "$consumed 千卡", Ink, 22.sp, FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    if (plan != null) {
                        DietFigure("每日目标", "${plan.targetKcal} 千卡", InkSoft, 14.sp, FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        DietFigure(if (consumed > plan.targetKcal) "已超出" else "还可摄入", "${abs(plan.targetKcal - consumed)} 千卡", if (consumed > plan.targetKcal) ApricotInk else Green700, 14.sp, FontWeight.SemiBold)
                    } else {
                        Text("仅记录模式\n不设热量预算", color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LightMacro("蛋白质", entries.sumOf { it.proteinG }, plan?.proteinG, Protein, Modifier.weight(1f))
                LightMacro("碳水", entries.sumOf { it.carbsG }, plan?.carbsG, Color(0xFFAEC76B), Modifier.weight(1f))
                LightMacro("脂肪", entries.sumOf { it.fatG }, plan?.fatG, Fat, Modifier.weight(1f))
            }
            if (plan != null && consumed > plan.targetKcal) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "今天比预算多了 ${consumed - plan.targetKcal} kcal，不需要补偿性节食，下一餐慢慢来。",
                    color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("今天的餐盘", style = MaterialTheme.typography.titleLarge, color = Ink)
                Spacer(Modifier.height(2.dp))
                Text(s.today.cnMonthDay() + " · " + entries.size + " 条记录", color = Muted, fontSize = 12.sp)
            }
            if (entries.isNotEmpty()) ManageToggle(managingFood, onClick = { managingFood = !managingFood })
        }
        Spacer(Modifier.height(4.dp))
        MealList(entries, onAdd = onFood, onDelete = onDeleteFood, showEmptyMeals = true, managing = managingFood, onEdit = onEditFood)
        Spacer(Modifier.height(10.dp))
        Text("喝水与运动", style = MaterialTheme.typography.titleLarge, color = Ink)
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Paper, contentPadding = PaddingValues(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Mist), contentAlignment = Alignment.Center) {
                    AppIcon(AppGlyph.DROP, MistInk, Modifier.size(20.dp), 1.8.dp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("喝水", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("$water / ${s.prefs.waterGoalMl} ml", color = Muted, fontSize = 12.sp)
                }
                if (water > 0) {
                    CompactButton("撤回", onUndoWater)
                    Spacer(Modifier.width(6.dp))
                }
                CompactButton("${s.prefs.waterServingMl} ml", onWater, leadingGlyph = AppGlyph.PLUS, filled = true)
            }
            Spacer(Modifier.height(11.dp))
            val fraction = (water.toFloat() / s.prefs.waterGoalMl).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(SurfaceSink)) {
                if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(50)).background(Color(0xFF6FA9B5)))
            }
            Spacer(Modifier.height(6.dp))
            Text("慢慢喝，不用等口渴；少量多次就好。", color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Paper, contentPadding = PaddingValues(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(ApricotSoft), contentAlignment = Alignment.Center) {
                    AppIcon(AppGlyph.EXERCISE, ApricotInk, Modifier.size(20.dp), 1.8.dp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("运动记录", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(if (exercises.isEmpty()) "今天还没有运动记录，按自己的节奏来。" else "消耗仅作估算", color = Muted, fontSize = 12.sp)
                }
                CompactButton("记运动", onExercise, leadingGlyph = AppGlyph.PLUS)
            }
            if (exercises.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("已记 ${exercises.size} 项", color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    ManageToggle(managingExercise, onClick = { managingExercise = !managingExercise })
                }
                exercises.forEach { e ->
                    key(e.id) {
                        SwipeRevealDeleteRow(
                            onDelete = { onDeleteExercise(e.id) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !managingExercise,
                        ) {
                            Row(
                                Modifier.fillMaxWidth().clickable(enabled = !managingExercise) { onEditExercise(e.id) }.padding(top = 3.dp, bottom = 1.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(e.nameSnapshot, color = InkSoft, fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
                                    Text("${e.durationMin} 分钟 · 估算消耗 ${e.kcalEstimated} kcal", color = Muted, fontSize = 12.sp)
                                }
                                if (managingExercise) {
                                    CompactButton("编辑", { onEditExercise(e.id) })
                                    Spacer(Modifier.width(4.dp))
                                    DangerCompactButton("删除", onClick = { onDeleteExercise(e.id) })
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceSoft).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(AppGlyph.INFO, Muted, Modifier.size(14.dp), 1.6.dp)
                Spacer(Modifier.width(6.dp))
                Text(activityBurnSummary(activityBurn(s, exercises)), color = Muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun DietFigure(label: String, value: String, valueColor: Color, valueSize: androidx.compose.ui.unit.TextUnit, weight: FontWeight) {
    Column {
        Text(label, color = Muted, fontSize = 12.sp, lineHeight = 15.sp)
        Text(value, color = valueColor, fontSize = valueSize, fontWeight = weight, lineHeight = (valueSize.value * 1.3f).sp)
    }
}

@Composable
private fun LightCalorieRing(consumed: Int, target: Int?) {
    val fraction = if (target == null || target <= 0) 0f else (consumed.toFloat() / target).coerceIn(0f, 1f)
    Box(Modifier.size(116.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            drawArc(SurfaceSink, -90f, 360f, false, style = stroke)
            if (fraction > 0f) drawArc(Green700, -90f, 360f * fraction, false, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(formatKcal(consumed), color = Ink, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.7).sp)
            Text("千卡 · 已摄入", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun LightMacro(label: String, value: Double, target: Int?, color: Color, modifier: Modifier) {
    val fraction = if (target == null || target <= 0) 0f else (value / target).toFloat().coerceIn(0f, 1f)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(4.dp))
            Text(label, color = InkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Spacer(Modifier.height(3.dp))
        Text("${"%.0f".format(Locale.US, value)}${target?.let { " / $it" } ?: ""} g", color = Muted, fontSize = 12.sp, maxLines = 1)
        Spacer(Modifier.height(5.dp))
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(SurfaceSink)) {
            if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
        }
    }
}

@Composable
private fun TrendScreen(s: AppUiState, onWeight: () -> Unit, onReview: () -> Unit, onDeleteWeight: (String) -> Unit, onDeleteWaist: (String) -> Unit) {
    var rangeDays by rememberSaveable { mutableIntStateOf(30) }
    var showRawPoints by rememberSaveable { mutableStateOf(true) }
    var managingWeights by rememberSaveable { mutableStateOf(false) }
    var managingWaist by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(s.weights.isEmpty()) { if (s.weights.isEmpty()) managingWeights = false }
    LaunchedEffect(s.waist.isEmpty()) { if (s.waist.isEmpty()) managingWaist = false }
    val todayEpoch = s.today.toEpochDay()
    val latest = s.weights.lastOrNull()
    val recent = s.weights.filter { it.epochDay in (todayEpoch - 6)..todayEpoch }.map { it.weightKg }
    val prior = s.weights.filter { it.epochDay in (todayEpoch - 13)..(todayEpoch - 7) }.map { it.weightKg }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = Dimens.FloatingNavClearance)) {
        PageHeader("", "体重趋势", action = { IconCircleButton(AppGlyph.PLUS, "记录体重", onWeight) })
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper, contentPadding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Green600))
                    Spacer(Modifier.width(6.dp))
                    Text("最新体重" + (latest?.let { " · ${LocalDate.ofEpochDay(it.epochDay).cnMonthDay()}" } ?: ""), color = InkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                if (recent.isNotEmpty() && prior.isNotEmpty()) {
                    val pct = (recent.average() - prior.average()) / prior.average() * 100
                    TinyTag((if (pct <= 0) "↓ " else "↑ ") + "${"%.2f".format(Locale.US, abs(pct))}% · 较前 7 天", Butter.copy(alpha = .68f), Warning)
                } else {
                    Spacer(Modifier)
                }
            }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(latest?.let { "%.1f".format(Locale.US, it.weightKg) } ?: "—", color = Ink, fontSize = 43.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
                Spacer(Modifier.width(6.dp))
                Text("kg", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp))
            }
            val trendText = when {
                recent.size >= 4 -> "近 7 天均值 ${"%.2f".format(Locale.US, recent.average())} kg" + if (prior.isNotEmpty()) " · 较前 7 天 ${if (recent.average() - prior.average() > 0) "+" else ""}${"%.2f".format(Locale.US, recent.average() - prior.average())} kg" else ""
                latest == null -> "还没有记录。第一次称重就是起点，不必和别人比较。"
                else -> "记录满 4 天后会显示 7 日均值。"
            }
            Spacer(Modifier.height(3.dp))
            Text(trendText, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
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
                WeightChart(visibleWeights, todayEpoch, days, showRawPoints, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(18.dp).height(2.dp).clip(RoundedCornerShape(50)).background(Green700))
                Spacer(Modifier.width(5.dp))
                Text("7 日均值", color = Muted, fontSize = 12.sp)
                if (showRawPoints) {
                    Spacer(Modifier.width(14.dp))
                    Box(Modifier.size(6.dp).clip(CircleShape).background(ApricotStrong))
                    Spacer(Modifier.width(5.dp))
                    Text("称重记录", color = Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.weight(1f))
                Text("单位：kg", color = Muted, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (showRawPoints) "隐藏单次称重点，只看 7 日均值" else "显示单次称重点，查看原始记录",
                    color = Green700, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).clickable(role = Role.Button) { showRawPoints = !showRawPoints }.padding(vertical = 12.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Surface(color = SurfaceSink.copy(alpha = .84f), shape = AppShapes.FloatingNav, modifier = Modifier.fillMaxWidth()) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp)) {
                val ranges = listOf(7 to "近 7 天", 30 to "近 30 天", 90 to "近 90 天")
                val slotWidth = maxWidth / ranges.size
                val shape = AppShapes.FloatingNavIndicator
                val selectedIndex = ranges.indexOfFirst { it.first == rangeDays }.coerceAtLeast(0)
                val indicatorX by animateDpAsState(
                    targetValue = slotWidth * selectedIndex,
                    animationSpec = SlidingTabSpring,
                    label = "rangeIndicatorX",
                )
                val indicatorColor by animateColorAsState(rangeTone(rangeDays).indicator, tween(300), label = "rangeIndicatorColor")
                Box(
                    Modifier.align(Alignment.CenterStart).offset { IntOffset(indicatorX.roundToPx(), 0) }
                        .width(slotWidth).height(48.dp).softShadow(shape, 4.dp).clip(shape)
                        .background(Brush.verticalGradient(listOf(indicatorColor.copy(alpha = .98f), indicatorColor.copy(alpha = .72f)))),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ranges.forEach { (days, label) ->
                        val selected = rangeDays == days
                        val tabText by animateColorAsState(if (selected) rangeTone(days).text else Muted, tween(220), label = "rangeTabText")
                        Box(
                            Modifier.weight(1f).height(48.dp).clip(shape).clickable { rangeDays = days },
                            contentAlignment = Alignment.Center,
                        ) { Text(label, color = tabText, fontSize = 12.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        val shape = RoundedCornerShape(20.dp)
        Box(
            Modifier.fillMaxWidth().softShadow(shape, 10.dp).clip(shape)
                .background(Brush.linearGradient(listOf(Green950, Green900, Color(0xFF1D5848)))).clickable(onClick = onReview),
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(Color.White.copy(alpha = .035f), size.width * .42f, Offset(size.width * 1.0f, size.height * .95f))
                drawCircle(Color.White.copy(alpha = .025f), size.width * .30f, Offset(size.width * .88f, size.height * .8f))
            }
            Column(Modifier.fillMaxWidth().padding(19.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = .09f)), contentAlignment = Alignment.Center) {
                        AppIcon(AppGlyph.CLOCK, Lime, Modifier.size(20.dp), 1.8.dp)
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("至少连续记录 14 天，并在最近两周有足够的饮食与称重记录，每周回顾才会给出调整建议。", color = Color.White.copy(alpha = .75f), fontSize = 12.sp, lineHeight = 20.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                val dietDays = s.entries.filter { it.loggedEpochDay in (todayEpoch - 6)..todayEpoch }.map { it.loggedEpochDay }.distinct().size
                val weightDays = s.weights.filter { it.epochDay in (todayEpoch - 6)..todayEpoch }.map { it.epochDay }.distinct().size
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("本周已记录 $dietDays 天饮食 · $weightDays 天体重", color = Lime.copy(alpha = .86f), fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text("看看本周回顾", color = Lime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(4.dp))
                    AppIcon(AppGlyph.ARROW_RIGHT, Lime, Modifier.size(14.dp), 2.dp)
                }
            }
        }
        val goal = s.profile?.currentWeightGoalKg
        Spacer(Modifier.height(14.dp))
        val weekExercises = s.exercises.filter { it.loggedEpochDay in (todayEpoch - 6)..todayEpoch }
        val weekSteps = s.steps.filter { it.epochDay in (todayEpoch - 6)..todayEpoch }
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Paper, contentPadding = PaddingValues(17.dp)) {
            Text("本周活动摘要", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(5.dp))
            if (weekExercises.isEmpty() && weekSteps.isEmpty()) {
                Text("本周还没有运动或步数记录。点「记录」里的运动，或在「今日」手动填写步数。", color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
            } else {
                if (weekExercises.isNotEmpty()) {
                    val totalMin = weekExercises.sumOf { it.durationMin }
                    val totalKcal = weekExercises.sumOf { it.kcalEstimated }
                    val strength = weekExercises.count { it.isStrength }
                    Text("运动 ${weekExercises.size} 次 · 共 $totalMin 分钟" + if (strength > 0) " · 力量 $strength 次" else "", color = InkSoft, fontSize = 13.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(2.dp))
                    Text("估算消耗合计 $totalKcal kcal（按体重与 MET 估算，仅供参考）", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                }
                if (weekSteps.isNotEmpty()) {
                    val totalSteps = weekSteps.sumOf { it.steps }
                    val averageSteps = totalSteps / weekSteps.size
                    Text("步数已记 ${weekSteps.size} 天 · 日均 $averageSteps 步 · 合计 $totalSteps 步", color = InkSoft, fontSize = 13.sp, lineHeight = 20.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text("运动消耗和步数不会加回每日饮食预算。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        if (goal != null) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.Top) {
                AppIcon(AppGlyph.LEAF, Green700, Modifier.size(16.dp), 1.8.dp)
                Spacer(Modifier.width(8.dp))
                val copy = if (latest == null) "目标 ${"%.1f".format(Locale.US, goal)} kg。第一次称重只是起点，慢慢来。"
                else {
                    val diff = latest.weightKg - goal
                    if (diff > 0.05) "距离目标 ${"%.1f".format(Locale.US, goal)} kg 还有 ${"%.1f".format(Locale.US, diff)} kg。按自己的节奏，慢慢来。"
                    else "已经到达目标 ${"%.1f".format(Locale.US, goal)} kg。好好吃饭，也继续照顾自己。"
                }
                Text(copy, color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Paper, contentPadding = PaddingValues(17.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("腰围记录", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    if (s.waist.isEmpty()) {
                        Text("腰围是可选记录，不必每周都量。点右上角 + 可和体重一起记。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    } else {
                        val last = s.waist.last()
                        val changeCopy = if (s.waist.size >= 4) {
                            val delta = last.waistCm - s.waist[s.waist.size - 4].waistCm
                            "较前三次记录 ${if (delta > 0) "+" else ""}${"%.1f".format(Locale.US, delta)} cm"
                        } else {
                            "已记录 ${s.waist.size} 次，记录满 4 次后再看变化"
                        }
                        Text("最近 ${"%.1f".format(Locale.US, last.waistCm)} cm · ${LocalDate.ofEpochDay(last.epochDay).cnMonthDay()}", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        Text("$changeCopy。单次变化只作参考。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
                if (s.waist.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    ManageToggle(managingWaist, onClick = { managingWaist = !managingWaist })
                }
            }
            if (s.waist.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                s.waist.takeLast(10).reversed().forEach { entry ->
                    key(entry.id) {
                        SwipeRevealDeleteRow(
                            onDelete = { onDeleteWaist(entry.id) },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            containerColor = SurfaceSoft.copy(alpha = .7f),
                            enabled = !managingWaist,
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 12.dp, end = if (managingWaist) 2.dp else 8.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(LocalDate.ofEpochDay(entry.epochDay).cnMonthDay(), color = InkSoft, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text("${"%.1f".format(Locale.US, entry.waistCm)} cm", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                if (managingWaist) DangerCompactButton("删除", onClick = { onDeleteWaist(entry.id) })
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("记录明细", style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.weight(1f))
            if (s.weights.isNotEmpty()) {
                Text("共 ${s.weights.size} 次称重", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.width(2.dp))
                ManageToggle(managingWeights, onClick = { managingWeights = !managingWeights })
            }
        }
        Spacer(Modifier.height(8.dp))
        if (s.weights.isEmpty()) {
            InfoCard("还没有体重记录", "点右上角 + 记下晨起体重。每周 1–3 次、相近条件下的读数，比每天盯着数字更有参考意义。")
        } else {
            s.weights.takeLast(10).reversed().forEach { w ->
                key(w.id) {
                    SwipeRevealDeleteRow(
                        onDelete = { onDeleteWeight(w.id) },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        containerColor = Paper.copy(alpha = .88f),
                        elevated = true,
                        enabled = !managingWeights,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 14.dp, end = if (managingWeights) 2.dp else 8.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(36.dp).clip(CircleShape).background(SurfaceSoft), contentAlignment = Alignment.Center) {
                                AppIcon(AppGlyph.SCALE, Muted, Modifier.size(18.dp), 1.7.dp)
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(LocalDate.ofEpochDay(w.epochDay).cnMonthDay(), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                                Text(if (w.epochDay == todayEpoch) "今天" else "手动记录", color = Muted, fontSize = 12.sp)
                            }
                            Text("${"%.1f".format(Locale.US, w.weightKg)} kg", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            if (managingWeights) DangerCompactButton("删除", onClick = { onDeleteWeight(w.id) })
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun WeightChart(weights: List<WeightEntryEntity>, todayEpoch: Long, rangeDays: Int, showRawPoints: Boolean, modifier: Modifier) {
    if (weights.isEmpty()) {
        Box(modifier.height(182.dp).clip(RoundedCornerShape(18.dp)).background(SurfaceSoft.copy(alpha = .55f)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(Paper), contentAlignment = Alignment.Center) {
                    AppIcon(AppGlyph.TREND, Green600, Modifier.size(22.dp), 1.7.dp)
                }
                Spacer(Modifier.height(9.dp))
                Text("记下第一笔体重，曲线会从这里开始。", color = Muted, fontSize = 12.sp)
            }
        }
        return
    }
    val sorted = weights.sortedBy { it.epochDay }
    val avgSeries = sorted.mapIndexed { i, w ->
        val inWindow = sorted.subList(0, i + 1).filter { it.epochDay in (w.epochDay - 6)..w.epochDay }
        w.epochDay to inWindow.map { it.weightKg }.average()
    }
    val rawMin = sorted.minOf { it.weightKg }
    val rawMax = sorted.maxOf { it.weightKg }
    val avgMin = avgSeries.minOf { it.second }
    val avgMax = avgSeries.maxOf { it.second }
    val lo0 = minOf(rawMin, avgMin); val hi0 = maxOf(rawMax, avgMax)
    val pad = max(0.35, (hi0 - lo0) * 0.22)
    val lo = lo0 - pad; val hi = hi0 + pad
    val startEpoch = todayEpoch - rangeDays + 1
    val endEpoch = max(todayEpoch, sorted.maxOf { it.epochDay })
    val yOf = { v: Double -> ((hi - v) / (hi - lo)).toFloat() }
    val chartDescription = "体重趋势图，近 $rangeDays 天共 ${sorted.size} 次称重。" +
        "原始读数最低 ${"%.1f".format(Locale.US, rawMin)} 千克，最高 ${"%.1f".format(Locale.US, rawMax)} 千克。" +
        "7 日均线最新为 ${"%.2f".format(Locale.US, avgSeries.last().second)} 千克。"
    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(37.dp).height(166.dp), verticalArrangement = Arrangement.SpaceBetween) {
                listOf(hi, (hi + lo) / 2, lo).forEach { v ->
                    Text("%.1f".format(Locale.US, v), color = Faint, fontSize = 12.sp, lineHeight = 12.sp)
                }
            }
            Canvas(Modifier.weight(1f).height(166.dp).semantics { contentDescription = chartDescription }) {
                val w = size.width; val h = size.height
                val topPad = 6.dp.toPx(); val bottomPad = 8.dp.toPx()
                val drawH = h - topPad - bottomPad
                fun xy(epoch: Long, value: Double): Offset {
                    val xf = ((epoch - startEpoch).toFloat() / (endEpoch - startEpoch).coerceAtLeast(1L)).coerceIn(0f, 1f)
                    return Offset(w * xf, topPad + yOf(value) * drawH)
                }
                for (i in 0..2) {
                    val y = topPad + drawH * i / 2f
                    drawLine(Line.copy(alpha = .8f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
                }
                if (avgSeries.size >= 2) {
                    val pts = avgSeries.map { xy(it.first, it.second) }
                    val path = smoothPath(pts)
                    val area = Path().apply {
                        addPath(path); lineTo(pts.last().x, h - bottomPad); lineTo(pts.first().x, h - bottomPad); close()
                    }
                    drawPath(area, Brush.verticalGradient(listOf(Green600.copy(alpha = .20f), Color.Transparent), startY = topPad, endY = h - bottomPad), style = Fill)
                    drawPath(path, Green700, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                if (showRawPoints) {
                    sorted.forEach { item ->
                        val p = xy(item.epochDay, item.weightKg)
                        drawCircle(Paper, 5.dp.toPx(), p)
                        drawCircle(ApricotStrong, 3.1.dp.toPx(), p)
                    }
                }
                avgSeries.lastOrNull()?.let { last ->
                    val p = xy(last.first, last.second)
                    drawCircle(Paper, 7.dp.toPx(), p)
                    drawCircle(Green700, 4.7.dp.toPx(), p)
                    drawCircle(LimeStrong, 1.6.dp.toPx(), p)
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(Modifier.fillMaxWidth().padding(start = 37.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val startDate = LocalDate.ofEpochDay(startEpoch)
            val midDate = LocalDate.ofEpochDay((startEpoch + endEpoch) / 2)
            listOf("${startDate.monthValue}/${startDate.dayOfMonth}", "${midDate.monthValue}/${midDate.dayOfMonth}", "今天").forEach {
                Text(it, color = Faint, fontSize = 12.sp)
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
private fun MeScreen(s: AppUiState, plan: PlanEntity?, vm: LoseWeightViewModel, onReview: () -> Unit, onRedoScreening: () -> Unit, onInfo: (InfoDoc) -> Unit) {
    var editProfile by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(false) }
    var clearAsk by remember { mutableStateOf(false) }
    var timeKind by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    var pendingEnable by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val kind = pendingEnable
        pendingEnable = null
        if (granted && kind != null) {
            if (kind == "WEEKLY") vm.saveWeeklyReview(true) else vm.saveReminder(kind, true, s.prefs.reminderMinutes(kind))
        } else if (!granted) {
            vm.notifyUser("未获得通知权限，提醒保持关闭。可在系统设置中允许通知。")
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.exportCsv(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.pickBackup(uri)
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
    val profile = s.profile
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = Dimens.FloatingNavClearance)) {
        PageHeader("", "个人中心")
        MeRecordCard(
            s = s,
            plan = plan,
            onReview = onReview,
            onEditName = { editName = true },
            onEditProfile = { editProfile = true },
        )
        Spacer(Modifier.height(20.dp))
        SectionLabel("筛查状态")
        Spacer(Modifier.height(8.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Paper, contentPadding = PaddingValues(16.dp)) {
            val statusText = when (s.screeningResultOrNull?.status) {
                com.joont.loseweight.domain.rules.ScreeningStatus.PASSED -> "筛查已通过，可按保守估算计划执行。"
                com.joont.loseweight.domain.rules.ScreeningStatus.BLOCKED -> "筛查命中需要注意的情况，当前不生成减脂计划。请先咨询专业人士。"
                com.joont.loseweight.domain.rules.ScreeningStatus.MANUAL_ONLY -> "你选择了仅记录模式，当前不生成减脂计划。"
                com.joont.loseweight.domain.rules.ScreeningStatus.NOT_STARTED -> "尚未完成筛查，当前不生成减脂计划。"
                null -> "尚未取得筛查结果。"
            }
            Text("筛查状态", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(Modifier.height(3.dp))
            Text(statusText, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(4.dp))
            Text("这里只显示结果，不保存你的逐题回答。", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(9.dp))
            SecondaryButton("重新筛查", onClick = onRedoScreening, modifier = Modifier.fillMaxWidth(), leadingGlyph = AppGlyph.SHIELD)
        }
        Spacer(Modifier.height(20.dp))
        SectionLabel("日常目标")
        Spacer(Modifier.height(8.dp))
        var waterGoal by remember(s.prefs.waterGoalMl) { mutableStateOf(s.prefs.waterGoalMl.toString()) }
        var stepGoal by remember(s.prefs.stepGoal) { mutableStateOf(s.prefs.stepGoal.toString()) }
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Paper, contentPadding = PaddingValues(15.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QingheField(waterGoal, { waterGoal = it.filter(Char::isDigit).take(4) }, "饮水 ml", Modifier.weight(1f), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                QingheField(stepGoal, { stepGoal = it.filter(Char::isDigit).take(5) }, "每日步数", Modifier.weight(1f), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
            }
            Spacer(Modifier.height(10.dp))
            SecondaryButton("保存目标", onClick = { vm.saveGoals(waterGoal.toIntOrNull() ?: s.prefs.waterGoalMl, stepGoal.toIntOrNull() ?: s.prefs.stepGoal) }, leadingGlyph = AppGlyph.CHECK)
        }
        Spacer(Modifier.height(20.dp))
        SectionLabel("轻提醒")

        Spacer(Modifier.height(8.dp))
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
        Spacer(Modifier.height(20.dp))
        SectionLabel("数据与隐私")
        Spacer(Modifier.height(8.dp))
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
        Spacer(Modifier.height(20.dp))
        SectionLabel("关于与隐私")
        Spacer(Modifier.height(8.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Paper, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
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
            Spacer(Modifier.height(4.dp))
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
    if (timeKind != null) {
        val kind = timeKind!!
        TimeDialog(minutesToClock(s.prefs.reminderMinutes(kind)), onDismiss = { timeKind = null }, onSave = { v -> timeKind = null; vm.saveReminder(kind, s.prefs.isReminderEnabled(kind), v) })
    }
    if (clearAsk) AlertDialog(
        onDismissRequest = { clearAsk = false }, containerColor = Paper, shape = RoundedCornerShape(20.dp),
        title = { Text("清空全部本地数据？", style = MaterialTheme.typography.headlineMedium, color = Ink) },
        text = { Text("所有饮食、运动、体重、档案与设置都会被清空，且无法撤销。", color = InkSoft) },
        confirmButton = { TextButton(onClick = { clearAsk = false; vm.clearAll() }) { Text("确认清空", color = Danger, fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton(onClick = { clearAsk = false }) { Text("先不清空", color = Muted) } },
    )
    val pending = s.pendingRestore
    if (pending != null) {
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
private fun InfoLinkRow(title: String, glyph: AppGlyph, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(Green50), contentAlignment = Alignment.Center) {
            AppIcon(glyph, Green700, Modifier.size(17.dp), 1.8.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
        }
        AppIcon(AppGlyph.ARROW_RIGHT, Muted, Modifier.size(15.dp), 1.9.dp)
    }
}

@Composable
private fun MeRecordCard(s: AppUiState, plan: PlanEntity?, onReview: () -> Unit, onEditName: () -> Unit, onEditProfile: () -> Unit) {
    val profile = s.profile
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.fillMaxWidth().softShadow(shape, 12.dp).clip(shape)
            .background(Brush.linearGradient(listOf(Green950, Green900, Color(0xFF1D5848)))),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = .04f), size.width * .46f, Offset(size.width * .96f, size.height * .08f))
            drawCircle(Color.White.copy(alpha = .03f), size.width * .32f, Offset(size.width * .88f, size.height * .92f))
        }
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Lime, Sage.copy(alpha = .85f)))),
                    contentAlignment = Alignment.Center,
                ) { AppIcon(AppGlyph.LEAF, Green900, Modifier.size(26.dp), 1.9.dp) }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            s.prefs.displayName.ifBlank { "我的记录" },
                            color = Color.White, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        TinyTag(
                            when { profile == null -> "仅记录"; plan != null -> "计划进行中"; else -> "记录中" },
                            Lime.copy(alpha = .16f), Lime,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (profile == null) "不生成减脂计划，也可以好好记录" else "把每天的小变化，慢慢存起来",
                        color = Color.White.copy(alpha = .68f), fontSize = 12.sp, lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = .09f))
                        .clickable(role = Role.Button, onClick = onEditName)
                        .semantics { contentDescription = "修改称呼" },
                    contentAlignment = Alignment.Center,
                ) { AppIcon(AppGlyph.EDIT, Lime, Modifier.size(19.dp), 1.8.dp) }
            }
            Spacer(Modifier.height(16.dp))
            if (profile != null) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = .07f))
                        .clickable(role = Role.Button, onClick = onEditProfile)
                        .semantics { contentDescription = "修改身体档案与目标" }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DarkCardStat("年龄", "${profile.ageYears} 岁", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(26.dp).background(Color.White.copy(alpha = .12f)))
                    DarkCardStat("身高", "${profile.heightCm.toTrimmed()} cm", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(26.dp).background(Color.White.copy(alpha = .12f)))
                    DarkCardStat("目标体重", "${profile.currentWeightGoalKg.toTrimmed()} kg", Modifier.weight(1f))
                }
                Spacer(Modifier.height(15.dp))
            }
            if (plan != null) {
                val day = (s.today.toEpochDay() - plan.startEpochDay + 1).coerceIn(1, 84)
                val fraction = (day / 84f).coerceIn(0f, 1f)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onReview)
                        .semantics { contentDescription = "查看本周回顾" }.padding(2.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("12 周温和计划", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(7.dp))
                                TinyTag("第 $day 天", Lime.copy(alpha = .16f), Lime)
                            }
                            Spacer(Modifier.height(5.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text("${plan.targetKcal}", color = Lime, fontSize = 29.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                                Text(" kcal / 天", color = Color.White.copy(alpha = .82f), fontSize = 12.sp, modifier = Modifier.padding(bottom = 3.dp))
                                Spacer(Modifier.width(10.dp))
                                Text("蛋白 ${plan.proteinG} g", color = Color.White.copy(alpha = .75f), fontSize = 12.sp, modifier = Modifier.padding(bottom = 3.dp))
                            }
                        }
                        Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = .09f)), contentAlignment = Alignment.Center) {
                            AppIcon(AppGlyph.ARROW_RIGHT, Lime, Modifier.size(18.dp), 1.9.dp)
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .13f))) {
                        if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(50)).background(LimeStrong))
                    }
                    Spacer(Modifier.height(9.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("每周回顾 · 按自己的节奏来", color = Color.White.copy(alpha = .62f), fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text("本周回顾", color = Lime, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(13.dp))
                DarkCardAction("调整身体档案与目标", AppGlyph.SCALE, onEditProfile, Modifier.fillMaxWidth())
            } else {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = .065f))
                        .clickable(role = Role.Button, onClick = onReview).padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(if (profile == null) "先记录，慢慢了解自己" else "你的 12 周计划还在等你", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (profile == null) "这里会一直为你保留每天的小变化。" else "准备好后，从每周回顾开始看看自己的节奏。",
                            color = Color.White.copy(alpha = .66f), fontSize = 12.sp, lineHeight = 17.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = .08f)), contentAlignment = Alignment.Center) {
                        AppIcon(AppGlyph.ARROW_RIGHT, Lime, Modifier.size(18.dp), 1.9.dp)
                    }
                }
                Spacer(Modifier.height(13.dp))
                DarkCardAction(if (profile == null) "填写身体档案" else "调整身体档案与目标", AppGlyph.SCALE, onEditProfile, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun DarkCardStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color.White.copy(alpha = .60f), fontSize = 11.5.sp, lineHeight = 15.sp)
        Spacer(Modifier.height(3.dp))
        Text(value, color = Color.White, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DarkCardAction(label: String, glyph: AppGlyph, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .10f))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        AppIcon(glyph, Lime, Modifier.size(17.dp), 1.8.dp)
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .8.sp, modifier = Modifier.padding(start = 4.dp))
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
