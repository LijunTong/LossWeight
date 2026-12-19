package com.joont.loseweight.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joont.loseweight.R
import com.joont.loseweight.ui.theme.DisplayFont
import com.joont.loseweight.ui.theme.Green900
import com.joont.loseweight.ui.theme.Green950
import com.joont.loseweight.ui.theme.Lime
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val ShrinkDelayMillis = 300
private const val ShrinkDurationMillis = 850
private const val CaptionDelayMillis = 1150
private const val SplashDurationMillis = 1600L
private const val ReducedMotionDurationMillis = 900L

/**
 * 「减肥」字标启动动画：青柠「减」保持不动，暖白「肥」由大粗缩到小细，
 * 两字共用基线、贴紧成一个字标。只播一次，结束即交还主界面。
 */
@Composable
fun SplashScreen(reduceMotion: Boolean, onFinished: () -> Unit) {
    var started by remember { mutableStateOf(false) }
    val shrink by animateFloatAsState(
        targetValue = if (reduceMotion || started) 1f else 0f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(ShrinkDurationMillis, delayMillis = ShrinkDelayMillis)
        },
        label = "splashShrink",
    )
    val captionAlpha by animateFloatAsState(
        targetValue = if (reduceMotion || started) 1f else 0f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(260, delayMillis = CaptionDelayMillis)
        },
        label = "splashCaption",
    )

    LaunchedEffect(Unit) {
        started = true
        delay(if (reduceMotion) ReducedMotionDurationMillis else SplashDurationMillis)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Green900, Green950))),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.offset(y = (-64).dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = stringResource(R.string.splash_jian),
                fontFamily = DisplayFont,
                fontSize = 68.sp,
                lineHeight = 112.sp,
                fontWeight = FontWeight(350),
                color = Lime,
            )
            Text(
                text = stringResource(R.string.splash_fei),
                fontFamily = DisplayFont,
                fontSize = (88 - 30 * shrink).sp,
                lineHeight = 112.sp,
                fontWeight = FontWeight((900 - 500 * shrink).roundToInt()),
                color = Color(0xFFFFFDF7),
                modifier = Modifier.graphicsLayer(scaleX = 1f - 0.14f * shrink),
            )
        }
        Text(
            text = stringResource(R.string.splash_caption),
            fontFamily = DisplayFont,
            fontSize = 14.sp,
            color = Lime,
            modifier = Modifier
                .offset(y = 132.dp)
                .alpha(captionAlpha),
        )
    }
}
