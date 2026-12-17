package com.jianfei.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jianfei.app.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

enum class AppGlyph {
    HOME, DIARY, TREND, PERSON, LEAF, PLUS, ARROW_RIGHT, ARROW_BACK, SEARCH, DROP, SCALE,
    MEAL, SPARK, BELL, SHIELD, LOCK, EDIT, EXPORT, IMPORT, CLOCK, CHECK, SUN, CLOSE, TRASH, INFO,
}

@Composable
fun AppIcon(glyph: AppGlyph, tint: Color, modifier: Modifier = Modifier, strokeWidth: Dp = 1.8.dp) {
    Canvas(modifier.size(22.dp)) {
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
            AppGlyph.DIARY -> {
                drawRoundRect(tint, at(.2f, .16f), Size(w * .58f, h * .68f), CornerRadius(w * .12f), style = stroke)
                line(.67f, .16f, .67f, .84f)
                line(.34f, .38f, .55f, .38f)
                line(.34f, .52f, .55f, .52f)
                line(.34f, .66f, .48f, .66f)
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
            AppGlyph.PLUS -> { line(.5f, .18f, .5f, .82f); line(.18f, .5f, .82f, .5f) }
            AppGlyph.ARROW_RIGHT -> {
                line(.16f, .5f, .84f, .5f)
                path { moveTo(w * .58f, h * .24f); lineTo(w * .84f, h * .5f); lineTo(w * .58f, h * .76f) }
            }
            AppGlyph.ARROW_BACK -> {
                line(.84f, .5f, .16f, .5f)
                path { moveTo(w * .42f, h * .24f); lineTo(w * .16f, h * .5f); lineTo(w * .42f, h * .76f) }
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
                drawRoundRect(tint, at(.15f, .2f), Size(w * .7f, h * .64f), CornerRadius(w * .18f), style = stroke)
                drawArc(tint, 195f, 150f, false, at(.3f, .34f), Size(w * .4f, h * .38f), style = stroke)
                line(.5f, .52f, .64f, .4f)
                drawCircle(tint, w * .035f, at(.5f, .55f))
            }
            AppGlyph.MEAL -> {
                path {
                    moveTo(w * .13f, h * .47f); lineTo(w * .87f, h * .47f)
                    cubicTo(w * .84f, h * .68f, w * .72f, h * .84f, w * .5f, h * .84f)
                    cubicTo(w * .28f, h * .84f, w * .16f, h * .68f, w * .13f, h * .47f)
                    close()
                }
                path { moveTo(w * .37f, h * .34f); cubicTo(w * .3f, h * .25f, w * .44f, h * .2f, w * .38f, h * .11f) }
                path { moveTo(w * .59f, h * .34f); cubicTo(w * .52f, h * .25f, w * .66f, h * .2f, w * .6f, h * .11f) }
            }
            AppGlyph.SPARK -> {
                val star = Path().apply {
                    moveTo(w * .5f, h * .06f)
                    quadraticTo(w * .55f, h * .44f, w * .94f, h * .5f)
                    quadraticTo(w * .55f, h * .56f, w * .5f, h * .94f)
                    quadraticTo(w * .45f, h * .56f, w * .06f, h * .5f)
                    quadraticTo(w * .45f, h * .44f, w * .5f, h * .06f)
                    close()
                }
                drawPath(star, tint)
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
                line(.5f, .12f, .5f, .64f)
                path { moveTo(w * .23f, .43f); lineTo(w * .5f, .7f); lineTo(w * .77f, .43f) }
                path { moveTo(w * .16f, .64f); lineTo(w * .16f, .87f); lineTo(w * .84f, .87f); lineTo(w * .84f, .64f) }
            }
            AppGlyph.IMPORT -> {
                line(.5f, .68f, .5f, .16f)
                path { moveTo(w * .23f, .37f); lineTo(w * .5f, .1f); lineTo(w * .77f, .37f) }
                path { moveTo(w * .16f, .64f); lineTo(w * .16f, .87f); lineTo(w * .84f, .87f); lineTo(w * .84f, .64f) }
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
                line(.18f, .27f, .82f, .27f)
                path { moveTo(w * .38f, h * .27f); lineTo(w * .38f, h * .14f); lineTo(w * .62f, h * .14f); lineTo(w * .62f, h * .27f) }
                path { moveTo(w * .26f, .27f); lineTo(w * .32f, .87f); lineTo(w * .68f, .87f); lineTo(w * .74f, .27f) }
                line(.43f, .42f, .45f, .73f); line(.57f, .42f, .55f, .73f)
            }
            AppGlyph.INFO -> {
                drawCircle(tint, w * .37f, at(.5f, .5f), style = stroke)
                line(.5f, .46f, .5f, .68f)
                drawCircle(tint, w * .04f, at(.5f, .32f))
            }
        }
    }
}

@Composable
fun LeafBadge(modifier: Modifier = Modifier, size: Dp = 36.dp, pale: Boolean = false) {
    val shape = CircleShape
    val bg = if (pale) Brush.linearGradient(listOf(Lime, LimeStrong)) else Brush.linearGradient(listOf(Green600, Green900))
    Box(modifier.size(size).clip(shape).background(bg), contentAlignment = Alignment.Center) {
        AppIcon(AppGlyph.LEAF, if (pale) Green900 else Color.White, Modifier.size(size * .56f), strokeWidth = if (size >= 32.dp) 1.8.dp else 1.4.dp)
    }
}

fun Modifier.softShadow(shape: RoundedCornerShape, elevation: Dp = 8.dp): Modifier =
    this.shadow(elevation = elevation, shape = shape, clip = false, ambientColor = CardShadow, spotColor = CardShadow)

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    color: Color = Paper,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    var base = modifier.softShadow(shape).clip(shape).background(color).border(1.dp, Color.White.copy(alpha = .72f), shape)
    if (onClick != null) base = base.clickable(onClick = onClick)
    Column(Modifier.then(base).padding(contentPadding), content = content)
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingArrow: Boolean = true,
) {
    val shape = RoundedCornerShape(18.dp)
    val base = if (enabled) Brush.horizontalGradient(listOf(Green900, Green700)) else SolidColor(Color(0xFFD9E1D6))
    Box(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .then(if (enabled) Modifier.softShadow(shape, 10.dp) else Modifier)
            .clip(shape)
            .background(base)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text(text, color = if (enabled) Color.White else Muted, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            if (trailingArrow) { Spacer(Modifier.width(8.dp)); AppIcon(AppGlyph.ARROW_RIGHT, if (enabled) Color.White else Muted, Modifier.size(18.dp)) }
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingGlyph: AppGlyph? = null,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(Paper)
            .border(1.dp, Line, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leadingGlyph != null) { AppIcon(leadingGlyph, if (enabled) Green700 else Faint, Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, color = if (enabled) Green800 else Faint, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SelectPill(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(if (selected) Green700 else Paper)
            .then(if (selected) Modifier else Modifier.border(1.dp, Line, shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color.White else InkSoft,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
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
) {
    val shape = RoundedCornerShape(16.dp)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = placeholder?.let { { Text(it, color = Faint, fontSize = 13.sp) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = singleLine,
        isError = isError,
        leadingIcon = leading,
        shape = shape,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
        modifier = modifier,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Ink,
            unfocusedTextColor = Ink,
            focusedContainerColor = Paper,
            unfocusedContainerColor = Paper,
            focusedBorderColor = Green600,
            unfocusedBorderColor = Line,
            focusedLabelColor = Green700,
            unfocusedLabelColor = Muted,
            cursorColor = Green700,
            errorBorderColor = Danger,
            errorContainerColor = Paper,
            errorLabelColor = Danger,
        ),
    )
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
    Box(modifier.clip(RoundedCornerShape(50)).background(background).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text(text, color = foreground, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 14.sp)
    }
}

@Composable
fun IconCircleButton(
    glyph: AppGlyph,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Green800,
    tint: Color = Color.White,
    size: Dp = 50.dp,
) {
    val shape = CircleShape
    val target = if (size < 48.dp) 48.dp else size
    Box(
        modifier.size(target).softShadow(shape, 8.dp).clip(shape).background(background).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { AppIcon(glyph, tint, Modifier.size(target * .46f), strokeWidth = 2.dp) }
}

@Composable
fun RowScope.StatColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        Text(value, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}
