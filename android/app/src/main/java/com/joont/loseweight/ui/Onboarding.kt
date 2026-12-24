package com.joont.loseweight.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.joont.loseweight.data.backup.BackupCodec
import com.joont.loseweight.data.reminder.OnboardingReminderOutcome
import com.joont.loseweight.domain.model.DailyTargets
import com.joont.loseweight.domain.model.ActivityLevel
import com.joont.loseweight.domain.model.EnergySex
import com.joont.loseweight.domain.model.PlanInput
import com.joont.loseweight.domain.model.PlanOutcome
import com.joont.loseweight.domain.model.PlanRejectReason
import com.joont.loseweight.domain.rules.EnergyPlanCalculator
import com.joont.loseweight.domain.rules.PlanOutlook
import com.joont.loseweight.domain.rules.PlanOutlookCalculator
import com.joont.loseweight.domain.rules.ScreeningAnswers
import com.joont.loseweight.domain.rules.ScreeningResult
import com.joont.loseweight.domain.rules.ScreeningRules
import com.joont.loseweight.domain.rules.ScreeningStatus
import com.joont.loseweight.domain.reminder.OnboardingReminderSelection
import com.joont.loseweight.ui.theme.*
import com.joont.loseweight.ui.ai.AiAssistantViewModel
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

@Composable
fun OnboardingRoot(vm: LoseWeightViewModel, onFinished: () -> Unit = {}, onCancel: (() -> Unit)? = null) {
    val s by vm.state.collectAsState()
    val onlyPolicyReconsent = s.consent != null &&
        !s.hasCurrentConsent &&
        s.screening != null &&
        (s.profile != null || s.manualOnly)
    if (onlyPolicyReconsent) {
        if (onCancel != null) BackHandler(onBack = onCancel)
        ConsentPage(vm, actionLabel = "同意并继续")
        return
    }
    var stage by rememberSaveable { mutableStateOf(OnboardingStage.WELCOME) }
    var blocked by remember { mutableStateOf<ScreeningResult?>(null) }
    var pendingManualOnly by rememberSaveable { mutableStateOf(false) }
    BackHandler(
        enabled = stage != OnboardingStage.WELCOME && stage != OnboardingStage.IDENTITY || onCancel != null,
    ) {
        when (stage) {
            OnboardingStage.BODY -> stage = OnboardingStage.IDENTITY
            OnboardingStage.LIFESTYLE -> stage = OnboardingStage.BODY
            OnboardingStage.SCREENING -> stage = OnboardingStage.LIFESTYLE
            OnboardingStage.RESULT -> {
                blocked = null
                stage = OnboardingStage.SCREENING
            }
            OnboardingStage.REMINDERS -> stage = OnboardingStage.RESULT
            OnboardingStage.WELCOME, OnboardingStage.IDENTITY -> onCancel?.invoke()
        }
    }
    LaunchedEffect(s.consent) {
        if (s.hasCurrentConsent && stage == OnboardingStage.WELCOME) stage = OnboardingStage.IDENTITY
    }
    var age by rememberSaveable { mutableStateOf("30") }
    var height by rememberSaveable { mutableStateOf("165") }
    var weight by rememberSaveable { mutableStateOf("62") }
    var goal by rememberSaveable { mutableStateOf("59") }
    var name by rememberSaveable { mutableStateOf(s.prefs.displayName) }
    var sexName by rememberSaveable { mutableStateOf(EnergySex.FEMALE.name) }
    var activityName by rememberSaveable { mutableStateOf(ActivityLevel.LIGHT.name) }
    var draft by remember { mutableStateOf(ScreeningDraft()) }
    val sex = EnergySex.valueOf(sexName)
    val activity = ActivityLevel.valueOf(activityName)
    val ageInt = age.toIntOrNull()
    val h = height.toDoubleOrNull()
    val w = weight.toDoubleOrNull()
    val g = goal.toDoubleOrNull()
    val bodyError = when {
        h == null || w == null || g == null -> null
        !h.isFinite() || h !in 120.0..230.0 || !w.isFinite() || w !in 35.0..300.0 ->
            "请检查身高和体重是否在可估算范围内。"
        !g.isFinite() || g >= w -> "目标体重需要低于当前体重。"
        else -> {
            val range = EnergyPlanCalculator.safeGoalRange(PlanInput(30, h, w, w - 0.5, sex, activity))
            when {
                range == null -> "按目前的身高和体重，暂时无法估算安全的 12 周目标，请咨询专业人士。"
                g < range.start -> "这个目标低于可设置的安全范围，建议先把目标定在 ${
                    "%.1f".format(Locale.US, range.start)
                } kg 或以上。"
                else -> null
            }
        }
    }
    val canContinueBody = h != null && w != null && g != null && h.isFinite() && w.isFinite() && g.isFinite() &&
        h in 120.0..230.0 && w in 35.0..300.0 && g < w && bodyError == null
    val input = if (ageInt != null && h != null && w != null && g != null) PlanInput(ageInt, h, w, g, sex, activity) else null
    val outcome: PlanOutcome = input?.let { EnergyPlanCalculator.evaluate(it, screeningPassed = true) }
        ?: PlanOutcome.Rejected(PlanRejectReason.INVALID_BODY_METRICS, "请填写完整的年龄、身高、体重和目标。")
    val outlook = if (outcome is PlanOutcome.Eligible && w != null && g != null) {
        PlanOutlookCalculator.forTargets(w, g, outcome.targets)
    } else null
    AnimatedContent(
        targetState = stage,
        transitionSpec = {
            val forward = targetState.ordinal >= initialState.ordinal
            (slideInHorizontally(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f)) { width ->
                if (forward) width / 3 else -width / 3
            } + fadeIn(tween(220, delayMillis = 35)))
                .togetherWith(
                    slideOutHorizontally(tween(190)) { width -> if (forward) -width / 5 else width / 5 } + fadeOut(tween(140)),
                )
        },
        label = "onboardingStage",
    ) { current ->
        when (current) {
            OnboardingStage.WELCOME -> ConsentPage(vm)
            OnboardingStage.IDENTITY -> IdentityPage(
                age = age, onAge = { age = it }, sex = sex, onSex = { sexName = it.name },
                name = name, onName = { name = it },
                onNext = { if (ageInt?.let { it in 1..120 } == true) stage = OnboardingStage.BODY },
            )
            OnboardingStage.BODY -> BodyPage(
                height, { height = it }, weight, { weight = it }, goal, { goal = it },
                bodyError, canContinueBody,
                outlook = outlook,
                onBack = { stage = OnboardingStage.IDENTITY },
                onNext = { if (canContinueBody) stage = OnboardingStage.LIFESTYLE },
            )
            OnboardingStage.LIFESTYLE -> LifestylePage(
                activity = activity, onActivity = { activityName = it.name },
                onBack = { stage = OnboardingStage.BODY },
                onNext = { stage = OnboardingStage.SCREENING },
            )
            OnboardingStage.SCREENING -> ScreeningPage(
                age = ageInt ?: 30,
                sex = sex,
                draft = draft,
                onDraft = { draft = it },
                blocked = blocked,
                onBlocked = { blocked = it },
                onBack = { stage = OnboardingStage.LIFESTYLE },
                onPassed = { stage = OnboardingStage.RESULT },
                onSave = { result -> vm.saveScreening(result) },
            )
            OnboardingStage.RESULT -> PlanReadyPage(
                name = name,
                outcome = outcome,
                outlook = outlook,
                onBack = { blocked = null; stage = OnboardingStage.SCREENING },
                onCreate = {
                    if (input != null && outcome is PlanOutcome.Eligible) {
                        pendingManualOnly = false
                        stage = OnboardingStage.REMINDERS
                    }
                },
                onManualOnly = {
                    pendingManualOnly = true
                    stage = OnboardingStage.REMINDERS
                },
            )
            OnboardingStage.REMINDERS -> ReminderSetupPage(
                vm = vm,
                onBack = { stage = OnboardingStage.RESULT },
                onDone = { reminderMessage ->
                    if (pendingManualOnly) {
                        vm.enterManualOnly(reminderMessage ?: "已进入仅记录模式")
                    } else if (input != null && outcome is PlanOutcome.Eligible) {
                        vm.createPlan(
                            input,
                            outcome.targets,
                            name,
                            reminderMessage ?: "你的 12 周计划已生成",
                        )
                    }
                    onFinished()
                },
            )
        }
    }
}

private enum class OnboardingStage { WELCOME, IDENTITY, BODY, LIFESTYLE, SCREENING, RESULT, REMINDERS }

internal data class ScreeningDraft(
    val pregnancyOrLactation: Boolean = false,
    val medicalNutritionTherapy: Boolean = false,
    val eatingDisorderHistoryOrCurrent: Boolean = false,
    val dietTreatmentConditionOrSurgery: Boolean = false,
    val weightAffectingMedication: Boolean = false,
    val otherRecentMedicalWarning: Boolean = false,
)

@Composable
fun LoseWeightRoot(
    vm: LoseWeightViewModel,
    aiVm: AiAssistantViewModel,
    onRequestStepPermission: () -> Unit = {},
) {
    val s by vm.state.collectAsState()
    LaunchedEffect(s.loading, s.consent) {
        if (!s.loading && s.consent == null) aiVm.resetAfterLocalDataCleared()
    }
    ProvideVm(vm) {
        Surface(color = Bg, modifier = Modifier.fillMaxSize()) {
            when {
                s.loading -> Box(Modifier.fillMaxSize().background(Bg), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BrandWordmark(size = 48.dp)
                        Spacer(Modifier.height(14.dp))
                        CircularProgressIndicator(color = Amber, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                }
                s.screeningResultOrNull?.status == ScreeningStatus.BLOCKED -> OnboardingRoot(vm)
                s.needsOnboarding -> OnboardingRoot(vm)
                else -> MainScreen(s, vm, aiVm, onRequestStepPermission)
            }
        }
    }
}

@Composable
private fun BrandMark() {
    BrandWordmark(size = 48.dp)
}

@Composable
private fun OnboardingScaffold(
    title: String,
    subtitle: String,
    step: Int? = null,
    totalSteps: Int = 5,
    completed: Boolean = false,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glow = Amber
    Box(Modifier.fillMaxSize().background(Bg)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glow.copy(alpha = .10f), glow.copy(alpha = .03f), Color.Transparent),
                    center = Offset(size.width * .92f, size.height * .03f),
                    radius = size.width * .65f,
                ),
                radius = size.width * .65f,
                center = Offset(size.width * .92f, size.height * .03f),
            )
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.FlowHorizontal)) {
                Spacer(Modifier.height(14.dp))
                FlowPageHeader(
                    title = title,
                    subtitle = subtitle,
                    leading = { BrandMark() },
                    trailing = step?.let { current -> { StepProgress(current = current, total = totalSteps, completed = completed) } },
                )
                content()
                Spacer(Modifier.height(24.dp))
            }
            if (footer != null) {
                Column(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.FlowHorizontal).padding(bottom = 16.dp)) { footer() }
            }
        }
    }
}

@Composable
private fun StepProgress(current: Int, total: Int, completed: Boolean = false) {
    Row(
        Modifier.semantics {
            contentDescription = if (completed) "引导设置已完成" else "第 $current 步，共 $total 步"
        },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 1..total) {
            val active = !completed && i == current
            val done = completed || i < current
            val width by animateDpAsState(if (active) 21.dp else 7.dp, tween(260), label = "stepWidth")
            val color by animateColorAsState(
                when {
                    active -> Amber
                    done -> if (completed) SageTint else Amber.copy(alpha = .40f)
                    else -> Line
                },
                tween(220), label = "stepColor",
            )
            Box(Modifier.width(width).height(7.dp).clip(RoundedCornerShape(50)).background(color))
        }
    }
}

@Composable
private fun OnboardingFooter(
    primaryText: String,
    onPrimary: () -> Unit,
    onBack: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onBack != null) {
            val backShape = AppShapes.Control
            Box(
                Modifier.size(Dimens.TouchMin).clip(backShape).background(Paper).border(1.dp, Line, backShape)
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics(mergeDescendants = true) { contentDescription = "上一步" },
                contentAlignment = Alignment.Center,
            ) { AppIcon(AppGlyph.ARROW_BACK, InkSoft, Modifier.size(20.dp), 2.dp) }
        }
        PrimaryButton(primaryText, onClick = onPrimary, enabled = enabled, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ConsentPage(vm: LoseWeightViewModel, actionLabel: String = "开始我的减肥计划") {
    val s by vm.state.collectAsState()
    var readAgreed by rememberSaveable { mutableStateOf(false) }
    var noticeUnderstood by rememberSaveable { mutableStateOf(false) }
    var infoDoc by remember { mutableStateOf<InfoDoc?>(null) }
    infoDoc?.let { doc ->
        InfoScreen(doc, onBack = { infoDoc = null })
        return
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.pickBackup(uri)
    }
    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 28.dp)) {
            Column(
                Modifier.weight(1f).fillMaxWidth().statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                BrandWordmark(size = 104.dp)
                Spacer(Modifier.height(34.dp))
                Text(
                    "把减肥，变成一件小事。",
                    style = MaterialTheme.typography.displayLarge, color = Ink,
                    fontSize = 26.sp, lineHeight = 38.sp, textAlign = TextAlign.Center,
                )
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Checkbox) { readAgreed = !readAgreed },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScreeningCheck(readAgreed)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    ConsentText(
                        onPrivacy = { infoDoc = InfoDoc.PRIVACY },
                        onNotice = { infoDoc = InfoDoc.NOTICE },
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Checkbox) { noticeUnderstood = !noticeUnderstood },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScreeningCheck(noticeUnderstood)
                Spacer(Modifier.width(10.dp))
                Text("我理解本应用是自我管理参考，不构成医疗诊断或治疗建议", color = InkSoft, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            PrimaryButton(actionLabel, onClick = { vm.acceptConsent() }, enabled = readAgreed && noticeUnderstood)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp))
                    .clickable { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text("已有备份？从文件恢复", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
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
            confirmButton = { ActionButton("覆盖并恢复", { vm.confirmRestore() }, enabled = !s.backupBusy) },
            dismissButton = { ActionButton("先不恢复", { vm.cancelRestore() }, enabled = !s.backupBusy, filled = false) },
        )
    }
}

@Composable
private fun ConsentText(onPrivacy: () -> Unit, onNotice: () -> Unit) {
    val linkStyle = TextLinkStyles(SpanStyle(color = Amber, fontWeight = FontWeight.Medium))
    Text(
        buildAnnotatedString {
            append("我已阅读并同意")
            withLink(LinkAnnotation.Clickable("privacy", linkStyle) { onPrivacy() }) { append("《隐私政策》") }
            append("与")
            withLink(LinkAnnotation.Clickable("notice", linkStyle) { onNotice() }) { append("《用户须知》") }
        },
        color = InkSoft, fontSize = 13.sp, lineHeight = 19.sp,
    )
}

@Composable
fun InfoCard(title: String, body: String) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().softShadow(shape, 3.dp).clip(shape).background(SurfaceSoft).padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(Amber.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
            AppIcon(AppGlyph.INFO, Amber, Modifier.size(17.dp), 1.7.dp)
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
private fun IdentityPage(
    age: String,
    onAge: (String) -> Unit,
    sex: EnergySex,
    onSex: (EnergySex) -> Unit,
    name: String,
    onName: (String) -> Unit,
    onNext: () -> Unit,
) {
    val validAge = age.toIntOrNull()?.let { it in 1..120 } == true
    val canContinue = validAge && name.isNotBlank()
    OnboardingScaffold(
        "先认识你",
        "年龄、性别和称呼，只用于估算每天的能量。",
        step = 1,
        footer = { OnboardingFooter(primaryText = "下一步", onPrimary = { if (canContinue) onNext() }, enabled = canContinue) },
    ) {
        AgeField(age, onAge)
        Spacer(Modifier.height(26.dp))
        Text("性别", color = Muted, fontSize = 12.sp, letterSpacing = .8.sp)
        Spacer(Modifier.height(8.dp))
        IdentitySexSelector(sex, onSex)
        Spacer(Modifier.height(26.dp))
        QingheField(
            value = name,
            onValueChange = { onName(it.take(20)) },
            label = "怎么称呼你",
            placeholder = "例如：小禾",
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun AgeField(age: String, onAge: (String) -> Unit) {
    QingheField(
        value = age,
        onValueChange = { onAge(it.filter(Char::isDigit).take(3)) },
        label = "年龄（周岁）",
        keyboardType = KeyboardType.Number,
        suffix = "岁",
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun IdentitySexSelector(
    selected: EnergySex,
    onSelect: (EnergySex) -> Unit,
) {
    SegmentedSelector(
        options = listOf(EnergySex.FEMALE, EnergySex.MALE),
        selected = selected,
        onSelect = onSelect,
        modifier = Modifier.width(168.dp),
        label = { it.label },
    )
}

@Composable
private fun BodyPage(
    height: String,
    onHeight: (String) -> Unit,
    weight: String,
    onWeight: (String) -> Unit,
    goal: String,
    onGoal: (String) -> Unit,
    bodyError: String?,
    canContinue: Boolean,
    outlook: PlanOutlook?,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    OnboardingScaffold(
        "填一下身体数据",
        "用来估算每日预算。结果只是起点，之后可以调整。",
        step = 2,
        footer = { OnboardingFooter(primaryText = "下一步", onPrimary = { if (canContinue) onNext() }, onBack = onBack, enabled = canContinue) },
    ) {
        QingheField(
            value = height,
            onValueChange = { onHeight(sanitizeDecimal(it)) },
            label = "身高",
            keyboardType = KeyboardType.Decimal,
            suffix = "cm",
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QingheField(
                value = weight,
                onValueChange = { onWeight(sanitizeDecimal(it)) },
                label = "当前体重",
                keyboardType = KeyboardType.Decimal,
                suffix = "kg",
                modifier = Modifier.weight(1f),
            )
            QingheField(
                value = goal,
                onValueChange = { onGoal(sanitizeDecimal(it)) },
                label = "目标体重",
                keyboardType = KeyboardType.Decimal,
                suffix = "kg",
                modifier = Modifier.weight(1f),
            )
        }
        if (bodyError != null) {
            Spacer(Modifier.height(14.dp))
            InfoCard("再核对一下", bodyError)
        } else if (canContinue) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(SageTint.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                    AppIcon(AppGlyph.CHECK, SageTint, Modifier.size(14.dp), 2.2.dp)
                }
                Spacer(Modifier.width(8.dp))
                Text("目标可设置，下面是按当前计划的估算。", color = SageTint, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            if (outlook != null) {
                Spacer(Modifier.height(8.dp))
                PlanOutlookDetails(outlook)
            }
        }
    }
}

@Composable
private fun LifestylePage(
    activity: ActivityLevel,
    onActivity: (ActivityLevel) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    OnboardingScaffold(
        "平常，你动得多吗？",
        "选最接近平常一周的状态，用来估算日常消耗。",
        step = 3,
        footer = { OnboardingFooter(primaryText = "下一步：安全筛查", onPrimary = onNext, onBack = onBack) },
    ) {
        ActivityLevel.entries.forEach { level ->
            val selected = activity == level
            SoftCard(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                shape = RoundedCornerShape(18.dp),
                color = if (selected) Amber.copy(alpha = .10f) else Paper,
                onClick = { onActivity(level) },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(level.label, fontWeight = FontWeight.SemiBold, color = if (selected) Ink else InkSoft, fontSize = 15.sp)
                        Text(level.description, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth(.7f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Line)) {
                            Box(
                                Modifier.fillMaxWidth(((level.factor - 1.1) / 0.8).toFloat()).height(3.dp)
                                    .clip(RoundedCornerShape(2.dp)).background(if (selected) Amber else Muted.copy(alpha = .55f)),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(if (selected) Amber else SurfaceSink),
                        contentAlignment = Alignment.Center,
                    ) { if (selected) AppIcon(AppGlyph.CHECK, AmberInk, Modifier.size(14.dp), 2.2.dp) }
                }
            }
        }
    }
}

@Composable
private fun ScreeningCheck(checked: Boolean) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.size(24.dp).clip(shape).background(if (checked) Amber else Paper)
            .then(if (checked) Modifier else Modifier.border(1.5.dp, Muted, shape)),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) AppIcon(AppGlyph.CHECK, AmberInk, Modifier.size(15.dp), 2.2.dp)
    }
}

@Composable
internal fun ScreeningPage(
    age: Int,
    sex: EnergySex,
    draft: ScreeningDraft,
    onDraft: (ScreeningDraft) -> Unit,
    blocked: ScreeningResult?,
    onBlocked: (ScreeningResult?) -> Unit,
    onBack: () -> Unit,
    onPassed: () -> Unit,
    onSave: (ScreeningResult) -> Unit,
    onManualDone: () -> Unit = {},
) {
    val vm = LocalVm.current
    if (blocked != null) {
        OnboardingScaffold(
            "先照顾好自己，\n比算卡路里重要。",
            "这不是诊断，但值得先听听医生或营养师的意见。",
            step = 4,
            footer = {
                PrimaryButton("进入仅记录模式", onClick = { vm.enterManualOnly(); onManualDone() })
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).clickable { onBlocked(null) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                ) { Text("我想重新核对回答", color = Amber, fontWeight = FontWeight.Medium, fontSize = 14.sp) }
            },
        ) {
            SoftCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Amber.copy(alpha = .10f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(Paper), contentAlignment = Alignment.Center) {
                        AppIcon(AppGlyph.SHIELD, Amber, Modifier.size(21.dp), 1.8.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("建议先咨询专业人士", color = Ink, fontFamily = DisplayFont, fontWeight = FontWeight.Medium, fontSize = 18.sp)
                        Spacer(Modifier.height(5.dp))
                        Text(
                            when {
                                blocked.reasons.any { it.code == "eating_disorder" } -> "有进食障碍史或相关困扰时，限制热量可能让情况更糟。可以先保留规律进食的记录，不设减重目标。"
                                blocked.reasons.any { it.code == "pregnancy_medical_nutrition" } && sex == EnergySex.MALE ->
                                    "需要医学营养治疗时，能量和营养需求可能不同，需要由专业人士制定方案。"
                                blocked.reasons.any { it.code == "pregnancy_medical_nutrition" } ->
                                    "孕期、哺乳期或有医学营养治疗需要时，能量和营养需求不同，需要由专业人士制定方案。"
                                else -> "年龄范围、正在用药、近期检查异常或治疗中的疾病都可能影响体重和饮食。先咨询医生或营养师，会更稳妥。"
                            },
                            color = InkSoft, fontSize = 13.sp, lineHeight = 21.sp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            InfoCard("为什么没有直接给我方案？", "减肥不根据筛查答案自动诊断，也不会在命中风险时生成减脂计划。")
        }
        return
    }
    val showPregnancyItem = sex != EnergySex.MALE
    val items = buildList {
        if (showPregnancyItem) add(ScreeningItem.PREGNANCY to "正在孕期或哺乳期")
        add(ScreeningItem.MEDICAL_NUTRITION to "需要医学营养治疗")
        add(ScreeningItem.EATING_DISORDER to "现在或曾经有进食障碍、暴食/催吐困扰")
        add(ScreeningItem.DIET_TREATMENT to "正在接受饮食治疗，或做过减重相关手术")
        add(ScreeningItem.WEIGHT_MEDICATION to "正在使用可能明显影响体重的药物")
        add(ScreeningItem.MEDICAL_WARNING to "近期体检或身体出现需要就医的异常")
    }
    val isChecked: (ScreeningItem) -> Boolean = { key ->
        when (key) {
            ScreeningItem.PREGNANCY -> draft.pregnancyOrLactation
            ScreeningItem.MEDICAL_NUTRITION -> draft.medicalNutritionTherapy
            ScreeningItem.EATING_DISORDER -> draft.eatingDisorderHistoryOrCurrent
            ScreeningItem.DIET_TREATMENT -> draft.dietTreatmentConditionOrSurgery
            ScreeningItem.WEIGHT_MEDICATION -> draft.weightAffectingMedication
            ScreeningItem.MEDICAL_WARNING -> draft.otherRecentMedicalWarning
        }
    }
    val toggle: (ScreeningItem) -> Unit = { key ->
        onDraft(
            when (key) {
                ScreeningItem.PREGNANCY -> draft.copy(pregnancyOrLactation = !draft.pregnancyOrLactation)
                ScreeningItem.MEDICAL_NUTRITION -> draft.copy(medicalNutritionTherapy = !draft.medicalNutritionTherapy)
                ScreeningItem.EATING_DISORDER -> draft.copy(eatingDisorderHistoryOrCurrent = !draft.eatingDisorderHistoryOrCurrent)
                ScreeningItem.DIET_TREATMENT -> draft.copy(dietTreatmentConditionOrSurgery = !draft.dietTreatmentConditionOrSurgery)
                ScreeningItem.WEIGHT_MEDICATION -> draft.copy(weightAffectingMedication = !draft.weightAffectingMedication)
                ScreeningItem.MEDICAL_WARNING -> draft.copy(otherRecentMedicalWarning = !draft.otherRecentMedicalWarning)
            },
        )
    }
    OnboardingScaffold(
        "最后一步，确认健康状况",
        "只用来判断是否适合生成计划，原始回答不会保存。",
        step = 4,
        footer = {
            OnboardingFooter(
                primaryText = "完成筛查",
                onPrimary = {
                    val answers = ScreeningAnswers(
                        age = age,
                        pregnancyOrMedicalNutrition = (sex != EnergySex.MALE && draft.pregnancyOrLactation) || draft.medicalNutritionTherapy,
                        eatingDisorderHistoryOrCurrent = draft.eatingDisorderHistoryOrCurrent,
                        dietTreatmentConditionOrSurgery = draft.dietTreatmentConditionOrSurgery,
                        weightAffectingMedication = draft.weightAffectingMedication,
                        otherRecentMedicalWarning = draft.otherRecentMedicalWarning,
                    )
                    val evaluated = ScreeningRules.evaluate(answers)
                    onSave(evaluated)
                    if (evaluated.status == ScreeningStatus.PASSED) onPassed() else onBlocked(evaluated)
                },
                onBack = onBack,
            )
        },
    ) {
        items.forEach { (key, label) ->
            val checked = isChecked(key)
            SoftCard(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                shape = RoundedCornerShape(18.dp),
                color = if (checked) Amber.copy(alpha = .10f) else Paper,
                onClick = { toggle(key) },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScreeningCheck(checked)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        label, modifier = Modifier.weight(1f), color = InkSoft, fontSize = 14.sp, lineHeight = 21.sp,
                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("都没有就不用勾选，直接完成筛查。", color = Muted, fontSize = 12.sp)
    }
}

/** 设置页重做筛查：复用首轮页面，只保存结果与规则命中码，不保存逐题回答。 */
@Composable
fun RescreenScreen(s: AppUiState, vm: LoseWeightViewModel, onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    val profile = s.profile
    val sex = runCatching { EnergySex.valueOf(profile?.sexForEnergy ?: "") }.getOrDefault(EnergySex.FEMALE)
    var draft by remember { mutableStateOf(ScreeningDraft()) }
    var blocked by remember { mutableStateOf<ScreeningResult?>(null) }
    ScreeningPage(
        age = profile?.ageYears ?: 0,
        sex = sex,
        draft = draft,
        onDraft = { draft = it },
        blocked = blocked,
        onBlocked = { blocked = it },
        onBack = onDone,
        onPassed = onDone,
        onSave = { result ->
            vm.saveScreening(result)
            if (result.status == ScreeningStatus.PASSED) onDone() else blocked = result
        },
        onManualDone = onDone,
    )
}

private enum class ScreeningItem { PREGNANCY, MEDICAL_NUTRITION, EATING_DISORDER, DIET_TREATMENT, WEIGHT_MEDICATION, MEDICAL_WARNING }

@Composable
private fun PlanReadyPage(
    name: String,
    outcome: PlanOutcome,
    outlook: PlanOutlook?,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onManualOnly: () -> Unit,
) {
    val eligible = outcome is PlanOutcome.Eligible
    OnboardingScaffold(
        if (eligible) "计划已准备好" else "还不能开始计划",
        if (eligible) "这是根据你的资料估算的每日预算。" else "先看看下面的原因，再决定下一步。",
        step = 4,
        footer = {
            if (outcome is PlanOutcome.Eligible) {
                OnboardingFooter(primaryText = "生成我的 12 周计划", onPrimary = onCreate, onBack = onBack)
            } else {
                SecondaryButton("暂不设计划，先只用记录功能", onClick = onManualOnly)
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onBack),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                ) { Text("返回修改资料", color = Amber, fontWeight = FontWeight.Medium, fontSize = 14.sp) }
            }
        },
    ) {
        when (outcome) {
            is PlanOutcome.Eligible -> {
                val t = outcome.targets
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${if (name.isBlank()) "你" else name}的每日预算", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp)
                    Spacer(Modifier.weight(1f))
                    TinyTag("温和缺口", Amber.copy(alpha = .14f), Amber)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(formatKcal(t.kcal), color = Ink, fontSize = 64.sp, lineHeight = 72.sp, fontWeight = FontWeight.Normal, letterSpacing = (-1.5).sp, fontFamily = DisplayFont)
                    Spacer(Modifier.width(8.dp))
                    Text("千卡 / 天", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 14.dp))
                }
                Spacer(Modifier.height(18.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth()) {
                    MacroStat("蛋白质", "${t.proteinG} g", Modifier.weight(1f))
                    MacroStat("碳水", "${t.carbsG} g", Modifier.weight(1f))
                    MacroStat("脂肪", "${t.fatG} g", Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                Spacer(Modifier.height(12.dp))
                if (outlook != null) {
                    PlanOutlookDetails(outlook)
                }
                Spacer(Modifier.height(14.dp))
                InfoCard("估算依据", "Mifflin–St Jeor 公式 · 基础代谢约 ${t.bmrKcal.toInt()} kcal，日常消耗约 ${t.tdeeKcal.toInt()} kcal，计划缺口约 ${t.deficitKcal.toInt()} kcal/天。${if (t.isConservativeEstimate) "已采用保守估算。" else ""}")
            }
            is PlanOutcome.Rejected -> InfoCard("为什么还不能生成？", outcome.message)
        }
    }
}

private data class ReminderSetupOption(
    val kind: String,
    val label: String,
    val time: String,
    val description: String,
    val glyph: AppGlyph,
    val tintBg: Color,
    val tint: Color,
)

@Composable
private fun ReminderSetupPage(vm: LoseWeightViewModel, onBack: () -> Unit, onDone: (String?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(OnboardingReminderSelection.recommended) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeIsError by remember { mutableStateOf(false) }
    val reminderSetupOptions = listOf(
        ReminderSetupOption("BREAKFAST", "早餐", "08:00", "记早餐时提醒我", AppGlyph.SUN, Butter.copy(alpha = .62f), ApricotInk),
        ReminderSetupOption("LUNCH", "午餐", "12:15", "别忙过饭点", AppGlyph.MEAL, AccentSoft, Amber),
        ReminderSetupOption("DINNER", "晚餐", "18:30", "晚饭前后记一下", AppGlyph.MEAL, AccentSoft, Amber),
        ReminderSetupOption("WATER", "喝水", "10:00", "喝点水，按自己的节奏", AppGlyph.DROP, Mist, MistInk),
        ReminderSetupOption("WEIGHT", "称重", "09:00", "选个相近的时间，数字只是一条线索", AppGlyph.SCALE, ApricotSoft, ApricotInk),
        ReminderSetupOption("WAIST", "腰围（周日）", "09:00", "每周日最多一次，按你的节奏", AppGlyph.SCALE, Mist, MistInk),
        ReminderSetupOption("WEEKLY", "周回顾", "10:00", "每 14 天看看这段时间的变化", AppGlyph.CALENDAR, AccentSoft, Amber),
    )

    fun enableSelected() {
        if (busy) return
        busy = true
        notice = null
        scope.launch {
            when (vm.enableOnboardingReminders(OnboardingReminderSelection.enabledAfterPermission(selected, notificationGranted = true))) {
                OnboardingReminderOutcome.TEST_SHOWN -> {
                    busy = false
                    onDone("提醒已开启，测试通知已发出。")
                }
                OnboardingReminderOutcome.TEST_NOT_SHOWN -> {
                    busy = false
                    onDone("提醒已保存，但测试通知没有显示，请检查系统通知权限。")
                }
                OnboardingReminderOutcome.FAILED -> {
                    notice = "提醒没有保存成功，请重试；也可以先暂不开启。"
                    noticeIsError = true
                    busy = false
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            enableSelected()
        } else {
            notice = "未获得通知权限，提醒没有开启。你可以暂不开启进入首页，之后在「我的 → 目标与偏好 → 通知提醒」再开。"
            noticeIsError = true
        }
    }

    fun requestEnable() {
        if (busy) return
        val granted = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            enableSelected()
        } else {
            notice = null
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    OnboardingScaffold(
        title = "要不要我按时提醒你？",
        subtitle = "记东西容易忘。可以让我在饭点、喝水和称重时轻轻提醒你。",
        step = 5,
        totalSteps = 5,
        footer = {
            PrimaryButton(
                text = when {
                    busy -> "正在开启…"
                    selected.isEmpty() -> "暂不开启，进入首页"
                    else -> "开启选中的提醒（${selected.size}）"
                },
                onClick = { if (selected.isEmpty()) onDone(null) else requestEnable() },
                enabled = !busy,
            )
            if (selected.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !busy) { onDone(null) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) { Text("暂不开启，先进入首页", color = InkSoft, style = AppText.Body, fontWeight = FontWeight.Medium) }
            }
        },
    ) {
        Spacer(Modifier.height(14.dp))
        Text("已勾选 ${selected.size} 项", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .4.sp)
        Spacer(Modifier.height(8.dp))
        SoftCard(Modifier.fillMaxWidth(), shape = AppShapes.Card, contentPadding = AppCardPadding.Group) {
            reminderSetupOptions.forEachIndexed { index, option ->
                val checked = option.kind in selected
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(option.tintBg), contentAlignment = Alignment.Center) {
                        AppIcon(option.glyph, option.tint, Modifier.size(18.dp), 1.8.dp)
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(option.label, color = Ink, fontWeight = FontWeight.Medium, style = AppText.Body)
                            Spacer(Modifier.width(7.dp))
                            Text(option.time, color = if (checked) Amber else Muted, style = AppText.Micro, fontWeight = FontWeight.SemiBold)
                            if (option.kind in OnboardingReminderSelection.recommended) {
                                Spacer(Modifier.width(6.dp))
                                TinyTag("推荐", Amber.copy(alpha = .14f), Amber)
                            }
                        }
                        Text(option.description, color = Muted, style = AppText.Caption)
                    }
                    CompactSwitch(checked) {
                        if (!busy) {
                            selected = OnboardingReminderSelection.toggle(selected, option.kind)
                            notice = null
                        }
                    }
                }
                if (index < reminderSetupOptions.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("现在没有替你开启任何一项。只有点下面的按钮并允许系统通知后才生效；提醒只在这台手机上调度，之后可在「我的 → 目标与偏好 → 通知提醒」修改或关闭。", color = Muted, style = AppText.Subtitle, modifier = Modifier.padding(horizontal = 4.dp))
        if (notice != null) {
            Spacer(Modifier.height(10.dp))
            Text(notice!!, color = if (noticeIsError) Danger else InkSoft, style = AppText.Body, modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}
// 由根节点在组合前注入，避免把 ViewModel 一路传给每个小组件。
private val LocalVm = androidx.compose.runtime.staticCompositionLocalOf<LoseWeightViewModel> { error("ViewModel not provided") }

@Composable
private fun MacroStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = Muted, fontSize = 11.sp, letterSpacing = .6.sp)
        Spacer(Modifier.height(3.dp))
        Text(value, color = Ink, fontSize = 18.sp, fontFamily = DisplayFont)
    }
}

@Composable
fun ProvideVm(vm: LoseWeightViewModel, content: @Composable () -> Unit) = CompositionLocalProvider(LocalVm provides vm, content = content)

/** 最多三位整数 + 一个小数点 + 一位小数，例如 165.5。 */
private fun sanitizeDecimal(raw: String): String {
    val dot = raw.indexOf('.')
    if (dot < 0) return raw.filter(Char::isDigit).take(3)
    val whole = raw.take(dot).filter(Char::isDigit).take(3).ifEmpty { "0" }
    val fraction = raw.drop(dot + 1).filter(Char::isDigit).take(1)
    return "$whole.$fraction"
}

@Composable
fun ChoicePill(label: String, selected: Boolean, onClick: () -> Unit) = SelectPill(label, selected, onClick)
