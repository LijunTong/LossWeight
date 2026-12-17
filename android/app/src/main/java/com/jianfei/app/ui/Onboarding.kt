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
    LaunchedEffect(s.consent) { if (s.consent != null && step == 0) step = 1 }
    when (step) {
        0 -> ConsentPage(vm)
        1 -> ScreeningPage(onPassed = { step = 2 }) { result -> vm.saveScreening(result) }
        else -> ProfilePage(s, vm)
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
        LeafBadge(size = 48.dp)
                        Spacer(Modifier.height(14.dp))
                        CircularProgressIndicator(color = Green700, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                }
                s.screeningResultOrNull?.status == ScreeningStatus.BLOCKED -> OnboardingRoot(vm)
                s.needsOnboarding -> OnboardingRoot(vm)
                else -> MainScreen(s, vm)
            }
        }
    }
}

@Composable
private fun BrandMark() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LeafBadge(size = 38.dp)
        Text("减肥", style = MaterialTheme.typography.titleLarge, color = Ink, fontWeight = FontWeight.Bold, fontSize = 22.sp)
    }
}

@Composable
private fun OnboardingScaffold(
    title: String,
    subtitle: String,
    stepText: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Bg)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ApricotSoft.copy(alpha = .5f), ApricotSoft.copy(alpha = .15f), Color.Transparent),
                    center = Offset(size.width * .92f, size.height * .03f),
                    radius = size.width * .65f,
                ),
                radius = size.width * .65f,
                center = Offset(size.width * .92f, size.height * .03f),
            )
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BrandMark()
                Spacer(Modifier.weight(1f))
                if (stepText != null) {
                    TinyTag(stepText, Paper.copy(alpha = .75f), Muted, Modifier)
                } else {
                    Text("JIANFEI · DAILY", color = Muted, fontSize = 12.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(title, style = MaterialTheme.typography.headlineLarge, color = Ink, fontSize = 31.sp, lineHeight = 41.sp)
            Spacer(Modifier.height(9.dp))
            Text(subtitle, color = Muted, style = MaterialTheme.typography.bodyMedium, lineHeight = 22.sp)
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
                    Text("JIANFEI · DAILY", color = Muted, fontSize = 12.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Medium)
                }
            }
            HeroPlate(Modifier.fillMaxWidth().height(252.dp))
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(24.dp).height(1.dp).background(Green700.copy(alpha = .7f)))
                    Spacer(Modifier.width(8.dp))
                    Text("温和减脂 · 好好吃饭", color = Green700, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp)
                }
                Spacer(Modifier.height(9.dp))
                Text("把健康，\n吃成一件小事。", style = MaterialTheme.typography.displayLarge, color = Ink, fontSize = 43.sp, lineHeight = 53.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    "不催你瘦得快，只陪你把饭吃好，把身体慢慢带回舒服的节奏。用一个 12 周的小计划，把日子过慢一点。",
                    color = InkSoft, fontSize = 14.sp, lineHeight = 24.sp,
                )
                Spacer(Modifier.height(20.dp))
                PrimaryButton("开始我的减肥计划", onClick = { vm.acceptConsent() })
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp))
                        .clickable { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    AppIcon(AppGlyph.IMPORT, Green800, Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("已有备份？从文件恢复", color = Green800, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(2.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    AppIcon(AppGlyph.LOCK, Muted, Modifier.size(13.dp), 1.4.dp)
                    Spacer(Modifier.width(5.dp))
                    Text("数据只保存在这台手机 · 无需注册，不联网", color = Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Paper.copy(alpha = .58f)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        "继续即表示你已了解健康提示与本地隐私说明：本工具不是医生，不替代诊断或治疗；孕期、进食障碍、慢性病或近期体检异常，请先咨询专业人士。记录、档案与设置仅保存在本机。",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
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
            shape = RoundedCornerShape(28.dp),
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
            // 暖橙晨光
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Apricot.copy(alpha = .68f), ApricotSoft.copy(alpha = .58f), Color.Transparent),
                    center = Offset(w * .67f, h * .37f), radius = w * .40f,
                ),
                radius = w * .40f, center = Offset(w * .67f, h * .37f),
            )
            // 远山与草地
            val hillBack = Path().apply {
                moveTo(0f, h * .83f)
                cubicTo(w * .2f, h * .72f, w * .46f, h * .73f, w * .66f, h * .82f)
                cubicTo(w * .8f, h * .88f, w * .92f, h * .84f, w, h * .78f)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(hillBack, Brush.verticalGradient(listOf(Green100.copy(alpha = .78f), Green100.copy(alpha = .2f)), startY = h * .7f, endY = h))
            val hillFront = Path().apply {
                moveTo(0f, h * .9f)
                cubicTo(w * .26f, h * .78f, w * .5f, h * .84f, w * .78f, h * .9f)
                cubicTo(w * .88f, h * .92f, w * .95f, h * .9f, w, h * .86f)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(hillFront, Green100.copy(alpha = .55f))

            // 晨光小星点
            drawCircle(ApricotStrong.copy(alpha = .65f), w * .012f, Offset(w * .18f, h * .52f))
            drawCircle(Sun, w * .012f, Offset(w * .82f, h * .31f))
            drawCircle(Sun.copy(alpha = .9f), w * .009f, Offset(w * .84f, h * .59f))
            drawLine(Sun.copy(alpha = .8f), Offset(w * .12f, h * .38f), Offset(w * .12f, h * .41f), 2.dp.toPx(), StrokeCap.Round)
            drawLine(Sun.copy(alpha = .8f), Offset(w * .105f, h * .395f), Offset(w * .135f, h * .395f), 2.dp.toPx(), StrokeCap.Round)

            // 右上方飘动的鼠尾草叶
            fun leaf(color: Color, cx: Float, cy: Float, length: Float, angle: Float) {
                val p = Path().apply {
                    moveTo(cx - length * .5f, cy)
                    quadraticTo(cx, cy - length * .34f, cx + length * .5f, cy)
                    quadraticTo(cx, cy + length * .34f, cx - length * .5f, cy)
                    close()
                }
                rotate(angle, Offset(cx, cy)) { drawPath(p, color) }
            }
            val leafX = w * .86f; val leafY = h * .26f
            drawLine(Green700.copy(alpha = .75f), Offset(leafX - w * .09f, leafY + h * .12f), Offset(leafX + w * .02f, leafY - h * .07f), 2.dp.toPx(), StrokeCap.Round)
            leaf(Green700, leafX, leafY, w * .085f, -24f)
            leaf(Green600, leafX - w * .045f, leafY + h * .055f, w * .075f, -62f)
            leaf(Green800, leafX + w * .042f, leafY + h * .06f, w * .06f, 22f)

            // 碗与食物
            val cx = w * .43f
            val cy = h * .58f
            val bw = w * .62f
            val bh = w * .19f
            drawOval(Green900.copy(alpha = .10f), Offset(cx - bw * .47f, cy + bh * .8f), Size(bw * .94f, h * .13f))
            val bowl = Path().apply {
                moveTo(cx - bw * .5f, cy + bh * .05f)
                cubicTo(cx - bw * .46f, cy + bh * 1.15f, cx - bw * .25f, cy + bh * 1.45f, cx, cy + bh * 1.5f)
                cubicTo(cx + bw * .25f, cy + bh * 1.45f, cx + bw * .46f, cy + bh * 1.15f, cx + bw * .5f, cy + bh * .05f)
                close()
            }
            drawPath(bowl, Brush.verticalGradient(listOf(Color(0xFFFFFEF8), Color(0xFFECE9DD)), startY = cy, endY = cy + bh * 1.5f))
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
                Triple(-.24f, -.03f, Sun), Triple(-.19f, .065f, Color(0xFFD9B78A)), Triple(-.08f, .08f, Sun),
                Triple(.02f, .03f, Color(0xFFD9B78A)), Triple(.11f, .085f, Sun), Triple(.22f, .03f, Color(0xFFD9B78A)),
                Triple(-.12f, -.02f, Color(0xFFD9B78A)), Triple(.18f, -.02f, Sun), Triple(-.26f, .07f, Color.White.copy(.7f)),
                Triple(.26f, .075f, Sun), Triple(-.02f, .12f, Color(0xFFD9B78A)),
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
        Surface(
            color = Paper.copy(alpha = .94f), shape = RoundedCornerShape(50), shadowElevation = 6.dp,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 44.dp),
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Green600))
                Spacer(Modifier.width(6.dp))
                Text("12 周温和计划 · 不赶路，也在往前走", color = InkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Surface(
            color = Paper.copy(alpha = .95f), shape = RoundedCornerShape(50), shadowElevation = 6.dp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 22.dp),
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(AppGlyph.LEAF, Green700, Modifier.size(15.dp), 1.6.dp)
                Spacer(Modifier.width(6.dp))
                Text("吃够也吃好 · 给身体温和的缺口", color = InkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun InfoCard(title: String, body: String) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().softShadow(shape, 3.dp).clip(shape).background(SurfaceSoft).padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(Green100), contentAlignment = Alignment.Center) {
            AppIcon(AppGlyph.LEAF, Green700, Modifier.size(17.dp), 1.7.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 14.sp)
            Spacer(Modifier.height(3.dp))
            Text(body, color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
        }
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
        OnboardingScaffold(
            "先照顾好自己，\n比算卡路里重要。",
            "你的回答提示，现在不适合自行制造热量缺口。这不是诊断，但值得先听听医生或营养师的意见。",
            stepText = "安全筛查",
        ) {
            SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = ApricotSoft) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(Paper.copy(alpha = .75f)), contentAlignment = Alignment.Center) {
                        AppIcon(AppGlyph.SHIELD, ApricotInk, Modifier.size(21.dp), 1.8.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("建议先咨询专业人士", color = ApricotInk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(5.dp))
                        Text(
                            when {
                                saved.reasons.any { it.code == "eating_disorder" } -> "有进食障碍史或相关困扰时，限制热量可能让情况更糟。可以先保留规律进食的记录，不设减重目标。"
                                saved.reasons.any { it.code == "pregnancy_medical_nutrition" } -> "孕期、哺乳期或有医学营养治疗需要时，能量和营养需求不同，需要由专业人士制定方案。"
                                else -> "年龄范围、正在用药、近期检查异常或治疗中的疾病都可能影响体重和饮食。先咨询医生或营养师，会更稳妥。"
                            },
                            color = InkSoft, fontSize = 13.sp, lineHeight = 21.sp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            InfoCard("为什么没有直接给我方案？", "减肥不根据筛查答案自动诊断，也不会在命中风险时生成减脂计划。")
            Spacer(Modifier.height(22.dp))
            PrimaryButton("进入仅记录模式", onClick = { vm.enterManualOnly() }, trailingArrow = false)
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).clickable { result = null },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) { Text("我想重新核对回答", color = Green700, fontWeight = FontWeight.Medium, fontSize = 14.sp) }
        }
        return
    }
    OnboardingScaffold(
        if (saved == null) "开始前，先确认几件事" else "可以制定计划了",
        "这些回答只在本机用于判断是否适合生成减脂计划，不会上传，也不会保存原始答案。",
        stepText = "第 1 步 / 共 3 步",
    ) {
        QingheField(
            value = age,
            onValueChange = { age = it.filter(Char::isDigit).take(3) },
            label = "年龄（周岁）",
            keyboardType = KeyboardType.Number,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Text("请选择符合你目前情况的项目", color = InkSoft, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        val items = listOf(
            "孕期、哺乳期，或需要医学营养治疗",
            "现在或曾经有进食障碍、暴食/催吐困扰",
            "正在接受饮食治疗，或做过减重相关手术",
            "正在使用可能明显影响体重的药物",
            "近期体检或身体出现需要就医的异常",
        )
        items.forEachIndexed { i, text ->
            val checked = when (i) {
                0 -> answers.pregnancyOrMedicalNutrition
                1 -> answers.eatingDisorderHistoryOrCurrent
                2 -> answers.dietTreatmentConditionOrSurgery
                3 -> answers.weightAffectingMedication
                else -> answers.otherRecentMedicalWarning
            }
            SoftCard(
                modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp),
                shape = RoundedCornerShape(18.dp),
                color = if (checked) Green50 else Paper,
                onClick = { answers = toggle(answers, i) },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScreeningCheck(checked)
                    Spacer(Modifier.width(11.dp))
                    Text(text, modifier = Modifier.weight(1f), color = InkSoft, fontSize = 13.sp, lineHeight = 20.sp, fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("以上都没有，就只填年龄后继续。", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(20.dp))
        if (saved == null) {
            PrimaryButton(
                "查看筛查结果",
                onClick = {
                    val parsed = age.toIntOrNull()
                    if (parsed == null || parsed !in 1..120) return@PrimaryButton
                    val r = ScreeningRules.evaluate(answers.copy(age = parsed))
                    result = r
                    onSave(r)
                    if (r.status == ScreeningStatus.PASSED) onPassed()
                },
                enabled = age.toIntOrNull()?.let { it in 1..120 } == true,
            )
        } else {
            PrimaryButton("适合，继续设置我的 12 周计划", onClick = onPassed)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            AppIcon(AppGlyph.LOCK, Faint, Modifier.size(13.dp), 1.4.dp)
            Spacer(Modifier.width(5.dp))
            Text("全程只在本机判断，不需要登录", color = Faint, fontSize = 12.sp)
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
    OnboardingScaffold(
        "给我一点基本信息",
        "用来估算每日预算。结果只是起点，之后可随身体变化调整；不根据体重给你打分。",
        stepText = "第 3 步 / 共 3 步",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumField("年龄", age, { age = it }, Modifier.weight(1f))
            NumField("身高 cm", height, { height = it }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumField("当前体重 kg", weight, { weight = it }, Modifier.weight(1f))
            NumField("目标体重 kg", goal, { goal = it }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        QingheField(value = name, onValueChange = { name = it.take(20) }, label = "怎么称呼你（可不填）", placeholder = "例如：小禾", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(18.dp))
        Text("用于能量估算的生理性别", color = InkSoft, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EnergySex.entries.forEach { option -> SelectPill(option.label, sex == option, onClick = { sex = option }) }
        }
        Spacer(Modifier.height(6.dp))
        Text("不同公式的估算结果不同；不确定可选「暂不提供」，会采用较保守的结果。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(18.dp))
        Text("日常活动量", color = InkSoft, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        ActivityLevel.entries.forEach { level ->
            val selected = activity == level
            SoftCard(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                shape = RoundedCornerShape(18.dp),
                color = if (selected) Green50 else Paper,
                onClick = { activity = level },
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
        Spacer(Modifier.height(10.dp))
        when (outcome) {
            is PlanOutcome.Eligible -> {
                val t = outcome.targets
                Box(
                    Modifier.fillMaxWidth().softShadow(RoundedCornerShape(26.dp), 10.dp).clip(RoundedCornerShape(26.dp))
                        .background(Brush.linearGradient(listOf(Green950, Green800, Color(0xFF236654)))),
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                    LeafBadge(size = 24.dp, pale = true)
                            Spacer(Modifier.width(8.dp))
                            Text("${if (name.isBlank()) "你" else name}的每日预算", color = Lime, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp)
                            Spacer(Modifier.weight(1f))
                            TinyTag("温和缺口", Color.White.copy(alpha = .12f), Lime)
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(formatKcal(t.kcal), color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
                            Spacer(Modifier.width(8.dp))
                            Text("千卡 / 天", color = Color.White.copy(alpha = .68f), fontSize = 13.sp, modifier = Modifier.padding(bottom = 9.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("蛋白质 ${t.proteinG} g  ·  碳水 ${t.carbsG} g  ·  脂肪 ${t.fatG} g", color = Color.White.copy(alpha = .88f), fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .12f)))
                        Spacer(Modifier.height(10.dp))
                        Text("预计每周约 ${"%.1f".format(java.util.Locale.US, t.predictedWeeklyKg)} kg，12 周约 ${"%.1f".format(java.util.Locale.US, t.predicted12WeekKg)} kg。只是估算，不保证实际结果。", color = Color.White.copy(alpha = .72f), fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                InfoCard("估算依据", "Mifflin–St Jeor 公式 · 基础代谢约 ${t.bmrKcal.toInt()} kcal，日常消耗约 ${t.tdeeKcal.toInt()} kcal，计划缺口约 ${t.deficitKcal.toInt()} kcal/天。${if (t.isConservativeEstimate) "已采用保守估算。" else ""}")
                Spacer(Modifier.height(20.dp))
                PrimaryButton("生成我的 12 周计划", onClick = { vm.createPlan(PlanInput(a!!, h!!, w!!, g!!, sex, activity), t, name) })
            }
            is PlanOutcome.Rejected -> {
                InfoCard("现在还不能生成计划", outcome.message)
                Spacer(Modifier.height(14.dp))
                SecondaryButton("暂不设计划，先只用记录功能", onClick = { vm.enterManualOnly() })
            }
        }
    }
}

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
