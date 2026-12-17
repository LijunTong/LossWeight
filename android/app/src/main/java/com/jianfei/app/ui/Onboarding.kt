package com.jianfei.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jianfei.app.data.backup.BackupCodec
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
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OnboardingRoot(vm: JianfeiViewModel) {
    val s by vm.state.collectAsState()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var age by rememberSaveable { mutableStateOf("30") }
    var sexName by rememberSaveable { mutableStateOf("") }
    var height by rememberSaveable { mutableStateOf("165") }
    var weight by rememberSaveable { mutableStateOf("62") }
    var goal by rememberSaveable { mutableStateOf("59") }
    var name by rememberSaveable { mutableStateOf(s.prefs.displayName) }
    var activityName by rememberSaveable { mutableStateOf(ActivityLevel.LIGHT.name) }
    var blockedCodes by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(s.consent) { if (s.consent != null && step == 0) step = 1 }
    val sex = EnergySex.entries.firstOrNull { it.name == sexName }
    val activity = ActivityLevel.entries.firstOrNull { it.name == activityName } ?: ActivityLevel.LIGHT
    val parsedAge = age.toIntOrNull()
    val parsedHeight = height.toDoubleOrNull()
    val parsedWeight = weight.toDoubleOrNull()
    val parsedGoal = goal.toDoubleOrNull()
    when (step) {
        0 -> ConsentPage(vm)
        1 -> BasicInfoPage(
            age = age, onAge = { age = it },
            sex = sex, onSex = { selected ->
                sexName = selected.name
            },
            height = height, onHeight = { height = it },
            weight = weight, onWeight = { weight = it },
            goal = goal, onGoal = { goal = it },
            name = name, onName = { name = it.take(20) },
            activity = activity, onActivity = { activityName = it.name },
            onNext = { step = 2 },
        )
        2 -> ScreeningPage(
            age = parsedAge ?: 0,
            sex = sex ?: EnergySex.UNSPECIFIED,
            onBack = { step = 1 },
            onPassed = { result ->
                vm.saveScreening(result)
                step = 3
            },
            onBlocked = { result ->
                vm.saveScreening(result)
                blockedCodes = result.reasons.joinToString(",") { it.code }
                step = 4
            },
        )
        3 -> {
            val input = PlanInput(
                age = parsedAge ?: 30,
                heightCm = parsedHeight ?: 165.0,
                weightKg = parsedWeight ?: 62.0,
                goalWeightKg = parsedGoal ?: 59.0,
                sex = sex ?: EnergySex.UNSPECIFIED,
                activity = activity,
            )
            PlanReviewPage(
                outcome = EnergyPlanCalculator.evaluate(input, screeningPassed = true),
                onBack = { step = 1 },
                onCreate = { targets -> vm.createPlan(input, targets, name) },
            )
        }
        else -> BlockedPage(
            codes = blockedCodes.split(",").filter { it.isNotBlank() }.toSet(),
            onReview = { step = 2 },
            onManualOnly = { vm.enterManualOnly() },
        )
    }
}

@Composable
fun JianfeiRoot(vm: JianfeiViewModel) {
    val s by vm.state.collectAsState()
    ProvideVm(vm) {
        Surface(color = Bg, modifier = Modifier.fillMaxSize()) {
            when {
                s.loading -> Box(Modifier.fillMaxSize().background(Bg), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("减肥", style = MaterialTheme.typography.headlineMedium, color = Ink, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        CircularProgressIndicator(color = Green700, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                }
                s.needsOnboarding || s.screeningResultOrNull?.status == ScreeningStatus.BLOCKED -> OnboardingRoot(vm)
                else -> MainScreen(s, vm)
            }
        }
    }
}

@Composable
private fun BrandMark() {
    Text("减肥", style = MaterialTheme.typography.titleLarge, color = Ink, fontWeight = FontWeight.Bold, fontSize = 23.sp)
}

@Composable
private fun OnboardingScaffold(
    title: String,
    subtitle: String,
    stepText: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BrandMark()
                Spacer(Modifier.weight(1f))
                if (stepText != null) {
                    Text(stepText, color = Muted, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(title, style = MaterialTheme.typography.headlineLarge, color = Ink, fontSize = 29.sp, lineHeight = 38.sp)
            Spacer(Modifier.height(8.dp))
            Text(subtitle, color = Muted, style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
            Spacer(Modifier.height(22.dp))
            content()
            Spacer(Modifier.height(36.dp))
        }
    }
}

@Composable
private fun ConsentPage(vm: JianfeiViewModel) {
    val s by vm.state.collectAsState()
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.pickBackup(uri)
    }
    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 22.dp)) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    BrandMark()
                    Spacer(Modifier.weight(1f))
                    Text("每日记录", color = Muted, fontSize = 13.sp)
                }
            }
            HeroPlate(Modifier.fillMaxWidth().height(206.dp))
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
                Text("吃得明白，\n减得踏实。", style = MaterialTheme.typography.displayLarge, color = Ink, fontSize = 36.sp, lineHeight = 46.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    "记下每天吃了什么、动了多少、体重怎样变化。适合时，会根据你的身体情况给出 12 周计划和每日热量预算。",
                    color = InkSoft, fontSize = 15.sp, lineHeight = 24.sp,
                )
                Spacer(Modifier.height(20.dp))
                PrimaryButton("开始设置", onClick = { vm.acceptConsent() })
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
                        .clickable { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text("已有备份？从文件恢复", color = Green700, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    AppIcon(AppGlyph.LOCK, Muted, Modifier.size(13.dp), 1.4.dp)
                    Spacer(Modifier.width(5.dp))
                    Text("数据只保存在这台手机，无需注册，不联网", color = Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().clip(AppShapes.Control).background(SurfaceSoft).padding(horizontal = 14.dp, vertical = 11.dp)) {
                    Text(
                        "本工具不是医生，不替代诊断或治疗。孕期、进食障碍、慢性病或近期体检异常，请先咨询专业人士。记录、档案与设置仅保存在本机。",
                        color = Muted, fontSize = 12.sp, lineHeight = 19.sp,
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    val pending = s.pendingRestore
    if (pending != null) {
        val preview = BackupCodec.preview(pending)
        AlertDialog(
            onDismissRequest = { vm.cancelRestore() },
            containerColor = Paper,
            shape = RoundedCornerShape(20.dp),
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
private fun HeroPlate(modifier: Modifier = Modifier) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val hillBack = Path().apply {
                moveTo(0f, h * .83f)
                cubicTo(w * .2f, h * .72f, w * .46f, h * .73f, w * .66f, h * .82f)
                cubicTo(w * .8f, h * .88f, w * .92f, h * .84f, w, h * .78f)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(hillBack, Green100)
            val hillFront = Path().apply {
                moveTo(0f, h * .9f)
                cubicTo(w * .26f, h * .78f, w * .5f, h * .84f, w * .78f, h * .9f)
                cubicTo(w * .88f, h * .92f, w * .95f, h * .9f, w, h * .86f)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(hillFront, Green50)
            fun leaf(color: Color, cx: Float, cy: Float, length: Float, angle: Float) {
                val p = Path().apply {
                    moveTo(cx - length * .5f, cy)
                    quadraticTo(cx, cy - length * .34f, cx + length * .5f, cy)
                    quadraticTo(cx, cy + length * .34f, cx - length * .5f, cy)
                    close()
                }
                rotate(angle, Offset(cx, cy)) { drawPath(p, color) }
            }
            val cx = w * .43f
            val cy = h * .53f
            val bw = w * .56f
            val bh = w * .155f
            drawOval(Green900.copy(alpha = .10f), Offset(cx - bw * .47f, cy + bh * .8f), Size(bw * .94f, h * .13f))
            val bowl = Path().apply {
                moveTo(cx - bw * .5f, cy + bh * .05f)
                cubicTo(cx - bw * .46f, cy + bh * 1.15f, cx - bw * .25f, cy + bh * 1.45f, cx, cy + bh * 1.5f)
                cubicTo(cx + bw * .25f, cy + bh * 1.45f, cx + bw * .46f, cy + bh * 1.15f, cx + bw * .5f, cy + bh * .05f)
                close()
            }
            drawPath(bowl, Color(0xFFFFFEF8))
            drawPath(bowl, Color.White.copy(alpha = .7f), style = Stroke(width = 1.4.dp.toPx()))
            // 碗足
            drawRoundRect(
                Color(0xFFE6E3D6), Offset(cx - bw * .19f, cy + bh * 1.43f), Size(bw * .38f, bh * .25f),
                androidx.compose.ui.geometry.CornerRadius(bh * .12f),
            )
            // 碗沿
            drawOval(Color(0xFFFDFBF4), Offset(cx - bw * .5f, cy - bh * .45f), Size(bw, bh))
            drawOval(Color(0xFFFFF6E1), Offset(cx - bw * .43f, cy - bh * .32f), Size(bw * .86f, bh * .72f))
            drawOval(Color(0xFFF5DDC0), Offset(cx - bw * .40f, cy - bh * .26f), Size(bw * .80f, bh * .57f))

            // 燕麦与谷物底
            drawOval(Color(0xFFF0D7B2), Offset(cx - bw * .28f, cy - bh * .12f), Size(bw * .56f, bh * .36f))
            val seeds = listOf(
                Triple(-.24f, -.03f, Grain), Triple(-.19f, .065f, Color(0xFFD9B78A)), Triple(-.08f, .08f, Grain),
                Triple(.02f, .03f, Color(0xFFD9B78A)), Triple(.11f, .085f, Grain), Triple(.22f, .03f, Color(0xFFD9B78A)),
                Triple(-.12f, -.02f, Color(0xFFD9B78A)), Triple(.18f, -.02f, Grain), Triple(-.26f, .07f, Color.White.copy(.7f)),
                Triple(.26f, .075f, Grain), Triple(-.02f, .12f, Color(0xFFD9B78A)),
            )
            seeds.forEach { (dx, dy, color) ->
                drawCircle(color, w * .0075f, Offset(cx + bw * dx, cy + bh * dy))
            }
            // 牛油果/黄瓜片
            fun cucumber(x: Float, y: Float, r: Float) {
                drawCircle(Green700, r, Offset(x, y))
                drawCircle(Color(0xFFD5E5A5), r * .78f, Offset(x, y))
                drawCircle(Color(0xFF8AB36F), r * .55f, Offset(x, y), style = Stroke(width = 1.2.dp.toPx()))
                for (i in 0 until 6) {
                    val a = Math.PI.toFloat() * i / 3f
                    drawCircle(Green700.copy(alpha = .75f), r * .07f, Offset(x + cos(a) * r * .32f, y + sin(a) * r * .32f))
                }
            }
            cucumber(cx + bw * .18f, cy + bh * .06f, w * .041f)
            cucumber(cx + bw * .255f, cy + bh * .13f, w * .028f)
            // 溏心蛋
            val eggX = cx - bw * .105f; val eggY = cy + bh * .06f
            rotate(-18f, Offset(eggX, eggY)) {
                drawOval(Color(0xFFFFFEF8), Offset(eggX - w * .055f, eggY - w * .039f), Size(w * .11f, w * .078f))
                drawCircle(Color(0xFFF4C760), w * .023f, Offset(eggX + w * .006f, eggY))
                drawCircle(Color.White.copy(alpha = .5f), w * .006f, Offset(eggX - w * .002f, eggY - w * .008f))
            }
            // 毛豆与番茄
            listOf(
                Triple(-.30f, .09f, Green600), Triple(-.20f, .125f, Green600), Triple(.08f, .12f, Green700),
                Triple(.31f, .09f, Green600), Triple(-.06f, .07f, Color(0xFFCB8B55)), Triple(.03f, .055f, Color(0xFFD7A36D)),
            ).forEach { (dx, dy, color) ->
                drawOval(color, Offset(cx + bw * dx - w * .013f, cy + bh * dy - w * .009f), Size(w * .026f, w * .019f))
            }
            drawCircle(Color(0xFFE47755), w * .015f, Offset(cx - bw * .025f, cy + bh * .112f))
            drawCircle(Color(0xFFFFC58A), w * .004f, Offset(cx - bw * .025f - w * .004f, cy + bh * .112f - w * .004f))
            // 碗边香草叶
            leaf(Green700, cx - bw * .36f, cy - bh * .04f, w * .065f, 50f)
            leaf(Green600, cx - bw * .33f, cy - bh * .16f, w * .05f, -25f)
            // 碗身高光
            drawArc(Color.White.copy(alpha = .85f), 56f, 54f, false, Offset(cx - bw * .34f, cy + bh * .42f), Size(bw * .68f, bh * 1.55f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
fun InfoCard(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().clip(AppShapes.Control).background(SurfaceSoft).padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Text(title, fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 14.sp)
        Spacer(Modifier.height(4.dp))
        Text(body, color = Muted, fontSize = 13.sp, lineHeight = 21.sp)
    }
}

@Composable
private fun ScreeningCheck(checked: Boolean) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.size(24.dp).clip(shape).background(if (checked) Green700 else Paper)
            .then(if (checked) Modifier else Modifier.border(1.5.dp, Muted, shape)),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) AppIcon(AppGlyph.CHECK, Color.White, Modifier.size(15.dp), 2.2.dp)
    }
}

@Composable
private fun BasicInfoPage(
    age: String, onAge: (String) -> Unit,
    sex: EnergySex?, onSex: (EnergySex) -> Unit,
    height: String, onHeight: (String) -> Unit,
    weight: String, onWeight: (String) -> Unit,
    goal: String, onGoal: (String) -> Unit,
    name: String, onName: (String) -> Unit,
    activity: ActivityLevel, onActivity: (ActivityLevel) -> Unit,
    onNext: () -> Unit,
) {
    val a = age.toIntOrNull()
    val h = height.toDoubleOrNull()
    val w = weight.toDoubleOrNull()
    val g = goal.toDoubleOrNull()
    val basicError = when {
        a == null || a !in 1..120 -> "请填写 1–120 的年龄（周岁）。"
        h == null || h !in 120.0..230.0 -> "身高请填写 120–230 cm。"
        w == null || w !in 35.0..300.0 -> "当前体重请填写 35–300 kg。"
        g == null || g <= 0 -> "请填写目标体重。"
        g >= w -> "目标体重需要低于当前体重。"
        else -> null
    }
    OnboardingScaffold(
        "先填写基本信息",
        "年龄、性别和身体数据用来估算每日预算。填好基本信息后，再确认与你相关的健康情况。",
        stepText = "第 1 步，共 2 步",
    ) {
        NumField("年龄（周岁）", age, onAge, Modifier.fillMaxWidth())
        Spacer(Modifier.height(18.dp))
        Text("用于能量估算的生理性别", color = InkSoft, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EnergySex.entries.forEach { option ->
                SelectPill(option.label, sex == option, onClick = { onSex(option) }, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when (sex) {
                null -> "请先选择一项，下一步才会显示与你相关的健康情况。"
                EnergySex.UNSPECIFIED -> "这一项只用于健康筛查和能量估算；「暂不提供」会采用较保守的估算。"
                else -> "这一项只用于健康筛查和能量估算，不同公式的结果会略有差异。"
            },
            color = if (sex == null) Green800 else Muted, fontSize = 12.sp, lineHeight = 18.sp,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumField("身高 cm", height, onHeight, Modifier.weight(1f))
            NumField("当前体重 kg", weight, onWeight, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumField("目标体重 kg", goal, onGoal, Modifier.weight(1f))
            QingheField(value = name, onValueChange = onName, label = "怎么称呼你（选填）", placeholder = "例如：小禾", modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        Text("日常活动量", color = InkSoft, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        ActivityLevel.entries.forEach { level ->
            val selected = activity == level
            SoftCard(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                shape = AppShapes.Control,
                color = if (selected) Green50 else Paper,
                onClick = { onActivity(level) },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(level.label, fontWeight = FontWeight.SemiBold, color = InkSoft, fontSize = 14.sp)
                        Text(level.description, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                    Box(Modifier.size(22.dp).clip(CircleShape).background(if (selected) Green700 else SurfaceSink), contentAlignment = Alignment.Center) {
                        if (selected) AppIcon(AppGlyph.CHECK, Color.White, Modifier.size(14.dp), 2.2.dp)
                    }
                }
            }
        }
        if (basicError != null) {
            Spacer(Modifier.height(4.dp))
            Text(basicError, color = Danger, fontSize = 13.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton("下一步：健康情况", onClick = onNext, enabled = sex != null && basicError == null)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text("下一步只询问与你相关的健康情况，所有判断都在本机完成。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun ScreeningPage(
    age: Int,
    sex: EnergySex,
    onBack: () -> Unit,
    onPassed: (ScreeningResult) -> Unit,
    onBlocked: (ScreeningResult) -> Unit,
) {
    var answers by remember(age, sex) { mutableStateOf(ScreeningAnswers(age)) }
    val toggle = { a: ScreeningAnswers, key: Int ->
        when (key) {
            0 -> a.copy(pregnancyOrMedicalNutrition = !a.pregnancyOrMedicalNutrition)
            1 -> a.copy(eatingDisorderHistoryOrCurrent = !a.eatingDisorderHistoryOrCurrent)
            2 -> a.copy(dietTreatmentConditionOrSurgery = !a.dietTreatmentConditionOrSurgery)
            3 -> a.copy(weightAffectingMedication = !a.weightAffectingMedication)
            else -> a.copy(otherRecentMedicalWarning = !a.otherRecentMedicalWarning)
        }
    }
    val items = buildList {
        if (sex != EnergySex.MALE) {
            add(0 to if (sex == EnergySex.UNSPECIFIED) "如适用：孕期、哺乳期，或需要医学营养治疗" else "孕期、哺乳期，或需要医学营养治疗")
        }
        add(1 to "现在或曾经有进食障碍、暴食/催吐困扰")
        add(2 to "正在接受饮食治疗，或做过减重相关手术")
        add(3 to "正在使用可能明显影响体重的药物")
        add(4 to "近期体检或身体出现需要就医的异常")
    }
    OnboardingScaffold(
        "最后，确认你的健康情况",
        "根据填写的基本信息，判断现在是否适合自行安排热量缺口。只在本机判断，不上传，也不保存原始回答。",
        stepText = "第 2 步，共 2 步",
    ) {
        Text("年龄 $age 岁 · 生理性别：${sex.label}", color = Green800, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(16.dp))
        Text("请选择符合你目前情况的项目（可多选）", color = InkSoft, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        items.forEach { (i, text) ->
            val checked = when (i) {
                0 -> answers.pregnancyOrMedicalNutrition
                1 -> answers.eatingDisorderHistoryOrCurrent
                2 -> answers.dietTreatmentConditionOrSurgery
                3 -> answers.weightAffectingMedication
                else -> answers.otherRecentMedicalWarning
            }
            SoftCard(
                modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp),
                shape = AppShapes.Control,
                color = if (checked) Green50 else Paper,
                onClick = { answers = toggle(answers, i) },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScreeningCheck(checked)
                    Spacer(Modifier.width(11.dp))
                    Text(text, modifier = Modifier.weight(1f), color = InkSoft, fontSize = 14.sp, lineHeight = 21.sp, fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("如果以上都不符合，直接查看结果。", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        PrimaryButton(
            "查看健康情况结果",
            onClick = {
                val r = ScreeningRules.evaluate(answers.copy(age = age))
                if (r.status == ScreeningStatus.PASSED) onPassed(r) else onBlocked(r)
            },
        )
        SecondaryButton("返回修改基本信息", onClick = onBack)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text("全程只在本机判断，不需要登录", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun BlockedPage(codes: Set<String>, onReview: () -> Unit, onManualOnly: () -> Unit) {
    OnboardingScaffold(
        "暂时不适合自行减重",
        "你的回答提示，现在不适合自行制造热量缺口。这不是诊断，建议先咨询医生或营养师。",
        stepText = "安全筛查结果",
    ) {
        SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, color = ApricotSoft) {
            Row(verticalAlignment = Alignment.Top) {
                AppIcon(AppGlyph.SHIELD, ApricotInk, Modifier.size(21.dp), 1.8.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("建议先咨询专业人士", color = ApricotInk, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        when {
                            codes.contains("eating_disorder") -> "有进食障碍史或相关困扰时，限制热量可能让情况更糟。可以先保留规律进食的记录，不设减重目标。"
                            codes.contains("pregnancy_medical_nutrition") -> "孕期、哺乳期或有医学营养治疗需要时，能量和营养需求不同，需要由专业人士制定方案。"
                            else -> "年龄范围、正在用药、近期检查异常或治疗中的疾病都可能影响体重和饮食。先咨询医生或营养师，会更稳妥。"
                        },
                        color = InkSoft, fontSize = 14.sp, lineHeight = 22.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        InfoCard("为什么没有生成方案", "减肥不根据筛查答案自动诊断，也不会在命中风险时生成减脂计划。")
        Spacer(Modifier.height(22.dp))
        PrimaryButton("进入仅记录模式", onClick = onManualOnly, trailingArrow = false)
        Spacer(Modifier.height(6.dp))
        SecondaryButton("返回修改健康情况", onClick = onReview)
    }
}

@Composable
private fun PlanReviewPage(
    outcome: PlanOutcome,
    onBack: () -> Unit,
    onCreate: (com.jianfei.app.domain.model.DailyTargets) -> Unit,
) {
    when (outcome) {
        is PlanOutcome.Eligible -> {
            val t = outcome.targets
            OnboardingScaffold(
                "这是你的 12 周计划",
                "基本信息与健康情况都符合条件。开始前，再确认一下每日预算和可能的变化。",
                stepText = "开始前",
            ) {
                Surface(color = Green50, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("每日热量预算", color = Green800, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            Text("温和缺口", color = Green800, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(formatKcal(t.kcal), color = Ink, fontSize = 46.sp, lineHeight = 52.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp)
                            Spacer(Modifier.width(7.dp))
                            Text("千卡 / 天", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("蛋白质 ${t.proteinG} g · 碳水 ${t.carbsG} g · 脂肪 ${t.fatG} g", color = InkSoft, fontSize = 13.sp, lineHeight = 19.sp)
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Green700.copy(alpha = .15f)))
                        Spacer(Modifier.height(11.dp))
                        Text("预计每周约 ${"%.1f".format(java.util.Locale.US, t.predictedWeeklyKg)} kg，12 周约 ${"%.1f".format(java.util.Locale.US, t.predicted12WeekKg)} kg。只是估算，不保证实际结果。", color = InkSoft, fontSize = 13.sp, lineHeight = 20.sp)
                    }
                }
                Spacer(Modifier.height(16.dp))
                InfoCard("估算依据", "Mifflin–St Jeor 公式 · 基础代谢约 ${t.bmrKcal.toInt()} kcal，日常消耗约 ${t.tdeeKcal.toInt()} kcal，计划缺口约 ${t.deficitKcal.toInt()} kcal/天。${if (t.isConservativeEstimate) "已采用保守估算。" else ""}")
                Spacer(Modifier.height(20.dp))
                PrimaryButton("生成我的 12 周计划", onClick = { onCreate(t) })
                Spacer(Modifier.height(4.dp))
                SecondaryButton("返回修改基本信息", onClick = onBack)
                Spacer(Modifier.height(6.dp))
                Text("开始后可以记录饮食、运动和体重，后续会根据实际记录回顾和调整计划。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        is PlanOutcome.Rejected -> {
            OnboardingScaffold(
                "这个计划需要先调整",
                "你的健康情况没有触发限制，但当前的目标或身体数据还需要再核对一下。",
                stepText = "开始前",
            ) {
                InfoCard("现在还不能生成计划", outcome.message)
                Spacer(Modifier.height(20.dp))
                PrimaryButton("返回修改基本信息", onClick = onBack, trailingArrow = false)
                Spacer(Modifier.height(8.dp))
                Text("如果暂时不想调整，可以退出应用，不会生成或保存减脂计划。", color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
            }
        }
    }
}

// 由根节点在组合前注入，避免把 ViewModel 一路传给每个小组件。
private val LocalVm = androidx.compose.runtime.staticCompositionLocalOf<JianfeiViewModel> { error("ViewModel not provided") }

@Composable
fun ProvideVm(vm: JianfeiViewModel, content: @Composable () -> Unit) = CompositionLocalProvider(LocalVm provides vm, content = content)

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    QingheField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' }.take(6)) },
        label = label,
        keyboardType = KeyboardType.Decimal,
        modifier = modifier,
    )
}

@Composable
fun ChoicePill(label: String, selected: Boolean, onClick: () -> Unit) = SelectPill(label, selected, onClick)
