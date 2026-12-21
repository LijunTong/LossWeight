package com.joont.loseweight.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joont.loseweight.domain.review.RuleCode
import com.joont.loseweight.domain.review.ReviewAdvice
import com.joont.loseweight.domain.review.WeeklyBehaviorSummary
import com.joont.loseweight.domain.review.WeeklyReviewEvaluator
import com.joont.loseweight.domain.rules.MacroCalculator
import com.joont.loseweight.ui.theme.*
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

private data class ReviewHeroCopy(val kicker: String, val first: String, val accent: String, val detail: String)

private fun heroCopy(session: ReviewSession, advance: ReviewAdvice, selectedPast: Boolean): ReviewHeroCopy {
    if (selectedPast) return ReviewHeroCopy("历史行为 · 只读", "那一周，", "只作回顾。", "不会改动现在的计划，也不会生成新的建议。")
    return when {
        session.status == "MANUAL" -> ReviewHeroCopy("记录模式", "不设热量目标，", "只看自己的节奏。", "这里只回顾行为，不给出增减预算的建议。")
        session.status == "ACCEPTED" -> ReviewHeroCopy("已采纳 · 已生效", "新的节奏，", "从今天开始。", "新的每日预算已生效，原计划已留在历史。")
        session.status == "SKIPPED" -> ReviewHeroCopy(
            "本期不调整", "按自己的节奏，", "慢慢来。",
            "${WeeklyReviewEvaluator.reviewCooldownDays(session.advice.code)} 天内不会重复提醒，想回看时随时可以回来。",
        )
        else -> when (advance.code) {
            RuleCode.UNDERWEIGHT -> ReviewHeroCopy(
                "BMI 偏低 · 先暂停减脂",
                "先照顾好", "身体。",
                "当前 BMI 已低于 18.5。建议先维持体重，并咨询医生或注册营养师；记录仍可以继续。",
            )
            RuleCode.TOO_FAST -> if (advance.proposal != null)
                ReviewHeroCopy("连续两次偏快 · 可选调整", "慢一点，", "反而更稳。", "建议把每日预算加回 100 千卡；要不要采纳，由你决定。")
            else ReviewHeroCopy("单次偏快 · 本期先观察", "先确认，", "别急着少吃。", "单次下降超过 1%，可能只是称重波动。下一次仍偏快再调整。")
            RuleCode.PLATEAU_CONFIRMED -> ReviewHeroCopy("平台期已确认 · 可选调整", "平台期，", "不是失败。", "连续两次周变化在 0.2% 内。先看看数据，再决定是否调整。")
            RuleCode.PLATEAU_WATCH -> ReviewHeroCopy("本期先观察", "先观察，", "暂时不改。", "周变化落在平台区间，继续记录两周看看。")
            RuleCode.PROTEIN_FIRST -> ReviewHeroCopy("平台期 · 先补蛋白质", "先把蛋白质，", "吃够。", "达标天数还偏少，先补足再考虑调整热量。")
            RuleCode.INCREASE_ACTIVITY -> ReviewHeroCopy("已到安全下限", "先多一点活动，", "不减摄入。", "预算到下限了，这期不减热量，只给日常活动一点温和的推动。")
            RuleCode.ON_TRACK -> ReviewHeroCopy("温和下降 · 本期不调整", "稳稳地，", "就很好。", "周变化在 0.2%–1% 的温和区间，保持现在的节奏。")
            RuleCode.INSUFFICIENT_DATA -> ReviewHeroCopy("记录还不完整", "数据不足，", "本期不判断。", "先按原来的节奏记录，不改目标。")
            RuleCode.NEEDS_PROFESSIONAL -> ReviewHeroCopy("不自行再减 · 建议咨询", "别一个人硬扛，", "找专业人士聊聊。", "连续两周持平且预算已到下限，建议带着记录咨询医生或注册营养师。")
            RuleCode.TOO_EARLY -> ReviewHeroCopy("计划刚开始", "给变化一点时间，", "先照常记录。", "计划满 14 天后评估；现在也可以回看这一周的行为。")
        }
    }
}

private fun signed(value: Double, digits: Int = 2, unit: String = ""): String {
    val sign = when { value > 0.000001 -> "+"; value < -0.000001 -> "−"; else -> "" }
    return sign + String.format(Locale.US, "%.${digits}f", abs(value)) + unit
}

private fun statusLabel(session: ReviewSession): String = when (session.status) {
    "PROPOSED" -> "本期建议 · 等你决定"
    "OBSERVED" -> "本期观察 · 不调整热量"
    "ACCEPTED" -> "已采纳 · 已生效"
    "SKIPPED" -> {
        val days = WeeklyReviewEvaluator.reviewCooldownDays(session.advice.code)
        if (session.advice.code == RuleCode.INSUFFICIENT_DATA) "已选择先不改 · $days 天后可再回顾" else "已选择先不改 · $days 天后再说"
    }
    "MANUAL" -> "记录模式 · 只看行为"
    else -> "提前预览 · 尚未到评估日"
}

@Composable
fun ReviewScreen(s: AppUiState, vm: LoseWeightViewModel, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { vm.openReview() }
    var selectedOffset by rememberSaveable { mutableStateOf(0) }
    val session = s.reviewSession
    val advice = session?.advice
    val summary = remember(s.entries, s.weights, s.exercises, s.plans, s.today, selectedOffset) {
        if (selectedOffset == 0) null else vm.weeklyBehavior(s.today.minusWeeks(selectedOffset.toLong()))
    }
    Surface(Modifier.fillMaxSize(), color = Bg) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            DetailPageHeader("阶段回顾", onClose, Modifier.padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, bottom = 8.dp))
            if (session == null || advice == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (s.reviewBusy) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Amber, strokeWidth = 3.dp)
                            Spacer(Modifier.height(14.dp))
                            Text("正在读取这 14 天的记录…", color = Muted, fontSize = 13.sp)
                        }
                    } else {
                        Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            BrandWordmark(size = 44.dp)
                            Spacer(Modifier.height(12.dp))
                            Text(s.reviewMessage ?: "这次回顾暂时没有可显示的数据。", color = InkSoft, fontSize = 14.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(16.dp))
                            SecondaryButton("重新读取", onClick = { vm.clearReviewNotice(); vm.openReview() }, modifier = Modifier.width(160.dp))
                        }
                    }
                }
            } else {
                val copy = heroCopy(session, advice, selectedOffset > 0)
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 30.dp)) {
                    Box(
                        Modifier.padding(horizontal = AppSpacing.PageHorizontal).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .background(Brush.linearGradient(listOf(AccentSoft, SurfaceSoft))),
                    ) {
                        Box(Modifier.align(Alignment.TopEnd).offset(42.dp, (-58).dp).size(176.dp).clip(CircleShape).background(Amber.copy(alpha = .05f)))
                        Column(Modifier.padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, top = 22.dp, bottom = 21.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(copy.kicker, color = Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = .7.sp, modifier = Modifier.weight(1f))
                                val end = if (selectedOffset == 0) s.today else s.today.minusWeeks(selectedOffset.toLong())
                                Text("${end.minusDays(if (selectedOffset == 0) 13 else 6).cnMonthDay()} – ${end.cnMonthDay()}", color = Muted, fontSize = 10.5.sp)
                            }
                            Spacer(Modifier.height(13.dp))
                            Text(copy.first, color = Ink, fontFamily = DisplayFont, fontSize = 29.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold)
                            Text(copy.accent, color = Amber, fontFamily = DisplayFont, fontSize = 29.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(9.dp))
                            Text(copy.detail, color = Muted, fontSize = 12.5.sp, lineHeight = 21.sp)
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, top = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            0 to "最近 14 天",
                            1 to "前 7 天",
                            2 to "14–20 天前",
                            3 to "21–27 天前",
                        ).forEach { (offset, label) ->
                            SelectPill(label, selectedOffset == offset, onClick = { selectedOffset = offset })
                        }
                    }
                    Text(
                        "按今天向前滚动取数，不按自然周；体重变化比较最近 7 天与前 7 天。",
                        color = Muted,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, top = 8.dp),
                    )

                    val statsChange = if (selectedOffset == 0) advice.evidence.weeklyChangeKg else summary?.weightChangeKg
                    val statsChangeSub = when {
                        session.status == "MANUAL" -> "记录模式"
                        selectedOffset == 0 -> advice.evidence.weeklyChangePercent?.let { "周均 ${signed(it, 2, "%")}" }
                            ?: when {
                                advice.evidence.weeklyChangeKg != null -> "较前 7 天"
                                advice.evidence.recentWeightReadings == 0 -> "还没有称重"
                                advice.evidence.priorWeightReadings == 0 -> "还缺前 7 天的称重"
                                else -> "称重还不足"
                            }
                        statsChange != null -> "较前 7 天"
                        else -> "称重不足"
                    }
                    val statsEffective = if (selectedOffset == 0) advice.evidence.effectiveDietDays else summary?.effectiveDietDays ?: 0
                    val statsProtein = if (selectedOffset == 0) advice.evidence.proteinTargetDays else summary?.proteinTargetDays ?: 0
                    val windowSize = if (selectedOffset == 0) 14 else 7
                    val requiredProtein = ceil(statsEffective * if (selectedOffset == 0) 0.60 else 0.60).toInt()
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = AppSpacing.PageHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReviewStat(
                            "7 日体重变化", if (statsChange != null) signed(statsChange) else "—", "kg",
                            statsChangeSub,
                            statsChange != null && statsChange < 0, Modifier.weight(1f),
                        )
                        ReviewStat(
                            "有效饮食日", statsEffective.toString(), "/$windowSize 天",
                            if (windowSize == 14) "≥2 主餐且够 60%" else "这一周的行为",
                            statsEffective >= if (windowSize == 14) 7 else 4, Modifier.weight(1f),
                        )
                        ReviewStat(
                            "蛋白质达标", if (session.status == "MANUAL") "—" else statsProtein.toString(), if (session.status == "MANUAL") "" else "天",
                            if (session.status == "MANUAL") "记录模式不评估" else if (statsEffective == 0) "有有效记录后评估" else "有效日的 $requiredProtein 天起",
                            session.status != "MANUAL" && statsEffective > 0 && statsProtein >= requiredProtein, Modifier.weight(1f),
                        )
                    }

                    SoftCard(
                        Modifier.padding(horizontal = AppSpacing.PageHorizontal, vertical = 12.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 15.dp, bottom = 8.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (selectedOffset == 0) "这期我们看了什么" else "那一周的行为", color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text("只使用你的记录", color = Muted, fontSize = 10.5.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        if (selectedOffset == 0) {
                            val e = advice.evidence
                            EvidenceLine("最近 7 天均重 · ${e.recentWeightReadings} 次称重", e.recentAverageWeightKg?.let { "${String.format(Locale.US, "%.2f", it)} kg" } ?: "记录不足")
                            EvidenceLine("前 7 天均重 · ${e.priorWeightReadings} 次称重", e.priorAverageWeightKg?.let { "${String.format(Locale.US, "%.2f", it)} kg" } ?: "记录不足")
                            EvidenceLine("周均变化率", e.weeklyChangePercent?.let { signed(it, 2, "%") + " · " + (if (it < -1.0) "下降偏快" else if (it < -0.2) "温和下降区间" else "平台区间 ±0.2%") } ?: "称重不足")
                            EvidenceLine("有效饮食记录", "${e.effectiveDietDays} / 14 天 · ${if (e.effectiveDietDays >= 7) "足够评估" else "还不够，不调整"}")
                            EvidenceLine(
                                "蛋白质达标天数",
                                when {
                                    session.status == "MANUAL" -> "记录模式不评估"
                                    e.effectiveDietDays == 0 -> "暂无可评估的有效日"
                                    e.proteinTargetDays >= e.requiredProteinTargetDays -> "${e.proteinTargetDays} / ${e.effectiveDietDays} 天 · 达标良好"
                                    else -> "${e.proteinTargetDays} / ${e.effectiveDietDays} 天 · 还需要多注意"
                                },
                            )
                            EvidenceLine("近 7 天活动", "${e.exerciseMinutes} 分钟 · 不计入摄入预算")
                        } else {
                            val w = summary
                            EvidenceLine("这一周平均体重", w?.averageWeightKg?.let { "${String.format(Locale.US, "%.2f", it)} kg" } ?: "记录不足")
                            EvidenceLine("7 日均重变化", w?.weightChangeKg?.let { signed(it) + " kg" } ?: "称重不足")
                            EvidenceLine("有饮食记录的天数", "已记录 ${w?.trackedDays ?: 0} 天 · 有效 ${w?.effectiveDietDays ?: 0} 天")
                            EvidenceLine("平均每日摄入", w?.averageKcal?.let { "$it 千卡" } ?: "记录不足")
                            EvidenceLine("蛋白质达标", if ((w?.effectiveDietDays ?: 0) == 0) "暂无有效饮食日" else "${w?.proteinTargetDays ?: 0} 天")
                            EvidenceLine("活动", "${w?.exerciseSessions ?: 0} 次 · ${w?.exerciseMinutes ?: 0} 分钟 · 不计入摄入预算")
                        }
                    }

                    if (selectedOffset == 0 && advice.code != RuleCode.TOO_EARLY) {
                        val canAct = session.status == "PROPOSED" && session.recordId != null && advice.proposal != null &&
                            (advice.code == RuleCode.TOO_FAST || advice.code == RuleCode.PLATEAU_CONFIRMED)
                        val proposal = advice.proposal
                        val cardShape = RoundedCornerShape(20.dp)
                        Column(
                            Modifier.padding(horizontal = AppSpacing.PageHorizontal).fillMaxWidth().clip(cardShape)
                                .background(Brush.linearGradient(listOf(AccentSoft.copy(alpha = .55f), Paper)))
                                .padding(start = 17.dp, end = 17.dp, top = 17.dp, bottom = 17.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppIcon(AppGlyph.CALENDAR, Amber, Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(statusLabel(session), color = Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = .5.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(advice.title, color = Ink, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 27.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(advice.detail, color = Muted, fontSize = 13.sp, lineHeight = 21.sp)
                            if (canAct) {
                                Spacer(Modifier.height(14.dp))
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CompareBox("现在", s.planFor()?.targetKcal ?: 0, false, Modifier.weight(1f))
                                    AppIcon(AppGlyph.ARROW_RIGHT, Amber, Modifier.size(19.dp))
                                    CompareBox("建议", proposal.newTargetKcal, true, Modifier.weight(1f))
                                }
                                val goal = s.profile?.currentWeightGoalKg
                                val macros = if (goal != null) MacroCalculator.forTarget(proposal.newTargetKcal, goal) else null
                                if (macros != null) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("蛋白质" to "${macros.proteinG} g", "脂肪" to "${macros.fatG} g", "碳水" to "${macros.carbsG} g").forEach { (label, value) ->
                                            Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Paper.copy(alpha = .78f)).padding(horizontal = 9.dp, vertical = 6.dp)) {
                                                Text(label, color = Muted, fontSize = 11.sp)
                                                Spacer(Modifier.width(4.dp))
                                                Text(value, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                PrimaryButton("采纳，立即生效", { vm.acceptReview() }, enabled = !s.reviewBusy)
                                Spacer(Modifier.height(8.dp))
                                SecondaryButton("先不改，保持现在", { vm.skipReview() }, enabled = !s.reviewBusy)
                                Spacer(Modifier.height(8.dp))
                                Text("新目标今天起生效，原计划会作为历史保留。", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                            } else if (advice.code == RuleCode.INCREASE_ACTIVITY && session.status != "ACCEPTED" && session.status != "SKIPPED") {
                                proposal?.alternativeActivity?.let {
                                    Spacer(Modifier.height(11.dp))
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Paper.copy(alpha = .8f)).padding(12.dp), verticalAlignment = Alignment.Top) {
                                        AppIcon(AppGlyph.EXERCISE, Amber, Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(it, color = InkSoft, fontSize = 12.5.sp, lineHeight = 20.sp)
                                    }
                                }
                            }
                        }
                    }

                    s.reviewMessage?.let { message ->
                        Spacer(Modifier.height(12.dp))
                        val positive = message.startsWith("已")
                        SoftCard(
                            Modifier.padding(horizontal = AppSpacing.PageHorizontal).fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp), color = if (positive) SuccessSoft else WarmSoft, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                AppIcon(if (positive) AppGlyph.CHECK else AppGlyph.INFO, if (positive) Success else WarmInk, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(message, color = if (positive) Success else WarmInk, fontSize = 12.5.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    if (selectedOffset == 0 && advice.code != RuleCode.TOO_EARLY && (session.status != "PROPOSED" || advice.proposal == null || session.recordId == null)) {
                        Spacer(Modifier.height(16.dp))
                        PrimaryButton(if (session.status == "ACCEPTED" || session.status == "SKIPPED" || session.status == "MANUAL") "完成，回到今日" else "知道了", { onClose() }, modifier = Modifier.padding(horizontal = AppSpacing.PageHorizontal))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewStat(label: String, value: String, unit: String, sub: String, good: Boolean, modifier: Modifier = Modifier) {
    SoftCard(modifier, shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(horizontal = 11.dp, vertical = 12.dp)) {
        Text(label, color = Muted, fontSize = 10.5.sp, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = if (good) Amber else Ink, fontFamily = UiFont, fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (unit.isNotBlank()) {
                Spacer(Modifier.width(2.dp))
                Text(unit, color = Muted, fontSize = 10.5.sp, modifier = Modifier.padding(bottom = 3.dp), maxLines = 1)
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(sub, color = Muted, fontSize = 9.5.sp, lineHeight = 13.sp, maxLines = 2)
    }
}

@Composable
private fun EvidenceLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}

@Composable
private fun CompareBox(label: String, kcal: Int, suggested: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).background(if (suggested) AccentSoft else Paper.copy(alpha = .78f)).padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Text(label, color = if (suggested) Amber else Muted, fontSize = 10.5.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(formatKcal(kcal), color = if (suggested) Amber else Ink, fontFamily = UiFont, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(3.dp))
            Text("千卡", color = Muted, fontSize = 10.5.sp, modifier = Modifier.padding(bottom = 3.dp))
        }
    }
}
