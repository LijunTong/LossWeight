package com.joont.loseweight.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joont.loseweight.R
import com.joont.loseweight.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

enum class AppGlyph {
    HOME, JOURNAL, MEAL, TREND, PERSON, LEAF, AI, PLUS, EXPAND, ARROW_RIGHT, ARROW_BACK, CHEVRON_RIGHT, CHEVRON_DOWN, SEND, STOP, SEARCH, DROP, SCALE,
    CALENDAR, EXERCISE, APPLE, STAR, BELL, SHIELD, LOCK, EDIT, EXPORT, OPEN_EXTERNAL, IMPORT, CLOCK, CHECK, SUN,
    CLOSE, TRASH, INFO, WALK, RUN, BIKE, SWIM, ROPE, STAIRS, HIIT, RACKET, LOTUS, STRETCH, DOTS, FILTER,
    PROFILE, HABITS, LICENSE, PHOTO, LABEL, REFRESH,
}

/**
 * 页面共用的字号层级：只带字号与行高，字重和颜色仍由调用处决定。
 * 主页面与二级页面统一从这里取，避免各处零散写死小字号。
 */
object AppText {
    val Micro = TextStyle(fontSize = 11.sp, lineHeight = 14.sp)        // 单位、极小注记
    val Caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)      // 说明文字
    val Label = TextStyle(fontSize = 12.sp, lineHeight = 17.sp)        // 标签、元信息
    val PageSubtitle = TextStyle(fontSize = 11.sp, lineHeight = 15.sp) // 一级页面副标题
    val Body = TextStyle(fontSize = 13.sp, lineHeight = 19.sp)         // 正文
    val Subtitle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)     // 小标题、导航
    val Title = TextStyle(fontSize = 15.sp, lineHeight = 20.sp)        // 区块标题
    val Emphasis = TextStyle(fontSize = 17.sp, lineHeight = 23.sp)     // 强调数值
}

/**
 * 应用内分段单选与男女切换共用的选择器：同一轨道、滑块、圆角、标签和
 * 180ms 背景过渡；字体放大时自动改为纵向全宽选项。
 */
@Composable
fun <T> SegmentedSelector(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (T) -> String,
) {
    val largeText = LocalDensity.current.fontScale >= 1.4f
    if (largeText) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { option ->
                SegmentedOption(
                    label = label(option),
                    selected = selected == option,
                    onClick = { onSelect(option) },
                    modifier = Modifier.fillMaxWidth(),
                    grouped = false,
                )
            }
        }
    } else {
        val shape = RoundedCornerShape(14.dp)
        Row(
            modifier.clip(shape).background(SurfaceSoft).padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { option ->
                SegmentedOption(
                    label = label(option),
                    selected = selected == option,
                    onClick = { onSelect(option) },
                    modifier = Modifier.weight(1f),
                    grouped = true,
                )
            }
        }
    }
}

@Composable
private fun SegmentedOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    grouped: Boolean,
) {
    val shape = RoundedCornerShape(10.dp)
    val background by animateColorAsState(
        when {
            selected -> AccentSoft
            grouped -> Color.Transparent
            else -> SurfaceSoft
        },
        tween(180),
        label = "segmentedOptionBackground",
    )
    Box(
        modifier.heightIn(min = Dimens.TouchMin)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 1.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxWidth().height(if (grouped) 38.dp else 44.dp)
                .clip(shape).background(background)
                .border(1.dp, if (selected) Amber.copy(alpha = .4f) else if (grouped) Color.Transparent else Line, shape)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                color = if (selected) Amber else InkSoft,
                style = AppText.Label,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
fun UserAvatar(
    name: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "我"
    Box(
        modifier.size(size).clip(CircleShape).background(Amber),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initial,
            color = AmberInk,
            fontFamily = DisplayFont,
            fontSize = (size.value * 0.41f).sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun AppIcon(
    glyph: AppGlyph,
    tint: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 1.8.dp,
    contentDescription: String? = null,
    isFilled: Boolean = false,
) {
    val described = if (contentDescription == null) modifier else modifier.semantics { this.contentDescription = contentDescription }
    Canvas(described.size(22.dp)) {
        val w = size.width
        val h = size.height
        val s = strokeWidth.toPx()
        fun at(x: Float, y: Float) = Offset(w * x, h * y)
        val stroke = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(tint, at(x1, y1), at(x2, y2), s, StrokeCap.Round)
        fun path(block: Path.() -> Unit) = drawPath(Path().apply(block), tint, style = stroke)
        when (glyph) {
            AppGlyph.HOME -> {
                path { moveTo(w * .12f, h * .48f); lineTo(w * .5f, h * .16f); lineTo(w * .88f, h * .48f) }
                path { moveTo(w * .24f, h * .43f); lineTo(w * .24f, h * .84f); lineTo(w * .76f, h * .84f); lineTo(w * .76f, h * .43f) }
                path { moveTo(w * .43f, h * .84f); lineTo(w * .43f, h * .64f); lineTo(w * .57f, h * .64f); lineTo(w * .57f, h * .84f) }
            }
            AppGlyph.JOURNAL -> {
                drawRoundRect(tint, at(.19f, .1f), Size(w * .62f, h * .8f), CornerRadius(w * .12f), style = stroke)
                line(.34f, .36f, .66f, .36f)
                line(.34f, .52f, .66f, .52f)
                line(.34f, .68f, .54f, .68f)
            }
            AppGlyph.TREND -> {
                path { moveTo(w * .12f, h * .7f); lineTo(w * .34f, h * .48f); lineTo(w * .53f, h * .63f); lineTo(w * .86f, h * .26f) }
                path { moveTo(w * .64f, h * .26f); lineTo(w * .86f, h * .26f); lineTo(w * .86f, h * .48f) }
            }
            AppGlyph.PERSON -> {
                drawCircle(tint, w * .14f, at(.5f, .33f), style = stroke)
                drawArc(tint, 200f, 140f, false, at(.16f, .48f), Size(w * .68f, h * .52f), style = stroke)
            }
            AppGlyph.LEAF -> {
                path {
                    moveTo(w * .15f, h * .8f)
                    cubicTo(w * .2f, h * .42f, w * .48f, h * .16f, w * .86f, h * .17f)
                    cubicTo(w * .84f, h * .55f, w * .58f, h * .83f, w * .15f, h * .8f)
                    close()
                }
                line(.17f, .83f, .65f, .34f)
            }
            AppGlyph.AI -> {
                val main = Path().apply {
                    moveTo(w * .42f, h * .06f)
                    cubicTo(w * .45f, h * .30f, w * .55f, h * .40f, w * .84f, h * .45f)
                    cubicTo(w * .55f, h * .50f, w * .45f, h * .60f, w * .42f, h * .88f)
                    cubicTo(w * .39f, h * .60f, w * .29f, h * .50f, w * .06f, h * .45f)
                    cubicTo(w * .29f, h * .40f, w * .39f, h * .30f, w * .42f, h * .06f)
                    close()
                }
                if (isFilled) drawPath(main, tint) else drawPath(main, tint, style = stroke)
                val small = Path().apply {
                    moveTo(w * .78f, h * .10f)
                    cubicTo(w * .80f, h * .18f, w * .83f, h * .21f, w * .90f, h * .23f)
                    cubicTo(w * .83f, h * .25f, w * .80f, h * .28f, w * .78f, h * .36f)
                    cubicTo(w * .76f, h * .28f, w * .73f, h * .25f, w * .66f, h * .23f)
                    cubicTo(w * .73f, h * .21f, w * .76f, h * .18f, w * .78f, h * .10f)
                    close()
                }
                drawPath(small, tint)
                drawCircle(tint, w * .07f, at(.78f, .78f))
            }
            AppGlyph.PLUS -> { line(.5f, .18f, .5f, .82f); line(.18f, .5f, .82f, .5f) }
            AppGlyph.EXPAND -> {
                line(.2f, .8f, .8f, .2f)
                path {
                    moveTo(w * .52f, h * .2f)
                    lineTo(w * .8f, h * .2f)
                    lineTo(w * .8f, h * .48f)
                }
                path {
                    moveTo(w * .48f, h * .8f)
                    lineTo(w * .2f, h * .8f)
                    lineTo(w * .2f, h * .52f)
                }
            }
            AppGlyph.ARROW_RIGHT -> {
                line(.16f, .5f, .84f, .5f)
                path { moveTo(w * .58f, h * .24f); lineTo(w * .84f, h * .5f); lineTo(w * .58f, h * .76f) }
            }
            AppGlyph.ARROW_BACK -> {
                line(.84f, .5f, .16f, .5f)
                path { moveTo(w * .42f, h * .24f); lineTo(w * .16f, h * .5f); lineTo(w * .42f, h * .76f) }
            }
            AppGlyph.CHEVRON_RIGHT -> {
                path { moveTo(w * .38f, h * .22f); lineTo(w * .64f, h * .5f); lineTo(w * .38f, h * .78f) }
            }
            AppGlyph.CHEVRON_DOWN -> {
                path { moveTo(w * .22f, h * .38f); lineTo(w * .5f, h * .64f); lineTo(w * .78f, h * .38f) }
            }
            AppGlyph.SEND -> {
                line(.5f, .84f, .5f, .18f)
                path { moveTo(w * .27f, h * .41f); lineTo(w * .5f, h * .18f); lineTo(w * .73f, h * .41f) }
            }
            AppGlyph.STOP -> {
                drawRoundRect(tint, at(.25f, .25f), Size(w * .5f, h * .5f), CornerRadius(w * .12f))
            }
            AppGlyph.SEARCH -> {
                drawCircle(tint, w * .25f, at(.43f, .43f), style = stroke)
                line(.61f, .61f, .84f, .84f)
            }
            AppGlyph.DROP -> {
                path {
                    moveTo(w * .5f, h * .1f)
                    cubicTo(w * .38f, h * .3f, w * .18f, h * .47f, w * .2f, h * .64f)
                    cubicTo(w * .21f, h * .86f, w * .36f, h * .92f, w * .5f, h * .92f)
                    cubicTo(w * .64f, h * .92f, w * .79f, h * .86f, w * .8f, h * .64f)
                    cubicTo(w * .82f, h * .47f, w * .62f, h * .3f, w * .5f, h * .1f)
                    close()
                }
            }
            AppGlyph.SCALE -> {
                drawRoundRect(tint, at(.12f, .13f), Size(w * .76f, h * .74f), CornerRadius(w * .18f), style = stroke)
                drawRoundRect(tint, at(.3f, .25f), Size(w * .4f, h * .17f), CornerRadius(w * .04f), style = stroke)
                line(.32f, .67f, .68f, .67f)
                line(.32f, .78f, .68f, .78f)
            }
            AppGlyph.MEAL -> {
                path {
                    moveTo(w * .29f, h * .1f); lineTo(w * .29f, h * .33f)
                    cubicTo(w * .29f, h * .46f, w * .5f, h * .46f, w * .5f, h * .33f)
                    lineTo(w * .5f, h * .1f)
                }
                line(.395f, .1f, .395f, .9f)
                path {
                    moveTo(w * .86f, h * .1f)
                    cubicTo(w * .73f, h * .2f, w * .68f, h * .4f, w * .7f, h * .61f)
                    lineTo(w * .86f, h * .61f)
                    close()
                }
                line(.86f, .61f, .86f, .9f)
            }
            AppGlyph.CALENDAR -> {
                drawRoundRect(tint, at(.14f, .2f), Size(w * .72f, h * .68f), CornerRadius(w * .12f), style = stroke)
                line(.14f, .41f, .86f, .41f)
                line(.34f, .1f, .34f, .27f)
                line(.66f, .1f, .66f, .27f)
                path { moveTo(w * .35f, h * .62f); lineTo(w * .46f, h * .73f); lineTo(w * .66f, h * .52f) }
            }
            AppGlyph.EXERCISE -> {
                line(.32f, .5f, .68f, .5f)
                drawRoundRect(tint, at(.225f, .35f), Size(w * .12f, h * .3f), CornerRadius(w * .04f), style = stroke)
                drawRoundRect(tint, at(.655f, .35f), Size(w * .12f, h * .3f), CornerRadius(w * .04f), style = stroke)
                drawRoundRect(tint, at(.09f, .27f), Size(w * .12f, h * .46f), CornerRadius(w * .05f), style = stroke)
                drawRoundRect(tint, at(.79f, .27f), Size(w * .12f, h * .46f), CornerRadius(w * .05f), style = stroke)
            }
            AppGlyph.WALK -> {
                drawCircle(tint, w * .1f, at(.5f, .16f), style = stroke)
                line(.5f, .27f, .47f, .55f)
                line(.47f, .55f, .34f, .86f)
                line(.47f, .55f, .62f, .84f)
                line(.5f, .36f, .34f, .5f)
                line(.5f, .36f, .65f, .46f)
            }
            AppGlyph.RUN -> {
                drawCircle(tint, w * .09f, at(.62f, .15f), style = stroke)
                line(.6f, .24f, .46f, .52f)
                line(.46f, .52f, .28f, .76f)
                line(.46f, .52f, .68f, .7f)
                line(.68f, .7f, .84f, .78f)
                line(.59f, .32f, .76f, .4f)
                line(.59f, .32f, .4f, .28f)
            }
            AppGlyph.BIKE -> {
                drawCircle(tint, w * .15f, at(.3f, .7f), style = stroke)
                drawCircle(tint, w * .15f, at(.72f, .7f), style = stroke)
                line(.3f, .7f, .5f, .48f)
                line(.5f, .48f, .72f, .7f)
                line(.5f, .48f, .44f, .3f)
                line(.44f, .3f, .3f, .3f)
                line(.5f, .48f, .63f, .34f)
                line(.55f, .34f, .7f, .34f)
            }
            AppGlyph.SWIM -> {
                drawCircle(tint, w * .09f, at(.34f, .3f), style = stroke)
                path { moveTo(w * .38f, h * .44f); cubicTo(w * .52f, h * .34f, w * .66f, h * .5f, w * .8f, h * .56f) }
                path {
                    moveTo(w * .14f, h * .72f)
                    cubicTo(w * .3f, h * .62f, w * .44f, h * .82f, w * .6f, h * .72f)
                    cubicTo(w * .68f, h * .67f, w * .76f, h * .68f, w * .86f, h * .74f)
                }
                path { moveTo(w * .18f, h * .86f); cubicTo(w * .34f, h * .76f, w * .46f, h * .94f, w * .62f, h * .86f) }
            }
            AppGlyph.ROPE -> {
                path { moveTo(w * .24f, h * .28f); cubicTo(w * .3f, h * .72f, w * .7f, h * .72f, w * .76f, h * .28f) }
                drawCircle(tint, w * .05f, at(.24f, .24f), style = stroke)
                drawCircle(tint, w * .05f, at(.76f, .24f), style = stroke)
            }
            AppGlyph.STAIRS -> {
                path {
                    moveTo(w * .14f, h * .84f); lineTo(w * .34f, h * .84f); lineTo(w * .34f, h * .66f); lineTo(w * .52f, h * .66f)
                    lineTo(w * .52f, h * .48f); lineTo(w * .7f, h * .48f); lineTo(w * .7f, h * .3f); lineTo(w * .88f, h * .3f)
                }
                line(.78f, .18f, .88f, .3f)
                line(.88f, .3f, .74f, .36f)
            }
            AppGlyph.HIIT -> {
                path {
                    moveTo(w * .56f, h * .1f); lineTo(w * .3f, h * .54f); lineTo(w * .48f, h * .54f)
                    lineTo(w * .42f, h * .9f); lineTo(w * .7f, h * .44f); lineTo(w * .52f, h * .44f); close()
                }
            }
            AppGlyph.RACKET -> {
                drawCircle(tint, w * .2f, at(.44f, .38f), style = stroke)
                line(.57f, .52f, .84f, .84f)
                path { moveTo(w * .62f, h * .1f); lineTo(w * .84f, h * .1f); lineTo(w * .74f, h * .28f); close() }
                line(.68f, .28f, .78f, .28f)
            }
            AppGlyph.LOTUS -> {
                drawCircle(tint, w * .08f, at(.5f, .16f), style = stroke)
                line(.5f, .25f, .5f, .52f)
                path { moveTo(w * .2f, h * .78f); cubicTo(w * .34f, h * .56f, w * .66f, h * .56f, w * .8f, h * .78f) }
                line(.5f, .52f, .3f, .66f)
                line(.5f, .52f, .7f, .66f)
                line(.2f, .88f, .8f, .88f)
            }
            AppGlyph.STRETCH -> {
                drawCircle(tint, w * .08f, at(.42f, .16f), style = stroke)
                path { moveTo(w * .46f, h * .26f); lineTo(w * .58f, h * .5f); lineTo(w * .4f, h * .72f) }
                line(.58f, .5f, .84f, .44f)
                line(.4f, .72f, .2f, .86f)
                line(.58f, .5f, .76f, .72f)
            }
            AppGlyph.DOTS -> {
                drawCircle(tint, w * .07f, at(.3f, .5f))
                drawCircle(tint, w * .07f, at(.5f, .5f))
                drawCircle(tint, w * .07f, at(.7f, .5f))
            }
            AppGlyph.FILTER -> {
                line(.16f, .3f, .84f, .3f)
                drawCircle(tint, w * .07f, at(.36f, .3f), style = stroke)
                line(.16f, .5f, .84f, .5f)
                drawCircle(tint, w * .07f, at(.62f, .5f), style = stroke)
                line(.16f, .7f, .84f, .7f)
                drawCircle(tint, w * .07f, at(.44f, .7f), style = stroke)
            }
            AppGlyph.APPLE -> {
                path {
                    moveTo(w * .5f, h * .3f)
                    cubicTo(w * .37f, h * .21f, w * .17f, h * .28f, w * .18f, h * .5f)
                    cubicTo(w * .18f, h * .73f, w * .33f, h * .9f, w * .5f, h * .87f)
                    cubicTo(w * .67f, h * .9f, w * .82f, h * .73f, w * .82f, h * .5f)
                    cubicTo(w * .83f, h * .28f, w * .63f, h * .21f, w * .5f, h * .3f)
                    close()
                }
                path { moveTo(w * .5f, h * .3f); cubicTo(w * .49f, h * .2f, w * .52f, h * .12f, w * .55f, h * .09f) }
                path { moveTo(w * .56f, h * .2f); quadraticTo(w * .72f, h * .08f, w * .82f, h * .15f); quadraticTo(w * .74f, h * .29f, w * .56f, h * .24f); close() }
            }
            AppGlyph.STAR -> {
                val star = Path().apply {
                    for (i in 0 until 10) {
                        val angle = -Math.PI / 2 + i * Math.PI / 5
                        val radius = if (i % 2 == 0) w * .41f else w * .19f
                        val x = w * .5f + cos(angle).toFloat() * radius
                        val y = h * .5f + sin(angle).toFloat() * radius
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                if (isFilled) drawPath(star, tint) else drawPath(star, tint, style = stroke)
            }
            AppGlyph.BELL -> {
                path {
                    moveTo(w * .2f, h * .7f)
                    cubicTo(w * .32f, h * .58f, w * .28f, h * .4f, w * .33f, h * .29f)
                    cubicTo(w * .41f, h * .13f, w * .59f, h * .13f, w * .67f, h * .29f)
                    cubicTo(w * .72f, h * .4f, w * .68f, h * .58f, w * .8f, h * .7f)
                    close()
                }
                path { moveTo(w * .41f, h * .82f); quadraticTo(w * .5f, h * .93f, w * .59f, h * .82f) }
                line(.5f, .08f, .5f, .14f)
            }
            AppGlyph.SHIELD -> {
                path {
                    moveTo(w * .5f, h * .09f); lineTo(w * .82f, h * .22f); lineTo(w * .82f, h * .5f)
                    cubicTo(w * .82f, h * .7f, w * .66f, h * .82f, w * .5f, h * .9f)
                    cubicTo(w * .34f, h * .82f, w * .18f, h * .7f, w * .18f, h * .5f)
                    lineTo(w * .18f, h * .22f); close()
                }
                path { moveTo(w * .35f, h * .5f); lineTo(w * .46f, h * .61f); lineTo(w * .67f, h * .38f) }
            }
            AppGlyph.LOCK -> {
                drawRoundRect(tint, at(.2f, .45f), Size(w * .6f, h * .4f), CornerRadius(w * .1f), style = stroke)
                drawArc(tint, 180f, 180f, false, at(.31f, .17f), Size(w * .38f, h * .55f), style = stroke)
                drawCircle(tint, w * .045f, at(.5f, .63f))
            }
            AppGlyph.EDIT -> {
                path { moveTo(w * .18f, h * .82f); lineTo(w * .23f, h * .6f); lineTo(w * .66f, h * .17f); lineTo(w * .83f, h * .34f); lineTo(w * .4f, h * .77f); close() }
                line(.58f, .25f, .75f, .42f)
            }
            AppGlyph.EXPORT -> {
                line(.5f, .12f, .5f, .62f)
                path { moveTo(w * .24f, h * .43f); lineTo(w * .5f, h * .69f); lineTo(w * .76f, h * .43f) }
                path { moveTo(w * .16f, h * .7f); lineTo(w * .16f, h * .88f); lineTo(w * .84f, h * .88f); lineTo(w * .84f, h * .7f) }
            }
            AppGlyph.OPEN_EXTERNAL -> {
                path { moveTo(w * .54f, h * .2f); lineTo(w * .22f, h * .2f); lineTo(w * .22f, h * .8f); lineTo(w * .8f, h * .8f); lineTo(w * .8f, h * .5f) }
                path { moveTo(w * .46f, h * .54f); lineTo(w * .84f, h * .16f) }
                path { moveTo(w * .62f, h * .16f); lineTo(w * .84f, h * .16f); lineTo(w * .84f, h * .38f) }
            }
            AppGlyph.IMPORT -> {
                line(.5f, .66f, .5f, .14f)
                path { moveTo(w * .24f, h * .38f); lineTo(w * .5f, h * .12f); lineTo(w * .76f, h * .38f) }
                path { moveTo(w * .16f, h * .7f); lineTo(w * .16f, h * .88f); lineTo(w * .84f, h * .88f); lineTo(w * .84f, h * .7f) }
            }
            AppGlyph.CLOCK -> {
                drawCircle(tint, w * .37f, at(.5f, .5f), style = stroke)
                path { moveTo(w * .5f, h * .27f); lineTo(w * .5f, h * .51f); lineTo(w * .66f, h * .6f) }
            }
            AppGlyph.CHECK -> path { moveTo(w * .16f, h * .52f); lineTo(w * .4f, h * .76f); lineTo(w * .85f, h * .24f) }
            AppGlyph.SUN -> {
                drawCircle(tint, w * .18f, at(.5f, .5f), style = stroke)
                for (i in 0 until 8) {
                    val a = Math.PI.toFloat() * i / 4f
                    line(.5f + cos(a) * .31f, .5f + sin(a) * .31f, .5f + cos(a) * .43f, .5f + sin(a) * .43f)
                }
            }
            AppGlyph.CLOSE -> { line(.2f, .2f, .8f, .8f); line(.8f, .2f, .2f, .8f) }
            AppGlyph.TRASH -> {
                path {
                    moveTo(w * .37f, h * .12f)
                    lineTo(w * .63f, h * .12f)
                    cubicTo(w * .68f, h * .12f, w * .71f, h * .15f, w * .72f, h * .21f)
                    lineTo(w * .28f, h * .21f)
                    cubicTo(w * .29f, h * .15f, w * .32f, h * .12f, w * .37f, h * .12f)
                    close()
                }
                drawRoundRect(tint, at(.11f, .25f), Size(w * .78f, h * .13f), CornerRadius(w * .065f))
                path {
                    moveTo(w * .22f, h * .43f)
                    lineTo(w * .78f, h * .43f)
                    lineTo(w * .72f, h * .82f)
                    cubicTo(w * .705f, h * .88f, w * .68f, h * .9f, w * .62f, h * .9f)
                    lineTo(w * .38f, h * .9f)
                    cubicTo(w * .32f, h * .9f, w * .295f, h * .88f, w * .28f, h * .82f)
                    close()
                }
            }
            AppGlyph.INFO -> {
                drawCircle(tint, w * .37f, at(.5f, .5f), style = stroke)
                line(.5f, .46f, .5f, .68f)
                drawCircle(tint, w * .04f, at(.5f, .32f))
            }
            AppGlyph.PROFILE -> {
                drawRoundRect(tint, at(.1f, .15f), Size(w * .8f, h * .7f), CornerRadius(w * .14f), style = stroke)
                drawCircle(tint, w * .085f, at(.36f, .41f), style = stroke)
                drawArc(tint, 200f, 140f, false, at(.235f, .44f), Size(w * .25f, h * .34f), style = stroke)
                line(.57f, .4f, .77f, .4f)
                line(.57f, .56f, .7f, .56f)
            }
            AppGlyph.HABITS -> {
                path {
                    moveTo(w * .5f, h * .83f)
                    cubicTo(w * .2f, h * .64f, w * .11f, h * .45f, w * .13f, h * .31f)
                    cubicTo(w * .15f, h * .17f, w * .31f, h * .15f, w * .42f, h * .25f)
                    cubicTo(w * .46f, h * .29f, w * .49f, h * .34f, w * .5f, h * .39f)
                    cubicTo(w * .51f, h * .34f, w * .54f, h * .29f, w * .58f, h * .25f)
                    cubicTo(w * .69f, h * .15f, w * .85f, h * .17f, w * .87f, h * .31f)
                    cubicTo(w * .89f, h * .45f, w * .8f, h * .64f, w * .5f, h * .83f)
                    close()
                }
                path {
                    moveTo(w * .25f, h * .5f)
                    lineTo(w * .38f, h * .5f)
                    lineTo(w * .46f, h * .37f)
                    lineTo(w * .54f, h * .63f)
                    lineTo(w * .61f, h * .5f)
                    lineTo(w * .75f, h * .5f)
                }
            }
            AppGlyph.LICENSE -> {
                path {
                    moveTo(w * .22f, h * .12f); lineTo(w * .6f, h * .12f); lineTo(w * .82f, h * .32f)
                    lineTo(w * .82f, h * .88f); lineTo(w * .22f, h * .88f); close()
                }
                path { moveTo(w * .6f, h * .12f); lineTo(w * .6f, h * .32f); lineTo(w * .82f, h * .32f) }
                line(.34f, .43f, .55f, .43f)
                line(.34f, .54f, .48f, .54f)
                drawCircle(tint, w * .135f, at(.64f, .69f), style = stroke)
                path { moveTo(w * .58f, h * .69f); lineTo(w * .625f, h * .74f); lineTo(w * .71f, h * .64f) }
            }
            AppGlyph.PHOTO -> {
                drawRoundRect(tint, at(.12f, .18f), Size(w * .76f, h * .68f), CornerRadius(w * .12f), style = stroke)
                drawCircle(tint, w * .07f, at(.34f, .38f), style = stroke)
                path { moveTo(w * .2f, h * .74f); lineTo(w * .42f, h * .52f); lineTo(w * .55f, h * .64f); lineTo(w * .67f, h * .5f); lineTo(w * .82f, h * .68f) }
            }
            AppGlyph.LABEL -> {
                drawRoundRect(tint, at(.2f, .12f), Size(w * .6f, h * .78f), CornerRadius(w * .1f), style = stroke)
                line(.34f, .34f, .66f, .34f)
                line(.34f, .5f, .58f, .5f)
                line(.34f, .66f, .62f, .66f)
                drawCircle(tint, w * .05f, at(.68f, .66f))
            }
            AppGlyph.REFRESH -> {
                drawArc(tint, -50f, 295f, false, at(.16f, .16f), Size(w * .68f, h * .68f), style = stroke)
                path {
                    moveTo(w * .66f, h * .28f)
                    lineTo(w * .82f, h * .32f)
                    lineTo(w * .75f, h * .17f)
                }
            }
        }
    }
}

/**
 * 「减肥」字标徽章：沿用启动字标的青柠「减」+ 暖白「肥」两色与字重关系，
 * 与原叶子徽章同尺寸同底色，用作各处的品牌标识。
 */
@Composable
fun BrandWordmark(modifier: Modifier = Modifier, size: Dp = 36.dp, pale: Boolean = false) {
    // 品牌标始终是深松绿底 + 浅色字，不跟随主题，避免浅色模式下「肥」融进底色。
    val brandPine = Color(0xFF143E33)
    val brandPineDeep = Color(0xFF0E2E25)
    val brandLime = Color(0xFFD8E8AB)
    val brandLimeStrong = Color(0xFFC5DD88)
    val brandCream = Color(0xFFFFFDF7)
    val bg = if (pale) {
        Brush.linearGradient(listOf(brandLime, brandLimeStrong))
    } else {
        Brush.linearGradient(listOf(brandPine, brandPineDeep))
    }
    Box(modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                stringResource(R.string.splash_jian),
                fontFamily = DisplayFont,
                fontSize = (size.value * .4f).sp,
                lineHeight = (size.value * .88f).sp,
                fontWeight = FontWeight(350),
                color = if (pale) brandPineDeep else brandLime,
            )
            Text(
                stringResource(R.string.splash_fei),
                fontFamily = DisplayFont,
                fontSize = (size.value * .5f).sp,
                lineHeight = (size.value * .88f).sp,
                fontWeight = FontWeight(850),
                color = if (pale) brandPineDeep else brandCream,
                modifier = Modifier.graphicsLayer(scaleX = .86f),
            )
        }
    }
}

@Composable
fun Modifier.softShadow(shape: RoundedCornerShape, elevation: Dp = 8.dp): Modifier =
    this.shadow(elevation = elevation, shape = shape, clip = false, ambientColor = CardShadow, spotColor = CardShadow)

/** 一级页面统一头部：页面标题、可选说明和轻量右侧操作。 */
@Composable
fun RootPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val largeText = LocalDensity.current.fontScale >= 1.4f
    if (largeText) {
        Column(modifier.fillMaxWidth().padding(top = 12.dp, bottom = 14.dp)) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = Ink)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = Muted, style = AppText.PageSubtitle)
            }
            if (action != null) {
                Spacer(Modifier.height(8.dp))
                action()
            }
        }
    } else {
        Row(
            modifier.fillMaxWidth().padding(top = 12.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = Ink)
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, color = Muted, style = AppText.PageSubtitle)
                }
            }
            action?.invoke()
        }
    }
}

/** 一级页面内统一的区块标题：标题在卡片外，操作与次要信息放在右侧。 */
@Composable
fun PageSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    meta: String? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    actionGlyph: AppGlyph = AppGlyph.ARROW_RIGHT,
    actionTint: Color = Amber,
    actionStrokeWidth: Dp = 1.9.dp,
) {
    val hasAction = action != null && onAction != null
    Row(
        modifier.fillMaxWidth().heightIn(min = if (hasAction || trailing != null) Dimens.TouchMin else 36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            color = Ink,
            fontFamily = DisplayFont,
            fontSize = 17.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        if (meta != null) {
            Text(meta, color = Muted, style = AppText.Label, maxLines = 1)
        }
        when {
            trailing != null -> {
                if (meta != null) Spacer(Modifier.width(6.dp))
                trailing()
            }
            hasAction -> {
                if (meta != null) Spacer(Modifier.width(6.dp))
                Row(
                    Modifier.defaultMinSize(minWidth = Dimens.TouchMin, minHeight = Dimens.TouchMin)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onAction!!)
                        .semantics { contentDescription = action }
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(actionGlyph, actionTint, Modifier.size(16.dp), actionStrokeWidth)
                }
            }
        }
    }
}

/** 二级页面统一头部：48dp 圆形返回键 + 页面标题，左右页面边距由头部统一提供。 */
@Composable
fun DetailPageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(start = AppSpacing.PageHorizontal, end = AppSpacing.PageHorizontal, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconCircleButton(AppGlyph.ARROW_BACK, "返回", onBack, background = Paper, tint = Ink)
        Spacer(Modifier.width(12.dp))
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(8.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Ink, fontWeight = FontWeight.Bold)
    }
}

/** 引导流程统一头部：品牌/进度位 + 步骤标题与说明。 */
@Composable
fun FlowPageHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            leading()
            Spacer(Modifier.weight(1f))
            trailing?.invoke()
        }
        Spacer(Modifier.height(26.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineLarge,
            color = Ink,
            fontSize = 30.sp,
            lineHeight = 40.sp,
            fontFamily = DisplayFont,
        )
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = Muted, style = MaterialTheme.typography.bodyMedium, lineHeight = 22.sp)
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = AppShapes.Card,
    color: Color = Paper,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = AppCardPadding.Standard,
    content: @Composable ColumnScope.() -> Unit,
) {
    var base = modifier.softShadow(shape).clip(shape).background(color).border(1.dp, Line, shape)
    if (onClick != null) base = base.clickable(role = Role.Button, onClick = onClick)
    Column(Modifier.then(base).padding(contentPadding), content = content)
}

/** 所有表单操作共用的紧凑实色按钮；次要操作为同尺寸描边样式，外层保留 48dp 热区。 */
@Composable
fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingGlyph: AppGlyph? = null,
    filled: Boolean = true,
    danger: Boolean = false,
) {
    val shape = AppShapes.Control
    val visualHeight = if (LocalDensity.current.fontScale >= 1.4f) Dimens.TouchMin else Dimens.ButtonHeight
    val background = when {
        !enabled -> SurfaceSink
        filled && danger -> Danger
        filled -> Amber
        else -> Paper
    }
    val contentColor = when {
        !enabled -> Faint
        filled && danger -> BgDeep
        filled -> AmberInk
        else -> InkSoft
    }
    Box(
        modifier
            .defaultMinSize(minWidth = Dimens.TouchMin, minHeight = Dimens.TouchMin)
            .then(if (enabled && filled) Modifier.softShadow(shape, 6.dp) else Modifier)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.matchParentSize().padding(vertical = (Dimens.TouchMin - visualHeight) / 2)
                .clip(shape)
                .background(background)
                .then(if (!filled) Modifier.border(1.dp, if (enabled) Line else Hairline, shape) else Modifier),
        )
        Row(
            Modifier.padding(vertical = (Dimens.TouchMin - visualHeight) / 2).height(visualHeight).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingGlyph != null) {
                AppIcon(leadingGlyph, contentColor, Modifier.size(if (filled) 19.dp else 18.dp), 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text,
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (filled) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingGlyph: AppGlyph? = null,
) {
    ActionButton(
        text = text,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        leadingGlyph = leadingGlyph,
    )
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingGlyph: AppGlyph? = null,
) {
    ActionButton(
        text = text,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        leadingGlyph = leadingGlyph,
        filled = false,
    )
}

@Composable
fun DetailActionFooter(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier.fillMaxWidth().padding(top = 20.dp)) {
        PrimaryButton(text, onClick, enabled = enabled)
    }
}

@Composable
fun SelectPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingGlyph: AppGlyph? = null,
    leadingTint: Color = Amber,
    leadingFilled: Boolean = false,
    role: Role = Role.RadioButton,
    compact: Boolean = false,
) {
    val shape = RoundedCornerShape(if (compact) 9.dp else 12.dp)
    val contentColor = if (selected) Amber else InkSoft
    val largeText = LocalDensity.current.fontScale >= 1.4f
    val visualHeight = when {
        compact && largeText -> Dimens.TouchMin
        compact -> Dimens.CompactPillHeight
        largeText -> Dimens.TouchMin
        else -> Dimens.SelectChipHeight
    }
    Box(
        modifier
            .defaultMinSize(minWidth = Dimens.TouchMin, minHeight = Dimens.TouchMin)
            .selectable(selected = selected, role = role, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(visualHeight)
                .clip(shape)
                .background(if (selected) AccentSoft else Paper)
                .border(1.dp, if (selected) Amber.copy(alpha = .42f) else Line, shape)
                .padding(horizontal = if (compact) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingGlyph != null) {
                AppIcon(leadingGlyph, if (selected) Amber else leadingTint, Modifier.size(if (compact) 15.dp else 18.dp), isFilled = leadingFilled)
                Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
            }
            Text(
                label,
                color = contentColor,
                style = if (compact) MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp) else MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}

@Composable
fun CompactButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingGlyph: AppGlyph? = null,
    filled: Boolean = false,
    enabled: Boolean = true,
    fillWidth: Boolean = false,
    compact: Boolean = false,
) {
    val shape = AppShapes.Compact
    val largeText = LocalDensity.current.fontScale >= 1.4f
    val background = when { !enabled -> SurfaceSink; filled -> Amber.copy(alpha = .13f); else -> Paper }
    val contentColor = when { !enabled -> Faint; filled -> Amber; else -> InkSoft }
    val borderColor = when { !enabled -> Hairline; filled -> Amber.copy(alpha = .32f); else -> Line }
    val pillHeight = when {
        compact && largeText -> Dimens.TouchMin
        compact -> Dimens.CompactPillHeight
        largeText -> Dimens.TouchMin
        else -> Dimens.CompactHeight
    }
    Box(
        modifier.defaultMinSize(minWidth = Dimens.TouchMin, minHeight = Dimens.TouchMin)
            .noRippleClickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(pillHeight).then(if (fillWidth) Modifier.fillMaxWidth() else Modifier).clip(shape).background(background)
                .border(1.dp, borderColor, shape).padding(horizontal = if (compact) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingGlyph != null) {
                AppIcon(leadingGlyph, contentColor, Modifier.size(if (compact) 15.dp else 16.dp), 2.dp)
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text, color = contentColor,
                style = if (compact) MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp) else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold, maxLines = 1,
            )
        }
    }
}

/** 去掉点击水波纹：小控件上默认的方形涟漪很突兀，只保留状态变化本身作为反馈。 */
@Composable
fun Modifier.noRippleClickable(enabled: Boolean = true, role: Role? = null, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return clickable(enabled = enabled, role = role, indication = null, interactionSource = interaction, onClick = onClick)
}

@Composable
fun IconActionButton(
    glyph: AppGlyph,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Muted,
    enabled: Boolean = true,
    isFilled: Boolean = false,
) {
    Box(
        modifier.size(Dimens.IconButton).clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(glyph, if (enabled) tint else Faint, Modifier.size(Dimens.ActionIcon), 1.9.dp, isFilled = isFilled)
    }
}

@Composable
fun QingheField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    suffix: String? = null,
    helperText: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val shape = RoundedCornerShape(12.dp)
    val fieldHeight = Dimens.TouchMin + Dimens.FormFieldLabelAllowance * LocalDensity.current.fontScale
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(fieldHeight)) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(label, fontSize = 12.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                singleLine = singleLine,
                isError = isError,
                leadingIcon = leading,
                trailingIcon = when {
                    trailingContent != null -> trailingContent
                    suffix != null -> {
                        {
                            Text(
                                suffix,
                                color = if (isError) Danger else Muted,
                                style = AppText.Body,
                                modifier = Modifier.padding(end = 2.dp),
                            )
                        }
                    }
                    else -> null
                },
                visualTransformation = visualTransformation,
                interactionSource = interactionSource,
                shape = shape,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
                modifier = Modifier.fillMaxWidth().height(fieldHeight),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Ink,
                    unfocusedTextColor = Ink,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedBorderColor = Amber,
                    unfocusedBorderColor = Line,
                    focusedLabelColor = Amber,
                    unfocusedLabelColor = Muted,
                    cursorColor = Amber,
                    errorBorderColor = Danger,
                    errorContainerColor = Color.Transparent,
                    errorLabelColor = Danger,
                ),
            )
            if (isFocused && value.isEmpty() && placeholder != null) {
                Text(
                    placeholder,
                    color = Muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(
                            start = if (leading != null) 48.dp else 16.dp,
                            end = if (trailingContent != null || suffix != null) 48.dp else 16.dp,
                        )
                        .offset(y = 5.dp),
                )
            }
        }
        if (helperText != null) {
            Text(
                helperText,
                color = if (isError) Danger else Muted,
                style = AppText.Caption,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 3.dp),
            )
        }
    }
}

/** 紧凑的单行输入：左侧小标签，右侧数值，边框 10dp 圆角，用于弹窗里的数字/文本输入。 */
@Composable
fun CompactField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null,
    onFocusChanged: (Boolean) -> Unit = {},
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.height(Dimens.FieldHeight).clip(shape).background(Paper).border(1.dp, Line, shape).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Muted, fontSize = 12.sp, maxLines = 1)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(color = Ink, fontSize = 15.sp),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = visualTransformation,
            cursorBrush = SolidColor(Amber),
            singleLine = true,
            modifier = Modifier.weight(1f).onFocusChanged { onFocusChanged(it.isFocused) },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder != null) Text(placeholder, color = Muted, fontSize = 14.sp)
                    inner()
                }
            },
        )
        trailingContent?.let {
            Spacer(Modifier.width(4.dp))
            it()
        }
    }
}

/** 紧凑搜索框：42dp 高、10dp 圆角，带清空按钮。 */
@Composable
fun CompactSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.height(Dimens.SearchHeight).clip(shape).background(Paper).border(1.dp, Line, shape).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(AppGlyph.SEARCH, Muted, Modifier.size(16.dp), 1.8.dp)
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(color = Ink, fontSize = 14.sp),
            cursorBrush = SolidColor(Amber),
            singleLine = true,
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, color = Muted, fontSize = 14.sp)
                    inner()
                }
            },
        )
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.size(Dimens.TouchMin).clickable(role = Role.Button) { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(AppGlyph.CLOSE, Muted, Modifier.size(15.dp), 1.9.dp)
            }
        }
    }
}

@Composable
fun LabelText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Muted,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        modifier = modifier,
    )
}

@Composable
fun TinyTag(text: String, background: Color, foreground: Color, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(50)).background(background).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Text(text, color = foreground, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 13.sp)
    }
}

@Composable
fun IconCircleButton(
    glyph: AppGlyph,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Amber,
    tint: Color = AmberInk,
    size: Dp = Dimens.IconButton,
) {
    val shape = CircleShape
    val target = if (size < Dimens.TouchMin) Dimens.TouchMin else size
    Box(
        modifier.size(target).softShadow(shape, 8.dp).clip(shape).background(background)
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { AppIcon(glyph, tint, Modifier.size(Dimens.Icon), strokeWidth = 2.dp) }
}

@Composable
fun RowScope.StatColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        Text(value, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}
