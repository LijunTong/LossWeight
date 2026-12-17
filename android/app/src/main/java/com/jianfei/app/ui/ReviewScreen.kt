package com.jianfei.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jianfei.app.domain.review.RuleCode
import com.jianfei.app.domain.review.ReviewAdvice
import com.jianfei.app.domain.review.WeeklyBehaviorSummary
import com.jianfei.app.domain.rules.MacroCalculator
import com.jianfei.app.ui.theme.*
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

private data class ReviewText(val title: String, val detail: String)

private fun reviewText(session: ReviewSession, advance: ReviewAdvice, selectedPast: Boolean): ReviewText {
    if (selectedPast) return ReviewText("那一周的记录", "仅展示当时的饮食、体重与活动，不会修改当前计划或生成新建议。")
    return when {
        session.status == "MANUAL" -> ReviewText("记录模式 · 不评估热量", "记录模式不设置热量目标，也不给出增减建议。")
        session.status == "ACCEPTED" -> ReviewText("调整已采纳，明天生效", "今天仍按原目标执行，新目标从明天开始生效。")
        session.status == "SKIPPED" -> ReviewText("本期选择暂不调整", "未来 14 天内不会重复提醒这条建议，仍可回来查看本期记录。")
        else -> when (advance.code) {
            RuleCode.TOO_FAST -> if (advance.proposal != null)
                ReviewText("连续两次下降偏快", "连续评估显示体重下降偏快，建议把每日预算加回 100 千卡。")
            else ReviewText("本周下降偏快 · 先观察", "单周下降超过 1%，可能受称重波动影响。先确认记录是否完整，下一次评估仍偏快再调整。")
            RuleCode.PLATEAU_CONFIRMED -> ReviewText("平台期已确认 · 可调整预算", "连续两次体重变化都在 0.2% 以内。可以先看评估依据，再决定是否采纳建议。")
            RuleCode.PLATEAU_WATCH -> ReviewText("进入平台期观察", "本周体重变化落在平台区间，按规则先继续记录两周，暂不调整热量。")
            RuleCode.PROTEIN_FIRST -> ReviewText("平台期已确认 · 先补足蛋白质", "蛋白质达标天数仍偏少。先补足每餐的蛋白质，再考虑调整热量。")
            RuleCode.INCREASE_ACTIVITY -> ReviewText("预算已到安全下限", "平台期已确认，且每日预算已到安全下限。本期不减热量，改为增加日常活动。")
            RuleCode.ON_TRACK -> ReviewText("体重变化平稳 · 无需调整", "本周 7 日均值处于 0.2%–1% 的温和下降区间，保持当前计划。")
            RuleCode.INSUFFICIENT_DATA -> ReviewText("记录不足 · 本期暂不判断", "目前的称重或饮食记录还不够完整，这一期不调整目标。")
            RuleCode.NEEDS_PROFESSIONAL -> ReviewText("建议咨询医生或注册营养师", "连续两周持平，预算已到安全下限且活动量不低。请携近期饮食和体重记录咨询专业人士。")
            RuleCode.TOO_EARLY -> ReviewText("还未到计划评估日", "可以先查看历史一周的行为记录。计划完成 14 天后，再评估是否需要调整趋势。")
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
    "ACCEPTED" -> "已采纳 · 明天开始生效"
    "SKIPPED" -> "已选择先不改 · 14 天后再说"
    "MANUAL" -> "记录模式 · 只看行为"
    else -> "提前预览 · 尚未到评估日"
}

@Composable
fun ReviewScreen(s: AppUiState, vm: JianfeiViewModel, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { vm.openReview() }
    var selectedOffset by rememberSaveable { mutableStateOf(0) }
    val session = s.reviewSession
    val advice = session?.advice
    val summary = remember(s.entries, s.weights, s.exercises, s.plans, s.today, selectedOffset) {
        if (selectedOffset == 0) null else vm.weeklyBehavior(s.today.minusWeeks(selectedOffset.toLong()))
    }
    Surface(Modifier.fillMaxSize(), color = Bg) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconCircleButton(AppGlyph.ARROW_BACK, "返回", onClose, background = Paper, tint = Ink)
                Spacer(Modifier.width(14.dp))
                Text("每周回顾", style = MaterialTheme.typography.headlineMedium, color = Ink, fontSize = 23.sp, lineHeight = 30.sp, modifier = Modifier.weight(1f))
            }
            if (session == null || advice == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (s.reviewBusy) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Green700, strokeWidth = 3.dp)
                            Spacer(Modifier.height(14.dp))
                            Text("正在读取这 14 天的记录…", color = Muted, fontSize = 13.sp)
                        }
                    } else {
                        Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            AppIcon(AppGlyph.CALENDAR, Muted, Modifier.size(26.dp), 1.7.dp)
                            Spacer(Modifier.height(10.dp))
                            Text(s.reviewMessage ?: "这次回顾暂时没有可显示的数据。", color = InkSoft, fontSize = 14.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(16.dp))
                            SecondaryButton("重新读取", onClick = { vm.clearReviewNotice(); vm.openReview() }, modifier = Modifier.width(160.dp))
                        }
                    }
                }
            } else {
                val copy = reviewText(session, advice, selectedOffset > 0)
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 30.dp)) {
                    SoftCard(
                        Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                        shape = AppShapes.Card, color = Paper, contentPadding = PaddingValues(18.dp),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(statusLabel(session), color = Green800, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                val end = if (selectedOffset == 0) s.today else s.today.minusWeeks(selectedOffset.toLong())
                                Text("${end.minusDays(if (selectedOffset == 0) 13 else 6).cnMonthDay()} – ${end.cnMonthDay()}", color = Muted, fontSize = 13.sp)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(copy.title, color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            Text(copy.detail, color = Muted, fontSize = 14.sp, lineHeight = 22.sp)
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(0 to "本周", 1 to "上周", 2 to "2 周前", 3 to "3 周前").forEach { (offset, label) ->
                            SelectPill(label, selectedOffset == offset, onClick = { selectedOffset = offset })
                        }
                    }

                    val statsChange = if (selectedOffset == 0) advice.evidence.weeklyChangeKg else summary?.weightChangeKg
                    val statsChangeSub = when {
                        session.status == "MANUAL" -> "记录模式"
                        selectedOffset == 0 -> advice.evidence.weeklyChangePercent?.let { "周均 ${signed(it, 2, "%")}" } ?: "称重不足"
                        statsChange != null -> "较前 7 天"
                        else -> "称重不足"
                    }
                    val statsEffective = if (selectedOffset == 0) advice.evidence.effectiveDietDays else summary?.effectiveDietDays ?: 0
                    val statsProtein = if (selectedOffset == 0) advice.evidence.proteinTargetDays else summary?.proteinTargetDays ?: 0
                    val windowSize = if (selectedOffset == 0) 14 else 7
                    val requiredProtein = ceil(statsEffective * if (selectedOffset == 0) 0.60 else 0.60).toInt()
                    Spacer(Modifier.height(12.dp))
                    SoftCard(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        shape = AppShapes.Card, color = Paper, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    }

                    SoftCard(
                        Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth(),
                        shape = AppShapes.Card, color = Paper, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 15.dp, bottom = 8.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (selectedOffset == 0) "评估依据" else "那一周的行为", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            Text("仅使用你的记录", color = Muted, fontSize = 12.sp)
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
                            EvidenceLine("近 14 天活动", "${e.exerciseMinutes} 分钟 · 不计入餐盘")
                        } else {
                            val w = summary
                            EvidenceLine("这一周平均体重", w?.averageWeightKg?.let { "${String.format(Locale.US, "%.2f", it)} kg" } ?: "记录不足")
                            EvidenceLine("7 日均重变化", w?.weightChangeKg?.let { signed(it) + " kg" } ?: "称重不足")
                            EvidenceLine("有饮食记录的天数", "已记录 ${w?.trackedDays ?: 0} 天 · 有效 ${w?.effectiveDietDays ?: 0} 天")
                            EvidenceLine("平均每日摄入", w?.averageKcal?.let { "$it 千卡" } ?: "记录不足")
                            EvidenceLine("蛋白质达标", if ((w?.effectiveDietDays ?: 0) == 0) "暂无有效饮食日" else "${w?.proteinTargetDays ?: 0} 天")
                            EvidenceLine("活动", "${w?.exerciseSessions ?: 0} 次 · ${w?.exerciseMinutes ?: 0} 分钟 · 不计入餐盘")
                        }
                    }

                    if (selectedOffset == 0) {
                        val canAct = session.status == "PROPOSED" && session.recordId != null && advice.proposal != null &&
                            (advice.code == RuleCode.TOO_FAST || advice.code == RuleCode.PLATEAU_CONFIRMED)
                        val proposal = advice.proposal
                        SoftCard(
                            Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                            shape = AppShapes.Card, color = Paper, contentPadding = PaddingValues(18.dp),
                        ) {
                            Text("本期建议", color = Green800, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(6.dp))
                            Text(advice.title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 26.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(advice.detail, color = Muted, fontSize = 14.sp, lineHeight = 22.sp)
                            if (canAct) {
                                Spacer(Modifier.height(14.dp))
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CompareBox("现在", s.planFor()?.targetKcal ?: 0, false, Modifier.weight(1f))
                                    AppIcon(AppGlyph.ARROW_RIGHT, Green600, Modifier.size(19.dp))
                                    CompareBox("建议", proposal.newTargetKcal, true, Modifier.weight(1f))
                                }
                                val goal = s.profile?.currentWeightGoalKg
                                val macros = if (goal != null) MacroCalculator.forTarget(proposal.newTargetKcal, goal) else null
                                if (macros != null) {
                                    Spacer(Modifier.height(10.dp))
                                    Text("蛋白质 ${macros.proteinG} g · 脂肪 ${macros.fatG} g · 碳水 ${macros.carbsG} g", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                                }
                                Spacer(Modifier.height(14.dp))
                                PrimaryButton("采纳，明天开始生效", { vm.acceptReview() }, enabled = !s.reviewBusy)
                                Spacer(Modifier.height(8.dp))
                                SecondaryButton("先不改，保持现在", { vm.skipReview() }, enabled = !s.reviewBusy)
                                Spacer(Modifier.height(8.dp))
                                Text("新目标从明天起生效，今天仍按原计划；原计划会保留。", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                            } else if (advice.code == RuleCode.INCREASE_ACTIVITY && session.status != "ACCEPTED" && session.status != "SKIPPED") {
                                proposal?.alternativeActivity?.let {
                                    Spacer(Modifier.height(11.dp))
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceSoft).padding(12.dp), verticalAlignment = Alignment.Top) {
                                        AppIcon(AppGlyph.INFO, Muted, Modifier.size(18.dp), 1.7.dp)
                                        Spacer(Modifier.width(9.dp))
                                        Text(it, color = InkSoft, fontSize = 13.sp, lineHeight = 21.sp)
                                    }
                                }
                            }
                        }
                    }

                    s.reviewMessage?.let { message ->
                        Spacer(Modifier.height(12.dp))
                        val positive = message.startsWith("已")
                        SoftCard(
                            Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                            shape = AppShapes.Card, color = SurfaceSoft, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                AppIcon(if (positive) AppGlyph.CHECK else AppGlyph.INFO, if (positive) Green700 else Muted, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(message, color = InkSoft, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.padding(horizontal = 22.dp), verticalAlignment = Alignment.Top) {
                        AppIcon(AppGlyph.SHIELD, Muted, Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "以上为基于自报记录的规则化建议，\n不是医疗诊断；如有不适，请咨询专业人士。\n每 14 天最多调整一次，单次最多 100 千卡；\n运动消耗不计入摄入预算。",
                            color = Muted,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                        )
                    }
                    if (selectedOffset == 0 && (session.status != "PROPOSED" || advice.proposal == null || session.recordId == null)) {
                        Spacer(Modifier.height(16.dp))
                        PrimaryButton(if (session.status == "ACCEPTED" || session.status == "SKIPPED" || session.status == "MANUAL") "完成，回到今日" else "知道了", { onClose() }, modifier = Modifier.padding(horizontal = 20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewStat(label: String, value: String, unit: String, sub: String, good: Boolean, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = Muted, fontSize = 12.5.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = if (good) Green800 else Ink, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (unit.isNotBlank()) {
                Spacer(Modifier.width(2.dp))
                Text(unit, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp), maxLines = 1)
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(sub, color = Muted, fontSize = 11.sp, lineHeight = 16.sp, maxLines = 2)
    }
}

@Composable
private fun EvidenceLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
    }
}

@Composable
private fun CompareBox(label: String, kcal: Int, suggested: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier.clip(shape).background(if (suggested) Green50 else SurfaceSoft).padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Text(label, color = if (suggested) Green800 else Muted, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(formatKcal(kcal), color = if (suggested) Green800 else Ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(3.dp))
            Text("千卡", color = if (suggested) Green800 else Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 3.dp))
        }
    }
}
