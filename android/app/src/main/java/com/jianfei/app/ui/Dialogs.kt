package com.jianfei.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jianfei.app.data.local.ExerciseCatalogEntity
import com.jianfei.app.data.local.FoodEntryEntity
import com.jianfei.app.data.local.FoodWithPortions
import com.jianfei.app.domain.model.ActivityLevel
import com.jianfei.app.domain.model.EnergySex
import com.jianfei.app.domain.model.ExerciseIntensity
import com.jianfei.app.domain.model.MealType
import com.jianfei.app.domain.model.PlanInput
import com.jianfei.app.domain.model.PlanOutcome
import com.jianfei.app.domain.review.RuleCode
import com.jianfei.app.domain.reminder.ReminderSchedule
import com.jianfei.app.domain.rules.CustomFoodDraft
import com.jianfei.app.domain.rules.CustomFoodRules
import com.jianfei.app.domain.rules.CustomFoodValidation
import com.jianfei.app.domain.rules.EnergyPlanCalculator
import com.jianfei.app.domain.rules.ExerciseCalculator
import com.jianfei.app.domain.rules.FoodEntryEditRules
import com.jianfei.app.domain.rules.FoodEntryEditValidation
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
        modifier = Modifier.heightIn(min = Dimens.ButtonHeight),
        shape = AppShapes.Control,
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
internal fun DeleteConfirmDialog(title: String, message: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Paper,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                LabelText("请再确认一下")
                Spacer(Modifier.height(5.dp))
                Text(title, color = Ink, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = { Text(message, color = InkSoft, fontSize = 14.sp, lineHeight = 22.sp) },
        confirmButton = { ConfirmButton("确认删除", danger = true, onClick = onConfirm) },
        dismissButton = { CancelButton("先留着", onClick = onDismiss) },
    )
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

private data class FoodTone(val background: Color, val foreground: Color, val glyph: AppGlyph)

private fun toneForFood(name: String): FoodTone = when {
    "蛋" in name -> FoodTone(Butter.copy(alpha = .62f), ApricotInk, AppGlyph.SUN)
    listOf("奶", "酸奶", "奶酪", "豆浆").any { it in name } -> FoodTone(Mist, MistInk, AppGlyph.DROP)
    listOf("豆腐", "豆").any { it in name } -> FoodTone(Green50, Green700, AppGlyph.LEAF)
    listOf("鸡", "牛", "肉", "鱼", "虾", "排").any { it in name } -> FoodTone(ApricotSoft, ApricotInk, AppGlyph.MEAL)
    listOf("果", "莓", "橙", "梨", "桃", "蕉", "柚", "葡萄", "瓜", "苹果").any { it in name } -> FoodTone(Green100, Green700, AppGlyph.APPLE)
    else -> FoodTone(Green50, Green700, AppGlyph.MEAL)
}

@Composable
internal fun AddFoodDialog(s: AppUiState, vm: JianfeiViewModel, day: LocalDate, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var favOnly by remember { mutableStateOf(false) }
    var creatingCustom by remember { mutableStateOf(false) }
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
                        val hasBack = creatingCustom || selected != null
                        IconCircleButton(if (hasBack) AppGlyph.ARROW_BACK else AppGlyph.CLOSE, if (hasBack) "返回" else "关闭", onClick = {
                            if (creatingCustom) creatingCustom = false else if (selected != null) selected = null else onDismiss()
                        }, background = Paper, tint = Green800, size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            LabelText(when { creatingCustom -> "只保存在这台手机里"; selected == null -> "今天的餐盘"; else -> "选择份量" })
                            Spacer(Modifier.height(3.dp))
                            Text(when { creatingCustom -> "记一个自定义食物"; selected != null -> selected?.food?.name ?: "记一餐"; else -> "记一餐" }, style = MaterialTheme.typography.headlineMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (selected == null && !creatingCustom) TinyTag("${filtered.size} 种", Green50, Green700)
                    }
                    Spacer(Modifier.height(12.dp))
                    if (creatingCustom) {
                        CustomFoodForm(
                            vm = vm, initialName = query.trim(), foods = s.foods,
                            onSaved = { savedName -> query = savedName; favOnly = false; creatingCustom = false },
                        )
                    } else {
                    val chosen = selected
                    if (chosen == null) {
                        QingheField(query, { query = it }, "搜索食物", Modifier.fillMaxWidth(), placeholder = "燕麦、鸡蛋、牛奶…", leading = { AppIcon(AppGlyph.SEARCH, Muted, Modifier.size(19.dp), 1.8.dp) })
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SelectPill(
                                "只看收藏", favOnly, { favOnly = !favOnly },
                                leadingGlyph = AppGlyph.STAR, leadingTint = ApricotInk, leadingFilled = favOnly, role = Role.Checkbox,
                            )
                            Spacer(Modifier.weight(1f))
                            CompactButton("自定义食物", { creatingCustom = true }, leadingGlyph = AppGlyph.PLUS)
                        }
                        Spacer(Modifier.height(8.dp))
                        if (filtered.isEmpty()) {
                            Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Box(Modifier.size(60.dp).clip(CircleShape).background(Paper), contentAlignment = Alignment.Center) { AppIcon(AppGlyph.SEARCH, Green700, Modifier.size(26.dp), 1.8.dp) }
                                Spacer(Modifier.height(12.dp))
                                Text(if (favOnly) "还没有收藏这类食物" else "没有找到这个食物", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(if (favOnly) "取消“只看收藏”，或换一个关键词试试。" else "演示库目前只有 37 种常见食物，试试更短的关键词。", color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(14.dp))
                                CompactButton("记一个自定义食物", { creatingCustom = true }, leadingGlyph = AppGlyph.PLUS, filled = true)
                            }
                        } else {
                            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                                items(filtered, key = { it.food.id }) { item ->
                                    val tone = toneForFood(item.food.name)
                                    SoftCard(
                                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Paper,
                                        onClick = {
                                            val defaultPortion = item.portions.firstOrNull { it.isDefault } ?: item.portions.firstOrNull()
                                            selected = item
                                            grams = defaultPortion?.grams?.toDisplayText() ?: "100"
                                            label = defaultPortion?.label
                                        },
                                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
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
                                            Box(Modifier.size(40.dp).clip(CircleShape).background(Green50), contentAlignment = Alignment.Center) {
                                                AppIcon(AppGlyph.PLUS, Green700, Modifier.size(18.dp), 2.dp)
                                            }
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
                            Spacer(Modifier.height(10.dp))
                            val isFavorite = chosen.food.id in s.favorites
                            SelectPill(
                                label = if (isFavorite) "已收藏" else "收藏这个食物",
                                selected = isFavorite,
                                onClick = { vm.toggleFavorite(chosen.food.id) },
                                leadingGlyph = AppGlyph.STAR,
                                leadingTint = ApricotInk,
                                leadingFilled = isFavorite,
                                role = Role.Checkbox,
                            )
                            Spacer(Modifier.height(14.dp))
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
}

@Composable
internal fun EditFoodLogDialog(s: AppUiState, entry: FoodEntryEntity, vm: JianfeiViewModel, onDismiss: () -> Unit) {
    val source = s.foods.firstOrNull { it.food.id == entry.foodId }?.food
    val initialMeal = remember(entry.id) { MealType.entries.firstOrNull { it.name == entry.mealType } ?: MealType.SNACK }
    var meal by remember(entry.id) { mutableStateOf(initialMeal) }
    var grams by remember(entry.id) { mutableStateOf(entry.grams.toDisplayText()) }
    val parsedGrams = grams.toDoubleOrNull()
    val validation = if (source != null && parsedGrams != null) {
        FoodEntryEditRules.evaluate(
            meal = meal.name, grams = parsedGrams, originalGrams = entry.grams,
            originalPortionLabel = entry.portionLabel, kcalPer100g = source.kcalPer100g,
            proteinPer100g = source.proteinPer100g, fatPer100g = source.fatPer100g, carbsPer100g = source.carbsPer100g,
        )
    } else null
    val valid = validation is FoodEntryEditValidation.Valid
    val changed = meal != initialMeal || parsedGrams != entry.grams
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(.84f),
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), color = Bg, shadowElevation = 18.dp,
            ) {
                Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp)) {
                    Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Line))
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconCircleButton(AppGlyph.CLOSE, "关闭", onClick = onDismiss, background = Paper, tint = Green800, size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            LabelText("编辑饮食记录")
                            Spacer(Modifier.height(3.dp))
                            Text(entry.nameSnapshot, style = MaterialTheme.typography.headlineMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (source == null) {
                        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.Center) {
                            NoteBox("这条记录暂时不能修改", "原始食物资料已不可用，无法可靠地重算营养。可以先删除这条记录，再重新记一次。")
                        }
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton("关闭", onDismiss, trailingArrow = false)
                    } else {
                        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                            SoftCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = Paper, contentPadding = PaddingValues(15.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val tone = toneForFood(source.name)
                                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(tone.background), contentAlignment = Alignment.Center) {
                                        AppIcon(tone.glyph, tone.foreground, Modifier.size(24.dp), 1.8.dp)
                                    }
                                    Spacer(Modifier.width(11.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("每 100 g 的营养参考", color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                        Spacer(Modifier.height(2.dp))
                                        Text("${source.kcalPer100g.toDisplayText()} kcal · 蛋白 ${source.proteinPer100g.toDisplayText()} g · 碳水 ${source.carbsPer100g.toDisplayText()} g · 脂肪 ${source.fatPer100g.toDisplayText()} g", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            SectionTitle("放进哪一餐")
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MealType.entries.forEach { option -> SelectPill(option.label, meal == option, onClick = { meal = option }) }
                            }
                            Spacer(Modifier.height(14.dp))
                            SectionTitle("这次吃了多少")
                            Spacer(Modifier.height(6.dp))
                            NumberField("克数（1–2000 g）", grams, { grams = it }, Modifier.fillMaxWidth())
                            (validation as? FoodEntryEditValidation.Invalid)?.let { invalid ->
                                Spacer(Modifier.height(6.dp))
                                Text(invalid.message, color = Danger, fontSize = 12.sp, lineHeight = 17.sp)
                            }
                            Spacer(Modifier.height(12.dp))
                            if (validation is FoodEntryEditValidation.Valid) {
                                val n = validation.snapshot
                                NoteBox(
                                    "调整后约 ${n.kcal} kcal",
                                    "蛋白质 ${n.proteinG.toDisplayText()} g · 碳水 ${n.carbsG.toDisplayText()} g · 脂肪 ${n.fatG.toDisplayText()} g。保存后会按新份量重算并写入营养快照。",
                                )
                                if (entry.portionLabel != null && parsedGrams != entry.grams) {
                                    Spacer(Modifier.height(8.dp))
                                    Text("克数改变后，原份量标记「${entry.portionLabel}」会被清除，避免把新份量误标成原份量。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                                }
                            }
                            if (!changed && valid) {
                                Spacer(Modifier.height(10.dp))
                                Text("调整餐次或克数后即可保存。", color = Muted, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(
                            if (changed) "保存修改" else "还没有改动",
                            onClick = {
                                val current = validation as? FoodEntryEditValidation.Valid ?: return@PrimaryButton
                                parsedGrams?.let { vm.updateFood(entry.id, it, current.mealType.name); onDismiss() }
                            },
                            enabled = valid && changed, trailingArrow = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.CustomFoodForm(
    vm: JianfeiViewModel,
    initialName: String,
    foods: List<FoodWithPortions>,
    onSaved: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var portionLabel by remember { mutableStateOf("1 份") }
    var portionGrams by remember { mutableStateOf("100") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().weight(1f)) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            SoftCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Green50, contentPadding = PaddingValues(14.dp)) {
                Text("照着你手边的包装或食谱填", color = Green900, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                Spacer(Modifier.height(4.dp))
                Text("营养值按每 100 g 填写；热量取整数，蛋白质、脂肪、碳水保留到 0.1 g。", color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(12.dp))
            QingheField(name, { name = it; error = null }, "食物名称", Modifier.fillMaxWidth(), placeholder = "例如：自制番茄牛肉汤")
            Spacer(Modifier.height(12.dp))
            SectionTitle("每 100 g 的营养")
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberField("热量 kcal", kcal, { kcal = it; error = null }, Modifier.weight(1f))
                NumberField("蛋白质 g", protein, { protein = it; error = null }, Modifier.weight(1f))
            }
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberField("脂肪 g", fat, { fat = it; error = null }, Modifier.weight(1f))
                NumberField("碳水 g", carbs, { carbs = it; error = null }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            SectionTitle("你常吃的一份是多少")
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                QingheField(portionLabel, { portionLabel = it; error = null }, "份量名称", Modifier.weight(1.1f), placeholder = "1 份 / 1 杯")
                NumberField("这份多少 g", portionGrams, { portionGrams = it; error = null }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            NoteBox("只在你的手机里", "不联网也能搜到并记录它；之后更新演示食物库，不会删掉你的自定义食物。")
            Spacer(Modifier.height(6.dp))
        }
        error?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = Danger, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton(
            "保存自定义食物",
            onClick = {
                val draft = CustomFoodDraft(name, kcal, protein, fat, carbs, portionLabel, portionGrams)
                when (val result = CustomFoodRules.validate(draft)) {
                    is CustomFoodValidation.Invalid -> error = result.message
                    is CustomFoodValidation.Valid -> {
                        if (foods.any { it.food.name.equals(result.values.name, ignoreCase = true) }) {
                            error = "已有同名食物，可以直接搜索使用。"
                        } else {
                            error = null
                            vm.addCustomFood(draft)
                            onSaved(result.values.name)
                        }
                    }
                }
            },
            trailingArrow = false,
        )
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
                        Modifier.fillMaxWidth().padding(bottom = 5.dp).defaultMinSize(minHeight = Dimens.TouchMin).clip(shape).background(if (active) Green50 else SurfaceSoft.copy(alpha = .7f))
                            .border(1.dp, if (active) Green600 else Line, shape).selectable(selected = active, role = Role.RadioButton) { selected = item }.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(AppGlyph.EXERCISE, if (active) Green700 else Muted, Modifier.size(18.dp), 1.8.dp)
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
