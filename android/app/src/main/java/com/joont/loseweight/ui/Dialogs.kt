package com.joont.loseweight.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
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
import com.joont.loseweight.data.local.DailyStepsEntity
import com.joont.loseweight.data.local.WaterEntryEntity
import com.joont.loseweight.data.local.UserProfileEntity
import com.joont.loseweight.domain.model.ActivityLevel
import com.joont.loseweight.domain.model.EnergySex
import com.joont.loseweight.domain.model.ExerciseIntensity
import com.joont.loseweight.domain.model.FoodIcon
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
import com.joont.loseweight.domain.rules.HouseholdPortionCatalog
import com.joont.loseweight.domain.rules.MealReuseEntry
import com.joont.loseweight.domain.rules.MealReuseItem
import com.joont.loseweight.domain.rules.MealReuseRules
import com.joont.loseweight.domain.rules.MealReuseSelection
import com.joont.loseweight.data.SavedMealCombo
import com.joont.loseweight.data.SavedMealItem
import com.joont.loseweight.domain.rules.MealFoodUsage
import com.joont.loseweight.domain.rules.MealSuggestionRules
import com.joont.loseweight.domain.rules.NutritionCalculator
import com.joont.loseweight.domain.rules.PlanOutlookCalculator
import com.joont.loseweight.domain.rules.RecordTimeRules
import com.joont.loseweight.domain.rules.WeightTrendCalculator
import com.joont.loseweight.domain.model.FoodSourceLabels
import com.joont.loseweight.ui.ai.AiMark
import com.joont.loseweight.ui.theme.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay

private fun Double.toDisplayText(): String = if (this == toLong().toDouble()) toLong().toString() else "%.1f".format(Locale.US, this)

internal fun recordDateLabel(day: LocalDate, today: LocalDate): String {
    val prefix = if (day == today) "今天 · " else ""
    val date = if (day.year == today.year) "${day.monthValue}月${day.dayOfMonth}日"
    else "${day.year}年${day.monthValue}月${day.dayOfMonth}日"
    return prefix + date
}

private fun LocalDate.toUtcDateMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecordDatePickerDialog(
    initial: LocalDate,
    today: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.toUtcDateMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                utcTimeMillis < today.plusDays(1).toUtcDateMillis()

            override fun isSelectableYear(year: Int): Boolean = year <= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { onPick(it.toUtcLocalDate()) }
                },
                enabled = state.selectedDateMillis != null,
            ) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    ) {
        DatePicker(state = state, showModeToggle = false)
    }
}

@Composable
internal fun RecordDateField(
    day: LocalDate,
    today: LocalDate,
    onDayChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "日期",
) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(shape).background(Paper).border(1.dp, Line, shape)
            .clickable(role = Role.Button) { open = true }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Muted, style = AppText.Caption, modifier = Modifier.width(42.dp))
        Text(
            recordDateLabel(day, today),
            color = Ink,
            style = AppText.Body,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Text("更改", color = Amber, style = AppText.Label, fontWeight = FontWeight.SemiBold)
    }
    if (open) {
        RecordDatePickerDialog(initial = day, today = today, onDismiss = { open = false }, onPick = {
            onDayChange(it)
            open = false
        })
    }
}

@Composable
internal fun RecordDateTimeFields(
    day: LocalDate,
    timeText: String,
    today: LocalDate,
    nowMinute: Int,
    onDayChange: (LocalDate) -> Unit,
    onTimeChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    dateLabel: String = "日期",
) {
    val error = RecordTimeRules.validate(day, timeText, today, nowMinute)
    Column(modifier) {
        RecordDateField(day = day, today = today, onDayChange = onDayChange, label = dateLabel)
        Spacer(Modifier.height(8.dp))
        QingheField(
            value = timeText,
            onValueChange = { raw ->
                onTimeChange(raw.filter { c -> c.isDigit() || c == ':' || c == '：' }.take(5))
            },
            label = "时间",
            modifier = Modifier.fillMaxWidth(),
            keyboardType = KeyboardType.Text,
            helperText = error ?: "24 小时制，例如 08:30",
            isError = error != null,
        )
    }
}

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

/**
 * 输入弹层统一铺到系统栏下方再按输入法让位；正文可滚动，操作按钮留在键盘上方。
 * 默认 Dialog 会把输入法当成窗口平移/裁剪，系统栏与输入法 inset 不可靠，所以这里显式关闭 decorFitsSystemWindows。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyboardAwareFormDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable ColumnScope.() -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().navigationBarsPadding().imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val availableHeight = maxHeight
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(max = availableHeight),
                shape = RoundedCornerShape(20.dp),
                color = Paper,
                shadowElevation = 12.dp,
            ) {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)) {
                    title()
                    Spacer(Modifier.height(12.dp))
                    Column(Modifier.weight(1f, fill = false).verticalScroll(scrollState)) { text() }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
                }
            }
        }
    }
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
internal fun WaterServingDialog(currentMl: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var value by remember { mutableStateOf(currentMl.toString()) }
    val parsed = value.toIntOrNull()
    val valid = parsed != null && parsed in 50..1000
    KeyboardAwareFormDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle("喝水", "每杯记多少") },
        text = {
            Text(
                "点一下「喝水」就按这里选的数量记。常用 250、300 或 500 ml，也可以填你常喝的水杯容量。只改变之后的记录，已有的饮水记录不会变。",
                color = InkSoft,
                fontSize = 14.sp,
                lineHeight = 22.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(250, 300, 500).forEach { ml ->
                    SelectPill("$ml ml", parsed == ml, { value = ml.toString() }, Modifier.weight(1f), compact = true)
                }
            }
            Spacer(Modifier.height(12.dp))
            QingheField(
                value = value,
                onValueChange = { value = it.filter(Char::isDigit).take(4) },
                label = "每杯水量",
                modifier = Modifier.fillMaxWidth(),
                keyboardType = KeyboardType.Number,
                suffix = "ml",
                helperText = "可填 50–1000 ml",
                isError = !valid,
            )
        },
        confirmButton = {
            ActionButton("保存杯量", { if (parsed != null && valid) onSave(parsed) }, enabled = valid)
        },
        dismissButton = { ActionButton("取消", onDismiss, filled = false) },
    )
}

@Composable
internal fun WaterLogDialog(
    s: AppUiState,
    vm: LoseWeightViewModel,
    day: LocalDate,
    onDismiss: () -> Unit,
    existing: WaterEntryEntity? = null,
    onDelete: (() -> Unit)? = null,
) {
    val initialDay = remember(existing?.id, day) {
        existing?.let { LocalDate.ofEpochDay(it.epochDay) } ?: day
    }
    val nowMillis = remember(existing?.id, day) { System.currentTimeMillis() }
    val nowMinute = remember(existing?.id, day) { RecordTimeRules.minuteOfDay(nowMillis) }
    val initialMinute = remember(existing?.id, day) {
        existing?.let { RecordTimeRules.minuteOfDay(it.loggedAtMillis) }
    }
    var recordDay by remember(existing?.id, day) { mutableStateOf(initialDay) }
    var timeText by remember(existing?.id, day) {
        mutableStateOf(existing?.let { RecordTimeRules.clockText(it.loggedAtMillis) } ?: RecordTimeRules.clockText(nowMillis))
    }
    var value by remember(existing?.id, day) {
        mutableStateOf((existing?.amountMl ?: s.prefs.waterServingMl).toString())
    }
    val parsed = value.toIntOrNull()
    val amountValid = parsed != null && parsed in 50..1000
    val recordMinute = RecordTimeRules.parseClock(timeText)
    val timeError = RecordTimeRules.validate(recordDay, timeText, s.today, nowMinute)
    val timeChanged = existing != null && (recordDay != initialDay || recordMinute != initialMinute)
    val changed = existing == null || timeChanged || parsed != existing.amountMl
    val canSave = amountValid && timeError == null && changed
    val resolvedMillis = if (existing != null && !timeChanged && recordMinute == initialMinute) {
        existing.loggedAtMillis
    } else if (recordMinute != null) {
        RecordTimeRules.millisAt(recordDay, recordMinute)
    } else nowMillis
    KeyboardAwareFormDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle("饮水", if (existing == null) "补录饮水" else "编辑饮水") },
        text = {
            RecordDateTimeFields(
                day = recordDay,
                timeText = timeText,
                today = s.today,
                nowMinute = nowMinute,
                onDayChange = { recordDay = it },
                onTimeChange = { timeText = it },
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(250, 300, 500).forEach { ml ->
                    SelectPill("$ml ml", parsed == ml, { value = ml.toString() }, Modifier.weight(1f), compact = true)
                }
            }
            Spacer(Modifier.height(12.dp))
            QingheField(
                value = value,
                onValueChange = { value = it.filter(Char::isDigit).take(4) },
                label = "饮水量",
                modifier = Modifier.fillMaxWidth(),
                keyboardType = KeyboardType.Number,
                suffix = "ml",
                helperText = "可填 50–1000 ml",
                isError = !amountValid,
            )
            if (existing != null && onDelete != null) {
                Spacer(Modifier.height(8.dp))
                DeleteLogButton("删除这条饮水记录", onDelete)
            }
        },
        confirmButton = {
            ActionButton(
                if (existing == null) "记一笔" else "保存修改",
                onClick = {
                    val ml = parsed ?: return@ActionButton
                    if (existing == null) {
                        vm.addWaterAt(recordDay, ml, resolvedMillis)
                    } else {
                        vm.updateWater(existing.id, recordDay, ml, resolvedMillis)
                    }
                    onDismiss()
                },
                enabled = canSave,
            )
        },
        dismissButton = { ActionButton("取消", onDismiss, filled = false) },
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
    val outlook = (outcome as? PlanOutcome.Eligible)?.let { eligible ->
        if (w != null && g != null) PlanOutlookCalculator.forTargets(w, g, eligible.targets) else null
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
        outcome is PlanOutcome.Eligible -> Column {
            BudgetPreview(outcome.targets.kcal, outcome.targets.proteinG)
            if (outlook != null) {
                Spacer(Modifier.height(10.dp))
                PlanOutlookDetails(outlook, Modifier.padding(horizontal = 4.dp))
            }
        }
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
internal fun AddFoodPage(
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
    var category by remember { mutableStateOf(s.prefs.foodCategory.ifBlank { null }) }
    var multiSelect by remember { mutableStateOf(false) }
    var selectedForBatch by remember { mutableStateOf(setOf<String>()) }
    var batchGrams by remember { mutableStateOf(mapOf<String, String>()) }
    var batchLabels by remember { mutableStateOf(mapOf<String, String?>()) }
    var reusing by remember { mutableStateOf(false) }
    var showReusePanel by remember { mutableStateOf(false) }
    var expandedBatchId by remember { mutableStateOf<String?>(null) }
    var transientNotice by remember { mutableStateOf<String?>(null) }
    var transientNoticeSerial by remember { mutableStateOf(0) }
    var managingCombos by remember { mutableStateOf(false) }
    var comboNameRequest by remember { mutableStateOf<MealComboNameRequest?>(null) }
    var deleteComboId by remember { mutableStateOf<String?>(null) }
    var creatingCustom by remember { mutableStateOf(false) }
    var editingFood by remember { mutableStateOf<FoodWithPortions?>(null) }
    var pendingRefreshFoodId by remember { mutableStateOf<String?>(null) }
    var pendingRefreshAfterMillis by remember { mutableStateOf(0L) }
    var selected by remember { mutableStateOf<FoodWithPortions?>(null) }
    var grams by remember { mutableStateOf("100") }
    val nowMillis = remember(day) { System.currentTimeMillis() }
    var recordDay by remember(day) { mutableStateOf(day) }
    var timeText by remember(day) { mutableStateOf(RecordTimeRules.clockText(nowMillis)) }
    val nowMinute = remember(day) { RecordTimeRules.minuteOfDay(nowMillis) }
    val timeError = RecordTimeRules.validate(recordDay, timeText, s.today, nowMinute)
    val recordMinute = RecordTimeRules.parseClock(timeText)
    val recordMillis = if (timeError == null && recordMinute != null) {
        RecordTimeRules.millisAt(recordDay, recordMinute)
    } else nowMillis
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
    val shownFoods = if (multiSelect && reusing) filtered.sortedByDescending { it.food.id in selectedForBatch } else filtered
    val batchFoods = s.foods.filter { it.food.id in selectedForBatch }
    val batchItems = batchFoods.mapNotNull { item ->
        val g = batchGrams[item.food.id]?.toDoubleOrNull()
        if (g != null && g in 1.0..2000.0) FoodBatchItem(item.food.id, g, batchLabels[item.food.id]) else null
    }
    val allBatchValid = batchFoods.isNotEmpty() && batchItems.size == batchFoods.size
    val batchKcal = batchDraftKcal(
        batchFoods.map {
            BatchDraftFood(
                id = it.food.id,
                kcalPer100g = it.food.kcalPer100g,
                proteinPer100g = it.food.proteinPer100g,
                fatPer100g = it.food.fatPer100g,
                carbsPer100g = it.food.carbsPer100g,
            )
        },
        batchGrams,
    )
    val reuseEntries = remember(s.entries) {
        s.entries.mapNotNull { entry ->
            val foodId = entry.foodId ?: return@mapNotNull null
            MealReuseEntry(entry.loggedEpochDay, entry.mealType, foodId, entry.grams, entry.portionLabel, entry.loggedAtMillis)
        }
    }
    val recentReuse = remember(reuseEntries) { MealReuseRules.latestMeal(reuseEntries) }
    val yesterdayReuse = remember(reuseEntries, day) {
        MealReuseRules.latestMealOnDay(reuseEntries, day.minusDays(1).toEpochDay())
    }
    val yesterdayName = yesterdayReuse?.let { selection ->
        MealType.entries.firstOrNull { it.name == selection.mealType }?.label
    }
    val canReuseAny = yesterdayReuse != null || recentReuse != null || s.prefs.mealCombos.isNotEmpty()
    fun clearBatchState() {
        selectedForBatch = emptySet()
        batchGrams = emptyMap()
        batchLabels = emptyMap()
        reusing = false
        expandedBatchId = null
        showReusePanel = false
        transientNotice = null
    }
    fun showTransientNotice(message: String) {
        transientNotice = message
        transientNoticeSerial += 1
    }
    fun loadReuse(selection: MealReuseSelection, label: String) {
        val available = selection.items.filter { it.foodId in byId }
        if (available.isEmpty()) {
            showReusePanel = false
            managingCombos = false
            showTransientNotice("这顿里的食物已不在本机食物库，可以搜索或用自定义食物记录。")
            return
        }
        if (selection.mealType in MealType.entries.map { it.name }) meal = selection.mealType
        query = ""
        filter = FoodFilter.ALL
        category = null
        creatingCustom = false
        managingCombos = false
        expandedBatchId = null
        showReusePanel = false
        multiSelect = true
        reusing = true
        selectedForBatch = available.map { it.foodId }.toSet()
        batchGrams = available.associate { it.foodId to it.grams.toDisplayText() }
        batchLabels = available.associate { it.foodId to it.portionLabel }
        val missing = selection.items.size - available.size
        showTransientNotice(if (missing > 0) {
            "$label：已带入 ${available.size} 项，另有 $missing 项已不在本机食物库。"
        } else {
            "$label：已带入 ${available.size} 项，可逐项改份量或克数；点记入才会保存。"
        })
    }
    LaunchedEffect(transientNoticeSerial) {
        if (transientNotice != null) {
            delay(5_000)
            transientNotice = null
        }
    }
    val defaultPortion: (FoodWithPortions) -> com.joont.loseweight.data.local.FoodPortionEntity? = { item ->
        item.portions.firstOrNull { it.isDefault } ?: item.portions.firstOrNull()
    }
    fun defaultPortionLabel(item: FoodWithPortions, portion: com.joont.loseweight.data.local.FoodPortionEntity?): String? {
        val preset = HouseholdPortionCatalog.presetsFor(item.food.id)
            .firstOrNull { p -> portion != null && kotlin.math.abs(p.grams - portion.grams) < 0.001 }
        return preset?.label ?: portion?.label
    }
    LaunchedEffect(s.foods, pendingRefreshFoodId) {
        val id = pendingRefreshFoodId ?: return@LaunchedEffect
        val refreshed = s.foods.firstOrNull { it.food.id == id } ?: return@LaunchedEffect
        if (refreshed.food.updatedAtMillis <= pendingRefreshAfterMillis) return@LaunchedEffect
        if (selected?.food?.id == id) {
            val previousDefault = selected?.portions?.firstOrNull { it.isDefault } ?: selected?.portions?.firstOrNull()
            val stillFollowingDefault = previousDefault != null && grams.toDoubleOrNull() == previousDefault.grams
            val newDefault = refreshed.portions.firstOrNull { it.isDefault } ?: refreshed.portions.firstOrNull()
            if (stillFollowingDefault && newDefault != null) {
                grams = newDefault.grams.toDisplayText()
                val preset = HouseholdPortionCatalog.presetsFor(id).firstOrNull { abs(it.grams - newDefault.grams) < 0.001 }
                label = preset?.label ?: newDefault.label
            } else if (!stillFollowingDefault) {
                label = null
            }
            selected = refreshed
        }
        pendingRefreshFoodId = null
    }
    fun goBackStep(): Boolean = when {
        showReusePanel -> {
            showReusePanel = false
            managingCombos = false
            true
        }
        creatingCustom -> {
            creatingCustom = false
            editingFood = null
            true
        }
        selected != null -> {
            selected = null
            pendingRefreshFoodId = null
            true
        }
        expandedBatchId != null -> {
            expandedBatchId = null
            true
        }
        multiSelect -> {
            multiSelect = false
            clearBatchState()
            true
        }
        else -> false
    }
    BackHandler(enabled = comboNameRequest == null && deleteComboId == null) {
        if (!goBackStep()) onDismiss()
    }
    Box(Modifier.fillMaxSize().background(Bg)) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = AppSpacing.PageHorizontal).padding(top = 10.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconCircleButton(
                        AppGlyph.ARROW_BACK,
                        "返回",
                        onClick = { if (!goBackStep()) onDismiss() },
                        background = Paper,
                        tint = Amber,
                        size = 48.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                showReusePanel -> "复用与组合"
                                creatingCustom -> if (editingFood != null) "编辑食物" else "记一个自定义食物"
                                selected != null -> "选择份量"
                                else -> "记一餐"
                            },
                            style = MaterialTheme.typography.headlineMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (selected == null && !creatingCustom && !showReusePanel) {
                        if (multiSelect) {
                            QuietTextAction("取消多选", onClick = {
                                multiSelect = false
                                clearBatchState()
                            })
                        } else {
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
                }
                Spacer(Modifier.height(10.dp))
                    if (!creatingCustom && !showReusePanel) {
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
                            vm = vm, initialName = query.trim(), initial = editingFood, foods = s.foods,
                            onSaved = { savedName ->
                                val edited = editingFood
                                query = savedName
                                filter = FoodFilter.ALL
                                category = null
                                creatingCustom = false
                                editingFood = null
                                if (edited != null) {
                                    pendingRefreshFoodId = edited.food.id
                                    pendingRefreshAfterMillis = edited.food.updatedAtMillis
                                    showTransientNotice("已更新「$savedName」，之后的记录按新营养计算。")
                                }
                            },
                        )
                    } else {
                    val chosen = selected
                    if (chosen == null) {
                        if (showReusePanel) {
                            FoodReusePanel(
                                s = s,
                                recentReuse = recentReuse,
                                yesterdayReuse = yesterdayReuse,
                                managingCombos = managingCombos,
                                onToggleManage = { managingCombos = !managingCombos },
                                onReuse = { selection, label -> loadReuse(selection, label) },
                                onLoadCombo = { combo ->
                                    loadReuse(
                                        MealReuseSelection(
                                            mealType = meal,
                                            items = combo.items.map { MealReuseItem(it.foodId, it.grams, it.portionLabel) },
                                        ),
                                        "组合「${combo.name}」",
                                    )
                                },
                                onRename = { combo -> comboNameRequest = MealComboNameRequest(combo.id, combo.name) },
                                onDelete = { combo -> deleteComboId = combo.id },
                                modifier = Modifier.fillMaxWidth().weight(1f),
                            )
                        } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CompactSearchField(query, { query = it }, "燕麦、鸡蛋、牛奶…", Modifier.weight(1f))
                            var categoryMenu by remember { mutableStateOf(false) }
                            Box {
                                val filterShape = RoundedCornerShape(10.dp)
                                val filterActive = category != null || filter != FoodFilter.ALL
                                Box(
                                    Modifier.heightIn(min = Dimens.TouchMin)
                                        .clip(filterShape)
                                        .background(if (filterActive) AccentSoft else Paper)
                                        .border(1.dp, if (filterActive) Amber.copy(alpha = .45f) else Line, filterShape)
                                        .clickable(role = Role.Button) { categoryMenu = true }
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        AppIcon(AppGlyph.FILTER, if (filterActive) Amber else Muted, Modifier.size(16.dp), 1.8.dp)
                                        Text(
                                            FoodSearchRules.categoryButtonLabel(category),
                                            color = if (filterActive) Amber else InkSoft,
                                            style = AppText.Caption,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            modifier = Modifier.widthIn(max = 92.dp),
                                        )
                                        AppIcon(AppGlyph.CHEVRON_DOWN, if (filterActive) Amber else Muted, Modifier.size(14.dp), 1.8.dp)
                                    }
                                }
                                DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }, containerColor = Paper) {
                                    listOf(
                                        FoodFilter.ALL to "全部食物",
                                        FoodFilter.FREQUENT to "常吃",
                                        FoodFilter.FAVORITE to "我的收藏",
                                    ).forEach { (option, text) ->
                                        DropdownMenuItem(
                                            text = { Text(text, color = if (filter == option) Amber else InkSoft, fontSize = 13.sp) },
                                            onClick = { filter = option; categoryMenu = false },
                                        )
                                    }
                                    HorizontalDivider(color = Hairline)
                                    DropdownMenuItem(
                                        text = { Text("全部类别", color = if (category == null) Amber else InkSoft, fontSize = 13.sp) },
                                        onClick = { category = null; vm.setFoodCategory(null); categoryMenu = false },
                                    )
                                    FoodSearchRules.categoryLabels.forEach { (key, text) ->
                                        DropdownMenuItem(
                                            text = { Text(text, color = if (category == key) Amber else InkSoft, fontSize = 13.sp) },
                                            onClick = { category = key; vm.setFoodCategory(key); categoryMenu = false },
                                        )
                                    }
                                    HorizontalDivider(color = Hairline)
                                    DropdownMenuItem(
                                        text = { Text("＋ 记一个自定义食物", color = Amber, fontSize = 13.sp) },
                                        onClick = { categoryMenu = false; clearBatchState(); creatingCustom = true },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!multiSelect) {
                                if (canReuseAny) {
                                    QuietTextAction("复用与组合", onClick = {
                                        managingCombos = false
                                        transientNotice = null
                                        showReusePanel = true
                                    })
                                }
                                QuietTextAction("多选", onClick = {
                                    multiSelect = true
                                    filter = FoodFilter.ALL
                                    clearBatchState()
                                    showTransientNotice("勾选一起吃的食物，逐项改份量或克数，再一起记入。")
                                })
                                QuietTextAction("＋ 自定义", onClick = { clearBatchState(); creatingCustom = true })
                            } else if (allBatchValid) {
                                QuietTextAction("存为组合", onClick = {
                                    comboNameRequest = MealComboNameRequest(
                                        comboId = null,
                                        initialName = "${MealType.entries.firstOrNull { it.name == meal }?.label ?: ""}组合",
                                    )
                                })
                            }
                            Spacer(Modifier.weight(1f))
                            val filterLabel = when (filter) {
                                FoodFilter.FREQUENT -> "常吃 · "
                                FoodFilter.FAVORITE -> "收藏 · "
                                FoodFilter.ALL -> ""
                            }
                            Text(
                                "$filterLabel${shownFoods.size} 种",
                                color = Muted,
                                style = AppText.Caption,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                        if (query.isBlank()) {
                            Text(
                                FoodSearchRules.sortExplanation(
                                    usesPersonalRanking = shownFoods.any { it.food.id in s.favorites || (usage[it.food.id] ?: 0) > 0 },
                                ),
                                color = Muted,
                                style = AppText.Caption,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        AnimatedVisibility(visible = transientNotice != null, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
                            Column {
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(AccentSoft).padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(transientNotice.orEmpty(), color = InkSoft, fontSize = 12.sp, lineHeight = 17.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (shownFoods.isEmpty()) {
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
                            SoftCard(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                shape = AppShapes.Card,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                LazyColumn(Modifier.fillMaxSize()) {
                                    items(shownFoods.take(visibleCount), key = { it.food.id }) { item ->
                                        val isChecked = item.food.id in selectedForBatch
                                        val currentGrams = batchGrams[item.food.id] ?: "100"
                                        val currentG = currentGrams.toDoubleOrNull()
                                        val expanded = multiSelect && isChecked && expandedBatchId == item.food.id
                                        val portionSummary = if (currentG != null && currentG in 1.0..2000.0) {
                                            val labelPrefix = batchLabels[item.food.id]?.let { "$it · " }.orEmpty()
                                            val kcal = NutritionCalculator.forEntry(
                                                item.food.kcalPer100g, item.food.proteinPer100g,
                                                item.food.fatPer100g, item.food.carbsPer100g, currentG,
                                            ).kcal
                                            "${labelPrefix}${currentG.toDisplayText()} g · 约 $kcal kcal"
                                        } else {
                                            "克数需在 1–2000 g"
                                        }
                                        Column(
                                            Modifier.fillMaxWidth()
                                                .background(if (multiSelect && isChecked) AccentSoft else Color.Transparent),
                                        ) {
                                            Row(
                                                Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                                                    .clickable(role = Role.Button) {
                                                        if (multiSelect) {
                                                            if (isChecked) {
                                                                selectedForBatch = selectedForBatch - item.food.id
                                                                batchGrams = batchGrams - item.food.id
                                                                batchLabels = batchLabels - item.food.id
                                                                if (expandedBatchId == item.food.id) expandedBatchId = null
                                                            } else {
                                                                val portion = defaultPortion(item)
                                                                selectedForBatch = selectedForBatch + item.food.id
                                                                batchGrams = batchGrams + (item.food.id to (portion?.grams?.toDisplayText() ?: "100"))
                                                                batchLabels = batchLabels + (item.food.id to defaultPortionLabel(item, portion))
                                                                expandedBatchId = null
                                                            }
                                                        } else {
                                                            val portion = defaultPortion(item)
                                                            selected = item
                                                            grams = portion?.grams?.toDisplayText() ?: "100"
                                                            label = defaultPortionLabel(item, portion)
                                                        }
                                                    }
                                                    .padding(start = 12.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                FoodIconTile(FoodIcon.fromStored(item.food.icon), tileSize = 30.dp)
                                                Spacer(Modifier.width(10.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(item.food.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    if (multiSelect && isChecked) {
                                                        Spacer(Modifier.height(1.dp))
                                                        Text(portionSummary, color = if (currentG != null && currentG in 1.0..2000.0) InkSoft else Danger, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                                if (multiSelect && isChecked) {
                                                    QuietTextAction(if (expanded) "收起" else "改量", onClick = {
                                                        expandedBatchId = if (expanded) null else item.food.id
                                                    })
                                                } else {
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        "${item.food.kcalPer100g.toDisplayText()} kcal/100g",
                                                        color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                                                    )
                                                }
                                                Spacer(Modifier.width(if (multiSelect) 4.dp else 5.dp))
                                                if (multiSelect) {
                                                    Box(
                                                        Modifier.size(22.dp).clip(CircleShape)
                                                            .background(if (isChecked) Amber else Color.Transparent)
                                                            .border(1.5.dp, if (isChecked) Amber else Muted.copy(alpha = .5f), CircleShape),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        if (isChecked) AppIcon(AppGlyph.CHECK, AmberInk, Modifier.size(12.dp), 2.dp)
                                                    }
                                                } else {
                                                    AppIcon(AppGlyph.CHEVRON_RIGHT, Muted, Modifier.size(14.dp), 1.8.dp)
                                                }
                                            }
                                            if (expanded) {
                                                BatchPortionEditor(
                                                    item = item,
                                                    grams = currentGrams,
                                                    selectedLabel = batchLabels[item.food.id],
                                                    onGramsChange = { raw ->
                                                        batchGrams = batchGrams + (item.food.id to raw)
                                                        batchLabels = batchLabels + (item.food.id to null)
                                                    },
                                                    onPreset = { presetLabel, presetGrams ->
                                                        batchGrams = batchGrams + (item.food.id to presetGrams.toDisplayText())
                                                        batchLabels = batchLabels + (item.food.id to presetLabel)
                                                    },
                                                )
                                            }
                                            HorizontalDivider(color = Hairline)
                                        }
                                    }
                                    if (shownFoods.size > visibleCount) {
                                        item {
                                            LaunchedEffect(visibleCount) { visibleCount += 20 }
                                            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
                                                Text("正在加载更多…", color = Muted, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                    item {
                                        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.Top) {
                                            AppIcon(AppGlyph.INFO, Muted, Modifier.padding(top = 1.dp).size(14.dp), 1.6.dp)
                                            Spacer(Modifier.width(6.dp))
                                            Text("内置菜品均为项目生成的 AI 粗略估算，不是权威检测数据，仅供参考。", color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                                        }
                                    }
                                }
                            }
                        }
                        }
                    } else {
                        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                            FoodReferenceCard(
                                icon = FoodIcon.fromStored(chosen.food.icon),
                                name = chosen.food.name,
                                source = chosen.food.source,
                                referenceLabel = "每 100 g 的营养参考",
                                nutritionText = "${chosen.food.kcalPer100g.toDisplayText()} kcal · 蛋白 ${chosen.food.proteinPer100g.toDisplayText()}g · 碳水 ${chosen.food.carbsPer100g.toDisplayText()}g · 脂肪 ${chosen.food.fatPer100g.toDisplayText()}g",
                                onEdit = {
                                    editingFood = chosen
                                    creatingCustom = true
                                    transientNotice = null
                                },
                            )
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
                            val household = HouseholdPortionCatalog.presetsFor(chosen.food.id)
                            if (household.isEmpty()) {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    chosen.portions.forEach { portion ->
                                        SelectPill("${portion.label} · ${portion.grams.toDisplayText()} g", label == portion.label, onClick = {
                                            grams = portion.grams.toDisplayText(); label = portion.label
                                        })
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    household.forEach { preset ->
                                        val presetKcal = NutritionCalculator.forEntry(
                                            chosen.food.kcalPer100g, chosen.food.proteinPer100g,
                                            chosen.food.fatPer100g, chosen.food.carbsPer100g, preset.grams,
                                        ).kcal
                                        SelectPill(
                                            "${preset.label} · ${preset.grams.toDisplayText()} g · 约 $presetKcal kcal",
                                            label == preset.label,
                                            onClick = { grams = preset.grams.toDisplayText(); label = preset.label },
                                        )
                                    }
                                    Text("家常份量按常见家用碗估算，仅作份量参考；仍可在下面改实际克数。", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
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
                            Spacer(Modifier.height(10.dp))
                            RecordDateTimeFields(
                                day = recordDay,
                                timeText = timeText,
                                today = s.today,
                                nowMinute = nowMinute,
                                onDayChange = { recordDay = it },
                                onTimeChange = { timeText = it },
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
                                if (g != null && g in 1.0..2000.0 && timeError == null) {
                                    vm.addFood(chosen.food.id, g, meal, label, recordDay, recordMillis)
                                    onDismiss()
                                }
                            }, enabled = grams.toDoubleOrNull()?.let { it in 1.0..2000.0 } == true && timeError == null,
                        )
                    }
                    if (multiSelect && batchFoods.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        RecordDateTimeFields(
                            day = recordDay,
                            timeText = timeText,
                            today = s.today,
                            nowMinute = nowMinute,
                            onDayChange = { recordDay = it },
                            onTimeChange = { timeText = it },
                        )
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(
                            when {
                                !allBatchValid -> "已选 ${batchFoods.size} 种 · 请先修正标红的克数"
                                else -> "记入摄入 · 已选 ${batchFoods.size} 种 · 约 $batchKcal kcal"
                            },
                            onClick = {
                                if (timeError == null) {
                                    vm.addFoods(batchItems, meal, recordDay, recordMillis)
                                    onDismiss()
                                }
                            },
                            enabled = allBatchValid && timeError == null,
                        )
                    }
                    }
                }
            }
            comboNameRequest?.let { request ->
                MealComboNameDialog(
                    initialName = request.initialName,
                    isRename = request.comboId != null,
                    existingNames = s.prefs.mealCombos.filter { it.id != request.comboId }.map { it.name.trim() },
                    onDismiss = { comboNameRequest = null },
                    onConfirm = { name ->
                        if (request.comboId == null) {
                            val items = batchFoods.mapNotNull { item ->
                                val g = batchGrams[item.food.id]?.toDoubleOrNull()?.takeIf { it in 1.0..2000.0 } ?: return@mapNotNull null
                                SavedMealItem(item.food.id, item.food.name, g, batchLabels[item.food.id])
                            }
                            if (items.isNotEmpty()) vm.saveMealCombo(name, items)
                        } else {
                            vm.renameMealCombo(request.comboId, name)
                        }
                        comboNameRequest = null
                    },
                )
            }
            deleteComboId?.let { id ->
                val combo = s.prefs.mealCombos.firstOrNull { it.id == id }
                if (combo != null) {
                    DeleteConfirmDialog(
                        title = "删除组合「${combo.name}」？",
                        message = "只删除这个组合，已经记下的饮食记录不会受影响。",
                        onDismiss = { deleteComboId = null },
                        onConfirm = {
                            vm.deleteMealCombo(id)
                            deleteComboId = null
                        },
                    )
                }
            }
        }
    }

@Composable
private fun QuietTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Amber,
) {
    Box(
        modifier.defaultMinSize(minWidth = Dimens.TouchMin, minHeight = Dimens.TouchMin)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun FoodReusePanel(
    s: AppUiState,
    recentReuse: MealReuseSelection?,
    yesterdayReuse: MealReuseSelection?,
    managingCombos: Boolean,
    onToggleManage: () -> Unit,
    onReuse: (MealReuseSelection, String) -> Unit,
    onLoadCombo: (SavedMealCombo) -> Unit,
    onRename: (SavedMealCombo) -> Unit,
    onDelete: (SavedMealCombo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val recentMeal = recentReuse?.let { selection ->
        MealType.entries.firstOrNull { it.name == selection.mealType }?.label ?: "同餐"
    }
    val yesterdayMeal = yesterdayReuse?.let { selection ->
        MealType.entries.firstOrNull { it.name == selection.mealType }?.label ?: "同餐"
    }
    val combos = s.prefs.mealCombos
    Column(modifier.verticalScroll(rememberScrollState())) {
        Text(
            "从最近吃过的或我的组合带入。先确认餐次和份量，再点记入；不会直接保存一条记录。",
            color = Muted, fontSize = 13.sp, lineHeight = 19.sp,
        )
        if (recentReuse != null || yesterdayReuse != null) {
            Spacer(Modifier.height(14.dp))
            SectionTitle("最近吃过的")
            Spacer(Modifier.height(6.dp))
            SoftCard(
                modifier = Modifier.fillMaxWidth(),
                shape = AppShapes.CardInset,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
            ) {
                if (recentReuse != null) {
                    ReuseFoodRow(
                        glyph = AppGlyph.CLOCK,
                        title = "复用最近一餐",
                        detail = "${recentMeal ?: "同餐"} · ${recentReuse.items.size} 项",
                        onClick = { onReuse(recentReuse, "复用最近一餐") },
                    )
                }
                if (recentReuse != null && yesterdayReuse != null) HorizontalDivider(color = Hairline)
                if (yesterdayReuse != null) {
                    ReuseFoodRow(
                        glyph = AppGlyph.CALENDAR,
                        title = "复用昨日${yesterdayMeal ?: "同餐"}",
                        detail = "${yesterdayReuse.items.size} 项",
                        onClick = { onReuse(yesterdayReuse, "复用昨日${yesterdayMeal ?: "同餐"}") },
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionTitle("我的组合") }
            if (combos.isNotEmpty()) {
                QuietTextAction(if (managingCombos) "完成管理" else "管理", onClick = onToggleManage)
            }
        }
        Spacer(Modifier.height(4.dp))
        if (combos.isEmpty()) {
            SoftCard(modifier = Modifier.fillMaxWidth(), shape = AppShapes.CardInset) {
                Text("还没有保存的组合。多选几样一起吃的食物后，把底部出现的搭配存下来，之后在这里就能一键带入。", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            }
        } else {
            SoftCard(
                modifier = Modifier.fillMaxWidth(),
                shape = AppShapes.CardInset,
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                combos.forEachIndexed { index, combo ->
                    if (managingCombos) {
                        Row(
                            Modifier.fillMaxWidth().defaultMinSize(minHeight = 60.dp).padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(combo.name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${combo.items.size} 项", color = Muted, fontSize = 11.5.sp)
                            }
                            QuietTextAction("改名", onClick = { onRename(combo) })
                            QuietTextAction("删除", onClick = { onDelete(combo) }, color = Danger)
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth().defaultMinSize(minHeight = 60.dp)
                                .clickable(role = Role.Button) { onLoadCombo(combo) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(AccentSoft), contentAlignment = Alignment.Center) {
                                AppIcon(AppGlyph.STAR, Amber, Modifier.size(16.dp), 1.8.dp)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(combo.name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    combo.items.joinToString("、") { it.name },
                                    color = Muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${combo.items.size} 项", color = Muted, fontSize = 11.5.sp)
                                Text("带入", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    if (index < combos.lastIndex) HorizontalDivider(color = Hairline)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun ReuseFoodRow(
    glyph: AppGlyph,
    title: String,
    detail: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(AccentSoft), contentAlignment = Alignment.Center) {
            AppIcon(glyph, Amber, Modifier.size(17.dp), 1.8.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = Muted, fontSize = 11.5.sp)
        }
        AppIcon(AppGlyph.CHEVRON_RIGHT, Muted, Modifier.size(15.dp), 1.8.dp)
    }
}

private data class MealComboNameRequest(val comboId: String?, val initialName: String)

@Composable
private fun MealComboNameDialog(
    initialName: String,
    isRename: Boolean,
    existingNames: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    val trimmed = name.trim()
    val duplicate = existingNames.any { it.equals(trimmed, ignoreCase = true) }
    val valid = trimmed.length in 1..30 && !duplicate
    val hint = when {
        trimmed.isEmpty() -> "给组合起个名字，例如「早餐固定搭配」"
        trimmed.length > 30 -> "最多 30 个字"
        duplicate -> "已有同名组合，换个名字"
        else -> "${trimmed.length}/30 个字"
    }
    KeyboardAwareFormDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle("我的组合", if (isRename) "给组合改名" else "把这份搭配存为组合") },
        text = {
            Text(
                if (isRename) "只改名字，组合里的食物和份量不变。" else "只保存食物、份量和餐次；之后可一键带入，改完份量再记入。",
                color = InkSoft, fontSize = 14.sp, lineHeight = 22.sp,
            )
            Spacer(Modifier.height(12.dp))
            QingheField(
                value = name,
                onValueChange = { name = it.replace("\n", " ").take(40) },
                label = "组合名称",
                modifier = Modifier.fillMaxWidth(),
                placeholder = "早餐固定搭配",
                helperText = hint,
                isError = trimmed.length > 30 || duplicate,
            )
        },
        confirmButton = {
            ConfirmButton(if (isRename) "保存名字" else "保存组合", enabled = valid) {
                if (valid) onConfirm(trimmed)
            }
        },
        dismissButton = { CancelButton("取消", onClick = onDismiss) },
    )
}

@Composable
private fun BatchPortionEditor(
    item: FoodWithPortions,
    grams: String,
    selectedLabel: String?,
    onGramsChange: (String) -> Unit,
    onPreset: (String, Double) -> Unit,
) {
    val household = HouseholdPortionCatalog.presetsFor(item.food.id)
    val default = item.portions.firstOrNull { it.isDefault } ?: item.portions.firstOrNull()
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(Paper.copy(alpha = 0.72f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            default?.let { portion ->
                if (household.none { kotlin.math.abs(it.grams - portion.grams) < 0.001 }) {
                    SelectPill(
                        "${portion.label} · ${portion.grams.toDisplayText()} g",
                        selectedLabel == portion.label,
                        onClick = { onPreset(portion.label, portion.grams) },
                        compact = true,
                    )
                }
            }
            household.forEach { preset ->
                SelectPill(
                    "${preset.label} · ${preset.grams.toDisplayText()} g",
                    selectedLabel == preset.label,
                    onClick = { onPreset(preset.label, preset.grams) },
                    compact = true,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        QingheField(
            value = grams,
            onValueChange = { onGramsChange(it.filter { c -> c.isDigit() || c == '.' }.take(6)) },
            label = "这一项实际克数",
            modifier = Modifier.fillMaxWidth(),
            keyboardType = KeyboardType.Number,
            suffix = "g",
            helperText = "范围 1–2000 g",
        )
        Spacer(Modifier.height(4.dp))
        val g = grams.toDoubleOrNull()
        if (g != null && g in 1.0..2000.0) {
            val n = NutritionCalculator.forEntry(
                item.food.kcalPer100g, item.food.proteinPer100g,
                item.food.fatPer100g, item.food.carbsPer100g, g,
            )
            Text(
                "这一项约 ${n.kcal} kcal · 蛋白 ${n.proteinG.toDisplayText()} g",
                color = InkSoft,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        } else {
            Text("请输入 1–2000 g 之间的克数。", color = Danger, fontSize = 12.sp)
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

/** 份量选择与改记录共用的食物参考卡；图标在左，名称与来源一行，营养读数保持单行。 */
@Composable
private fun FoodReferenceCard(
    icon: FoodIcon,
    name: String,
    source: String?,
    referenceLabel: String,
    nutritionText: String,
    onEdit: (() -> Unit)? = null,
) {
    val sourceLabel = FoodSourceLabels.textOrNull(source)
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.CardInset,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (onEdit != null && sourceLabel != null) {
                Box(
                    Modifier.size(width = 55.dp, height = 56.dp).clickable(role = Role.Button, onClick = onEdit)
                        .semantics { contentDescription = "编辑$name" },
                ) {
                    FoodIconTile(icon, tileSize = 44.dp, modifier = Modifier.align(Alignment.TopStart))
                    Box(
                        Modifier.align(Alignment.BottomEnd).offset(x = (-4).dp).size(19.dp).clip(CircleShape).background(Amber)
                            .border(1.5.dp, Paper, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(AppGlyph.EDIT, AmberInk, Modifier.size(10.dp), strokeWidth = 2.dp)
                    }
                }
            } else {
                FoodIconTile(icon, tileSize = 46.dp)
                Spacer(Modifier.width(11.dp))
            }
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 21.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (sourceLabel != null) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            sourceLabel,
                            color = if (FoodSourceLabels.isAiEstimate(source)) Amber else Muted,
                            fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp, lineHeight = 15.sp, maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(1.dp))
                Text(referenceLabel, color = InkSoft, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(1.dp))
                Text(nutritionText, color = Muted, fontSize = 11.5.sp, lineHeight = 16.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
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
    val initialDay = remember(entry.id) { LocalDate.ofEpochDay(entry.loggedEpochDay) }
    val initialMinute = remember(entry.id) { RecordTimeRules.minuteOfDay(entry.loggedAtMillis) }
    val initialTimeText = remember(entry.id) { RecordTimeRules.clockText(entry.loggedAtMillis) }
    val nowMillis = remember(entry.id) { System.currentTimeMillis() }
    val nowMinute = remember(entry.id) { RecordTimeRules.minuteOfDay(nowMillis) }
    var meal by remember(entry.id) { mutableStateOf(initialMeal) }
    var grams by remember(entry.id) { mutableStateOf(entry.grams.toDisplayText()) }
    var recordDay by remember(entry.id) { mutableStateOf(initialDay) }
    var timeText by remember(entry.id) { mutableStateOf(initialTimeText) }
    val recordMinute = RecordTimeRules.parseClock(timeText)
    val timeError = RecordTimeRules.validate(recordDay, timeText, s.today, nowMinute)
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
    val timeChanged = recordDay != initialDay || recordMinute != initialMinute
    val resolvedLoggedAtMillis = if (timeChanged && timeError == null && recordMinute != null) {
        RecordTimeRules.millisAt(recordDay, recordMinute)
    } else {
        entry.loggedAtMillis
    }
    val changed = meal != initialMeal || parsedGrams != entry.grams || timeChanged
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().navigationBarsPadding().imePadding(), contentAlignment = Alignment.BottomCenter) {
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(.84f),
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), color = Bg, shadowElevation = 18.dp,
            ) {
                Column(Modifier.fillMaxSize().padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, top = 16.dp, bottom = 12.dp)) {
                    Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Line))
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconCircleButton(AppGlyph.CLOSE, "关闭", onClick = onDismiss, background = Paper, tint = Amber, size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("编辑饮食记录", style = MaterialTheme.typography.headlineMedium, color = Ink)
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
                            FoodReferenceCard(
                                icon = FoodIcon.fromStored(source?.icon),
                                name = entry.nameSnapshot,
                                source = entry.source,
                                referenceLabel = if (source != null) "每 100 g 的营养参考" else "原记录营养 · 按克数折算",
                                nutritionText = if (source != null) {
                                    "${source.kcalPer100g.toDisplayText()} kcal · 蛋白 ${source.proteinPer100g.toDisplayText()}g · 碳水 ${source.carbsPer100g.toDisplayText()}g · 脂肪 ${source.fatPer100g.toDisplayText()}g"
                                } else {
                                    "${entry.kcal} kcal · 蛋白 ${entry.proteinG.toDisplayText()}g · 碳水 ${entry.carbsG.toDisplayText()}g · 脂肪 ${entry.fatG.toDisplayText()}g"
                                },
                            )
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
                            Spacer(Modifier.height(10.dp))
                            RecordDateTimeFields(
                                day = recordDay,
                                timeText = timeText,
                                today = s.today,
                                nowMinute = nowMinute,
                                onDayChange = { recordDay = it },
                                onTimeChange = { timeText = it },
                            )
                            Spacer(Modifier.height(12.dp))
                            if (validation is FoodEntryEditValidation.Valid) {
                                val n = validation.snapshot
                                NoteBox(
                                    "${FoodSourceLabels.textOrNull(entry.source)?.let { "$it · " }.orEmpty()}调整后约 ${n.kcal} kcal",
                                    "蛋白质 ${n.proteinG.toDisplayText()} g · 碳水 ${n.carbsG.toDisplayText()} g · 脂肪 ${n.fatG.toDisplayText()} g。保存后会按新份量重算并写入营养快照。",
                                )
                                if (entry.portionLabel != null && parsedGrams != entry.grams) {
                                    Spacer(Modifier.height(8.dp))
                                    Text("克数改变后，原份量标记「${entry.portionLabel}」会被清除，避免把新份量误标成原份量。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                                }
                            }
                            if (!changed && valid) {
                                Spacer(Modifier.height(10.dp))
                                Text("调整餐次、克数、日期或时间后即可保存。", color = Muted, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(
                            if (changed) "保存修改" else "还没有改动",
                            onClick = {
                                val current = validation as? FoodEntryEditValidation.Valid ?: return@PrimaryButton
                                parsedGrams?.let {
                                    vm.updateFood(entry.id, it, current.mealType.name, recordDay, resolvedLoggedAtMillis)
                                    onDismiss()
                                }
                            },
                            enabled = valid && timeError == null && changed,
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
    initial: FoodWithPortions? = null,
    foods: List<FoodWithPortions>,
    onSaved: (String) -> Unit,
) {
    val editingId = initial?.food?.id
    val initialPortion = initial?.portions?.firstOrNull { it.isDefault } ?: initial?.portions?.firstOrNull()
    var name by remember(editingId) { mutableStateOf(initial?.food?.name ?: initialName) }
    var kcal by remember(editingId) { mutableStateOf(initial?.food?.kcalPer100g?.toDisplayText().orEmpty()) }
    var protein by remember(editingId) { mutableStateOf(initial?.food?.proteinPer100g?.toDisplayText().orEmpty()) }
    var fat by remember(editingId) { mutableStateOf(initial?.food?.fatPer100g?.toDisplayText().orEmpty()) }
    var carbs by remember(editingId) { mutableStateOf(initial?.food?.carbsPer100g?.toDisplayText().orEmpty()) }
    var portionLabel by remember(editingId) { mutableStateOf(initialPortion?.label ?: "1 份") }
    var portionGrams by remember(editingId) { mutableStateOf(initialPortion?.grams?.toDisplayText() ?: "100") }
    var icon by remember(editingId) { mutableStateOf(FoodIcon.fromStored(initial?.food?.icon)) }
    var error by remember(editingId) { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().weight(1f)) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Text(
                if (initial != null) "营养和份量都能改，已有记录保持当时的快照" else "照着你手边的包装或食谱填",
                color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                if (initial != null) "之后记这条食物时按新营养计算；修改内置于手机里的食物后，会转成你自己的食物，不再随食物库更新。"
                else "营养值按每 100 g 填写；热量取整数，蛋白质、脂肪、碳水保留到 0.1 g。",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
            )
            Spacer(Modifier.height(14.dp))
            QingheField(
                value = name,
                onValueChange = { name = it; error = null },
                label = "名称",
                modifier = Modifier.fillMaxWidth(),
                placeholder = "例如：自制番茄牛肉汤",
            )
            Spacer(Modifier.height(8.dp))
            FoodIconSelector(selected = icon, onSelect = { icon = it; error = null })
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
                if (initial != null) "保存修改" else "保存自定义食物",
                onClick = {
                    val draft = CustomFoodDraft(name, kcal, protein, fat, carbs, portionLabel, portionGrams, icon)
                    when (val result = CustomFoodRules.validate(draft)) {
                        is CustomFoodValidation.Invalid -> error = result.message
                        is CustomFoodValidation.Valid -> {
                            if (foods.any { it.food.id != editingId && it.food.name.equals(result.values.name, ignoreCase = true) }) {
                                error = "已有同名食物，可以直接搜索使用。"
                            } else {
                                error = null
                                if (editingId == null) vm.addCustomFood(draft) else vm.updateCustomFood(editingId, draft)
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
    val initialDay = remember(day) { day }
    val existing = remember(day) { s.weights.firstOrNull { it.epochDay == initialDay.toEpochDay() } }
    val existingWaist = remember(day) { s.waist.firstOrNull { it.epochDay == initialDay.toEpochDay() } }
    var recordDay by remember(day) { mutableStateOf(initialDay) }
    var kg by remember(day) { mutableStateOf((existing?.weightKg ?: s.weights.lastOrNull()?.weightKg ?: s.profile?.startWeightKg ?: 60.0).toDisplayText()) }
    var note by remember(day) { mutableStateOf(existing?.note ?: "") }
    var confirmAnomaly by remember(day) { mutableStateOf(false) }
    var waist by remember(day) { mutableStateOf(existingWaist?.waistCm?.toDisplayText() ?: "") }
    var confirmDelete by remember(recordDay) { mutableStateOf(false) }
    val value = kg.toDoubleOrNull()
    val valid = value != null && value in 20.0..300.0
    val waistValue = waist.toDoubleOrNull()
    val waistValid = waist.isBlank() || (waistValue != null && waistValue in 30.0..250.0)
    val previous = s.weights.filter { it.id != existing?.id }.maxByOrNull { it.epochDay }
    val changed = existing == null ||
        (value != null && NutritionCalculator.round1(value) != NutritionCalculator.round1(existing.weightKg)) ||
        recordDay != initialDay
    val targetWeight = s.weights.firstOrNull { it.epochDay == recordDay.toEpochDay() && it.id != existing?.id }
    val targetWaist = s.waist.firstOrNull { it.epochDay == recordDay.toEpochDay() && it.id != existingWaist?.id }
    val weightConflict = targetWeight != null
    val waistConflict = !waist.isBlank() && targetWaist != null
    val dayConflict = weightConflict || waistConflict
    val anomaly = valid && changed &&
        WeightTrendCalculator.needsAnomalyConfirmation(NutritionCalculator.round1(value!!), previous?.weightKg, previous == null)
    val nowMillis = System.currentTimeMillis()
    val resolvedMeasuredAt = when {
        existing != null && recordDay == initialDay -> existing.measuredAtMillis
        existing != null -> RecordTimeRules.millisAt(recordDay, RecordTimeRules.minuteOfDay(existing.measuredAtMillis))
        recordDay == s.today -> nowMillis
        else -> RecordTimeRules.millisAt(recordDay, RecordTimeRules.minuteOfDay(nowMillis))
    }
    KeyboardAwareFormDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle("身体的变化", if (existing == null && existingWaist == null) "记录体重和腰围" else "编辑身体记录") },
        text = {
            Column {
                Text("记录日期 · 可补录任意历史日期", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(7.dp))
                RecordDateField(day = recordDay, today = s.today, onDayChange = { recordDay = it })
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
                if (dayConflict) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        when {
                            weightConflict && waistConflict -> "目标日期已有体重和腰围记录，请直接编辑那天的记录，或换一天。"
                            weightConflict -> "目标日期已有体重记录，请直接编辑那天的记录，或换一天。"
                            else -> "目标日期已有腰围记录，请直接编辑那天的记录，或换一天。"
                        },
                        color = Danger, fontSize = 12.sp, lineHeight = 17.sp,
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
            ConfirmButton("保存", enabled = valid && waistValid && !dayConflict && (!anomaly || confirmAnomaly)) {
                if (valid && waistValid) {
                    if (existing != null) {
                        vm.updateWeight(existing.id, recordDay, value!!, note, confirmedAnomaly = confirmAnomaly, measuredAtMillis = resolvedMeasuredAt)
                    } else {
                        vm.saveWeight(recordDay, value!!, note, confirmedAnomaly = confirmAnomaly, measuredAtMillis = resolvedMeasuredAt)
                    }
                    if (!waist.isBlank() && waistValue != null) {
                        if (existingWaist != null) vm.updateWaist(existingWaist.id, recordDay, waistValue)
                        else vm.saveWaist(recordDay, waistValue)
                    }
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
            message = "将删除 ${initialDay.cnMonthDay()} 的 $summary。趋势曲线与摘要会重新计算，删除后无法恢复。",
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
    val initialDay = remember(existing?.id, day) { existing?.let { LocalDate.ofEpochDay(it.loggedEpochDay) } ?: day }
    val nowMillis = remember(existing?.id, day) { System.currentTimeMillis() }
    val nowMinute = remember(existing?.id, day) { RecordTimeRules.minuteOfDay(nowMillis) }
    val initialMinute = remember(existing?.id, day) { existing?.let { RecordTimeRules.minuteOfDay(it.loggedAtMillis) } }
    var recordDay by remember(existing?.id, day) { mutableStateOf(initialDay) }
    var timeText by remember(existing?.id, day) {
        mutableStateOf(existing?.let { RecordTimeRules.clockText(it.loggedAtMillis) } ?: RecordTimeRules.clockText(nowMillis))
    }
    val recordMinute = RecordTimeRules.parseClock(timeText)
    val timeError = RecordTimeRules.validate(recordDay, timeText, s.today, nowMinute)
    val timeUnchanged = existing != null && recordDay == initialDay && recordMinute == initialMinute
    val resolvedLoggedAt = if (timeUnchanged) {
        existing?.loggedAtMillis ?: nowMillis
    } else if (recordMinute != null) {
        RecordTimeRules.millisAt(recordDay, recordMinute)
    } else nowMillis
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
    val valid = timeError == null && selected != null && mins != null && mins in 1..1440 &&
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
    KeyboardAwareFormDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "记录运动" else "编辑运动", style = MaterialTheme.typography.headlineMedium, color = Ink) },
        text = {
            Column {
                RecordDateTimeFields(
                    day = recordDay,
                    timeText = timeText,
                    today = s.today,
                    nowMinute = nowMinute,
                    onDayChange = { recordDay = it },
                    onTimeChange = { timeText = it },
                )
                Spacer(Modifier.height(12.dp))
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
        scrollState = exerciseScroll,
        confirmButton = {
            ConfirmButton("保存记录", enabled = valid) {
                selected?.let {
                    if (existing == null) vm.addExercise(
                        it.id, mins!!, intensity, recordDay, manualKcal = if (needsManual) manualValue else null,
                        note = note, strengthCompleted = it.id == "strength" && strengthCompleted,
                        loggedAtMillis = resolvedLoggedAt,
                    ) else vm.updateExercise(
                        existing.id, it.id, mins!!, intensity, manualKcal = if (needsManual) manualValue else null,
                        note = note, strengthCompleted = it.id == "strength" && strengthCompleted,
                        day = recordDay, loggedAtMillis = resolvedLoggedAt,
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
    onRetryAutoSteps: () -> Unit = {},
    onSave: (LocalDate, Int) -> Unit,
    onMove: (LocalDate, LocalDate, Int) -> Unit = { _, day, value -> onSave(day, value) },
) {
    var recordDay by remember(day) { mutableStateOf(day) }
    val isToday = recordDay == s.today
    val originalSaved = s.steps.firstOrNull { it.epochDay == day.toEpochDay() }
    val saved = s.steps.firstOrNull { it.epochDay == recordDay.toEpochDay() }
    val moveConflict = originalSaved != null && recordDay != day && saved != null
    var text by remember(recordDay) { mutableStateOf(saved?.steps?.toString().orEmpty()) }
    val value = text.toIntOrNull()
    val valid = value != null && value in 0..200000 && !moveConflict
    val updatedClock = saved?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.updatedAtMillis)) }.orEmpty()
    val noteTitle = if (!isToday) {
        if (saved != null) "${recordDateLabel(recordDay, s.today)} · 已记录 ${saved.steps} 步"
        else "${recordDateLabel(recordDay, s.today)} · 还没有步数"
    } else when {
        s.stepAuto && saved?.source == "system" -> "已读取设备计步：今日 ${saved.steps} 步（$updatedClock 更新）"
        s.stepAuto && saved?.source == "manual" -> "今日已手动记录 ${saved.steps} 步"
        s.stepAuto -> "尚未读取到设备步数"
        s.stepPermissionDenied -> "未获得计步权限，尚未读取设备步数"
        s.stepSensorAvailable -> "手动填写或开启自动计步"
        else -> "手动记录步数"
    }
    val noteBody = if (!isToday) {
        "可以补录或修改这一天的步数；步数不会加回摄入预算，原始数据不上传。"
    } else when {
        s.stepAuto && saved?.source == "system" ->
            "已在本机自动读取设备计步；手动修改并保存会覆盖自动值。步数不会加回摄入预算。"
        s.stepAuto && saved?.source == "manual" ->
            "已开启自动计步，但当天手动值优先，自动读数不会覆盖它。步数不会加回摄入预算。"
        s.stepAuto ->
            "已允许读取，但还没有收到设备回传的计步数据。可以重新读取，或直接手动填写今天的步数；手动值保存后会覆盖自动值。步数不会加回摄入预算。"
        s.stepPermissionDenied ->
            "你可以重新授权读取设备计步，或直接手动填写；步数不会加回摄入预算，原始数据不上传。"
        s.stepSensorAvailable ->
            "可以直接填写今天的步数；也可以在本机读取设备计步，原始数据不上传。步数不会加回摄入预算。"
        else -> "当前设备不支持自动计步，可以手动填写；步数不会加回摄入预算。"
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Paper, shape = RoundedCornerShape(20.dp),
        title = { DialogTitle("日常活动", if (isToday) "记录今日步数" else "记录步数") },
        text = {
            Column {
                RecordDateField(
                    day = recordDay,
                    today = s.today,
                    onDayChange = { recordDay = it },
                    label = "日期",
                )
                if (moveConflict) {
                    Spacer(Modifier.height(6.dp))
                    Text("这一天已有步数记录，请直接编辑那一条。", color = Danger, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.height(9.dp))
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
                    noteTitle,
                    noteBody,
                )
                if (isToday && s.stepSensorAvailable && !s.stepAuto) {
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(
                        text = if (s.stepPermissionDenied) "重新授权自动计步" else "开启自动计步",
                        onClick = onRequestAutoSteps,
                        leadingGlyph = AppGlyph.WALK,
                    )
                }
                if (isToday && s.stepAuto && saved?.source != "system") {
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(
                        text = "重新读取设备计步",
                        onClick = onRetryAutoSteps,
                        leadingGlyph = AppGlyph.WALK,
                    )
                }
            }
        },
        confirmButton = {
            ConfirmButton(if (originalSaved == null) "保存步数" else "保存修改", enabled = valid) {
                value?.let {
                    if (originalSaved != null && recordDay != day) onMove(day, recordDay, it) else onSave(recordDay, it)
                }
                onDismiss()
            }
        },
        dismissButton = { CancelButton("取消", onClick = onDismiss) },
    )
}
