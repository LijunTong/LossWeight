package com.joont.loseweight.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Line
import com.joont.loseweight.ui.theme.Muted

/**
 * 分段圆环：每个槽位有独立的底轨，槽内按完成比例填充，槽间留缝。
 * 用于「三等分预算环」这类需要同时表达分项目标与完成度的整体。
 */
@Composable
fun SegmentedRing(
    slotFractions: List<Float>,
    fillFractions: List<Float>,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    trackColor: Color = Line,
    strokeWidth: Dp = 6.dp,
    gapDegrees: Float = 8f,
    content: @Composable () -> Unit = {},
) {
    val fallbackColor = Amber
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Butt)
            var start = -90f
            slotFractions.forEachIndexed { index, rawSlot ->
                val slot = rawSlot.coerceIn(0f, 1f)
                if (slot > 0f) {
                    val slotSweep = 360f * slot
                    val trackSweep = (slotSweep - gapDegrees).coerceAtLeast(1f)
                    val arcStart = start + (slotSweep - trackSweep) / 2f
                    drawArc(trackColor, arcStart, trackSweep, false, style = stroke)
                    val fill = (fillFractions.getOrElse(index) { 0f }).coerceIn(0f, 1f)
                    if (fill > 0f) {
                        drawArc(
                            color = colors.getOrElse(index) { colors.lastOrNull() ?: fallbackColor },
                            startAngle = arcStart,
                            sweepAngle = (trackSweep * fill).coerceAtLeast(1f),
                            useCenter = false,
                            style = stroke,
                        )
                    }
                }
                start += 360f * slot
            }
        }
        content()
    }
}

data class MiniBar(
    val label: String,
    val valueLabel: String,
    val fraction: Float,
    val highlight: Boolean = false,
    val rest: Boolean = false,
)

/** 迷你柱状图：一周七格，今日高亮，没记录的那天画一条短线。 */
@Composable
fun MiniBars(
    bars: List<MiniBar>,
    modifier: Modifier = Modifier,
    trackHeight: Dp = 56.dp,
    barColor: Color = InkSoft.copy(alpha = .55f),
    highlightColor: Color = Amber,
    restColor: Color = Muted.copy(alpha = .55f),
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        bars.forEach { bar ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(bar.valueLabel, color = if (bar.highlight) highlightColor else Muted, style = AppText.Micro, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(trackHeight), contentAlignment = Alignment.BottomCenter) {
                    if (bar.rest) {
                        Box(Modifier.fillMaxWidth(.45f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(restColor))
                    } else {
                        Box(
                            Modifier.fillMaxWidth(.55f).fillMaxHeight(bar.fraction.coerceIn(.04f, 1f))
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (bar.highlight) highlightColor else barColor),
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(bar.label, color = if (bar.highlight) Amber else Muted, style = AppText.Micro)
            }
        }
    }
}

/** 折线：可带面积填充与目标虚线。值按 (v - min) / (max - min) 归一化。 */
@Composable
fun Sparkline(
    values: List<Float>,
    color: Color = Amber,
    modifier: Modifier = Modifier,
    target: Float? = null,
    targetColor: Color? = null,
    withFill: Boolean = true,
    strokeWidth: Dp = 2.dp,
) {
    if (values.size < 2) return
    val dashColor = targetColor ?: Muted.copy(alpha = .5f)
    Canvas(modifier) {
        val all = values + listOfNotNull(target)
        val minV = all.minOrNull() ?: 0f
        val maxV = all.maxOrNull() ?: 1f
        val span = (maxV - minV).takeIf { it > 0f } ?: 1f
        fun y(v: Float) = size.height - (v - minV) / span * size.height
        fun x(i: Int) = size.width * i / (values.size - 1)

        if (target != null) {
            val ty = y(target)
            var dash = 0f
            while (dash < size.width) {
                drawLine(dashColor, Offset(dash, ty), Offset((dash + 6.dp.toPx()).coerceAtMost(size.width), ty), strokeWidth = 1.dp.toPx())
                dash += 11.dp.toPx()
            }
        }
        val path = Path().apply {
            moveTo(x(0), y(values[0]))
            for (i in 1 until values.size) lineTo(x(i), y(values[i]))
        }
        if (withFill) {
            val area = Path().apply {
                addPath(path)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(
                area,
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(lerp(color, Color.Transparent, .72f), Color.Transparent),
                ),
            )
        }
        drawPath(path, color, style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(color, radius = 3.dp.toPx(), center = Offset(x(values.lastIndex), y(values.last())))
    }
}
