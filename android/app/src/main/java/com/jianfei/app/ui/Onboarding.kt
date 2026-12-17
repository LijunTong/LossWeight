package com.jianfei.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jianfei.app.domain.model.ActivityLevel
import com.jianfei.app.domain.model.EnergySex
import com.jianfei.app.domain.model.PlanInput
import com.jianfei.app.domain.model.PlanOutcome
import com.jianfei.app.domain.rules.EnergyPlanCalculator
import com.jianfei.app.domain.rules.ScreeningAnswers
import com.jianfei.app.domain.rules.ScreeningResult
import com.jianfei.app.domain.rules.ScreeningRules
import com.jianfei.app.domain.rules.ScreeningStatus
import com.jianfei.app.ui.theme.*

@Composable
fun OnboardingRoot(vm: JianfeiViewModel) {
    val s by vm.state.collectAsState()
    var step by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(s.consent) { if (s.consent != null && step == 0) step = 1 }
    when (step) {
        0 -> ConsentPage { vm.acceptConsent() }
        1 -> ScreeningPage(onPassed = { step = 2 }) { result -> vm.saveScreening(result) }
        else -> ProfilePage(s, vm)
    }
}

@Composable
fun JianfeiRoot(vm: JianfeiViewModel) {
    val s by vm.state.collectAsState()
    ProvideVm(vm) {
        Surface(color = Cream, modifier = Modifier.fillMaxSize()) {
            when {
                s.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Pine) }
                s.screeningResultOrNull?.status == ScreeningStatus.BLOCKED -> OnboardingRoot(vm)
                s.needsOnboarding -> OnboardingRoot(vm)
                else -> MainScreen(s, vm)
            }
        }
    }
}

@Composable
private fun BrandMark() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = CircleShape, color = Pine, modifier = Modifier.size(34.dp)) {
            Box(contentAlignment = Alignment.Center) { Text("禾", color = Color.White, fontWeight = FontWeight.Bold) }
        }
        Text("轻禾", style = MaterialTheme.typography.headlineMedium, color = Ink)
    }
}

@Composable
private fun OnboardingScaffold(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = Cream, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 22.dp).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(18.dp)); BrandMark(); Spacer(Modifier.height(24.dp))
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp)); Text(subtitle, color = Muted, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(22.dp)); content(); Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ConsentPage(onAccept: () -> Unit) {
    OnboardingScaffold("把健康，\n吃成一件小事。", "不催你瘦得快，只陪你把饭吃好，把身体慢慢带回舒服的节奏。") {
        Surface(shape = RoundedCornerShape(26.dp), color = PineDeep, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp)) {
                Text("12 周的小计划", color = Sage, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Text("不节食、不打卡惩罚。\n每天多懂自己一点点。", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(16.dp))
                Text("记录饮食 · 温和缺口 · 趋势回看", color = Color.White.copy(alpha = .72f), fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        InfoCard("你的数据只在这台手机", "无需注册、不联网。体重、饮食和筛查结果保存在本机；可在「我的」导出或清空。")
        Spacer(Modifier.height(12.dp))
        InfoCard("它是工具，不是医生", "预算来自指南常用估算公式，不替代诊断或治疗。孕期、进食障碍、慢性病或近期体检异常时，请先咨询医生或营养师。")
        Spacer(Modifier.height(12.dp))
        Text("继续即表示你已阅读并同意上述说明（隐私说明版本 privacy-2026.12-local-1）。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(22.dp))
        Button(onClick = onAccept, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp)) {
            Text("我了解了，开始设置  →", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun InfoCard(title: String, body: String) {
    Surface(color = Paper, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.height(4.dp)); Text(body, color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ScreeningPage(onPassed: () -> Unit, onSave: (ScreeningResult) -> Unit) {
    var age by rememberSaveable { mutableStateOf("30") }
    var answers by remember { mutableStateOf(ScreeningAnswers(30)) }
    var result by remember { mutableStateOf<ScreeningResult?>(null) }
    val toggle = { a: ScreeningAnswers, key: Int ->
        when (key) {
            0 -> a.copy(pregnancyOrMedicalNutrition = !a.pregnancyOrMedicalNutrition)
            1 -> a.copy(eatingDisorderHistoryOrCurrent = !a.eatingDisorderHistoryOrCurrent)
            2 -> a.copy(dietTreatmentConditionOrSurgery = !a.dietTreatmentConditionOrSurgery)
            3 -> a.copy(weightAffectingMedication = !a.weightAffectingMedication)
            else -> a.copy(otherRecentMedicalWarning = !a.otherRecentMedicalWarning)
        }
    }
    val saved = result
    if (saved != null && saved.status != ScreeningStatus.PASSED) {
        val vm = LocalVm.current
        OnboardingScaffold("先照顾好自己，\n比算卡路里重要。", "你的回答提示，现在不适合自行制造热量缺口。这不是诊断，但值得先听听医生或营养师的意见。") {
            InfoCard("建议先咨询专业人士", when {
                saved.reasons.any { it.code == "eating_disorder" } -> "有进食障碍史或相关困扰时，限制热量可能让情况更糟。可以先保留规律进食的记录，不设减重目标。"
                saved.reasons.any { it.code == "pregnancy_medical_nutrition" } -> "孕期、哺乳期或有医学营养治疗需要时，能量和营养需求不同，需要由专业人士制定方案。"
                else -> "年龄范围、正在用药、近期检查异常或治疗中的疾病都可能影响体重和饮食。先咨询医生或营养师，会更稳妥。"
            })
            Spacer(Modifier.height(16.dp))
            ListItem(headlineContent = { Text("为什么没有直接给我方案？") }, supportingContent = { Text("轻禾不根据筛查答案自动诊断，也不会在命中风险时生成减脂计划。") })
            Spacer(Modifier.height(16.dp))
            Button(onClick = { vm.enterManualOnly() }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp)) { Text("进入仅记录模式，不设减重计划") }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { result = null }) { Text("我想重新核对回答") }
        }
        return
    }
    OnboardingScaffold(if (saved == null) "开始前，先确认几件事" else "可以制定计划了", "这些回答只在本机用于判断是否适合生成减脂计划，不会上传，也不会保存原始答案。") {
        OutlinedTextField(value = age, onValueChange = { age = it.filter(Char::isDigit).take(3) }, label = { Text("年龄（周岁）") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), singleLine = true)
        Spacer(Modifier.height(14.dp))
        val items = listOf(
            "孕期、哺乳期，或需要医学营养治疗",
            "现在或曾经有进食障碍、暴食/催吐困扰",
            "正在接受饮食治疗，或做过减重相关手术",
            "正在使用可能明显影响体重的药物",
            "近期体检或身体出现需要就医的异常",
        )
        items.forEachIndexed { i, text ->
            val checked = when (i) { 0 -> answers.pregnancyOrMedicalNutrition; 1 -> answers.eatingDisorderHistoryOrCurrent; 2 -> answers.dietTreatmentConditionOrSurgery; 3 -> answers.weightAffectingMedication; else -> answers.otherRecentMedicalWarning }
            Surface(color = Paper, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { answers = toggle(answers, i) }) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = checked, onCheckedChange = { answers = toggle(answers, i) })
                    Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Spacer(Modifier.height(4.dp)); Text("以上都没有，就只填年龄后继续。", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(18.dp))
        if (saved == null) {
            Button(onClick = {
                val parsed = age.toIntOrNull()
                if (parsed == null || parsed !in 1..120) return@Button
                val r = ScreeningRules.evaluate(answers.copy(age = parsed)); result = r; onSave(r)
                if (r.status == ScreeningStatus.PASSED) onPassed()
            }, enabled = age.toIntOrNull()?.let { it in 1..120 } == true, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp)) { Text("查看筛查结果") }
        } else {
            Button(onClick = onPassed, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp)) { Text("适合，继续设置我的 12 周计划  →") }
        }
    }
}

// 由根节点在组合前注入，避免把 ViewModel 一路传给每个小组件。
private val LocalVm = androidx.compose.runtime.staticCompositionLocalOf<JianfeiViewModel> { error("ViewModel not provided") }

@Composable
fun ProvideVm(vm: JianfeiViewModel, content: @Composable () -> Unit) = CompositionLocalProvider(LocalVm provides vm, content = content)

@Composable
private fun ProfilePage(s: AppUiState, vm: JianfeiViewModel) {
    val savedAge = s.screening?.let { 30 } ?: 30
    var age by rememberSaveable { mutableStateOf(savedAge.toString()) }
    var height by rememberSaveable { mutableStateOf("165") }
    var weight by rememberSaveable { mutableStateOf("62") }
    var goal by rememberSaveable { mutableStateOf("59") }
    var name by rememberSaveable { mutableStateOf(s.prefs.displayName) }
    var sex by rememberSaveable { mutableStateOf(EnergySex.FEMALE) }
    var activity by rememberSaveable { mutableStateOf(ActivityLevel.LIGHT) }
    val a = age.toIntOrNull(); val h = height.toDoubleOrNull(); val w = weight.toDoubleOrNull(); val g = goal.toDoubleOrNull()
    val outcome = if (a != null && h != null && w != null && g != null) EnergyPlanCalculator.evaluate(PlanInput(a, h, w, g, sex, activity), screeningPassed = true) else PlanOutcome.Rejected(com.jianfei.app.domain.model.PlanRejectReason.INVALID_BODY_METRICS, "请填写年龄、身高、当前体重和目标体重。")
    OnboardingScaffold("给我一点基本信息", "用来估算每日预算。结果只是起点，之后可随身体变化调整；不根据体重给你打分。") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumField("年龄", age, { age = it }, Modifier.weight(1f)); NumField("身高 cm", height, { height = it }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumField("当前体重 kg", weight, { weight = it }, Modifier.weight(1f)); NumField("目标体重 kg", goal, { goal = it }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp)); Text("怎么称呼你（可不填）", color = Muted, style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(value = name, onValueChange = { name = it.take(20) }, placeholder = { Text("例如：小禾") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
        Spacer(Modifier.height(16.dp)); Text("用于能量估算的生理性别", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EnergySex.entries.forEach { option -> ChoicePill(option.label, sex == option) { sex = option } }
        }
        Text("不同公式的估算结果不同；不确定可选「暂不提供」，会采用较保守的结果。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(16.dp)); Text("日常活动量", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp)); ActivityLevel.entries.forEach { level ->
            Surface(color = if (activity == level) Sage else Paper, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).clickable { activity = level }) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(level.label, fontWeight = FontWeight.SemiBold); Text(level.description, color = Muted, fontSize = 12.sp) }
                    if (activity == level) Icon(Icons.Default.Check, null, tint = Pine)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        when (outcome) {
            is PlanOutcome.Eligible -> {
                val t = outcome.targets
                Surface(color = PineDeep, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text("${if (name.isBlank()) "你好" else name}的每日预算", color = Sage, style = MaterialTheme.typography.labelLarge)
                        Row(verticalAlignment = Alignment.Bottom) { Text(formatKcal(t.kcal), color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.width(8.dp)); Text("千卡 / 天", color = Color.White.copy(.75f), modifier = Modifier.padding(bottom = 8.dp)) }
                        Text("蛋白质 ${t.proteinG} g  ·  脂肪 ${t.fatG} g  ·  碳水 ${t.carbsG} g", color = Color.White.copy(.86f), fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp)); Text("预计每周约 ${"%.1f".format(java.util.Locale.US, t.predictedWeeklyKg)} kg，12 周约 ${"%.1f".format(java.util.Locale.US, t.predicted12WeekKg)} kg。", color = Color.White.copy(.75f), fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                InfoCard("估算依据", "Mifflin–St Jeor 公式 · 基础代谢约 ${t.bmrKcal.toInt()} kcal，日常消耗约 ${t.tdeeKcal.toInt()} kcal，计划缺口约 ${t.deficitKcal.toInt()} kcal/天。${if (t.isConservativeEstimate) "已采用保守估算。" else ""}")
                Spacer(Modifier.height(18.dp))
                Button(onClick = { vm.createPlan(PlanInput(a!!, h!!, w!!, g!!, sex, activity), t, name) }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp)) { Text("生成我的 12 周计划  →") }
            }
            is PlanOutcome.Rejected -> {
                InfoCard("现在还不能生成计划", outcome.message); Spacer(Modifier.height(14.dp))
                OutlinedButton(onClick = { vm.enterManualOnly() }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(18.dp)) { Text("暂不设计划，先只用记录功能") }
            }
        }
    }
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(value = value, onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' }.take(6)) }, label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = modifier, shape = RoundedCornerShape(16.dp))
}

@Composable
fun ChoicePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = if (selected) Pine else Paper, contentColor = if (selected) Color.White else Ink) {
        Text(label, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
