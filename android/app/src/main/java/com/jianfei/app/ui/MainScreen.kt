package com.jianfei.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jianfei.app.data.backup.BackupCodec
import com.jianfei.app.data.local.ExerciseEntryEntity
import com.jianfei.app.data.local.FoodEntryEntity
import com.jianfei.app.data.local.PlanEntity
import com.jianfei.app.data.local.WeightEntryEntity
import com.jianfei.app.domain.model.MealType
import com.jianfei.app.domain.review.RuleCode
import com.jianfei.app.domain.rules.ExerciseCalculator
import com.jianfei.app.domain.rules.EnergyPlanCalculator
import com.jianfei.app.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

enum class MainTab(val label: String) {
    TODAY("今日"), RECORD("记录"), TREND("趋势"), ME("我的"),
}

private data class DeleteRequest(val title: String, val message: String, val onConfirm: () -> Unit)

@Composable
fun MainScreen(s: AppUiState, vm: JianfeiViewModel) {
    var tab by rememberSaveable { mutableStateOf(MainTab.TODAY) }
    var showRecordMenu by rememberSaveable { mutableStateOf(false) }
    var showFood by remember { mutableStateOf(false) }
    var showWeight by remember { mutableStateOf(false) }
    var showExercise by remember { mutableStateOf(false) }
    var showReview by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<DeleteRequest?>(null) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(s.message, s.canUndoWater) {
        val message = s.message ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(message = message, actionLabel = if (s.canUndoWater) "撤回" else null)
        if (result == SnackbarResult.ActionPerformed && s.canUndoWater) vm.undoWater(s.today)
        vm.clearMessage()
    }
    LaunchedEffect(s.plans, s.adjustments, s.loading, s.manualOnly, s.today) { vm.refreshReviewDue() }
    if (showReview) {
        ReviewScreen(s, vm) {
            showReview = false
            tab = MainTab.TODAY
        }
        return
    }
    val plan = s.planFor()
    val entriesToday = s.entries.filter { it.loggedEpochDay == s.today.toEpochDay() }
    val waterToday = s.water.filter { it.epochDay == s.today.toEpochDay() }.sumOf { it.amountMl }
    val exercisesToday = s.exercises.filter { it.loggedEpochDay == s.today.toEpochDay() }
    val openReview = { showReview = true }
    fun requestFoodDelete(id: String) {
        val entry = s.entries.firstOrNull { it.id == id } ?: return
        pendingDelete = DeleteRequest(
            title = "删除这条饮食记录？",
            message = "将删除「${entry.nameSnapshot}」这条记录，今日摄入与营养汇总会随之更新。删除后无法恢复。",
            onConfirm = { vm.deleteFood(id) },
        )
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
    Scaffold(
        containerColor = Bg,
        snackbarHost = { SnackbarHost(snackbar) { data -> Snackbar(data, containerColor = Ink, contentColor = Paper, actionColor = Paper, shape = AppShapes.Compact) } },
        bottomBar = {
            QingheBottomBar(
                tab = tab,
                isAddExpanded = showRecordMenu,
                onTab = { tab = it; showRecordMenu = false },
                onAdd = { showRecordMenu = !showRecordMenu },
            )
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            Box(Modifier.fillMaxSize().then(if (showRecordMenu) Modifier.clearAndSetSemantics {} else Modifier)) {
                when (tab) {
                    MainTab.TODAY -> TodayScreen(s, plan, entriesToday, waterToday, exercisesToday, onFood = { showFood = true }, onWeight = { showWeight = true }, onExercise = { showExercise = true }, onWater = { vm.addWater(s.today, s.prefs.waterServingMl) }, onRecord = { tab = MainTab.RECORD })
                    MainTab.RECORD -> RecordScreen(s, plan, entriesToday, waterToday, exercisesToday, onFood = { showFood = true }, onExercise = { showExercise = true }, onWater = { vm.addWater(s.today, s.prefs.waterServingMl) }, onUndoWater = { vm.undoWater(s.today) }, onDeleteFood = ::requestFoodDelete, onDeleteExercise = ::requestExerciseDelete)
                    MainTab.TREND -> TrendScreen(s, onWeight = { showWeight = true }, onReview = openReview, onDeleteWeight = ::requestWeightDelete)
                    MainTab.ME -> MeScreen(s, plan, vm, onReview = openReview)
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
        }
    }
    if (showFood) AddFoodDialog(s, vm, s.today) { showFood = false }
    if (showWeight) WeightDialog(s, vm, s.today) { showWeight = false }
    if (showExercise) ExerciseDialog(s, vm, s.today) { showExercise = false }
    pendingDelete?.let { request ->
        DeleteConfirmDialog(request.title, request.message, onDismiss = { pendingDelete = null }) {
            request.onConfirm()
            pendingDelete = null
        }
    }
}

@Composable
private fun QingheBottomBar(tab: MainTab, isAddExpanded: Boolean, onTab: (MainTab) -> Unit, onAdd: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(Paper).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line).align(Alignment.TopCenter))
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(MainTab.TODAY, MainTab.RECORD).forEach { item ->
                BottomItem(item, tab == item, { onTab(item) }, Modifier.weight(1f))
            }
            Spacer(Modifier.weight(1f))
            listOf(MainTab.TREND, MainTab.ME).forEach { item ->
                BottomItem(item, tab == item, { onTab(item) }, Modifier.weight(1f))
            }
        }
        val circle = CircleShape
        val rotation by animateFloatAsState(if (isAddExpanded) 45f else 0f, tween(180), label = "addRotation")
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = (-12).dp).size(52.dp).softShadow(circle, 4.dp)
                .clip(circle).background(if (isAddExpanded) Green900 else Green800)
                .clickable(role = Role.Button, onClick = onAdd)
                .semantics { contentDescription = if (isAddExpanded) "收起添加记录菜单" else "添加记录" },
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(AppGlyph.PLUS, Color.White, Modifier.size(24.dp).rotate(rotation), 2.1.dp)
        }
    }
}

@Composable
private fun BottomItem(item: MainTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val glyph = when (item) {
        MainTab.TODAY -> AppGlyph.HOME
        MainTab.RECORD -> AppGlyph.JOURNAL
        MainTab.TREND -> AppGlyph.TREND
        MainTab.ME -> AppGlyph.PERSON
    }
    val tint = if (selected) Green800 else Muted
    Column(
        modifier.fillMaxHeight().selectable(selected = selected, role = Role.Tab, onClick = onClick).padding(top = 8.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIcon(glyph, tint, Modifier.size(22.dp), if (selected) 2.dp else 1.7.dp)
        Spacer(Modifier.height(3.dp))
        Text(item.label, fontSize = 12.sp, lineHeight = 16.sp, color = tint, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun PageHeader(title: String, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.headlineLarge, color = Ink, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
private fun GreetingHeader(name: String, today: LocalDate) {
    val greeting = when (LocalTime.now().hour) { in 5..10 -> "早上好"; in 11..17 -> "下午好"; else -> "晚上好" }
    val weekday = "一二三四五六日"[today.dayOfWeek.value - 1]
    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 0.dp)) {
        Text(
            "${today.monthValue}月${today.dayOfMonth}日 · 周$weekday",
            color = Muted, fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal,
        )
        Spacer(Modifier.height(2.dp))
        Text(if (name.isBlank()) greeting else "$greeting，$name", style = MaterialTheme.typography.headlineMedium, color = Ink, fontSize = 22.sp, lineHeight = 29.sp)
    }
}

@Composable
private fun WeekStrip(s: AppUiState) {
    val start = s.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val todayEpoch = s.today.toEpochDay()
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp)) {
        for (i in 0..6) {
            val day = start.plusDays(i.toLong())
            val epoch = day.toEpochDay()
            val isToday = day == s.today
            val logged = s.entries.any { it.loggedEpochDay == epoch } || s.weights.any { it.epochDay == epoch } || s.water.any { it.epochDay == epoch } || s.exercises.any { it.loggedEpochDay == epoch }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("一二三四五六日"[i].toString(), fontSize = 11.sp, color = if (isToday) Green800 else Muted, fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal)
                Spacer(Modifier.height(2.dp))
                Box(Modifier.height(28.dp), contentAlignment = Alignment.Center) {
                    Text(day.dayOfMonth.toString(), fontSize = 15.sp, fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal, color = if (isToday) Green900 else InkSoft)
                }
                Box(Modifier.height(2.dp).width(if (isToday) 16.dp else 3.dp).clip(CircleShape).background(if (isToday) Green700 else if (logged) Green600.copy(alpha = .7f) else Color.Transparent))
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
    onFood: () -> Unit,
    onWeight: () -> Unit,
    onExercise: () -> Unit,
    onWater: () -> Unit,
    onRecord: () -> Unit,
) {
    val consumed = entries.sumOf { it.kcal }
    val name = s.prefs.displayName
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        GreetingHeader(name, s.today)
        WeekStrip(s)
        if (plan == null) {
            SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, color = Paper, contentPadding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("仅记录模式", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(s.today.cnMonthDay(), color = Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text("不计算热量预算，只记录吃过的食物。", color = InkSoft, fontSize = 15.sp, lineHeight = 24.sp)
                Spacer(Modifier.height(10.dp))
                Text("今天已记录 $consumed 千卡 · ${entries.size} 条", color = Muted, fontSize = 13.sp)
            }
        } else {
            BudgetCard(s, plan, entries, consumed)
        }
        Spacer(Modifier.height(14.dp))
        QuickActionPanel(
            water = water,
            waterGoal = s.prefs.waterGoalMl,
            mealCount = entries.size,
            latestWeight = s.weights.lastOrNull()?.weightKg,
            exerciseCount = exercises.size,
            onFood = onFood,
            onWater = onWater,
            onWeight = onWeight,
            onExercise = onExercise,
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("今天的餐盘", style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.weight(1f))
            Row(
                Modifier.height(48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onRecord).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("全部记录", color = Green700, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(4.dp))
                AppIcon(AppGlyph.ARROW_RIGHT, Green700, Modifier.size(14.dp), 1.8.dp)
            }
        }
        Spacer(Modifier.height(6.dp))
        if (entries.isEmpty()) EmptyMealCard(onFood) else MealList(entries, onAdd = null, onDelete = null, showEmptyMeals = false)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BudgetCard(s: AppUiState, plan: PlanEntity, entries: List<FoodEntryEntity>, consumed: Int) {
    val dayNo = (s.today.toEpochDay() - plan.startEpochDay + 1).coerceIn(1, 84)
    val remaining = (plan.targetKcal - consumed).coerceAtLeast(0)
    val overBy = (consumed - plan.targetKcal).coerceAtLeast(0)
    SoftCard(
        Modifier.fillMaxWidth(), shape = AppShapes.Card, color = Paper,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("今日预算", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(
                if (plan.effectiveFromEpochDay > s.today.toEpochDay()) "新预算明天生效" else "第 $dayNo 天",
                color = Muted, fontSize = 12.sp,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(if (overBy > 0) "超出预算" else "还可摄入", color = Muted, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                formatKcal(if (overBy > 0) overBy else remaining),
                color = if (overBy > 0) Danger else Ink,
                fontSize = 58.sp, lineHeight = 62.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.6).sp,
            )
            Spacer(Modifier.width(8.dp))
            Text("千卡", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 11.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text("已摄入 ${formatKcal(consumed)} 千卡  ·  每日目标 ${formatKcal(plan.targetKcal)} 千卡", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            MacroMeter("蛋白质", entries.sumOf { it.proteinG }, plan.proteinG.toDouble(), Modifier.weight(1f))
            MacroMeter("碳水", entries.sumOf { it.carbsG }, plan.carbsG.toDouble(), Modifier.weight(1f))
            MacroMeter("脂肪", entries.sumOf { it.fatG }, plan.fatG.toDouble(), Modifier.weight(1f))
        }
    }
}

@Composable
private fun MacroMeter(label: String, value: Double, target: Double, modifier: Modifier = Modifier) {
    val fraction = (value / target.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    Column(modifier) {
        Text(label, color = Muted, fontSize = 13.sp, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        Text("${"%.0f".format(Locale.US, value)} / ${target.toInt()} g", color = InkSoft, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(1.5.dp)).background(SurfaceSink)) {
            if (fraction > 0f) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(1.5.dp)).background(Green700))
            }
        }
    }
}

@Composable
private fun QuickActionPanel(
    water: Int,
    waterGoal: Int,
    mealCount: Int,
    latestWeight: Double?,
    exerciseCount: Int,
    onFood: () -> Unit,
    onWater: () -> Unit,
    onWeight: () -> Unit,
    onExercise: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        HairlineDivider()
        Row(Modifier.fillMaxWidth()) {
            QuickActionCell("记一餐", if (mealCount == 0) "还没有记录" else "已记 $mealCount 条", AppGlyph.MEAL, onFood, Modifier.weight(1f))
            QuickActionCell("喝水", "$water / $waterGoal ml", AppGlyph.DROP, onWater, Modifier.weight(1f))
        }
        HairlineDivider()
        Row(Modifier.fillMaxWidth()) {
            QuickActionCell("称体重", latestWeight?.let { "${"%.1f".format(Locale.US, it)} kg" } ?: "还没有记录", AppGlyph.SCALE, onWeight, Modifier.weight(1f))
            QuickActionCell("运动", if (exerciseCount == 0) "还没有记录" else "已记 $exerciseCount 项", AppGlyph.EXERCISE, onExercise, Modifier.weight(1f))
        }
        HairlineDivider()
    }
}

@Composable
private fun QuickActionCell(title: String, value: String, glyph: AppGlyph, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.height(56.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(glyph, Muted, Modifier.size(18.dp), 1.6.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 1)
            Spacer(Modifier.height(1.dp))
            Text(value, color = Muted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EmptyMealCard(onFood: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onFood).padding(vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIcon(AppGlyph.MEAL, Muted, Modifier.size(24.dp), 1.6.dp)
        Spacer(Modifier.height(8.dp))
        Text("还没有饮食记录", color = Ink, fontWeight = FontWeight.Medium, fontSize = 15.sp)
        Spacer(Modifier.height(4.dp))
        Text("记下一餐后会显示在这里。", color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text("＋ 记一餐", color = Green800, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

private data class MealTone(val glyph: AppGlyph, val foreground: Color, val label: String)

private fun toneFor(mealName: String, fallback: String?): MealTone = when (mealName) {
    "BREAKFAST" -> MealTone(AppGlyph.SUN, Green700, "早餐")
    "LUNCH" -> MealTone(AppGlyph.MEAL, Green700, "午餐")
    "DINNER" -> MealTone(AppGlyph.MEAL, Green700, "晚餐")
    else -> MealTone(AppGlyph.APPLE, Green700, fallback ?: "加餐")
}

@Composable
private fun MealList(
    entries: List<FoodEntryEntity>,
    onAdd: (() -> Unit)?,
    onDelete: ((String) -> Unit)?,
    showEmptyMeals: Boolean,
    managing: Boolean = false,
) {
    val grouped = entries.groupBy { it.mealType }
    val groups: List<Pair<String, List<FoodEntryEntity>>> = if (showEmptyMeals) {
        MealType.entries.map { it.name to grouped[it.name].orEmpty() }
    } else {
        grouped.entries.map { it.key to it.value }.sortedBy { pair -> listOf("BREAKFAST", "LUNCH", "DINNER", "SNACK").indexOf(pair.first).let { if (it < 0) 4 else it } }
    }
    if (groups.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        groups.forEachIndexed { index, (mealName, list) ->
            val enumLabel = MealType.entries.firstOrNull { it.name == mealName }?.label
            val tone = toneFor(mealName, enumLabel)
            val label = if (mealName == "BREAKFAST" || mealName == "LUNCH" || mealName == "DINNER") tone.label else enumLabel ?: "加餐"
            if (index > 0) {
                Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp).height(1.dp).background(Hairline))
            }
            if (list.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .then(if (onAdd != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { onAdd() } else Modifier)
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(tone.glyph, Muted, Modifier.size(18.dp), 1.6.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(label, color = InkSoft, fontWeight = FontWeight.Medium, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("未记录", color = Muted, fontSize = 13.sp)
                    if (onAdd != null) {
                        Spacer(Modifier.width(12.dp))
                        Text("＋ 添加", color = Green700, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp)) {
                        AppIcon(tone.glyph, tone.foreground, Modifier.size(18.dp), 1.6.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(label, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("${list.sumOf { it.kcal }} 千卡", color = InkSoft, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    }
                    Column(Modifier.padding(start = 28.dp)) {
                        list.forEach { e ->
                            if (onDelete == null) {
                                MealEntryRow(e, compact = false, onManageDelete = null, showKcal = list.size > 1)
                            } else {
                                key(e.id) {
                                    SwipeRevealDeleteRow(
                                        onDelete = { onDelete(e.id) },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        containerColor = Bg,
                                        enabled = !managing,
                                    ) {
                                        MealEntryRow(e, compact = true, onManageDelete = if (managing) ({ onDelete(e.id) }) else null, showKcal = list.size > 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MealEntryRow(e: FoodEntryEntity, compact: Boolean, onManageDelete: (() -> Unit)?, showKcal: Boolean) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(e.nameSnapshot, color = Ink, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(1.dp))
            Text("${if (e.grams == e.grams.toInt().toDouble()) e.grams.toInt().toString() else "%.1f".format(Locale.US, e.grams)} g${e.portionLabel?.let { " · $it" } ?: ""} · 蛋白 ${"%.1f".format(Locale.US, e.proteinG)} g", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(8.dp))
        if (showKcal) Text("${e.kcal} 千卡", color = InkSoft, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        if (onManageDelete != null) {
            Spacer(Modifier.width(2.dp))
            DangerCompactButton("删除", onClick = onManageDelete)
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
    onFood: () -> Unit,
    onExercise: () -> Unit,
    onWater: () -> Unit,
    onUndoWater: () -> Unit,
    onDeleteFood: (String) -> Unit,
    onDeleteExercise: (String) -> Unit,
) {
    var managingFood by rememberSaveable { mutableStateOf(false) }
    var managingExercise by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(entries.isEmpty()) { if (entries.isEmpty()) managingFood = false }
    LaunchedEffect(exercises.isEmpty()) { if (exercises.isEmpty()) managingExercise = false }
    val consumed = entries.sumOf { it.kcal }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        PageHeader("今日记录")
        IntakeSummary(plan, consumed)
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("今天的餐次", style = MaterialTheme.typography.titleLarge, color = Ink)
                Spacer(Modifier.height(2.dp))
                Text(s.today.cnMonthDay() + " · " + entries.size + " 条记录", color = Muted, fontSize = 12.sp)
            }
            if (entries.isNotEmpty()) ManageToggle(managingFood, onClick = { managingFood = !managingFood })
        }
        Spacer(Modifier.height(4.dp))
        MealList(entries, onAdd = onFood, onDelete = onDeleteFood, showEmptyMeals = true, managing = managingFood)
        Spacer(Modifier.height(22.dp))
        Text("喝水与运动", style = MaterialTheme.typography.titleLarge, color = Ink)
        Spacer(Modifier.height(4.dp))
        Column(Modifier.fillMaxWidth()) {
            HairlineDivider()
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(AppGlyph.DROP, Green700, Modifier.size(20.dp), 1.7.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("饮水", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(1.dp))
                    Text("$water / ${s.prefs.waterGoalMl} ml", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
                if (water > 0) {
                    CompactButton("撤回", onUndoWater)
                    Spacer(Modifier.width(4.dp))
                }
                CompactButton("${s.prefs.waterServingMl} ml", onWater, leadingGlyph = AppGlyph.PLUS, filled = true)
            }
            Spacer(Modifier.height(8.dp))
            val fraction = (water.toFloat() / s.prefs.waterGoalMl).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(SurfaceSink)) {
                if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(Green600))
            }
            Spacer(Modifier.height(10.dp))
            HairlineDivider()
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(AppGlyph.EXERCISE, Green700, Modifier.size(20.dp), 1.7.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("运动", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(1.dp))
                    Text(if (exercises.isEmpty()) "还没有记录" else "已记 ${exercises.size} 项", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
                CompactButton("记一项", onExercise, leadingGlyph = AppGlyph.PLUS)
            }
            if (exercises.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("今日运动", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    ManageToggle(managingExercise, onClick = { managingExercise = !managingExercise })
                }
                exercises.forEach { e ->
                    key(e.id) {
                        SwipeRevealDeleteRow(
                            onDelete = { onDeleteExercise(e.id) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = Bg,
                            enabled = !managingExercise,
                        ) {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(e.nameSnapshot, color = Ink, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp)
                                    Text("${e.durationMin} 分钟 · 估算消耗 ${e.kcalEstimated} 千卡", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                                }
                                if (managingExercise) DangerCompactButton("删除", onClick = { onDeleteExercise(e.id) })
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(AppGlyph.INFO, Muted, Modifier.size(15.dp), 1.6.dp)
                Spacer(Modifier.width(6.dp))
                Text("运动消耗不计入饮食预算。", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            }
            HairlineDivider()
        }
        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun IntakeSummary(plan: PlanEntity?, consumed: Int) {
    val target = plan?.targetKcal
    val remaining = target?.let { (it - consumed).coerceAtLeast(0) } ?: 0
    val overBy = target?.let { (consumed - it).coerceAtLeast(0) } ?: 0
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("今日已摄入", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(1.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        formatKcal(consumed), color = Ink, fontSize = 32.sp, lineHeight = 36.sp,
                        fontWeight = FontWeight.SemiBold, letterSpacing = (-.7).sp,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("千卡", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 5.dp)) {
                if (plan != null && target != null) {
                    Text(
                        when {
                            overBy > 0 -> "超出 $overBy 千卡"
                            remaining == 0 -> "已到每日目标"
                            else -> "还可摄入 $remaining 千卡"
                        },
                        color = if (overBy > 0) Danger else InkSoft, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(1.dp))
                    Text("每日目标 ${formatKcal(target)}", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                } else {
                    Text("仅记录模式", color = InkSoft, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("不设每日预算", color = Muted, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        if (plan != null && target != null && target > 0) {
            val fraction = (consumed.toFloat() / target).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)).background(SurfaceSink)) {
                if (fraction > 0f) {
                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(if (overBy > 0) Danger else Green700))
                }
            }
        }
    }
}

@Composable
private fun TrendScreen(s: AppUiState, onWeight: () -> Unit, onReview: () -> Unit, onDeleteWeight: (String) -> Unit) {
    var rangeDays by rememberSaveable { mutableIntStateOf(30) }
    var managingWeights by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(s.weights.isEmpty()) { if (s.weights.isEmpty()) managingWeights = false }
    val todayEpoch = s.today.toEpochDay()
    val latest = s.weights.lastOrNull()
    val recent = s.weights.filter { it.epochDay in (todayEpoch - 6)..todayEpoch }.map { it.weightKg }
    val prior = s.weights.filter { it.epochDay in (todayEpoch - 13)..(todayEpoch - 7) }.map { it.weightKg }
    val shownWeights = s.weights.filter { it.epochDay in (todayEpoch - rangeDays + 1)..todayEpoch }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        PageHeader("体重趋势", action = { IconCircleButton(AppGlyph.PLUS, "记录体重", onWeight) })
        Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("最新体重" + (latest?.let { " · ${LocalDate.ofEpochDay(it.epochDay).cnMonthDay()}" } ?: ""), color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (recent.isNotEmpty() && prior.isNotEmpty()) {
                    val pct = (recent.average() - prior.average()) / prior.average() * 100
                    Text("较前 7 天 " + (if (pct <= 0) "↓ " else "↑ ") + "${"%.2f".format(Locale.US, abs(pct))}%", color = InkSoft, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(latest?.let { "%.1f".format(Locale.US, it.weightKg) } ?: "—", color = Ink, fontSize = 52.sp, lineHeight = 56.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.4).sp)
                Spacer(Modifier.width(6.dp))
                Text("kg", color = Muted, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 9.dp))
            }
            val trendText = when {
                recent.size >= 4 -> "近 7 天均值 ${"%.2f".format(Locale.US, recent.average())} kg" + if (prior.isNotEmpty()) " · 较前 7 天 ${if (recent.average() - prior.average() > 0) "+" else ""}${"%.2f".format(Locale.US, recent.average() - prior.average())} kg" else ""
                latest == null -> "还没有体重记录。"
                else -> "再记 ${4 - recent.size} 天可查看 7 日均值。"
            }
            Spacer(Modifier.height(4.dp))
            Text(trendText, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(14.dp))
            WeightChart(shownWeights, todayEpoch, rangeDays, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(18.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(Green700))
                Spacer(Modifier.width(5.dp))
                Text("7 日均值", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.width(14.dp))
                Box(Modifier.size(6.dp).clip(CircleShape).background(Tawny))
                Spacer(Modifier.width(5.dp))
                Text("称重记录", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                Text("kg", color = Muted, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        HairlineDivider()
        Row(Modifier.fillMaxWidth()) {
            listOf(7 to "近 7 天", 30 to "近 30 天", 90 to "近 90 天").forEach { (days, label) ->
                val selected = rangeDays == days
                Column(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Tab) { rangeDays = days },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(label, color = if (selected) Ink else Muted, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.width(22.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(if (selected) Green700 else Color.Transparent))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val dietDays = s.entries.filter { it.loggedEpochDay in (todayEpoch - 6)..todayEpoch }.map { it.loggedEpochDay }.distinct().size
        val weightDays = s.weights.filter { it.epochDay in (todayEpoch - 6)..todayEpoch }.map { it.epochDay }.distinct().size
        if (s.reviewDue) {
            Surface(color = ApricotSoft, shape = RoundedCornerShape(10.dp), onClick = onReview, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(AppGlyph.CALENDAR, ApricotInk, Modifier.size(19.dp), 1.7.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("本周回顾可以查看", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(2.dp))
                        Text("根据最近两周的记录，查看计划是否需要调整。", color = ApricotInk, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                    Spacer(Modifier.width(6.dp))
                    AppIcon(AppGlyph.ARROW_RIGHT, ApricotInk, Modifier.size(16.dp), 1.9.dp)
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onReview).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(AppGlyph.CALENDAR, Muted, Modifier.size(18.dp), 1.6.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("每周回顾", color = InkSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(1.dp))
                    Text(
                        "本周已记录 $dietDays 天饮食、$weightDays 天体重。满足连续记录 14 天等条件后，回顾会给出计划调整建议。",
                        color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
                    )
                }
                Spacer(Modifier.width(6.dp))
                AppIcon(AppGlyph.ARROW_RIGHT, Muted, Modifier.size(16.dp), 1.8.dp)
            }
        }
        val goal = s.profile?.currentWeightGoalKg
        if (goal != null) {
            Spacer(Modifier.height(4.dp))
            val copy = if (latest == null) "目标体重 ${"%.1f".format(Locale.US, goal)} kg。"
                else {
                    val diff = latest.weightKg - goal
                    if (diff > 0.05) "目标体重 ${"%.1f".format(Locale.US, goal)} kg，距目标还差 ${"%.1f".format(Locale.US, diff)} kg。"
                    else "已达到目标体重 ${"%.1f".format(Locale.US, goal)} kg。"
                }
            Text(copy, color = Muted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(horizontal = 4.dp))
        }
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("称重记录", style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.weight(1f))
            if (s.weights.isNotEmpty()) {
                Text("共 ${s.weights.size} 次", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.width(4.dp))
                ManageToggle(managingWeights, onClick = { managingWeights = !managingWeights })
            }
        }
        Spacer(Modifier.height(8.dp))
        if (s.weights.isEmpty()) {
            InfoCard("还没有体重记录", "点右上角 + 记录体重。每周 1–3 次、条件相近的读数更适合观察趋势。")
        } else {
            Column(Modifier.fillMaxWidth()) {
                s.weights.takeLast(10).reversed().forEachIndexed { index, w ->
                    if (index > 0) HairlineDivider()
                    key(w.id) {
                        SwipeRevealDeleteRow(
                            onDelete = { onDeleteWeight(w.id) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = Bg,
                            enabled = !managingWeights,
                        ) {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(LocalDate.ofEpochDay(w.epochDay).cnMonthDay(), color = Ink, fontWeight = FontWeight.Normal, fontSize = 15.sp)
                                    if (w.epochDay == todayEpoch) Text("今天", color = Muted, fontSize = 12.sp)
                                }
                                Text("${"%.1f".format(Locale.US, w.weightKg)} kg", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                if (managingWeights) DangerCompactButton("删除", onClick = { onDeleteWeight(w.id) })
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun WeightChart(weights: List<WeightEntryEntity>, todayEpoch: Long, rangeDays: Int, modifier: Modifier) {
    if (weights.isEmpty()) {
        Box(modifier.height(204.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppIcon(AppGlyph.TREND, Muted, Modifier.size(24.dp), 1.7.dp)
                Spacer(Modifier.height(8.dp))
                Text("还没有体重记录", color = InkSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Text("记录后会在这里显示变化趋势。", color = Muted, fontSize = 13.sp)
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
    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(37.dp).height(204.dp), verticalArrangement = Arrangement.SpaceBetween) {
                listOf(hi, (hi + lo) / 2, lo).forEach { v ->
                    Text("%.1f".format(Locale.US, v), color = Muted, fontSize = 12.sp, lineHeight = 12.sp)
                }
            }
            Canvas(Modifier.weight(1f).height(204.dp)) {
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
                    drawPath(path, Green700, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                sorted.forEach { item ->
                    val p = xy(item.epochDay, item.weightKg)
                    drawCircle(Paper, 5.dp.toPx(), p)
                    drawCircle(Paper, 4.6.dp.toPx(), p)
                    drawCircle(Tawny, 2.6.dp.toPx(), p)
                }
                avgSeries.lastOrNull()?.let { last ->
                    val p = xy(last.first, last.second)
                    drawCircle(Paper, 6.4.dp.toPx(), p)
                    drawCircle(Green700, 4.2.dp.toPx(), p)
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(Modifier.fillMaxWidth().padding(start = 37.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val startDate = LocalDate.ofEpochDay(startEpoch)
            val midDate = LocalDate.ofEpochDay((startEpoch + endEpoch) / 2)
            listOf("${startDate.monthValue}/${startDate.dayOfMonth}", "${midDate.monthValue}/${midDate.dayOfMonth}", "今天").forEach {
                Text(it, color = Muted, fontSize = 12.sp)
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
private fun MeScreen(s: AppUiState, plan: PlanEntity?, vm: JianfeiViewModel, onReview: () -> Unit) {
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        PageHeader("我的")
        Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            if (s.prefs.displayName.isNotBlank()) {
                Text(s.prefs.displayName, color = Ink, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
            } else {
                Text("还没有设置称呼", color = Muted, fontSize = 14.sp, lineHeight = 22.sp)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                if (profile == null) "仅记录模式"
                else "${profile.ageYears} 岁 · ${profile.heightCm.toTrimmed()} cm · 目标 ${profile.currentWeightGoalKg.toTrimmed()} kg",
                color = Muted, fontSize = 13.sp, lineHeight = 19.sp,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.height(48.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { editName = true }.padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(AppGlyph.EDIT, Green700, Modifier.size(16.dp), 1.7.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("改称呼", color = Green800, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                if (profile != null) {
                    Spacer(Modifier.width(14.dp))
                    Row(
                        Modifier.height(48.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { editProfile = true }.padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(AppGlyph.SCALE, Green700, Modifier.size(16.dp), 1.7.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("编辑档案与目标", color = Green800, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        if (plan != null) {
            Spacer(Modifier.height(10.dp))
            val day = (s.today.toEpochDay() - plan.startEpochDay + 1).coerceIn(1, 84)
            Surface(color = Green50, shape = RoundedCornerShape(14.dp), onClick = onReview, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 17.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("12 周计划", color = Green800, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        AppIcon(AppGlyph.ARROW_RIGHT, Green800, Modifier.size(17.dp), 1.8.dp)
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("第", color = InkSoft, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 6.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("$day", color = Ink, fontSize = 46.sp, lineHeight = 52.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp)
                        Spacer(Modifier.width(5.dp))
                        Text("天 / 84", color = InkSoft, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 7.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    val fraction = (day / 84f).coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = .72f))) {
                        if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(Green700))
                    }
                    Spacer(Modifier.height(15.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("每日热量目标", color = Muted, fontSize = 12.sp)
                            Spacer(Modifier.height(2.dp))
                            Text("${plan.targetKcal} 千卡", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(Modifier.width(1.dp).height(32.dp).background(Green700.copy(alpha = .16f)))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text("每日蛋白目标", color = Muted, fontSize = 12.sp)
                            Spacer(Modifier.height(2.dp))
                            Text("${plan.proteinG} g", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Green700.copy(alpha = .13f)))
                    Spacer(Modifier.height(13.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("本周回顾", color = InkSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text("查看本周回顾", color = Green800, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(4.dp))
                        AppIcon(AppGlyph.ARROW_RIGHT, Green800, Modifier.size(14.dp), 1.9.dp)
                    }
                }
            }
        } else {
            Spacer(Modifier.height(20.dp))
            Text("当前为仅记录模式", color = InkSoft, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text("可以记录饮食、饮水、运动和体重；如需减脂计划，请先完成健康筛查。", color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
        }
        Spacer(Modifier.height(24.dp))
        SectionLabel("提醒")
        Spacer(Modifier.height(4.dp))
        Column(Modifier.fillMaxWidth()) {
            ReminderRow("早餐", AppGlyph.SUN, s.prefs.breakfastEnabled, s.prefs.breakfastMinutes, { if (it) enableReminder("BREAKFAST") else vm.saveReminder("BREAKFAST", false, s.prefs.breakfastMinutes) }, { timeKind = "BREAKFAST" })
            HairlineDivider()
            ReminderRow("午餐", AppGlyph.MEAL, s.prefs.lunchEnabled, s.prefs.lunchMinutes, { if (it) enableReminder("LUNCH") else vm.saveReminder("LUNCH", false, s.prefs.lunchMinutes) }, { timeKind = "LUNCH" })
            HairlineDivider()
            ReminderRow("晚餐", AppGlyph.MEAL, s.prefs.dinnerEnabled, s.prefs.dinnerMinutes, { if (it) enableReminder("DINNER") else vm.saveReminder("DINNER", false, s.prefs.dinnerMinutes) }, { timeKind = "DINNER" })
            HairlineDivider()
            ReminderRow("称重", AppGlyph.SCALE, s.prefs.weightEnabled, s.prefs.weightMinutes, { if (it) enableReminder("WEIGHT") else vm.saveReminder("WEIGHT", false, s.prefs.weightMinutes) }, { timeKind = "WEIGHT" })
            HairlineDivider()
            ReminderRow("喝水", AppGlyph.DROP, s.prefs.waterEnabled, s.prefs.waterMinutes, { if (it) enableReminder("WATER") else vm.saveReminder("WATER", false, s.prefs.waterMinutes) }, { timeKind = "WATER" })
            HairlineDivider()
            ReminderRow("周回顾", AppGlyph.CALENDAR, s.prefs.weeklyReviewEnabled, null, { if (it) enableReminder("WEEKLY") else vm.saveWeeklyReview(false) }, null)
        }
        Spacer(Modifier.height(12.dp))
        Text("提醒只在本机安排，省电模式下可能延迟。默认关闭，每天最多 4 个，22:00–08:00 不提醒。", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
        Spacer(Modifier.height(24.dp))
        SectionLabel("日常目标")
        Spacer(Modifier.height(10.dp))
        var waterGoal by remember(s.prefs.waterGoalMl) { mutableStateOf(s.prefs.waterGoalMl.toString()) }
        var stepGoal by remember(s.prefs.stepGoal) { mutableStateOf(s.prefs.stepGoal.toString()) }
        Column(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QingheField(waterGoal, { waterGoal = it.filter(Char::isDigit).take(4) }, "饮水 ml", Modifier.weight(1f), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                QingheField(stepGoal, { stepGoal = it.filter(Char::isDigit).take(5) }, "每日步数", Modifier.weight(1f), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
            }
            Spacer(Modifier.height(2.dp))
            SecondaryButton("保存目标", onClick = { vm.saveGoals(waterGoal.toIntOrNull() ?: s.prefs.waterGoalMl, stepGoal.toIntOrNull() ?: s.prefs.stepGoal) }, leadingGlyph = AppGlyph.CHECK)
        }
        Spacer(Modifier.height(24.dp))
        SectionLabel("数据与隐私")
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth()) {
            Text("备份与恢复", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(Modifier.height(5.dp))
            Text("备份包含档案、计划、记录与设置。恢复前会校验文件并显示内容摘要。", color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PrimaryButton("导出备份", onClick = { exportLauncher.launch(vm.suggestedBackupFileName()) }, modifier = Modifier.weight(1f), enabled = !s.backupBusy && !s.loading, trailingArrow = false, leadingGlyph = AppGlyph.EXPORT)
                SecondaryButton("从备份恢复", onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, modifier = Modifier.weight(1f), enabled = !s.backupBusy && !s.loading, leadingGlyph = AppGlyph.IMPORT)
            }
            if (s.backupBusy) { Spacer(Modifier.height(8.dp)); Text("正在处理备份，请稍候…", color = Muted, fontSize = 13.sp) }
            Spacer(Modifier.height(22.dp))
            Text("只保存在这台手机", color = InkSoft, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text("当前版本不联网、无账号。记录、档案和设置只存在本机应用数据库；卸载或清除数据后将无法找回。", color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) { clearAsk = true }.padding(horizontal = 2.dp),
                contentAlignment = Alignment.CenterStart,
            ) { Text("清空全部本地数据", color = Danger, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
            Spacer(Modifier.height(4.dp))
            Text("当前内置食物为演示数据，营养值未经正式来源核验，不能代替权威食物成分表。", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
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
        text = { Text("所有饮食、运动、体重、档案与设置都会从这台设备删除，无法撤销。", color = InkSoft) },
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
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp))
}

@Composable
private fun HairlineDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
}

@Composable
private fun ReminderRow(label: String, glyph: AppGlyph, enabled: Boolean, minutes: Int?, onToggle: (Boolean) -> Unit, onTime: (() -> Unit)?) {
    val description = when (label) {
        "早餐" -> "记录早餐的提醒时间"
        "午餐" -> "记录午餐的提醒时间"
        "晚餐" -> "记录晚餐的提醒时间"
        "称重" -> "按设定时间提醒称重"
        "喝水" -> "按设定时间提醒喝水"
        else -> "每 14 天提醒查看本周回顾"
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(glyph, if (enabled) Green700 else Faint, Modifier.size(20.dp), 1.7.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Ink, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                if (minutes != null) {
                    Spacer(Modifier.width(7.dp))
                    Box(
                        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clip(RoundedCornerShape(8.dp)).background(if (enabled) Green50 else SurfaceSoft)
                            .clickable(enabled = onTime != null, role = Role.Button) { onTime?.invoke() }.padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(minutesToClock(minutes), color = if (enabled) Green800 else Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(description, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(6.dp))
        Switch(
            checked = enabled, onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = Green700,
                uncheckedThumbColor = Color.White, uncheckedTrackColor = Color(0xFFD8D1C3), uncheckedBorderColor = Line,
            ),
        )
    }
}

private fun Double.toTrimmed(): String = if (this == toLong().toDouble()) toLong().toString() else "%.1f".format(Locale.US, this)
