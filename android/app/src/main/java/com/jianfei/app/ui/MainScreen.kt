package com.jianfei.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.jianfei.app.data.local.ExerciseCatalogEntity
import com.jianfei.app.data.local.FoodEntryEntity
import com.jianfei.app.data.local.FoodWithPortions
import com.jianfei.app.data.local.PlanEntity
import com.jianfei.app.data.backup.BackupCodec
import com.jianfei.app.domain.model.ActivityLevel
import com.jianfei.app.domain.model.EnergySex
import com.jianfei.app.domain.model.ExerciseIntensity
import com.jianfei.app.domain.model.PlanInput
import com.jianfei.app.domain.model.PlanOutcome
import com.jianfei.app.domain.review.RuleCode
import com.jianfei.app.domain.reminder.ReminderSchedule
import com.jianfei.app.domain.rules.ExerciseCalculator
import com.jianfei.app.domain.rules.EnergyPlanCalculator
import com.jianfei.app.domain.rules.WeightTrendCalculator
import com.jianfei.app.ui.theme.*
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

enum class MainTab(val label: String, val icon: ImageVector) {
    TODAY("今日", Icons.Default.Home), DIET("饮食", Icons.Default.Favorite), TREND("趋势", Icons.Default.Star), ME("我的", Icons.Default.Person),
}

@Composable
fun MainScreen(s: AppUiState, vm: JianfeiViewModel) {
    var tab by rememberSaveable { mutableStateOf(MainTab.TODAY) }
    var showFood by remember { mutableStateOf(false) }
    var showWeight by remember { mutableStateOf(false) }
    var showExercise by remember { mutableStateOf(false) }
    var showReview by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(s.message) { s.message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }
    val plan = s.planFor()
    val entriesToday = s.entries.filter { it.loggedEpochDay == s.today.toEpochDay() }
    val waterToday = s.water.filter { it.epochDay == s.today.toEpochDay() }.sumOf { it.amountMl }
    val exercisesToday = s.exercises.filter { it.loggedEpochDay == s.today.toEpochDay() }
    Scaffold(
        containerColor = Cream,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { QingheBottomBar(tab, onTab = { tab = it }, onAdd = { showFood = true }) },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                MainTab.TODAY -> TodayScreen(s, plan, entriesToday, waterToday, exercisesToday, onFood = { showFood = true }, onWeight = { showWeight = true }, onExercise = { showExercise = true }, onWater = { vm.addWater(s.today, s.prefs.waterServingMl) }, onDiet = { tab = MainTab.DIET })
                MainTab.DIET -> DietScreen(s, plan, entriesToday, waterToday, exercisesToday, onFood = { showFood = true }, onExercise = { showExercise = true }, onWater = { vm.addWater(s.today, s.prefs.waterServingMl) }, onUndoWater = { vm.undoWater(s.today) }, onDeleteFood = { vm.deleteFood(it) }, onDeleteExercise = { vm.deleteExercise(it) })
                MainTab.TREND -> TrendScreen(s, plan, vm, onWeight = { showWeight = true })
                MainTab.ME -> MeScreen(s, plan, vm, onReview = { vm.evaluateReview(); showReview = true }, onWeight = { showWeight = true })
            }
        }
    }
    if (showFood) AddFoodDialog(s, vm, s.today) { showFood = false }
    if (showWeight) WeightDialog(s, vm, s.today) { showWeight = false }
    if (showExercise) ExerciseDialog(s, vm, s.today) { showExercise = false }
    if (showReview && s.reviewAdvice != null) ReviewDialog(s, vm) { showReview = false }
}

@Composable
private fun QingheBottomBar(tab: MainTab, onTab: (MainTab) -> Unit, onAdd: () -> Unit) {
    Surface(color = Paper, tonalElevation = 2.dp, shadowElevation = 8.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(70.dp), verticalAlignment = Alignment.CenterVertically) {
            val tabs = listOf(MainTab.TODAY, MainTab.DIET)
            tabs.forEach { item -> BottomItem(item, tab == item, { onTab(item) }, Modifier.weight(1f)) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Surface(onClick = onAdd, shape = CircleShape, color = Pine, shadowElevation = 6.dp, modifier = Modifier.size(54.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, "记一餐", tint = Color.White, modifier = Modifier.size(28.dp)) }
                }
            }
            listOf(MainTab.TREND, MainTab.ME).forEach { item -> BottomItem(item, tab == item, { onTab(item) }, Modifier.weight(1f)) }
        }
    }
}
@Composable
private fun BottomItem(item: MainTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Column(modifier.clickable(onClick = onClick).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(item.icon, item.label, tint = if (selected) Pine else Muted, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(2.dp)); Text(item.label, fontSize = 12.sp, color = if (selected) Pine else Muted, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun PageHeader(kicker: String, title: String, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(kicker, color = Muted, style = MaterialTheme.typography.bodySmall); Text(title, style = MaterialTheme.typography.headlineLarge) }
        action?.invoke()
    }
}

@Composable
private fun RoundAdd(onClick: () -> Unit, label: String) {
    Surface(onClick = onClick, shape = CircleShape, color = Pine, modifier = Modifier.size(48.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, label, tint = Color.White) } }
}

@Composable
private fun TodayScreen(s: AppUiState, plan: PlanEntity?, entries: List<FoodEntryEntity>, water: Int, exercises: List<com.jianfei.app.data.local.ExerciseEntryEntity>, onFood: () -> Unit, onWeight: () -> Unit, onExercise: () -> Unit, onWater: () -> Unit, onDiet: () -> Unit) {
    val consumed = entries.sumOf { it.kcal }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        PageHeader(if (s.profile == null) "${s.today.cnMonthDay()} · 只记录，也很好" else "你好，${s.prefs.displayName.ifBlank { "小禾" }} · ${s.today.cnMonthDay()}", "今天，也好好吃饭。")
        if (plan == null) {
            Surface(color = PineDeep, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(24.dp)) {
                    Text("仅记录模式", color = Sage, style = MaterialTheme.typography.labelLarge); Spacer(Modifier.height(8.dp))
                    Text("不计算缺口，\n只把吃过的、身体的感受记下来。", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp)); Text("今天已记录 $consumed kcal · ${entries.size} 条", color = Color.White.copy(.72f))
                }
            }
        } else {
            val dayNo = (s.today.toEpochDay() - plan.startEpochDay + 1).coerceIn(1, 84)
            Surface(color = PineDeep, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("今日餐盘预算", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); Surface(color = Leaf.copy(.75f), shape = RoundedCornerShape(50)) { Text("第 $dayNo / 84 天", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) } }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CalorieRing(consumed, plan.targetKcal)
                        Spacer(Modifier.width(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (plan.effectiveFromEpochDay > s.today.toEpochDay()) "明天生效的新预算" else "还可以吃", color = Color.White.copy(.65f), fontSize = 13.sp)
                            Row(verticalAlignment = Alignment.Bottom) { Text(formatKcal((plan.targetKcal - consumed).coerceAtLeast(0)), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.width(6.dp)); Text("千卡", color = Color.White.copy(.65f), modifier = Modifier.padding(bottom = 6.dp)) }
                            Text("已摄入 $consumed / ${plan.targetKcal}", color = Color.White.copy(.65f), fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp)); Text(if (consumed > plan.targetKcal) "超出预算也没关系，下一餐慢慢来。" else "缺口留给明天，不用吃得太满。", color = Sage, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    MacroBar("蛋白质", entries.sumOf { it.proteinG }, plan.proteinG.toDouble(), Color(0xFFB8DCC1), Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp)); MacroBar("碳水", entries.sumOf { it.carbsG }, plan.carbsG.toDouble(), Color(0xFFF3D48B), Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp)); MacroBar("脂肪", entries.sumOf { it.fatG }, plan.fatG.toDouble(), Color(0xFFF0AF92), Modifier.fillMaxWidth())
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickCard("记一餐", "搜食物", Pine, onFood, Modifier.weight(1f))
            QuickCard("喝杯水", "${water} / ${s.prefs.waterGoalMl} ml", Color(0xFF3A6D86), onWater, Modifier.weight(1f))
            QuickCard("称体重", s.weights.lastOrNull()?.let { "${"%.1f".format(Locale.US, it.weightKg)} kg" } ?: "还没记录", Clay, onWeight, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Surface(onClick = onExercise, color = Mist, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("今天动一动了吗？", fontWeight = FontWeight.SemiBold); Text("记下散步、拉伸或训练；运动消耗不会加回餐盘预算。", color = Muted, fontSize = 12.sp) }; Text("＋ 记录", color = Pine, fontWeight = FontWeight.SemiBold) }
        }
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) { Text("今天的餐盘", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f)); TextButton(onClick = onDiet) { Text("饮食日记 →", color = Pine) } }
        if (entries.isEmpty()) EmptyMealCard(onFood) else MealList(entries, s, onDelete = null)
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun CalorieRing(consumed: Int, target: Int) {
    val fraction = (consumed.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(Color.White.copy(.15f), 0f, 360f, false, style = Stroke(width = 12.dp.toPx()))
            drawArc(Sage, -90f, 360f * fraction, false, style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("已摄入", color = Color.White.copy(.65f), fontSize = 12.sp); Text(formatKcal(consumed), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold); Text("千卡", color = Color.White.copy(.65f), fontSize = 12.sp) }
    }
}
@Composable
private fun MacroBar(label: String, value: Double, target: Double, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row { Text("$label ${"%.1f".format(Locale.US, value)} / ${target.toInt()} g", color = Color.White.copy(.82f), fontSize = 12.sp, modifier = Modifier.weight(1f)) }
        Spacer(Modifier.height(4.dp)); LinearProgressIndicator(progress = { (value / target.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)), color = color, trackColor = Color.White.copy(.13f), strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {})
    }
}
@Composable
private fun QuickCard(title: String, sub: String, tint: Color, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, color = Paper, shape = RoundedCornerShape(20.dp), modifier = modifier) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 14.dp)) { Box(Modifier.size(32.dp).clip(CircleShape).background(tint.copy(.13f)), contentAlignment = Alignment.Center) { Text(title.take(1), color = tint, fontWeight = FontWeight.Bold) }; Spacer(Modifier.height(8.dp)); Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Text(sub, color = Muted, fontSize = 11.sp, maxLines = 1) }
    }
}
@Composable
private fun EmptyMealCard(onFood: () -> Unit) {
    Surface(onClick = onFood, color = Paper, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text("餐盘还是空的", fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(4.dp)); Text("记下第一餐，从熟悉的家常味道开始。", color = Muted, fontSize = 13.sp); Spacer(Modifier.height(10.dp)); Text("＋ 记一餐", color = Pine, fontWeight = FontWeight.SemiBold) }
    }
}
@Composable
private fun MealList(entries: List<FoodEntryEntity>, s: AppUiState, onDelete: ((String) -> Unit)?) {
    entries.groupBy { it.mealType }.forEach { (meal, list) ->
        val label = com.jianfei.app.domain.model.MealType.entries.firstOrNull { it.name == meal }?.label ?: "加餐"
        Surface(color = Paper, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(label, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Text("${list.sumOf { it.kcal }} kcal", color = Muted, fontSize = 13.sp) }
                Spacer(Modifier.height(8.dp))
                list.forEach { e ->
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(e.nameSnapshot, fontWeight = FontWeight.Medium); Text("${if (e.grams == e.grams.toInt().toDouble()) e.grams.toInt() else e.grams} g${e.portionLabel?.let { " · $it" } ?: ""} · 蛋白 ${"%.1f".format(Locale.US, e.proteinG)} g", color = Muted, fontSize = 12.sp) }
                        Text("${e.kcal} kcal", fontSize = 13.sp)
                        if (onDelete != null) IconButton(onClick = { onDelete(e.id) }, modifier = Modifier.size(36.dp)) { Icon(Icons.Default.Delete, "删除", tint = Muted, modifier = Modifier.size(18.dp)) }
                    }
                }
                if (onDelete == null && list.size == 1 && s.entries.size > 1) Spacer(Modifier.height(1.dp))
            }
        }
    }
}

@Composable
private fun DietScreen(s: AppUiState, plan: PlanEntity?, entries: List<FoodEntryEntity>, water: Int, exercises: List<com.jianfei.app.data.local.ExerciseEntryEntity>, onFood: () -> Unit, onExercise: () -> Unit, onWater: () -> Unit, onUndoWater: () -> Unit, onDeleteFood: (String) -> Unit, onDeleteExercise: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        PageHeader("${s.today.cnMonthDay()} · 饮食日记", "今天的每一口", action = { RoundAdd(onFood, "记一餐") })
        val consumed = entries.sumOf { it.kcal }
        Surface(color = Paper, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.Bottom) { Text(formatKcal(consumed), style = MaterialTheme.typography.headlineLarge, color = Pine); Spacer(Modifier.width(6.dp)); Text("kcal 已摄入", color = Muted, modifier = Modifier.padding(bottom = 4.dp)) }
                if (plan != null) { Spacer(Modifier.height(4.dp)); Text(if (consumed <= plan.targetKcal) "距离今日预算还有 ${plan.targetKcal - consumed} kcal。" else "今天比预算多了 ${consumed - plan.targetKcal} kcal，不需要补偿性节食。", color = Muted, style = MaterialTheme.typography.bodyMedium) }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MacroChip("蛋白质", entries.sumOf { it.proteinG }, plan?.proteinG, Modifier.weight(1f)); MacroChip("碳水", entries.sumOf { it.carbsG }, plan?.carbsG, Modifier.weight(1f)); MacroChip("脂肪", entries.sumOf { it.fatG }, plan?.fatG, Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        if (entries.isEmpty()) EmptyMealCard(onFood) else MealList(entries, s, onDeleteFood)
        Spacer(Modifier.height(16.dp)); Text("喝水与运动", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Surface(color = Paper, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("饮水", fontWeight = FontWeight.SemiBold); Text("$water / ${s.prefs.waterGoalMl} ml", color = Muted, fontSize = 13.sp) }; TextButton(onClick = onUndoWater) { Text("撤回一杯") }; Button(onClick = onWater, shape = RoundedCornerShape(50), contentPadding = PaddingValues(horizontal = 14.dp)) { Text("+${s.prefs.waterServingMl} ml") } }
                LinearProgressIndicator(progress = { (water.toFloat() / s.prefs.waterGoalMl).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)), color = Color(0xFF3A6D86), trackColor = Mist, strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {})
            }
        }
        Spacer(Modifier.height(10.dp))
        Surface(color = Paper, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text("运动记录", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); TextButton(onClick = onExercise) { Text("＋ 记运动") } }
                if (exercises.isEmpty()) Text("今天还没有运动记录，按自己的节奏来。", color = Muted, fontSize = 13.sp)
                exercises.forEach { e -> Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(e.nameSnapshot, fontWeight = FontWeight.Medium); Text("${e.durationMin} 分钟 · 估算消耗 ${e.kcalEstimated} kcal", color = Muted, fontSize = 12.sp) }; IconButton(onClick = { onDeleteExercise(e.id) }, modifier = Modifier.size(36.dp)) { Icon(Icons.Default.Delete, "删除", tint = Muted, modifier = Modifier.size(18.dp)) } } }
                Text("运动消耗仅作估算，不会增加今日餐盘预算。", color = Muted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}
@Composable
private fun MacroChip(label: String, value: Double, target: Int?, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.Start) { Text(label, color = Muted, fontSize = 11.sp); Text("${"%.0f".format(Locale.US, value)}${target?.let { " / $it" } ?: ""} g", fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
}

@Composable
private fun TrendScreen(s: AppUiState, plan: PlanEntity?, vm: JianfeiViewModel, onWeight: () -> Unit) {
    val todayEpoch = s.today.toEpochDay()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        PageHeader("身体的变化，不只看一天", "体重趋势", action = { RoundAdd(onWeight, "记录体重") })
        val latest = s.weights.lastOrNull()
        Surface(color = Paper, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("最新体重", color = Muted, fontSize = 12.sp)
                Row(verticalAlignment = Alignment.Bottom) { Text(latest?.let { "%.1f".format(Locale.US, it.weightKg) } ?: "—", style = MaterialTheme.typography.headlineLarge, fontSize = 40.sp); Spacer(Modifier.width(6.dp)); Text("kg", color = Muted, modifier = Modifier.padding(bottom = 5.dp)) }
                val today = s.today; val end = today.toEpochDay(); val recent = s.weights.filter { it.epochDay in (end - 6)..end }.map { it.weightKg }; val prior = s.weights.filter { it.epochDay in (end - 13)..(end - 7) }.map { it.weightKg }
                val trendText = when { recent.size >= 4 -> "近 7 天均值 ${"%.2f".format(Locale.US, recent.average())} kg"; latest == null -> "还没有记录。第一次称重就是起点，不必和别人比较。"; else -> "记录满 4 天后会显示 7 日均值，单日波动不代表白努力。" }
                Spacer(Modifier.height(4.dp)); Text(trendText, color = Muted, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(14.dp))
                WeightChart(s.weights.takeLast(30), Modifier.fillMaxWidth().height(170.dp))
                if (recent.isNotEmpty() && prior.isNotEmpty()) { Spacer(Modifier.height(8.dp)); val diff = recent.average() - prior.average(); Text("较前 7 天均值 ${if (diff > 0) "+" else ""}${"%.2f".format(Locale.US, diff)} kg。${if (abs(diff) < 0.1) "方向比速度更重要。" else "慢慢来，不用追快。"}", color = Muted, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(14.dp))
        Surface(color = PineDeep, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("再给数据一点时间", color = Color.White, style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(6.dp))
                Text("至少连续记录 14 天，并在最近两周有足够的饮食与称重记录，每周回顾才会给出调整建议。", color = Color.White.copy(.76f), style = MaterialTheme.typography.bodyMedium)
                val dietDaysThisWeek = s.entries.filter { it.loggedEpochDay in (todayEpoch - 6)..todayEpoch }.map { it.loggedEpochDay }.distinct().size
                val weightDaysThisWeek = s.weights.filter { it.epochDay in (todayEpoch - 6)..todayEpoch }.map { it.epochDay }.distinct().size
                Spacer(Modifier.height(10.dp)); Text("本周已记录 $dietDaysThisWeek 天饮食 · $weightDaysThisWeek 天体重", color = Sage, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(20.dp)); Text("记录明细", style = MaterialTheme.typography.titleLarge)
        if (s.weights.isEmpty()) InfoCard("还没有体重记录", "点右上角 + 记下晨起体重。每周 1–3 次、相近条件下的读数，比每天盯着数字更有参考意义。")
        s.weights.takeLast(10).reversed().forEach { w ->
            Surface(color = Paper, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(LocalDate.ofEpochDay(w.epochDay).cnMonthDay(), fontWeight = FontWeight.Medium); Text(if (w.epochDay == s.today.toEpochDay()) "今天" else "手动记录", color = Muted, fontSize = 12.sp) }; Text("${"%.1f".format(Locale.US, w.weightKg)} kg", fontWeight = FontWeight.SemiBold); IconButton(onClick = { vm.deleteWeight(w.id) }, modifier = Modifier.size(36.dp)) { Icon(Icons.Default.Delete, "删除体重", tint = Muted, modifier = Modifier.size(18.dp)) } }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}
@Composable
private fun WeightChart(weights: List<com.jianfei.app.data.local.WeightEntryEntity>, modifier: Modifier) {
    Canvas(modifier) {
        if (weights.isEmpty()) return@Canvas
        val min = weights.minOf { it.weightKg }; val max = weights.maxOf { it.weightKg }
        val span = (max - min).coerceAtLeast(0.6)
        val left = 12.dp.toPx(); val top = 14.dp.toPx(); val bottom = size.height - 12.dp.toPx(); val right = size.width - 12.dp.toPx()
        for (i in 0..2) { val y = top + (bottom - top) * i / 2f; drawLine(Line.copy(.65f), Offset(left, y), Offset(right, y), strokeWidth = 1.dp.toPx()) }
        val pts = weights.mapIndexed { i, w -> Offset(if (weights.size == 1) left + (right - left) / 2 else left + (right - left) * i / (weights.size - 1), bottom - ((w.weightKg - min + (span - (max - min)) / 2) / span).toFloat() * (bottom - top)) }
        if (pts.size > 1) { val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }; drawPath(path, Pine, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)) }
        pts.forEach { p -> drawCircle(Mist, 6.dp.toPx(), p); drawCircle(Pine, 3.5.dp.toPx(), p) }
    }
}

@Composable
private fun MeScreen(s: AppUiState, plan: PlanEntity?, vm: JianfeiViewModel, onReview: () -> Unit, onWeight: () -> Unit) {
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
        PageHeader("我的节奏", "个人中心")
        Surface(color = Paper, shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = Sage, modifier = Modifier.size(54.dp)) { Box(contentAlignment = Alignment.Center) { Text("禾", color = Pine, fontWeight = FontWeight.Bold, fontSize = 20.sp) } }
                    Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(s.prefs.displayName.ifBlank { "小禾" }, style = MaterialTheme.typography.titleLarge); Text(if (profile == null) "仅记录模式" else "${profile.ageYears} 岁 · ${profile.heightCm.toInt()} cm · 目标 ${profile.currentWeightGoalKg} kg", color = Muted, fontSize = 13.sp) }
                    TextButton(onClick = { editName = true }) { Text("改称呼") }
                }
                if (profile != null) { Spacer(Modifier.height(10.dp)); OutlinedButton(onClick = { editProfile = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("调整身体档案与目标") } }
            }
        }
        if (plan != null) {
            Spacer(Modifier.height(12.dp))
            Surface(color = PineDeep, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    val day = (s.today.toEpochDay() - plan.startEpochDay + 1).coerceIn(1, 84)
                    Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("第 $day 天 · 12 周计划", color = Sage, fontSize = 12.sp); Text("${plan.targetKcal} kcal / 天 · 蛋白 ${plan.proteinG} g", color = Color.White, style = MaterialTheme.typography.titleMedium) }; TextButton(onClick = onReview) { Text("本周回顾 →", color = Sage) } }
                    LinearProgressIndicator(progress = { day / 84f }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)), color = Sage, trackColor = Color.White.copy(.15f), strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {})
                    Spacer(Modifier.height(10.dp)); Text("目标 ${profile?.currentWeightGoalKg ?: "—"} kg · 预计每周约 ${"%.2f".format(Locale.US, plan.deficitKcal * 7 / 7700)} kg。估算不保证实际结果。", color = Color.White.copy(.7f), fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(20.dp)); Text("提醒", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(8.dp))
        Surface(color = Paper, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                ReminderRow("早餐", s.prefs.breakfastEnabled, s.prefs.breakfastMinutes, { if (it) enableReminder("BREAKFAST") else vm.saveReminder("BREAKFAST", false, s.prefs.breakfastMinutes) }, { timeKind = "BREAKFAST" })
                HorizontalDivider(color = Line); ReminderRow("午餐", s.prefs.lunchEnabled, s.prefs.lunchMinutes, { if (it) enableReminder("LUNCH") else vm.saveReminder("LUNCH", false, s.prefs.lunchMinutes) }, { timeKind = "LUNCH" })
                HorizontalDivider(color = Line); ReminderRow("晚餐", s.prefs.dinnerEnabled, s.prefs.dinnerMinutes, { if (it) enableReminder("DINNER") else vm.saveReminder("DINNER", false, s.prefs.dinnerMinutes) }, { timeKind = "DINNER" })
                HorizontalDivider(color = Line); ReminderRow("称重", s.prefs.weightEnabled, s.prefs.weightMinutes, { if (it) enableReminder("WEIGHT") else vm.saveReminder("WEIGHT", false, s.prefs.weightMinutes) }, { timeKind = "WEIGHT" })
                HorizontalDivider(color = Line); ReminderRow("喝水", s.prefs.waterEnabled, s.prefs.waterMinutes, { if (it) enableReminder("WATER") else vm.saveReminder("WATER", false, s.prefs.waterMinutes) }, { timeKind = "WATER" })
                HorizontalDivider(color = Line)
                Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("回顾提醒", fontWeight = FontWeight.Medium); Text("每 14 天邀请你看一次本周回顾", color = Muted, fontSize = 12.sp) }; Switch(checked = s.prefs.weeklyReviewEnabled, onCheckedChange = { if (it) enableReminder("WEEKLY") else vm.saveWeeklyReview(false) }) }
                Text("提醒由系统在本机调度，省电模式下可能有延迟。首次默认关闭，每天最多 4 个，22:00–08:00 不安排提醒。", color = Muted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(20.dp)); Text("日常目标", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(8.dp))
        var waterGoal by remember(s.prefs.waterGoalMl) { mutableStateOf(s.prefs.waterGoalMl.toString()) }
        var stepGoal by remember(s.prefs.stepGoal) { mutableStateOf(s.prefs.stepGoal.toString()) }
        Surface(color = Paper, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { OutlinedTextField(waterGoal, { waterGoal = it.filter(Char::isDigit).take(4) }, label = { Text("饮水 ml") }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(14.dp)); OutlinedTextField(stepGoal, { stepGoal = it.filter(Char::isDigit).take(5) }, label = { Text("步数") }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(14.dp)) }
                Spacer(Modifier.height(8.dp)); OutlinedButton(onClick = { vm.saveGoals(waterGoal.toIntOrNull() ?: s.prefs.waterGoalMl, stepGoal.toIntOrNull() ?: s.prefs.stepGoal) }, shape = RoundedCornerShape(14.dp)) { Text("保存目标") }
            }
        }
        Spacer(Modifier.height(20.dp)); Text("数据与隐私", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(8.dp))
        Surface(color = Paper, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("备份与恢复", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("导出的完整备份包含档案、计划、记录与设置；恢复前会校验文件并显示内容摘要。请把备份文件像健康记录一样妥善保管。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { exportLauncher.launch(vm.suggestedBackupFileName()) }, enabled = !s.backupBusy && !s.loading, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Text("导出备份") }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, enabled = !s.backupBusy && !s.loading, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Text("从备份恢复") }
                }
                if (s.backupBusy) { Spacer(Modifier.height(8.dp)); Text("正在处理备份，请稍候…", color = Muted, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(10.dp))
        InfoCard("只保存在这台手机", "当前版本不联网、无账号。记录、档案和设置只存在本机应用数据库；卸载或清除数据后将无法找回。")
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = { clearAsk = true }, modifier = Modifier.fillMaxWidth()) { Text("清空全部本地数据", color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(8.dp)); Text("示例食物库为原型演示数据，营养值未经正式来源核验，不能代替权威食物成分表。", color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(28.dp))
    }
    if (editName) NameDialog(s.prefs.displayName) { editName = false; vm.saveName(it) }
    if (editProfile && profile != null) ProfileEditDialog(s, onCancel = { editProfile = false }) { input, targets -> editProfile = false; vm.reviseProfile(input, targets) }
    if (timeKind != null) {
        val kind = timeKind!!
        TimeDialog(minutesToClock(s.prefs.reminderMinutes(kind)), onDismiss = { timeKind = null }, onSave = { v -> timeKind = null; vm.saveReminder(kind, s.prefs.isReminderEnabled(kind), v) })
    }
    if (clearAsk) AlertDialog(onDismissRequest = { clearAsk = false }, title = { Text("清空全部本地数据？") }, text = { Text("所有饮食、运动、体重、档案与设置都会从这台设备删除，无法撤销。") }, confirmButton = { TextButton(onClick = { clearAsk = false; vm.clearAll() }) { Text("确认清空", color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton(onClick = { clearAsk = false }) { Text("先不清空") } })
    val pending = s.pendingRestore
    if (pending != null) {
        val preview = BackupCodec.preview(pending)
        AlertDialog(
            onDismissRequest = { vm.cancelRestore() },
            title = { Text("恢复这份备份？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("导出于 ${formatBackupTime(pending.exportedAt)} · 应用版本 ${pending.appVersion}", style = MaterialTheme.typography.bodyMedium)
                    Text("包含 ${preview.foodEntryCount} 条饮食、${preview.exerciseEntryCount} 条运动、${preview.weightEntryCount} 条体重记录${if (preview.hasProfile) "，以及身体档案、计划与设置。" else "，以及设置。"}")
                    Text("恢复会覆盖本机当前的全部本地数据，且无法撤销。内置食物与运动目录会保留，提醒会在恢复后重建。", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { TextButton(onClick = { vm.confirmRestore() }, enabled = !s.backupBusy) { Text("覆盖并恢复") } },
            dismissButton = { TextButton(onClick = { vm.cancelRestore() }, enabled = !s.backupBusy) { Text("先不恢复") } },
        )
    }
}
@Composable
private fun ReminderRow(label: String, enabled: Boolean, minutes: Int, onToggle: (Boolean) -> Unit, onTime: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text("${label}提醒", fontWeight = FontWeight.Medium); TextButton(onClick = onTime, contentPadding = PaddingValues(0.dp)) { Text(minutesToClock(minutes), color = Pine, fontWeight = FontWeight.SemiBold) } }
        Switch(checked = enabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun NameDialog(current: String, onDone: (String) -> Unit) {
    var value by remember { mutableStateOf(current) }
    AlertDialog(onDismissRequest = { onDone(current) }, title = { Text("怎么称呼你") }, text = { OutlinedTextField(value, { value = it.take(20) }, singleLine = true, placeholder = { Text("例如：小禾") }) }, confirmButton = { TextButton(onClick = { onDone(value) }) { Text("保存") } }, dismissButton = { TextButton(onClick = { onDone(current) }) { Text("取消") } })
}
@Composable
private fun TimeDialog(initial: String, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    val parsed = clockToMinutes(value)
    val allowed = parsed != null && ReminderSchedule.isAllowed(parsed)
    val hint = when {
        parsed == null -> "请输入 24 小时制时间，例如 07:30"
        !allowed -> "为避免打扰休息，提醒时间需在 08:00–22:00 之间。"
        else -> "24 小时制，例如 07:30"
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("提醒时间") }, text = {
        Column { OutlinedTextField(value, { value = it.filter { c -> c.isDigit() || c == ':' }.take(5) }, singleLine = true, label = { Text("HH:mm") }, isError = parsed != null && !allowed); Spacer(Modifier.height(6.dp)); Text(hint, color = if (parsed != null && !allowed) MaterialTheme.colorScheme.error else Muted, fontSize = 12.sp) }
    }, confirmButton = { TextButton(onClick = { if (parsed != null && allowed) onSave(parsed) }, enabled = allowed) { Text("保存") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}

@Composable
private fun ProfileEditDialog(s: AppUiState, onCancel: () -> Unit, onDone: (PlanInput, com.jianfei.app.domain.model.DailyTargets) -> Unit) {
    val p = s.profile ?: return
    var age by remember { mutableStateOf(p.ageYears.toString()) }; var height by remember { mutableStateOf(p.heightCm.toDisplay()) }; var goal by remember { mutableStateOf(p.currentWeightGoalKg.toDisplay()) }; var weight by remember { mutableStateOf(s.weights.lastOrNull()?.weightKg?.toDisplay() ?: p.startWeightKg.toDisplay()) }
    var sex by remember { mutableStateOf(runCatching { EnergySex.valueOf(p.sexForEnergy) }.getOrDefault(EnergySex.FEMALE)) }; var activity by remember { mutableStateOf(runCatching { ActivityLevel.valueOf(p.activityLevel) }.getOrDefault(ActivityLevel.LIGHT)) }
    val a = age.toIntOrNull(); val h = height.toDoubleOrNull(); val w = weight.toDoubleOrNull(); val g = goal.toDoubleOrNull()
    val outcome = if (a != null && h != null && w != null && g != null) EnergyPlanCalculator.evaluate(PlanInput(a, h, w, g, sex, activity), true) else null
    AlertDialog(onDismissRequest = onCancel, title = { Text("调整身体档案") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { NumSmall("年龄", age, { age = it }, Modifier.weight(1f)); NumSmall("身高 cm", height, { height = it }, Modifier.weight(1f)) }
            Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { NumSmall("当前体重", weight, { weight = it }, Modifier.weight(1f)); NumSmall("目标体重", goal, { goal = it }, Modifier.weight(1f)) }
            Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { EnergySex.entries.forEach { ChoicePill(it.label, sex == it) { sex = it } } }
            Spacer(Modifier.height(10.dp)); Text("日常活动量", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            ActivityLevel.entries.forEach { level -> Surface(color = if (activity == level) Sage else Mist, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp).clickable { activity = level }) { Text(level.label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), fontSize = 13.sp, fontWeight = if (activity == level) FontWeight.Bold else FontWeight.Normal) } }
            Spacer(Modifier.height(10.dp))
            when (outcome) { is PlanOutcome.Eligible -> Text("新预算 ${outcome.targets.kcal} kcal/天，蛋白 ${outcome.targets.proteinG} g。若与当前不同，将从明天生效并保留旧计划。", color = Pine, fontSize = 12.sp, lineHeight = 18.sp); is PlanOutcome.Rejected -> Text(outcome.message, color = MaterialTheme.colorScheme.error, fontSize = 12.sp); null -> Text("请填写完整。", color = Muted, fontSize = 12.sp) }
        }
    }, confirmButton = { TextButton(enabled = outcome is PlanOutcome.Eligible && a != null && h != null && w != null && g != null, onClick = { val out = outcome; if (out is PlanOutcome.Eligible && a != null && h != null && w != null && g != null) onDone(PlanInput(a, h, w, g, sex, activity), out.targets) }) { Text("保存并重估") } }, dismissButton = { TextButton(onClick = onCancel) { Text("取消") } })
}
private fun Double.toDisplay(): String = if (this == toLong().toDouble()) toLong().toString() else "%.1f".format(Locale.US, this)
@Composable private fun NumSmall(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) { OutlinedTextField(value, { onChange(it.filter { c -> c.isDigit() || c == '.' }.take(6)) }, label = { Text(label, fontSize = 11.sp) }, singleLine = true, modifier = modifier, shape = RoundedCornerShape(12.dp)) }

@Composable
private fun ReviewDialog(s: AppUiState, vm: JianfeiViewModel, onDismiss: () -> Unit) {
    val advice = s.reviewAdvice ?: return
    val plan = s.planFor()
    val canAccept = advice.code == RuleCode.TOO_FAST || advice.code == RuleCode.PLATEAU_CONFIRMED
    AlertDialog(onDismissRequest = onDismiss, title = { Text("本周回顾") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(advice.title, style = MaterialTheme.typography.titleLarge, color = Pine); Spacer(Modifier.height(8.dp)); Text(advice.detail, color = Ink, lineHeight = 22.sp)
            Spacer(Modifier.height(14.dp)); Surface(color = Mist, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text("这次看到的数据", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    val e = advice.evidence
                    Text("有效饮食日 ${e.effectiveDietDays} 天 · 蛋白达标 ${e.proteinTargetDays} 天\n近 7 天称重 ${e.recentWeightReadings} 次 · 前 7 天 ${e.priorWeightReadings} 次\n运动 ${e.exerciseSessions} 次 / ${e.exerciseMinutes} 分钟", color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
                    e.weeklyChangePercent?.let { Text("周变化 ${if (it > 0) "+" else ""}${"%.2f".format(Locale.US, it)}%", color = Muted, fontSize = 13.sp) }
                }
            }
            advice.proposal?.let { p -> Spacer(Modifier.height(10.dp)); Text("建议：${p.explanation}", color = Ink); if (canAccept) Text("若采用，将从明天起执行新目标；今天仍按原计划。", color = Muted, fontSize = 12.sp) }
            Spacer(Modifier.height(8.dp)); Text("这是估算建议，不替代医生或营养师意见。", color = Muted, fontSize = 11.sp)
        }
    }, confirmButton = { if (canAccept) Button(onClick = { vm.acceptReview(); onDismiss() }) { Text("采用建议") } else TextButton(onClick = onDismiss) { Text("知道了") } }, dismissButton = { if (canAccept) TextButton(onClick = onDismiss) { Text("暂不调整") } })
}

@Composable
private fun AddFoodDialog(s: AppUiState, vm: JianfeiViewModel, day: LocalDate, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }; var favOnly by remember { mutableStateOf(false) }; var selected by remember { mutableStateOf<FoodWithPortions?>(null) }; var grams by remember { mutableStateOf("100") }; var meal by remember { mutableStateOf(if (s.entries.none { it.loggedEpochDay == day.toEpochDay() }) "BREAKFAST" else "LUNCH") }; var label by remember { mutableStateOf<String?>(null) }
    val filtered = s.foods.filter { (query.isBlank() || it.food.name.contains(query.trim(), true) || it.food.aliases.split("|").any { a -> a.contains(query.trim(), true) }) && (!favOnly || it.food.id in s.favorites) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = Cream, modifier = Modifier.fillMaxWidth().fillMaxHeight(.88f)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(if (selected == null) "记一餐" else selected!!.food.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f)); TextButton(onClick = { if (selected != null) selected = null else onDismiss() }) { Text(if (selected != null) "返回" else "关闭") } }
                val food = selected
                if (food == null) {
                    OutlinedTextField(query, { query = it }, placeholder = { Text("搜索食物，如燕麦、鸡蛋") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) { FilterChip(selected = favOnly, onClick = { favOnly = !favOnly }, label = { Text("只看收藏") }); Spacer(Modifier.width(8.dp)); Text("${filtered.size} 种 · 演示食物库", color = Muted, fontSize = 12.sp) }
                    if (filtered.isEmpty()) Text("没有找到这个食物。演示库目前只有 37 种常见食物，后续会接入有来源的正式食物库。", color = Muted, modifier = Modifier.padding(16.dp))
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filtered, key = { it.food.id }) { item ->
                            Surface(onClick = { selected = item; grams = (item.portions.firstOrNull { it.isDefault } ?: item.portions.firstOrNull())?.grams?.toDisplay() ?: "100"; label = (item.portions.firstOrNull { it.isDefault } ?: item.portions.firstOrNull())?.label }, color = Paper, shape = RoundedCornerShape(18.dp)) {
                                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) { Text(item.food.name, fontWeight = FontWeight.SemiBold); Text("每 100 g · ${item.food.kcalPer100g.toDisplay()} kcal · 蛋白 ${item.food.proteinPer100g.toDisplay()} g", color = Muted, fontSize = 12.sp) }
                                    IconButton(onClick = { vm.toggleFavorite(item.food.id) }) { Icon(Icons.Default.Star, "收藏", tint = if (item.food.id in s.favorites) Sun else Line) }
                                    Icon(Icons.Default.Add, "选择", tint = Pine)
                                }
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                        Text("每 100 g：${food.food.kcalPer100g.toDisplay()} kcal · 蛋白 ${food.food.proteinPer100g.toDisplay()} g · 碳水 ${food.food.carbsPer100g.toDisplay()} g · 脂肪 ${food.food.fatPer100g.toDisplay()} g", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        Spacer(Modifier.height(10.dp)); Text("选一份量", fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Spacer(Modifier.height(6.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { food.portions.forEach { p -> ChoicePill("${p.label} · ${p.grams.toDisplay()} g", label == p.label) { grams = p.grams.toDisplay(); label = p.label } } }
                        Spacer(Modifier.height(10.dp)); NumSmall("或自定义克数（1–2000 g）", grams, { grams = it }, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp)); Text("放进哪一餐", fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Spacer(Modifier.height(6.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { com.jianfei.app.domain.model.MealType.entries.forEach { m -> ChoicePill(m.label, meal == m.name) { meal = m.name } } }
                        Spacer(Modifier.height(12.dp)); val g = grams.toDoubleOrNull(); if (g != null && g in 1.0..2000.0) { val n = com.jianfei.app.domain.rules.NutritionCalculator.forEntry(food.food.kcalPer100g, food.food.proteinPer100g, food.food.fatPer100g, food.food.carbsPer100g, g); InfoCard("这一份约 ${n.kcal} kcal", "蛋白质 ${n.proteinG} g · 碳水 ${n.carbsG} g · 脂肪 ${n.fatG} g。添加时会保存当时的营养快照。") }
                    }
                    Button(onClick = { val g = grams.toDoubleOrNull(); if (g != null && g in 1.0..2000.0) { vm.addFood(food.food.id, g, meal, label, day); onDismiss() } }, enabled = grams.toDoubleOrNull()?.let { it in 1.0..2000.0 } == true, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) { Text("加入餐盘") }
                }
            }
        }
    }
}

@Composable
private fun WeightDialog(s: AppUiState, vm: JianfeiViewModel, day: LocalDate, onDismiss: () -> Unit) {
    val existing = s.weights.lastOrNull { it.epochDay == day.toEpochDay() }
    var kg by remember { mutableStateOf((existing?.weightKg ?: s.weights.lastOrNull()?.weightKg ?: s.profile?.startWeightKg ?: 60.0).toDisplay()) }
    var confirmAnomaly by remember { mutableStateOf(false) }; var waist by remember { mutableStateOf("") }
    val value = kg.toDoubleOrNull(); val valid = value != null && value in 20.0..300.0
    val latest = s.weights.lastOrNull()
    val anomaly = valid && latest != null && latest.epochDay != day.toEpochDay() && abs(value!! - latest.weightKg) > 3.0
    AlertDialog(onDismissRequest = onDismiss, title = { Text("记录体重") }, text = {
        Column {
            Text("${day.cnMonthDay()} · 建议晨起、空腹、相近着装时称重。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp); Spacer(Modifier.height(10.dp))
            NumSmall("体重 kg（20–300）", kg, { kg = it; confirmAnomaly = false }, Modifier.fillMaxWidth())
            if (existing != null) Text("今天已有一条记录，保存会更新它。", color = Muted, fontSize = 12.sp)
            if (anomaly && !confirmAnomaly) { Spacer(Modifier.height(8.dp)); InfoCard("和上次相差超过 3 kg", "可能是一次波动或输入错误。确认是真实读数后再保存，不会因为单次数值改变预算。") }
            if (confirmAnomaly) { Spacer(Modifier.height(8.dp)); Text("已确认这是实际称重读数，仍按单日记录保存；调整判断会等待完整趋势。", color = Clay, fontSize = 12.sp) }
            Spacer(Modifier.height(12.dp)); Text("腰围（可选，cm）", fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Spacer(Modifier.height(4.dp)); NumSmall("腰围 cm", waist, { waist = it }, Modifier.fillMaxWidth())
        }
    }, confirmButton = { Button(enabled = valid && (!anomaly || confirmAnomaly), onClick = { if (valid) { vm.saveWeight(day, value!!); waist.toDoubleOrNull()?.let { if (it in 30.0..250.0) vm.saveWaist(day, it) }; onDismiss() } }) { Text("保存") } }, dismissButton = { if (valid && anomaly && !confirmAnomaly) TextButton(onClick = { confirmAnomaly = true }) { Text("确认读数，仍然记录") } else TextButton(onClick = onDismiss) { Text("取消") } })
}

@Composable
private fun ExerciseDialog(s: AppUiState, vm: JianfeiViewModel, day: LocalDate, onDismiss: () -> Unit) {
    var selected by remember { mutableStateOf<ExerciseCatalogEntity?>(null) }; var minutes by remember { mutableStateOf("30") }; var intensity by remember { mutableStateOf(ExerciseIntensity.MODERATE) }
    val mins = minutes.toIntOrNull(); val weight = s.weights.lastOrNull()?.weightKg ?: s.profile?.startWeightKg
    AlertDialog(onDismissRequest = onDismiss, title = { Text("记录运动") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("选择今天的运动", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            s.catalog.forEach { t -> Surface(onClick = { selected = t }, color = if (selected?.id == t.id) Sage else Mist, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(top = 5.dp).clickable { selected = t }) { Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) { Text(t.name, modifier = Modifier.weight(1f), fontWeight = if (selected?.id == t.id) FontWeight.Bold else FontWeight.Normal); Text("MET ${t.met}", color = Muted, fontSize = 12.sp) } } }
            Spacer(Modifier.height(10.dp)); NumSmall("时长（分钟）", minutes, { minutes = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { ExerciseIntensity.entries.forEach { i -> ChoicePill("${i.label}强度", intensity == i) { intensity = i } } }
            Spacer(Modifier.height(8.dp)); val m = mins; if (selected != null && m != null && m in 1..1440 && weight != null) { val estimate = ExerciseCalculator.estimateKcal(selected!!.met, weight, m); InfoCard("估算消耗约 $estimate kcal", "按体重 ${"%.1f".format(Locale.US, weight)} kg、目录 MET ${selected!!.met} 与时长估算。强度仅作记录，结果只是粗略值，不增加今日预算。") } else Text("请先记录体重，再估算运动消耗。", color = Muted, fontSize = 12.sp)
        }
    }, confirmButton = { Button(enabled = selected != null && mins != null && mins in 1..1440, onClick = { selected?.let { vm.addExercise(it.id, mins!!, intensity, day); onDismiss() } }) { Text("保存记录") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}
