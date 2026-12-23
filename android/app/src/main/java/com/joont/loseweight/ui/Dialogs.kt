package com.joont.loseweight.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.joont.loseweight.R
import com.joont.loseweight.data.FoodBatchItem
import com.joont.loseweight.data.local.ExerciseCatalogEntity
import com.joont.loseweight.data.local.ExerciseEntryEntity
import com.joont.loseweight.data.local.FoodEntryEntity
import com.joont.loseweight.data.local.FoodWithPortions
import com.joont.loseweight.data.local.UserProfileEntity
import com.joont.loseweight.domain.model.ActivityLevel
import com.joont.loseweight.domain.model.EnergySex
import com.joont.loseweight.domain.model.ExerciseIntensity
import com.joont.loseweight.domain.model.MealType
import com.joont.loseweight.domain.model.NutritionSnapshot
import com.joont.loseweight.domain.model.PlanInput
import com.joont.loseweight.domain.model.PlanOutcome
import com.joont.loseweight.domain.review.RuleCode
import com.joont.loseweight.domain.reminder.ReminderSchedule
import com.joont.loseweight.domain.rules.CustomFoodDraft
import com.joont.loseweight.domain.rules.CustomFoodRules
import com.joont.loseweight.domain.rules.CustomFoodValidation
import com.joont.loseweight.domain.rules.EnergyPlanCalculator
import com.joont.loseweight.domain.rules.ExerciseCalculator
import com.joont.loseweight.domain.rules.FoodEntryEditRules
import com.joont.loseweight.domain.rules.FoodEntryEditValidation
import com.joont.loseweight.domain.rules.FoodFilter
import com.joont.loseweight.domain.rules.FoodSearchCandidate
import com.joont.loseweight.domain.rules.FoodSearchRules
import com.joont.loseweight.domain.rules.MealFoodUsage
import com.joont.loseweight.domain.rules.MealSuggestionRules
import com.joont.loseweight.domain.rules.NutritionCalculator
import com.joont.loseweight.domain.rules.WeightTrendCalculator
import com.joont.loseweight.ui.ai.AiMark
import com.joont.loseweight.ui.theme.*
import java.time.LocalDate
import java.time.LocalTime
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
    ActionButton(
        text = text,
        onClick = onClick, enabled = enabled,
        danger = danger,
    )
}

@Composable
private fun CancelButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    ActionButton(text = text, onClick = onClick, enabled = enabled, filled = false)
}

@Composable
internal fun DeleteConfirmDialog(title: String, message: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Paper,
        shape = RoundedCornerShape(20.dp),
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
private fun NoteBox(title: String, body: String, tint: Color = SuccessSoft) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tint).border(1.dp, Line, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(2.dp))
        Text(body, color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp)
    }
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
        onDismissRequest = onDismiss, containerColor = Paper, shape = RoundedCornerShape(20.dp),
        title = { DialogTitle("轻提醒", "提醒时间") },
        text = {
            QingheField(
                value = value,
                onValueChange = { value = it.filter { c -> c.isDigit() || c == ':' }.take(5) },
                label = "时间",
                modifier = Modifier.fillMaxWidth(),
                placeholder = "07:30",
                helperText = hint,
                isError = parsed != null && !allowed,
            )
        },
        confirmButton = { ConfirmButton("保存", enabled = allowed) { if (parsed != null && allowed) onSave(parsed) } },
        dismissButton = { CancelButton("取消", onClick = onDismiss) },
    )
}

@Composable
internal fun ProfileEditContent(s: AppUiState, vm: LoseWeightViewModel) {
    val p = s.profile
    if (p == null) {
        NoteBox("还没有身体档案", "完成健康筛查并生成计划后，可以在这里调整。")
        return
    }
    val initialWeight = s.weights.lastOrNull()?.weightKg ?: p.startWeightKg
    val initialSex = runCatching { EnergySex.valueOf(p.sexForEnergy) }.getOrNull()
        ?.takeIf { it != EnergySex.UNSPECIFIED }
    val initialActivity = runCatching { ActivityLevel.valueOf(p.activityLevel) }.getOrDefault(ActivityLevel.LIGHT)
    var name by remember(s.prefs.displayName) { mutableStateOf(s.prefs.displayName) }
    var age by remember { mutableStateOf(p.ageYears.toString()) }
    var height by remember { mutableStateOf(p.heightCm.toDisplayText()) }
    var goal by remember { mutableStateOf(p.currentWeightGoalKg.toDisplayText()) }
    var weight by remember { mutableStateOf(initialWeight.toDisplayText()) }
    var confirmAnomaly by remember { mutableStateOf(false) }
    var sex by remember { mutableStateOf(initialSex) }
    var activity by remember { mutableStateOf(initialActivity) }
    val a = age.toIntOrNull(); val h = height.toDoubleOrNull(); val w = weight.toDoubleOrNull(); val g = goal.toDoubleOrNull()
    val selectedSex = sex
    val weightToday = s.weights.lastOrNull { it.epochDay == s.today.toEpochDay() }
    val previousWeight = s.weights.filter { it.id != weightToday?.id }.maxByOrNull { it.epochDay }
    val latestWeight = s.weights.maxByOrNull { it.epochDay }
    val weightChanged = w != null &&
        (latestWeight == null || NutritionCalculator.round1(latestWeight.weightKg) != NutritionCalculator.round1(w))
    val weightAnomaly = w != null && weightChanged &&
        WeightTrendCalculator.needsAnomalyConfirmation(NutritionCalculator.round1(w), previousWeight?.weightKg, previousWeight == null)
    val outcome = if (a != null && h != null && w != null && g != null && selectedSex != null) {
        EnergyPlanCalculator.evaluate(PlanInput(a, h, w, g, selectedSex, activity), true)
    } else {
        null
    }
    val hasChanges = profileEditHasChanges(
        profile = p,
        initialWeightKg = initialWeight,
        initialSex = initialSex,
        age = age,
        height = height,
        weight = weight,
        goal = goal,
        sex = sex,
        activity = activity,
        initialActivity = initialActivity,
    )
    val nameChanged = name.trim() != s.prefs.displayName
    val profileReady = outcome is PlanOutcome.Eligible && sex != null && (!weightAnomaly || confirmAnomaly) &&
        a != null && h != null && w != null && g != null
    val canSave = (nameChanged || hasChanges) && (!hasChanges || profileReady)
    PageSectionHeader("基本资料")
    Spacer(Modifier.height(6.dp))
    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            QingheField(
                value = name,
                onValueChange = { name = it.take(20) },
                label = "怎么称呼你",
                modifier = Modifier.fillMaxWidth(),
                placeholder = "例如：小禾",
            )
            QingheField(
                value = age,
                onValueChange = { age = it.filter(Char::isDigit).take(3) },
                label = "年龄",
                modifier = Modifier.fillMaxWidth(),
                keyboardType = KeyboardType.Number,
                suffix = "岁",
            )
            QingheField(
                value = height,
                onValueChange = { height = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                label = "身高",
                modifier = Modifier.fillMaxWidth(),
                keyboardType = KeyboardType.Number,
                suffix = "cm",
            )
            QingheField(
                value = weight,
                onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' }.take(6); confirmAnomaly = false },
                label = "体重",
                modifier = Modifier.fillMaxWidth(),
                keyboardType = KeyboardType.Number,
                suffix = "kg",
            )
            QingheField(
                value = goal,
                onValueChange = { goal = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                label = "目标体重",
                modifier = Modifier.fillMaxWidth(),
                keyboardType = KeyboardType.Number,
                suffix = "kg",
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    PageSectionHeader("生理信息与活动量", meta = "仅用于能量估算")
    Spacer(Modifier.height(6.dp))
    SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("生理性别", color = Muted, style = AppText.Body, modifier = Modifier.weight(1f))
            SegmentedSelector(
                options = listOf(EnergySex.FEMALE, EnergySex.MALE),
                selected = sex,
                onSelect = { sex = it },
                modifier = Modifier.width(168.dp),
                label = { it.label },
            )
        }
        ProfileRowDivider()
        Spacer(Modifier.height(6.dp))
        Text("日常活动量", color = Ink, style = AppText.Body, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        ActivityLevel.entries.forEach { level ->
            val selected = activity == level
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (selected) AccentSoft else Color.Transparent)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { activity = level })
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(16.dp).clip(CircleShape)
                        .background(if (selected) Amber else Color.Transparent)
                        .border(1.dp, if (selected) Amber else Faint, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) Box(Modifier.size(6.dp).clip(CircleShape).background(Paper))
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    level.label,
                    color = if (selected) Amber else InkSoft,
                    style = AppText.Body,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
    Spacer(Modifier.height(10.dp))
    when {
        !hasChanges && !nameChanged -> Text("没有修改时不会重新计算预算。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        !hasChanges -> Text("称呼会立即保存；身体信息未改动，不会重新计算预算。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        outcome is PlanOutcome.Eligible -> BudgetPreview(outcome.targets.kcal, outcome.targets.proteinG)
        outcome is PlanOutcome.Rejected -> NoteBox("暂不能按这组信息调整", outcome.message, ApricotSoft.copy(alpha = .72f))
        else -> NoteBox("请填写完整", "年龄、身高、当前体重、目标体重与性别都需要填写，才能重新估算。")
    }
    if (weightAnomaly && !confirmAnomaly) {
        Spacer(Modifier.height(8.dp))
        NoteBox("和上次相差超过 3 kg", "可能是一次波动或输入错误。确认是真实读数后再保存。", ApricotSoft.copy(alpha = .66f))
        Spacer(Modifier.height(6.dp))
        SecondaryButton("确认读数，仍然保存", { confirmAnomaly = true })
    } else if (weightAnomaly && confirmAnomaly) {
        Spacer(Modifier.height(8.dp))
        Text("已确认这是实际称重读数。", color = ApricotInk, fontSize = 12.sp, lineHeight = 18.sp)
    }
    Spacer(Modifier.height(16.dp))
    PrimaryButton(
        text = when {
            hasChanges -> "保存并重估"
            nameChanged -> "保存称呼"
            else -> "没有改动"
        },
        onClick = {
            if (nameChanged) vm.saveName(name.trim())
            if (hasChanges) {
                val out = outcome
                val chosenSex = sex
                if (out is PlanOutcome.Eligible && chosenSex != null && a != null && h != null && w != null && g != null) {
                    vm.reviseProfile(PlanInput(a, h, w, g, chosenSex, activity), out.targets, confirmAnomaly)
                }
            }
        },
        enabled = canSave,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        "称呼会立即保存；身体档案改动会重新估算每日预算，只影响之后的建议。",
        color = Muted, style = AppText.Caption, modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun ProfileRowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
}

internal fun profileEditHasChanges(
    profile: UserProfileEntity,
    initialWeightKg: Double,
    initialSex: EnergySex?,
    age: String,
    height: String,
    weight: String,
    goal: String,
    sex: EnergySex?,
    activity: ActivityLevel,
    initialActivity: ActivityLevel,
): Boolean {
    val ageValue = age.toIntOrNull()
    val heightValue = height.toDoubleOrNull()
    val weightValue = weight.toDoubleOrNull()
    val goalValue = goal.toDoubleOrNull()
    val baseHeight = profile.heightCm.toDisplayText().toDoubleOrNull() ?: profile.heightCm
    val baseWeight = initialWeightKg.toDisplayText().toDoubleOrNull() ?: initialWeightKg
    val baseGoal = profile.currentWeightGoalKg.toDisplayText().toDoubleOrNull() ?: profile.currentWeightGoalKg
    return ageValue != profile.ageYears ||
        heightValue == null || abs(heightValue - baseHeight) > 0.001 ||
        weightValue == null || abs(weightValue - baseWeight) > 0.001 ||
        goalValue == null || abs(goalValue - baseGoal) > 0.001 ||
        sex != initialSex ||
        activity != initialActivity
}

private data class FoodTone(val background: Color, val foreground: Color, val glyph: AppGlyph)

@Composable
private fun toneForFood(name: String): FoodTone = when {
    "蛋" in name -> FoodTone(Butter.copy(alpha = .62f), ApricotInk, AppGlyph.SUN)
    listOf("奶", "酸奶", "奶酪", "豆浆").any { it in name } -> FoodTone(Mist, MistInk, AppGlyph.DROP)
    listOf("豆腐", "豆").any { it in name } -> FoodTone(AccentSoft, Amber, AppGlyph.LEAF)
    listOf("鸡", "牛", "肉", "鱼", "虾", "排").any { it in name } -> FoodTone(ApricotSoft, ApricotInk, AppGlyph.MEAL)
    listOf("果", "莓", "橙", "梨", "桃", "蕉", "柚", "葡萄", "瓜", "苹果").any { it in name } -> FoodTone(AccentSoft, Amber, AppGlyph.APPLE)
    else -> FoodTone(AccentSoft, Amber, AppGlyph.MEAL)
}

@Composable
private fun AiSparkleButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "addFoodAiPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "addFoodAiGlow",
    )
    Box(
        modifier.size(Dimens.TouchMin).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "问 AI" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(40.dp)
                .graphicsLayer {
                    alpha = 0.12f + 0.22f * pulse
                    scaleX = 0.82f + 0.24f * pulse
                    scaleY = 0.82f + 0.24f * pulse
                }
                .clip(CircleShape).background(Amber),
        )
        AiMark(
            modifier = Modifier.graphicsLayer {
                alpha = 0.62f + 0.38f * pulse
                scaleX = 0.9f + 0.12f * pulse
                scaleY = 0.9f + 0.12f * pulse
            },
            size = 28.dp,
            highlighted = true,
        )
    }
}

@Composable
internal fun AddFoodDialog(
    s: AppUiState,
    vm: LoseWeightViewModel,
    day: LocalDate,
    initialMeal: MealType? = null,
    onDismiss: () -> Unit,
    onAiEstimate: (String) -> Unit = {},
    onOpenAi: () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(FoodFilter.ALL) }
    var category by remember { mutableStateOf<String?>(null) }
    var multiSelect by remember { mutableStateOf(false) }
    var selectedForBatch by remember { mutableStateOf(setOf<String>()) }
    var creatingCustom by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<FoodWithPortions?>(null) }
    var grams by remember { mutableStateOf("100") }
    var meal by remember(day, initialMeal) {
        mutableStateOf(
            initialMeal?.name
                ?: s.entries
                    .filter { it.loggedEpochDay == day.toEpochDay() }
                    .maxByOrNull { it.loggedAtMillis }
                    ?.mealType
                    ?.takeIf { name -> MealType.entries.any { it.name == name } }
                ?: MealSuggestionRules.mealForHour(LocalTime.now().hour).name
        )
    }
    var label by remember { mutableStateOf<String?>(null) }
    val usage = remember(s.foodUsage) {
        s.foodUsage.associate { it.foodId to it.usageCount }
    }
    val lastUsed = remember(s.foodUsage) {
        s.foodUsage.associate { it.foodId to it.lastUsedMillis }
    }
    val mealType = runCatching { MealType.valueOf(meal) }.getOrNull()
    val ordered = FoodSearchRules.filterAndSort(
        candidates = s.foods.map { item ->
            FoodSearchCandidate(
                id = item.food.id,
                name = item.food.name,
                aliases = item.food.aliases.split("|").filter { it.isNotBlank() },
                category = item.food.category,
                isFavorite = item.food.id in s.favorites,
                usageCount = usage[item.food.id] ?: 0,
                lastUsedMillis = lastUsed[item.food.id] ?: 0L,
            )
        },
        query = query,
        filter = filter,
        category = category,
        meal = mealType,
    )
    val byId = s.foods.associateBy { it.food.id }
    val filtered = ordered.mapNotNull { byId[it] }
    val batchFoods = s.foods.filter { it.food.id in selectedForBatch }
    val defaultPortion: (FoodWithPortions) -> com.joont.loseweight.data.local.FoodPortionEntity? = { item ->
        item.portions.firstOrNull { it.isDefault } ?: item.portions.firstOrNull()
    }
    fun goBackStep(): Boolean = when {
        creatingCustom -> {
            creatingCustom = false
            true
        }
        selected != null -> {
            selected = null
            true
        }
        multiSelect -> {
            multiSelect = false
            selectedForBatch = emptySet()
            true
        }
        else -> false
    }
    Dialog(
        onDismissRequest = { if (!goBackStep()) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(modifier = Modifier.fillMaxWidth().fillMaxHeight(.93f), shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), color = Bg, shadowElevation = 18.dp) {
                Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, top = 16.dp, bottom = 12.dp)) {
                    Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Line))
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val hasBack = creatingCustom || selected != null || multiSelect
                        IconCircleButton(
                            if (hasBack) AppGlyph.ARROW_BACK else AppGlyph.CLOSE,
                            if (hasBack) "返回" else "关闭",
                            onClick = { if (!goBackStep()) onDismiss() },
                            background = Paper,
                            tint = Amber,
                            size = 48.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            LabelText(when { creatingCustom -> "只保存在这台手机里"; selected != null -> "选择份量"; multiSelect -> "可一次勾选多种"; else -> "今天的摄入" })
                            Spacer(Modifier.height(3.dp))
                            Text(when { creatingCustom -> "记一个自定义食物"; selected != null -> selected?.food?.name ?: "记一餐"; multiSelect -> "多选食物"; else -> "记一餐" }, style = MaterialTheme.typography.headlineMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (selected == null && !creatingCustom) {
                            AiSparkleButton(
                                onClick = {
                                    if (query.isNotBlank()) {
                                        val dishName = query.trim()
                                        onDismiss()
                                        onAiEstimate("帮我估算这道菜：$dishName")
                                    } else {
                                        onDismiss()
                                        onOpenAi()
                                    }
                                },
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (!creatingCustom) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MealType.entries.forEach { m ->
                                SelectPill(
                                    when (m) {
                                        MealType.BREAKFAST -> stringResource(R.string.meal_breakfast)
                                        MealType.LUNCH -> stringResource(R.string.meal_lunch)
                                        MealType.DINNER -> stringResource(R.string.meal_dinner)
                                        MealType.SNACK -> stringResource(R.string.meal_snack)
                                    },
                                    meal == m.name,
                                    onClick = { meal = m.name },
                                    compact = true,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (creatingCustom) {
                        CustomFoodForm(
                            vm = vm, initialName = query.trim(), foods = s.foods,
                            onSaved = { savedName -> query = savedName; filter = FoodFilter.ALL; category = null; creatingCustom = false },
                        )
                    } else {
                    val chosen = selected
                    if (chosen == null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CompactSearchField(query, { query = it }, "燕麦、鸡蛋、牛奶…", Modifier.weight(1f))
                            var categoryMenu by remember { mutableStateOf(false) }
                            Box {
                                val filterShape = RoundedCornerShape(10.dp)
                                Box(
                                    Modifier.size(Dimens.TouchMin)
                                        .clickable(role = Role.Button) { categoryMenu = true },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        Modifier.size(42.dp).clip(filterShape)
                                            .background(if (category != null) AccentSoft else Paper)
                                            .border(1.dp, if (category != null) Amber.copy(alpha = .45f) else Line, filterShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AppIcon(AppGlyph.FILTER, if (category != null) Amber else Muted, Modifier.size(18.dp), 1.8.dp)
                                    }
                                }
                                DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }, containerColor = Paper) {
                                    DropdownMenuItem(
                                        text = { Text("全部类别", color = if (category == null) Amber else InkSoft, fontSize = 13.sp) },
                                        onClick = { category = null; categoryMenu = false },
                                    )
                                    FoodSearchRules.categoryLabels.forEach { (key, text) ->
                                        DropdownMenuItem(
                                            text = { Text(text, color = if (category == key) Amber else InkSoft, fontSize = 13.sp) },
                                            onClick = { category = key; categoryMenu = false },
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SelectPill("常吃", filter == FoodFilter.FREQUENT, { filter = if (filter == FoodFilter.FREQUENT) FoodFilter.ALL else FoodFilter.FREQUENT }, compact = true)
                            SelectPill(
                                "收藏", filter == FoodFilter.FAVORITE, { filter = if (filter == FoodFilter.FAVORITE) FoodFilter.ALL else FoodFilter.FAVORITE },
                                leadingGlyph = AppGlyph.STAR, leadingTint = ApricotInk, leadingFilled = filter == FoodFilter.FAVORITE, role = Role.Checkbox, compact = true,
                            )
                            CompactButton(if (multiSelect) "完成" else "多选", { multiSelect = !multiSelect; selectedForBatch = emptySet() }, compact = true, filled = multiSelect)
                            CompactButton("自定义", { multiSelect = false; selectedForBatch = emptySet(); creatingCustom = true }, leadingGlyph = AppGlyph.PLUS, compact = true)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (query.isBlank() && filter == FoodFilter.ALL && category == null && !multiSelect) {
                                Text(
                                    "首屏按${mealType?.label ?: "这一餐"}常吃、收藏和常见搭配排序。",
                                    color = Muted,
                                    style = AppText.Caption,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${filtered.size} 种",
                                color = Muted,
                                style = AppText.Caption,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        if (filtered.isEmpty()) {
                            Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Box(Modifier.size(60.dp).clip(CircleShape).background(Paper), contentAlignment = Alignment.Center) { AppIcon(AppGlyph.SEARCH, Amber, Modifier.size(26.dp), 1.8.dp) }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    when {
                                        filter == FoodFilter.FAVORITE -> "还没有收藏这类食物"
                                        filter == FoodFilter.FREQUENT -> "常吃里还没有这类食物"
                                        else -> "没有找到这个食物"
                                    },
                                    color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(if (filter != FoodFilter.ALL) "切换类别或筛选试试，也可以记一个自定义食物。" else "试试更短的词，或记一个自定义食物。", color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(14.dp))
                                CompactButton("记一个自定义食物", { creatingCustom = true }, leadingGlyph = AppGlyph.PLUS, filled = true)
                                if (query.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    CompactButton(
                                        "AI 帮我估算这道菜",
                                        {
                                            val dishName = query.trim()
                                            onDismiss()
                                            onAiEstimate("帮我估算这道菜：$dishName")
                                        },
                                        leadingGlyph = AppGlyph.AI,
                                        fillWidth = true,
                                    )
                                }
                            }
                        } else {
                            var visibleCount by remember(query, filter, category) { mutableStateOf(20) }
                            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                                items(filtered.take(visibleCount), key = { it.food.id }) { item ->
                                    val tone = toneForFood(item.food.name)
                                    val isChecked = item.food.id in selectedForBatch
                                    SoftCard(
                                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = if (isChecked) AccentSoft else Paper,
                                        onClick = {
                                            if (multiSelect) {
                                                selectedForBatch = if (isChecked) selectedForBatch - item.food.id else selectedForBatch + item.food.id
                                            } else {
                                                val portion = defaultPortion(item)
                                                selected = item
                                                grams = portion?.grams?.toDisplayText() ?: "100"
                                                label = portion?.label
                                            }
                                        },
                                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(tone.background), contentAlignment = Alignment.Center) {
                                                AppIcon(tone.glyph, tone.foreground, Modifier.size(16.dp), 1.8.dp)
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(item.food.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Spacer(Modifier.height(2.dp))
                                                val estimatePrefix = if (item.food.source == "ai_estimate") "AI估算 · " else ""
                                                Text("$estimatePrefix 每 100 g · ${item.food.kcalPer100g.toDisplayText()} kcal · 蛋白 ${item.food.proteinPer100g.toDisplayText()} g", color = Muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Box(Modifier.size(28.dp).clip(CircleShape).background(if (isChecked) Amber else AccentSoft), contentAlignment = Alignment.Center) {
                                                AppIcon(if (isChecked) AppGlyph.CHECK else AppGlyph.PLUS, if (isChecked) AmberInk else Amber, Modifier.size(13.dp), 2.dp)
                                            }
                                        }
                                    }
                                }
                                if (filtered.size > visibleCount) {
                                    item {
                                        LaunchedEffect(visibleCount) { visibleCount += 20 }
                                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
                                            Text("正在加载更多…", color = Muted, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                AppIcon(AppGlyph.INFO, Muted, Modifier.size(14.dp), 1.6.dp)
                                Spacer(Modifier.width(6.dp))
                                Text("内置菜品均为项目生成的 AI 粗略估算，不是权威检测数据，仅供参考。", color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                            SoftCard(modifier = Modifier.fillMaxWidth(), shape = AppShapes.CardInset) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val tone = toneForFood(chosen.food.name)
                                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(tone.background), contentAlignment = Alignment.Center) {
                                        AppIcon(tone.glyph, tone.foreground, Modifier.size(24.dp), 1.8.dp)
                                    }
                                    Spacer(Modifier.width(11.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(if (chosen.food.source == "ai_estimate") "AI估算 · 每 100 g 营养参考" else "每 100 g 的营养参考", color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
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
                            QingheField(
                                value = grams,
                                onValueChange = { grams = it.filter { c -> c.isDigit() || c == '.' }.take(6); label = null },
                                label = "或自定义克数",
                                modifier = Modifier.fillMaxWidth(),
                                keyboardType = KeyboardType.Number,
                                suffix = "g",
                                helperText = "范围 1–2000 g",
                            )
                            Spacer(Modifier.height(14.dp))
                            val g = grams.toDoubleOrNull()
                            if (g != null && g in 1.0..2000.0) {
                                val n = com.joont.loseweight.domain.rules.NutritionCalculator.forEntry(chosen.food.kcalPer100g, chosen.food.proteinPer100g, chosen.food.fatPer100g, chosen.food.carbsPer100g, g)
                                NoteBox("这一份约 ${n.kcal} kcal", "蛋白质 ${n.proteinG.toDisplayText()} g · 碳水 ${n.carbsG.toDisplayText()} g · 脂肪 ${n.fatG.toDisplayText()} g。加入后会保存当时的营养快照。")
                            } else if (g != null) {
                                Text("请输入 1–2000 g 之间的份量。", color = Danger, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(
                            "记入摄入", onClick = {
                                val g = grams.toDoubleOrNull()
                                if (g != null && g in 1.0..2000.0) { vm.addFood(chosen.food.id, g, meal, label, day); onDismiss() }
                            }, enabled = grams.toDoubleOrNull()?.let { it in 1.0..2000.0 } == true,
                        )
                    }
                    if (multiSelect) {
                        Spacer(Modifier.height(8.dp))
                        if (batchFoods.isNotEmpty()) {
                            Text("已选 ${batchFoods.size} 种 · 每项先按默认份量，加入${MealType.entries.firstOrNull { it.name == meal }?.label ?: "这一餐"}", color = InkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Text("勾选几种常一起吃的食物，再统一选餐次；每一种都会按默认份量记录。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(
                            if (batchFoods.isEmpty()) "先勾选食物" else "记入摄入 · 已选 ${batchFoods.size} 种",
                            onClick = {
                                val items = batchFoods.map { item ->
                                    val portion = defaultPortion(item)
                                    FoodBatchItem(item.food.id, portion?.grams ?: 100.0, portion?.label)
                                }
                                vm.addFoods(items, meal, day)
                                onDismiss()
                            },
                            enabled = batchFoods.isNotEmpty(),
                        )
                    }
                    }
                }
            }
        }
    }
}

/** 身体档案底部的新预算预演：一个大数字 + 蛋白，比整段提示更好扫读。 */
@Composable
private fun BudgetPreview(kcal: Int, protein: Int) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AccentSoft).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("新预算", color = Muted, fontSize = 10.5.sp)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$kcal", color = Ink, fontFamily = DisplayFont, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                    Text(" kcal / 天", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
                }
            }
            Text("蛋白 $protein g", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 4.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text("从明天生效，旧计划留在历史；改当前体重会同步记入今天。", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable
internal fun EditFoodLogDialog(
    s: AppUiState,
    entry: FoodEntryEntity,
    vm: LoseWeightViewModel,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val source = s.foods.firstOrNull { it.food.id == entry.foodId }?.food
    val usesRecordedSnapshot = entry.foodId == null
    val canEdit = source != null || usesRecordedSnapshot
    val initialMeal = remember(entry.id) { MealType.entries.firstOrNull { it.name == entry.mealType } ?: MealType.SNACK }
    var meal by remember(entry.id) { mutableStateOf(initialMeal) }
    var grams by remember(entry.id) { mutableStateOf(entry.grams.toDisplayText()) }
    val parsedGrams = grams.toDoubleOrNull()
    val validation = when {
        parsedGrams == null -> null
        source != null -> FoodEntryEditRules.evaluate(
            meal = meal.name, grams = parsedGrams, originalGrams = entry.grams,
            originalPortionLabel = entry.portionLabel, kcalPer100g = source.kcalPer100g,
            proteinPer100g = source.proteinPer100g, fatPer100g = source.fatPer100g, carbsPer100g = source.carbsPer100g,
        )
        usesRecordedSnapshot -> FoodEntryEditRules.evaluateFromRecordedSnapshot(
            meal = meal.name, grams = parsedGrams, originalGrams = entry.grams,
            originalPortionLabel = entry.portionLabel,
            recorded = NutritionSnapshot(entry.kcal, entry.proteinG, entry.fatG, entry.carbsG),
        )
        else -> null
    }
    val valid = validation is FoodEntryEditValidation.Valid
    val changed = meal != initialMeal || parsedGrams != entry.grams
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(.84f),
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), color = Bg, shadowElevation = 18.dp,
            ) {
                Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, top = 16.dp, bottom = 12.dp)) {
                    Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Line))
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconCircleButton(AppGlyph.CLOSE, "关闭", onClick = onDismiss, background = Paper, tint = Amber, size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            LabelText("编辑饮食记录")
                            Spacer(Modifier.height(3.dp))
                            Text(entry.nameSnapshot, style = MaterialTheme.typography.headlineMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (!canEdit) {
                        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.Center) {
                            NoteBox("这条记录暂时不能修改", "原始食物资料已不可用，无法可靠地重算营养。可以先删除这条记录，再重新记一次。")
                        }
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton("关闭", onDismiss)
                        if (onDelete != null) {
                            Spacer(Modifier.height(4.dp))
                            DeleteLogButton("删除这条饮食记录", onDelete)
                        }
                    } else {
                        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                            SoftCard(modifier = Modifier.fillMaxWidth(), shape = AppShapes.CardInset) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val tone = toneForFood(source?.name ?: entry.nameSnapshot)
                                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(tone.background), contentAlignment = Alignment.Center) {
                                        AppIcon(tone.glyph, tone.foreground, Modifier.size(24.dp), 1.8.dp)
                                    }
                                    Spacer(Modifier.width(11.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            if (source != null) "每 100 g 的营养参考" else stringResource(R.string.food_edit_snapshot_title),
                                            color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            if (source != null) {
                                                "${source.kcalPer100g.toDisplayText()} kcal · 蛋白 ${source.proteinPer100g.toDisplayText()} g · 碳水 ${source.carbsPer100g.toDisplayText()} g · 脂肪 ${source.fatPer100g.toDisplayText()} g"
                                            } else {
                                                "${entry.kcal} kcal · 蛋白 ${entry.proteinG.toDisplayText()} g · 碳水 ${entry.carbsG.toDisplayText()} g · 脂肪 ${entry.fatG.toDisplayText()} g"
                                            },
                                            color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
                                        )
                                    }
                                }
                            }
                            if (usesRecordedSnapshot) {
                                Spacer(Modifier.height(6.dp))
                                Text(stringResource(R.string.food_edit_snapshot_hint), color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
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
                            QingheField(
                                value = grams,
                                onValueChange = { grams = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                                label = "克数",
                                modifier = Modifier.fillMaxWidth(),
                                keyboardType = KeyboardType.Number,
                                suffix = "g",
                                helperText = (validation as? FoodEntryEditValidation.Invalid)?.message ?: "范围 1–2000 g",
                                isError = validation is FoodEntryEditValidation.Invalid,
                            )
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
                            enabled = valid && changed,
                        )
                        if (onDelete != null) {
                            Spacer(Modifier.height(4.dp))
                            DeleteLogButton("删除这条饮食记录", onDelete)
                        }
                    }
                }
            }
        }
    }
}

/** 编辑弹层里的低强调删除入口；真正的删除仍由外层确认框执行。 */
@Composable
private fun DeleteLogButton(text: String, onDelete: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = Dimens.TouchMin).clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onDelete),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Danger, style = AppText.Label, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ColumnScope.CustomFoodForm(
    vm: LoseWeightViewModel,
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
            Text("照着你手边的包装或食谱填", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Spacer(Modifier.height(3.dp))
            Text("营养值按每 100 g 填写；热量取整数，蛋白质、脂肪、碳水保留到 0.1 g。", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(14.dp))
            QingheField(
                value = name,
                onValueChange = { name = it; error = null },
                label = "名称",
                modifier = Modifier.fillMaxWidth(),
                placeholder = "例如：自制番茄牛肉汤",
            )
            Spacer(Modifier.height(14.dp))
            SectionTitle("每 100 g 的营养")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QingheField(
                    value = kcal,
                    onValueChange = { kcal = it; error = null },
                    label = "热量",
                    modifier = Modifier.weight(1f),
                    keyboardType = KeyboardType.Number,
                    suffix = "kcal",
                )
                QingheField(
                    value = protein,
                    onValueChange = { protein = it; error = null },
                    label = "蛋白质",
                    modifier = Modifier.weight(1f),
                    keyboardType = KeyboardType.Number,
                    suffix = "g",
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QingheField(
                    value = fat,
                    onValueChange = { fat = it; error = null },
                    label = "脂肪",
                    modifier = Modifier.weight(1f),
                    keyboardType = KeyboardType.Number,
                    suffix = "g",
                )
                QingheField(
                    value = carbs,
                    onValueChange = { carbs = it; error = null },
                    label = "碳水",
                    modifier = Modifier.weight(1f),
                    keyboardType = KeyboardType.Number,
                    suffix = "g",
                )
            }
            Spacer(Modifier.height(14.dp))
            SectionTitle("你常吃的一份是多少")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                QingheField(
                    value = portionLabel,
                    onValueChange = { portionLabel = it; error = null },
                    label = "份量",
                    modifier = Modifier.weight(1.1f),
                    placeholder = "1 份 / 1 杯",
                )
                QingheField(
                    value = portionGrams,
                    onValueChange = { portionGrams = it; error = null },
                    label = "克数",
                    modifier = Modifier.weight(1f),
                    keyboardType = KeyboardType.Number,
                    suffix = "g",
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        error?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = Danger, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            ConfirmButton(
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
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
}

@Composable
internal fun WeightDialog(s: AppUiState, vm: LoseWeightViewModel, day: LocalDate, onDismiss: () -> Unit) {
    var recordDay by remember { mutableStateOf(day) }
    val existing = s.weights.lastOrNull { it.epochDay == recordDay.toEpochDay() }
    val existingWaist = s.waist.lastOrNull { it.epochDay == recordDay.toEpochDay() }
    var kg by remember { mutableStateOf((existing?.weightKg ?: s.weights.lastOrNull()?.weightKg ?: s.profile?.startWeightKg ?: 60.0).toDisplayText()) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var confirmAnomaly by remember { mutableStateOf(false) }
    var waist by remember { mutableStateOf(existingWaist?.waistCm?.toDisplayText() ?: "") }
    var confirmDelete by remember(recordDay) { mutableStateOf(false) }
    val value = kg.toDoubleOrNull()
    val valid = value != null && value in 20.0..300.0
    val waistValue = waist.toDoubleOrNull()
    val waistValid = waist.isBlank() || (waistValue != null && waistValue in 30.0..250.0)
    val previous = s.weights.filter { it.id != existing?.id }.maxByOrNull { it.epochDay }
    val changed = existing == null ||
        (value != null && NutritionCalculator.round1(value) != NutritionCalculator.round1(existing.weightKg))
    val anomaly = valid && changed &&
        WeightTrendCalculator.needsAnomalyConfirmation(NutritionCalculator.round1(value!!), previous?.weightKg, previous == null)
    fun chooseDay(candidate: LocalDate) {
        recordDay = candidate
        val weight = s.weights.lastOrNull { it.epochDay == candidate.toEpochDay() }
        kg = (weight?.weightKg ?: s.weights.lastOrNull()?.weightKg ?: s.profile?.startWeightKg ?: 60.0).toDisplayText()
        note = weight?.note ?: ""
        waist = s.waist.lastOrNull { it.epochDay == candidate.toEpochDay() }?.waistCm?.toDisplayText() ?: ""
        confirmAnomaly = false
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Paper, shape = RoundedCornerShape(20.dp),
        title = { DialogTitle("身体的变化", "记录体重和腰围") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("记录日期 · 可补记 30 天", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(7.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (offset in 0..29) {
                        val candidate = s.today.minusDays(offset.toLong())
                        SelectPill(
                            when (offset) { 0 -> "今天"; 1 -> "昨天"; else -> candidate.cnMonthDay() },
                            recordDay == candidate,
                            { chooseDay(candidate) },
                            compact = true,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QingheField(
                        value = kg,
                        onValueChange = { kg = it.filter { c -> c.isDigit() || c == '.' }.take(6); confirmAnomaly = false },
                        label = "体重",
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number,
                        suffix = "kg",
                    )
                    QingheField(
                        value = waist,
                        onValueChange = { waist = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                        label = "腰围",
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number,
                        suffix = "cm",
                        helperText = if (!waistValid) "可留空；范围 30–250 cm" else null,
                        isError = !waistValid,
                    )
                }
                if (existing != null || existingWaist != null) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        if (existing != null) "这一天已有记录，保存会更新它。" else "这一天已有腰围记录，保存会更新它。",
                        color = Amber, fontSize = 12.sp,
                    )
                }
                if (anomaly && !confirmAnomaly) { Spacer(Modifier.height(9.dp)); NoteBox("和上次相差超过 3 kg", "可能是一次波动或输入错误。确认是真实读数后再保存，不会因为单次数值改变预算。", ApricotSoft.copy(alpha = .66f)) }
                if (confirmAnomaly) { Spacer(Modifier.height(8.dp)); Text("已确认这是实际称重读数，仍按单日记录保存；调整判断会等待完整趋势。", color = ApricotInk, fontSize = 12.sp, lineHeight = 18.sp) }
                Spacer(Modifier.height(10.dp))
                QingheField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = "备注",
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "可选，例如：运动后、经期前",
                )
                if (existing != null || existingWaist != null) {
                    Spacer(Modifier.height(8.dp))
                    DeleteLogButton(
                        when {
                            existing != null && existingWaist != null -> "删除这天的身体记录"
                            existing != null -> "删除这天的体重记录"
                            else -> "删除这天的腰围记录"
                        },
                    ) { confirmDelete = true }
                }
            }
        },
        confirmButton = {
            ConfirmButton("保存", enabled = valid && waistValid && (!anomaly || confirmAnomaly)) {
                if (valid && waistValid) {
                    vm.saveWeight(recordDay, value!!, note, confirmedAnomaly = confirmAnomaly)
                    if (!waist.isBlank()) waistValue?.let { vm.saveWaist(recordDay, it) }
                    onDismiss()
                }
            }
        },
        dismissButton = {
            if (valid && anomaly && !confirmAnomaly) CancelButton("确认读数，仍然记录") { confirmAnomaly = true }
            else CancelButton("取消", onClick = onDismiss)
        },
    )
    if (confirmDelete && (existing != null || existingWaist != null)) {
        val summary = buildList {
            existing?.let { add("体重 ${it.weightKg.toDisplayText()} kg") }
            existingWaist?.let { add("腰围 ${it.waistCm.toDisplayText()} cm") }
        }.joinToString("、")
        DeleteConfirmDialog(
            title = "删除这天的身体记录？",
            message = "将删除 ${recordDay.cnMonthDay()} 的 $summary。趋势曲线与摘要会重新计算，删除后无法恢复。",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                existing?.let { vm.deleteWeight(it.id) }
                existingWaist?.let { vm.deleteWaist(it.id) }
                confirmDelete = false
                onDismiss()
            },
        )
    }
}

@Composable
internal fun ExerciseDialog(
    s: AppUiState,
    vm: LoseWeightViewModel,
    day: LocalDate,
    existing: ExerciseEntryEntity? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var selected by remember(existing?.id) { mutableStateOf(s.catalog.firstOrNull { it.id == existing?.exerciseTypeId }) }
    var minutes by remember(existing?.id) { mutableStateOf(existing?.durationMin?.toString() ?: "30") }
    var intensity by remember(existing?.id) { mutableStateOf(runCatching { ExerciseIntensity.valueOf(existing?.intensity ?: "") }.getOrDefault(ExerciseIntensity.MODERATE)) }
    var note by remember(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var strengthCompleted by remember(existing?.id) { mutableStateOf(existing?.isStrength == true) }
    var manualEntry by remember(existing?.id) { mutableStateOf(existing != null && existing.met == 0.0 && existing.exerciseTypeId != "other") }
    var manualKcal by remember(existing?.id) { mutableStateOf(if (existing != null && existing.met == 0.0) existing.kcalEstimated.toString() else "") }
    var selectionReady by remember(existing?.id) { mutableStateOf(false) }
    val mins = minutes.toIntOrNull()
    val weight = if (existing != null && existing.exerciseTypeId == selected?.id && !existing.wasManual()) existing.weightSnapshotKg
    else s.weights.lastOrNull()?.weightKg ?: s.profile?.startWeightKg
    val needsManual = manualEntry || selected?.id == "other"
    val manualValue = manualKcal.toIntOrNull()
    val valid = selected != null && mins != null && mins in 1..1440 &&
        if (needsManual) manualValue != null && manualValue in 1..3000 else weight != null
    val exerciseScroll = rememberScrollState()
    LaunchedEffect(selected?.id) {
        if (!selectionReady) { selectionReady = true; return@LaunchedEffect }
        manualEntry = selected?.id == "other"
        manualKcal = ""
        if (selected != null) {
            withFrameNanos { }
            exerciseScroll.animateScrollTo(exerciseScroll.maxValue)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Paper, shape = RoundedCornerShape(20.dp),
        title = { Text(if (existing == null) "记录运动" else "编辑运动", style = MaterialTheme.typography.headlineMedium, color = Ink) },
        text = {
            Column(Modifier.verticalScroll(exerciseScroll)) {
                Text("选择运动", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(7.dp))
                s.catalog.chunked(2).forEach { rowItems ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        rowItems.forEach { item ->
                            val active = selected?.id == item.id
                            val shape = RoundedCornerShape(12.dp)
                            Box(
                                Modifier.weight(1f).heightIn(min = Dimens.TouchMin).clip(shape)
                                    .selectable(selected = active, role = Role.RadioButton) { selected = item },
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 34.dp)
                                        .background(if (active) AccentSoft else SurfaceSoft.copy(alpha = .7f))
                                        .border(1.dp, if (active) Amber else Line, shape)
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AppIcon(exerciseGlyph(item.id), if (active) Amber else Muted, Modifier.size(14.dp), 1.7.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        item.name, modifier = Modifier.weight(1f),
                                        color = if (active) Ink else InkSoft, fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.height(8.dp))
                QingheField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit).take(4) },
                    label = "时长",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardType = KeyboardType.Number,
                    suffix = "分钟",
                )
                Spacer(Modifier.height(10.dp))
                Text("运动强度（仅记录）", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ExerciseIntensity.entries.forEach { option ->
                        SelectPill("${option.label}强度", intensity == option, { intensity = option }, Modifier.weight(1f), compact = true)
                    }
                }
                if (selected?.id == "strength") {
                    Spacer(Modifier.height(8.dp))
                    SelectPill("这次力量训练已完成", strengthCompleted, { strengthCompleted = !strengthCompleted }, leadingGlyph = AppGlyph.CHECK, role = Role.Checkbox, compact = true)
                }
                Spacer(Modifier.height(11.dp))
                if (selected != null) {
                    if (selected?.id != "other") {
                        SelectPill("改为手动填写消耗", manualEntry, { manualEntry = !manualEntry; manualKcal = "" }, role = Role.Checkbox, compact = true)
                        Spacer(Modifier.height(8.dp))
                    }
                    if (needsManual) {
                        QingheField(
                            value = manualKcal,
                            onValueChange = { manualKcal = it.filter(Char::isDigit).take(4) },
                            label = "本次消耗",
                            modifier = Modifier.fillMaxWidth(),
                            keyboardType = KeyboardType.Number,
                            suffix = "kcal",
                            helperText = "手动填写，范围 1–3000 kcal",
                        )
                        Spacer(Modifier.height(7.dp))
                        Text("手动数值来自你的设备或自己的估计，可能存在误差；不计入每日摄入预算。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
                val m = mins
                if (selected != null && m != null && m in 1..1440 && !needsManual && weight != null) {
                    val estimate = ExerciseCalculator.estimateKcal(selected!!.met, weight, m)
                    NoteBox("估算消耗约 $estimate kcal", "按体重 ${"%.1f".format(Locale.US, weight)} kg、目录 MET ${selected!!.met} 与时长估算。强度仅作记录，结果只是粗略值，不增加今日预算。")
                } else if (!needsManual) {
                    Text(
                        if (weight == null) "请先记录体重或建立身体档案，再估算运动消耗。" else "选好运动与时长，就会看到本次的粗略消耗估算。",
                        color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                QingheField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = "备注",
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "可选，例如：晚饭后散步",
                )
                Spacer(Modifier.height(12.dp))
                Text("如有不适请停止运动，并咨询专业人士。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(6.dp))
                if (existing != null && onDelete != null) {
                    Spacer(Modifier.height(4.dp))
                    DeleteLogButton("删除这条运动记录", onDelete)
                }
            }
        },
        confirmButton = {
            ConfirmButton("保存记录", enabled = valid) {
                selected?.let {
                    if (existing == null) vm.addExercise(
                        it.id, mins!!, intensity, day, manualKcal = if (needsManual) manualValue else null,
                        note = note, strengthCompleted = it.id == "strength" && strengthCompleted,
                    ) else vm.updateExercise(
                        existing.id, it.id, mins!!, intensity, manualKcal = if (needsManual) manualValue else null,
                        note = note, strengthCompleted = it.id == "strength" && strengthCompleted,
                    )
                    onDismiss()
                }
            }
        },
        dismissButton = { CancelButton("取消", onClick = onDismiss) },
    )
}

private fun ExerciseEntryEntity.wasManual(): Boolean = met == 0.0

/** 每种运动一个无底色的线性图标，与运动目录的 id 对应。 */
private fun exerciseGlyph(id: String): AppGlyph = when (id) {
    "walk", "brisk_walk" -> AppGlyph.WALK
    "jog", "run" -> AppGlyph.RUN
    "cycle" -> AppGlyph.BIKE
    "swim" -> AppGlyph.SWIM
    "rope" -> AppGlyph.ROPE
    "stairs" -> AppGlyph.STAIRS
    "strength" -> AppGlyph.EXERCISE
    "hiit" -> AppGlyph.HIIT
    "badminton" -> AppGlyph.RACKET
    "yoga" -> AppGlyph.LOTUS
    "stretch" -> AppGlyph.STRETCH
    else -> AppGlyph.DOTS
}

@Composable
internal fun StepsDialog(
    s: AppUiState,
    day: LocalDate,
    onDismiss: () -> Unit,
    onRequestAutoSteps: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var text by remember(day) { mutableStateOf(s.steps.firstOrNull { it.epochDay == day.toEpochDay() }?.steps?.toString().orEmpty()) }
    val value = text.toIntOrNull()
    val valid = value != null && value in 0..200000
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Paper, shape = RoundedCornerShape(20.dp),
        title = { DialogTitle("日常活动", "记录今日步数") },
        text = {
            Column {
                QingheField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(6) },
                    label = "步数",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardType = KeyboardType.Number,
                    suffix = "步",
                    helperText = "范围 0–200000 步",
                    isError = text.isNotEmpty() && !valid,
                )
                Spacer(Modifier.height(9.dp))
                NoteBox(
                    when {
                        s.stepAuto -> "自动读取中，可手动覆盖"
                        s.stepSensorAvailable -> "手动填写或开启自动计步"
                        else -> "手动记录步数"
                    },
                    when {
                        s.stepAuto -> "已在本机自动读取设备计步，手动修改当天步数会覆盖自动值；步数不会加回摄入预算。"
                        s.stepSensorAvailable -> "可以直接填写今天的步数；也可以在本机读取设备计步，原始数据不上传。步数不会加回摄入预算。"
                        else -> "当前设备不支持自动计步，可以手动填写；步数不会加回摄入预算。"
                    },
                )
                if (s.stepSensorAvailable && !s.stepAuto) {
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(
                        text = "开启自动计步",
                        onClick = onRequestAutoSteps,
                        leadingGlyph = AppGlyph.WALK,
                    )
                }
            }
        },
        confirmButton = { ConfirmButton("保存步数", enabled = valid) { value?.let(onSave); onDismiss() } },
        dismissButton = { CancelButton("取消", onClick = onDismiss) },
    )
}
