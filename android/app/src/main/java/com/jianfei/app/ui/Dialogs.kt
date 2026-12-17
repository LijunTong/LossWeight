package com.jianfei.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jianfei.app.data.local.ExerciseCatalogEntity
import com.jianfei.app.data.local.FoodWithPortions
import com.jianfei.app.domain.model.ActivityLevel
import com.jianfei.app.domain.model.EnergySex
import com.jianfei.app.domain.model.ExerciseIntensity
import com.jianfei.app.domain.model.PlanInput
import com.jianfei.app.domain.model.PlanOutcome
import com.jianfei.app.domain.review.RuleCode
import com.jianfei.app.domain.reminder.ReminderSchedule
import com.jianfei.app.domain.rules.EnergyPlanCalculator
import com.jianfei.app.domain.rules.ExerciseCalculator
import com.jianfei.app.ui.theme.*
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

private fun Double.toDisplayText(): String = if (this == toLong().toDouble()) toLong().toString() else "%.1f".format(Locale.US, this)

@Composable
private fun DialogTitle(label: String, title: String) {
    Column {
        LabelText(label)
        Spacer(Modifier.height(5.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Ink)
    }
}

@Composable
private fun ConfirmButton(text: String, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (danger) Danger else Green800, contentColor = Color.White,
            disabledContainerColor = SurfaceSink, disabledContentColor = Faint,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    ) { Text(text, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun CancelButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(
        onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) { Text(text, color = if (enabled) Muted else Faint, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1) }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    QingheField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' }.take(6)) },
        label = label, modifier = modifier, keyboardType = KeyboardType.Number,
    )
}

@Composable
private fun NoteBox(title: String, body: String, tint: Color = Sage.copy(alpha = .55f)) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tint).border(1.dp, Color.White.copy(alpha = .65f), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(2.dp))
        Text(body, color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
internal fun NameDialog(current: String, onDone: (String) -> Unit) {
    var value by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = { onDone(current) }, containerColor = Paper, shape = RoundedCornerShape(28.dp),
        title = { DialogTitle("怎么称呼你", "改个称呼") },
        text = {
            QingheField(value, { value = it.take(20) }, "称呼", Modifier.fillMaxWidth(), placeholder = "例如：小禾")
        },
        confirmButton = { ConfirmButton("保存") { onDone(value.trim()) } },
        dismissButton = { CancelButton("取消") { onDone(current) } },
    )
}

@Composable
internal fun TimeDialog(initial: String, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    val parsed = clockToMinutes(value)
    val allowed = parsed != null && ReminderSchedule.isAllowed(parsed)
    val hint = when {
        parsed == null -> "请输入 24 小时制时间，例如 07:30"
        !allowed -> "为避免打扰休息，提醒时间需在 08:00–22:00 之间。"
        else -> "24 小时制，例如 07:30"
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Paper, shape = RoundedCornerShape(28.dp),
        title = { DialogTitle("轻提醒", "提醒时间") },
        text = {
            Column {
                QingheField(value, { value = it.filter { c -> c.isDigit() || c == ':' }.take(5) }, "HH:mm", Modifier.fillMaxWidth(), placeholder = "07:30", isError = parsed != null && !allowed)
                Spacer(Modifier.height(8.dp))
                Text(hint, color = if (parsed != null && !allowed) Danger else Muted, fontSize = 12.sp, lineHeight = 18.sp)
            }
        },
        confirmButton = { ConfirmButton("保存", enabled = allowed) { if (parsed != null && allowed) onSave(parsed) } },
        dismissButton = { CancelButton("取消", onClick = onDismiss) },
    )
}

@Composable
internal fun ProfileEditDialog(s: AppUiState, onCancel: () -> Unit, onDone: (PlanInput, com.jianfei.app.domain.model.DailyTargets) -> Unit) {
    val p = s.profile ?: return
    var age by remember { mutableStateOf(p.ageYears.toString()) }
    var height by remember { mutableStateOf(p.heightCm.toDisplayText()) }
    var goal by remember { mutableStateOf(p.currentWeightGoalKg.toDisplayText()) }
    var weight by remember { mutableStateOf(s.weights.lastOrNull()?.weightKg?.toDisplayText() ?: p.startWeightKg.toDisplayText()) }
    var sex by remember { mutableStateOf(runCatching { EnergySex.valueOf(p.sexForEnergy) }.getOrDefault(EnergySex.FEMALE)) }
    var activity by remember { mutableStateOf(runCatching { ActivityLevel.valueOf(p.activityLevel) }.getOrDefault(ActivityLevel.LIGHT)) }
    val a = age.toIntOrNull(); val h = height.toDoubleOrNull(); val w = weight.toDoubleOrNull(); val g = goal.toDoubleOrNull()
    val outcome = if (a != null && h != null && w != null && g != null) EnergyPlanCalculator.evaluate(PlanInput(a, h, w, g, sex, activity), true) else null
    AlertDialog(
        onDismissRequest = onCancel, containerColor = Paper, shape = RoundedCornerShape(28.dp),
        title = { DialogTitle("身体档案", "调整身体档案") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("年龄", age, { age = it }, Modifier.weight(1f))
                    NumberField("身高 cm", height, { height = it }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("当前体重", weight, { weight = it }, Modifier.weight(1f))
                    NumberField("目标体重", goal, { goal = it }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Text("用于能量估算的生理信息", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    EnergySex.entries.forEach { option ->
                        SelectPill(option.label, sex == option, { sex = option }, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("日常活动量", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                Spacer(Modifier.height(6.dp))
                ActivityLevel.entries.forEach { level ->
                    val selected = activity == level
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 5.dp).defaultMinSize(minHeight = 48.dp).clip(shape).background(if (selected) Green50 else Paper)
                            .border(1.dp, if (selected) Green600 else Line, shape).clickable { activity = level }.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(15.dp).clip(CircleShape).background(if (selected) Green700 else Color.Transparent).border(1.dp, if (selected) Green700 else Faint, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(level.label, color = if (selected) Green900 else InkSoft, fontSize = 12.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(6.dp))
                when (outcome) {
                    is PlanOutcome.Eligible -> NoteBox("新预算 ${outcome.targets.kcal} kcal / 天 · 蛋白 ${outcome.targets.proteinG} g", "若与当前不同，将从明天生效，旧计划会保留在历史中。")
                    is PlanOutcome.Rejected -> NoteBox("暂不能按这组信息调整", outcome.message, ApricotSoft.copy(alpha = .72f))
                    null -> NoteBox("请填写完整", "年龄、身高、当前体重与目标体重都需要填写，才能重新估算。")
                }
            }
        },
        confirmButton = {
            ConfirmButton("保存并重估", enabled = outcome is PlanOutcome.Eligible && a != null && h != null && w != null && g != null) {
                val out = outcome
                if (out is PlanOutcome.Eligible && a != null && h != null && w != null && g != null) onDone(PlanInput(a, h, w, g, sex, activity), out.targets)
            }
        },
        dismissButton = { CancelButton("取消", onClick = onCancel) },
    )
}

@Composable
internal fun ReviewDialog(s: AppUiState, vm: JianfeiViewModel, onDismiss: () -> Unit) {
    val advice = s.reviewAdvice ?: return
    val canAccept = advice.code == RuleCode.TOO_FAST || advice.code == RuleCode.PLATEAU_CONFIRMED
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Paper, shape = RoundedCornerShape(28.dp),
        title = { DialogTitle("每 14 天一次", "本周回顾") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = Sage.copy(alpha = .48f), contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
        LeafBadge(size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(advice.title, style = MaterialTheme.typography.titleLarge, color = Green900, fontSize = 18.sp, lineHeight = 25.sp)
                            Spacer(Modifier.height(5.dp))
                            Text(advice.detail, color = InkSoft, fontSize = 12.5.sp, lineHeight = 20.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("这次看到的数据", color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(7.dp))
                val e = advice.evidence
                SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = SurfaceSoft.copy(alpha = .85f), contentPadding = PaddingValues(13.dp)) {
                    EvidenceRow("有效饮食日", "${e.effectiveDietDays} 天")
                    EvidenceRow("蛋白达标", "${e.proteinTargetDays} 天")
                    EvidenceRow("近 7 天称重", "${e.recentWeightReadings} 次 · 前 7 天 ${e.priorWeightReadings} 次")
                    EvidenceRow("运动记录", "${e.exerciseSessions} 次 / ${e.exerciseMinutes} 分钟")
                    e.weeklyChangePercent?.let { EvidenceRow("周变化", "${if (it > 0) "+" else ""}${"%.2f".format(Locale.US, it)}%") }
                }
                advice.proposal?.let { p ->
                    Spacer(Modifier.height(12.dp))
                    Text("建议", color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(p.explanation, color = InkSoft, fontSize = 12.5.sp, lineHeight = 20.sp)
                    if (canAccept) {
                        Spacer(Modifier.height(5.dp))
                        Text("若采用，将从明天起执行新目标；今天仍按原计划。", color = Green700, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
                Spacer(Modifier.height(11.dp))
                Text("这是基于记录给出的估算建议，不替代医生或营养师意见。", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            }
        },
        confirmButton = {
            if (canAccept) ConfirmButton("采用建议") { vm.acceptReview(); onDismiss() } else ConfirmButton("知道了") { onDismiss() }
        },
        dismissButton = { if (canAccept) CancelButton("暂不调整", onClick = onDismiss) },
    )
}

@Composable
private fun EvidenceRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(value, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

private data class FoodTone(val background: Color, val foreground: Color, val glyph: AppGlyph)

private fun toneForFood(name: String): FoodTone = when {
    listOf("蛋", "奶", "豆", "豆腐", "豆浆").any { it in name } -> FoodTone(Butter.copy(alpha = .62f), ApricotInk, AppGlyph.SUN)
    listOf("鸡", "牛", "肉", "鱼", "虾", "排").any { it in name } -> FoodTone(ApricotSoft, ApricotInk, AppGlyph.MEAL)
    listOf("果", "莓", "橙", "梨", "桃", "蕉", "柚", "葡萄", "瓜", "苹果").any { it in name } -> FoodTone(Green100, Green700, AppGlyph.LEAF)
    else -> FoodTone(Green50, Green700, AppGlyph.MEAL)
}

@Composable
internal fun AddFoodDialog(s: AppUiState, vm: JianfeiViewModel, day: LocalDate, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var favOnly by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<FoodWithPortions?>(null) }
    var grams by remember { mutableStateOf("100") }
    var meal by remember { mutableStateOf(if (s.entries.none { it.loggedEpochDay == day.toEpochDay() }) "BREAKFAST" else "LUNCH") }
    var label by remember { mutableStateOf<String?>(null) }
    val filtered = s.foods.filter { item ->
        (query.isBlank() || item.food.name.contains(query.trim(), true) || item.food.aliases.split("|").any { alias -> alias.contains(query.trim(), true) }) &&
            (!favOnly || item.food.id in s.favorites)
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(modifier = Modifier.fillMaxWidth().fillMaxHeight(.93f), shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), color = Bg, shadowElevation = 18.dp) {
                Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp)) {
                    Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Line))
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconCircleButton(if (selected != null) AppGlyph.ARROW_BACK else AppGlyph.CLOSE, if (selected != null) "返回" else "关闭", onClick = { if (selected != null) selected = null else onDismiss() }, background = Paper, tint = Green800, size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            LabelText(if (selected == null) "今天的餐盘" else "选择份量")
                            Spacer(Modifier.height(3.dp))
                            Text(selected?.food?.name ?: "记一餐", style = MaterialTheme.typography.headlineMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (selected == null) TinyTag("${filtered.size} 种", Green50, Green700)
                    }
                    Spacer(Modifier.height(12.dp))
                    val chosen = selected
                    if (chosen == null) {
                        QingheField(query, { query = it }, "搜索食物", Modifier.fillMaxWidth(), placeholder = "燕麦、鸡蛋、牛奶…", leading = { AppIcon(AppGlyph.SEARCH, Muted, Modifier.size(19.dp), 1.8.dp) })
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SelectPill(if (favOnly) "★ 只看收藏" else "☆ 只看收藏", favOnly, { favOnly = !favOnly })
                            Spacer(Modifier.width(10.dp))
                            Text("本地演示食物库", color = Muted, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        if (filtered.isEmpty()) {
                            Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Box(Modifier.size(60.dp).clip(CircleShape).background(Paper), contentAlignment = Alignment.Center) { AppIcon(AppGlyph.SEARCH, Green700, Modifier.size(26.dp), 1.8.dp) }
                                Spacer(Modifier.height(12.dp))
                                Text(if (favOnly) "还没有收藏这类食物" else "没有找到这个食物", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(if (favOnly) "取消“只看收藏”，或换一个关键词试试。" else "演示库目前只有 37 种常见食物，试试更短的关键词。", color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
                            }
                        } else {
                            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                                items(filtered, key = { it.food.id }) { item ->
                                    val tone = toneForFood(item.food.name)
                                    val fav = item.food.id in s.favorites
                                    SoftCard(
                                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper,
                                        onClick = {
                                            val defaultPortion = item.portions.firstOrNull { it.isDefault } ?: item.portions.firstOrNull()
                                            selected = item
                                            grams = defaultPortion?.grams?.toDisplayText() ?: "100"
                                            label = defaultPortion?.label
                                        },
                                        contentPadding = PaddingValues(start = 12.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(tone.background), contentAlignment = Alignment.Center) {
                                                AppIcon(tone.glyph, tone.foreground, Modifier.size(21.dp), 1.8.dp)
                                            }
                                            Spacer(Modifier.width(11.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(item.food.name, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Spacer(Modifier.height(2.dp))
                                                Text("每 100 g · ${item.food.kcalPer100g.toDisplayText()} kcal · 蛋白 ${item.food.proteinPer100g.toDisplayText()} g", color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Box(Modifier.size(48.dp).clip(CircleShape).clickable { vm.toggleFavorite(item.food.id) }, contentAlignment = Alignment.Center) {
                                                Text(if (fav) "★" else "☆", color = if (fav) ApricotStrong else Faint, fontSize = 20.sp)
                                            }
                                            Box(Modifier.size(40.dp).clip(CircleShape).background(Green50), contentAlignment = Alignment.Center) {
                                                AppIcon(AppGlyph.PLUS, Green700, Modifier.size(18.dp), 2.dp)
                                            }
                                            Spacer(Modifier.width(6.dp))
                                        }
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                AppIcon(AppGlyph.INFO, Muted, Modifier.size(14.dp), 1.6.dp)
                                Spacer(Modifier.width(6.dp))
                                Text("示例食物营养值仅用于演示，正式版会替换为可追溯食物库。", color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                            SoftCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = Paper, contentPadding = PaddingValues(15.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val tone = toneForFood(chosen.food.name)
                                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(tone.background), contentAlignment = Alignment.Center) {
                                        AppIcon(tone.glyph, tone.foreground, Modifier.size(24.dp), 1.8.dp)
                                    }
                                    Spacer(Modifier.width(11.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("每 100 g 的营养参考", color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                        Spacer(Modifier.height(2.dp))
                                        Text("${chosen.food.kcalPer100g.toDisplayText()} kcal · 蛋白 ${chosen.food.proteinPer100g.toDisplayText()} g · 碳水 ${chosen.food.carbsPer100g.toDisplayText()} g · 脂肪 ${chosen.food.fatPer100g.toDisplayText()} g", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                                    }
                                }
                            }
                            Spacer(Modifier.height(15.dp))
                            SectionTitle("选一份量")
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                chosen.portions.forEach { portion ->
                                    SelectPill("${portion.label} · ${portion.grams.toDisplayText()} g", label == portion.label, onClick = {
                                        grams = portion.grams.toDisplayText(); label = portion.label
                                    })
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            NumberField("或自定义克数（1–2000 g）", grams, { grams = it; label = null }, Modifier.fillMaxWidth())
                            Spacer(Modifier.height(15.dp))
                            SectionTitle("放进哪一餐")
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                com.jianfei.app.domain.model.MealType.entries.forEach { m -> SelectPill(m.label, meal == m.name, onClick = { meal = m.name }) }
                            }
                            Spacer(Modifier.height(14.dp))
                            val g = grams.toDoubleOrNull()
                            if (g != null && g in 1.0..2000.0) {
                                val n = com.jianfei.app.domain.rules.NutritionCalculator.forEntry(chosen.food.kcalPer100g, chosen.food.proteinPer100g, chosen.food.fatPer100g, chosen.food.carbsPer100g, g)
                                NoteBox("这一份约 ${n.kcal} kcal", "蛋白质 ${n.proteinG.toDisplayText()} g · 碳水 ${n.carbsG.toDisplayText()} g · 脂肪 ${n.fatG.toDisplayText()} g。加入后会保存当时的营养快照。")
                            } else if (g != null) {
                                Text("请输入 1–2000 g 之间的份量。", color = Danger, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(
                            "加入餐盘", onClick = {
                                val g = grams.toDoubleOrNull()
                                if (g != null && g in 1.0..2000.0) { vm.addFood(chosen.food.id, g, meal, label, day); onDismiss() }
                            }, enabled = grams.toDoubleOrNull()?.let { it in 1.0..2000.0 } == true, trailingArrow = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
}

@Composable
internal fun WeightDialog(s: AppUiState, vm: JianfeiViewModel, day: LocalDate, onDismiss: () -> Unit) {
    val existing = s.weights.lastOrNull { it.epochDay == day.toEpochDay() }
    var kg by remember { mutableStateOf((existing?.weightKg ?: s.weights.lastOrNull()?.weightKg ?: s.profile?.startWeightKg ?: 60.0).toDisplayText()) }
    var confirmAnomaly by remember { mutableStateOf(false) }
    var waist by remember { mutableStateOf("") }
    val value = kg.toDoubleOrNull()
    val valid = value != null && value in 20.0..300.0
    val latest = s.weights.lastOrNull()
    val anomaly = valid && latest != null && latest.epochDay != day.toEpochDay() && abs(value!! - latest.weightKg) > 3.0
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Paper, shape = RoundedCornerShape(28.dp),
        title = { DialogTitle("身体的变化", "记录体重") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("${day.cnMonthDay()} · 建议晨起、空腹、相近着装时称重。单日波动是正常的。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                NumberField("体重 kg（20–300）", kg, { kg = it; confirmAnomaly = false }, Modifier.fillMaxWidth())
                if (existing != null) { Spacer(Modifier.height(5.dp)); Text("今天已有一条记录，保存会更新它。", color = Green700, fontSize = 12.sp) }
                if (anomaly && !confirmAnomaly) { Spacer(Modifier.height(9.dp)); NoteBox("和上次相差超过 3 kg", "可能是一次波动或输入错误。确认是真实读数后再保存，不会因为单次数值改变预算。", ApricotSoft.copy(alpha = .66f)) }
                if (confirmAnomaly) { Spacer(Modifier.height(8.dp)); Text("已确认这是实际称重读数，仍按单日记录保存；调整判断会等待完整趋势。", color = ApricotInk, fontSize = 12.sp, lineHeight = 18.sp) }
                Spacer(Modifier.height(14.dp))
                SectionTitle("腰围（可选，cm）")
                Spacer(Modifier.height(6.dp))
                NumberField("腰围 cm", waist, { waist = it }, Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            ConfirmButton("保存", enabled = valid && (!anomaly || confirmAnomaly)) {
                if (valid) {
                    vm.saveWeight(day, value!!)
                    waist.toDoubleOrNull()?.let { if (it in 30.0..250.0) vm.saveWaist(day, it) }
                    onDismiss()
                }
            }
        },
        dismissButton = {
            if (valid && anomaly && !confirmAnomaly) CancelButton("确认读数，仍然记录") { confirmAnomaly = true }
            else CancelButton("取消", onClick = onDismiss)
        },
    )
}

@Composable
internal fun ExerciseDialog(s: AppUiState, vm: JianfeiViewModel, day: LocalDate, onDismiss: () -> Unit) {
    var selected by remember { mutableStateOf<ExerciseCatalogEntity?>(null) }
    var minutes by remember { mutableStateOf("30") }
    var intensity by remember { mutableStateOf(ExerciseIntensity.MODERATE) }
    val mins = minutes.toIntOrNull()
    val weight = s.weights.lastOrNull()?.weightKg ?: s.profile?.startWeightKg
    val exerciseScroll = rememberScrollState()
    LaunchedEffect(selected?.id) {
        if (selected != null) {
            withFrameNanos { }
            exerciseScroll.animateScrollTo(exerciseScroll.maxValue)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Paper, shape = RoundedCornerShape(28.dp),
        title = { DialogTitle("今天动一动", "记录运动") },
        text = {
            Column(Modifier.verticalScroll(exerciseScroll)) {
                SectionTitle("选择今天的运动")
                Spacer(Modifier.height(7.dp))
                s.catalog.forEach { item ->
                    val active = selected?.id == item.id
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 5.dp).defaultMinSize(minHeight = 48.dp).clip(shape).background(if (active) Green50 else SurfaceSoft.copy(alpha = .7f))
                            .border(1.dp, if (active) Green600 else Line, shape).clickable { selected = item }.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(AppGlyph.SPARK, if (active) Green700 else Muted, Modifier.size(18.dp), 1.8.dp)
                        Spacer(Modifier.width(9.dp))
                        Text(item.name, modifier = Modifier.weight(1f), color = if (active) Green900 else InkSoft, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        Text("MET ${item.met}", color = if (active) Green700 else Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                NumberField("时长（分钟）", minutes, { minutes = it }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                SectionTitle("运动强度（仅记录）")
                Spacer(Modifier.height(7.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ExerciseIntensity.entries.forEach { option ->
                        SelectPill("${option.label}强度", intensity == option, { intensity = option }, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(11.dp))
                val m = mins
                if (selected != null && m != null && m in 1..1440 && weight != null) {
                    val estimate = ExerciseCalculator.estimateKcal(selected!!.met, weight, m)
                    NoteBox("估算消耗约 $estimate kcal", "按体重 ${"%.1f".format(Locale.US, weight)} kg、目录 MET ${selected!!.met} 与时长估算。强度仅作记录，结果只是粗略值，不增加今日预算。")
                } else {
                    Text(if (weight == null) "请先记录体重或建立身体档案，再估算运动消耗。" else "选好运动与时长，就会看到本次的粗略消耗估算。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        },
        confirmButton = {
            ConfirmButton("保存记录", enabled = selected != null && mins != null && mins in 1..1440) {
                selected?.let { vm.addExercise(it.id, mins!!, intensity, day); onDismiss() }
            }
        },
        dismissButton = { CancelButton("取消", onClick = onDismiss) },
    )
}
