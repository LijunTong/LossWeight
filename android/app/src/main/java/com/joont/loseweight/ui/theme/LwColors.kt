package com.joont.loseweight.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 应用语义色板。界面只读语义名（背景 / 卡片 / 正文 / 强调……），
 * 具体色值按系统深浅色切换，不在页面里写死颜色。
 */
@Immutable
data class LwColors(
    val bg: Color,
    val bgDeep: Color,
    val paper: Color,
    val surfaceSoft: Color,
    val surfaceSink: Color,
    val ink: Color,
    val inkSoft: Color,
    val muted: Color,
    val faint: Color,
    val line: Color,
    val hairline: Color,
    val cardShadow: Color,
    val accent: Color,
    val accentDeep: Color,
    val onAccent: Color,
    val accentSoft: Color,
)

/** 浅色：白纸 + 墨字 + 暖橙强调。 */
val LightLwColors = LwColors(
    bg = Color(0xFFFFFFFF),
    bgDeep = Color(0xFFF4F5F7),
    paper = Color(0xFFFFFFFF),
    surfaceSoft = Color(0xFFF4F5F7),
    surfaceSink = Color(0xFFE9EBEF),
    ink = Color(0xFF111317),
    inkSoft = Color(0xFF3A3F47),
    muted = Color(0xFF5B6170),
    faint = Color(0xFF8A909C),
    line = Color(0xFFE3E5EA),
    hairline = Color(0x14000000),
    cardShadow = Color(0x14000000),
    accent = Color(0xFFC2410C),
    accentDeep = Color(0xFF9A3412),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFFFF1E8),
)

/** 深色：近黑 + 米白字 + 琥珀强调。 */
val DarkLwColors = LwColors(
    bg = Color(0xFF111312),
    bgDeep = Color(0xFF0B0D0C),
    paper = Color(0xFF171A18),
    surfaceSoft = Color(0xFF1B1E1C),
    surfaceSink = Color(0xFF202421),
    ink = Color(0xFFF2EFE6),
    inkSoft = Color(0xFFCFCBBF),
    muted = Color(0xFF9A9D94),
    faint = Color(0xFF6E726B),
    line = Color(0xFF2A2D2B),
    hairline = Color(0x1AFFFFFF),
    cardShadow = Color(0x66000000),
    accent = Color(0xFFF5B05B),
    accentDeep = Color(0xFFD98E3A),
    onAccent = Color(0xFF241A0C),
    accentSoft = Color(0xFF2E2415),
)

val LocalLwColors = compositionLocalOf { LightLwColors }

object LwTheme {
    val colors: LwColors
        @androidx.compose.runtime.Composable
        @ReadOnlyComposable
        get() = LocalLwColors.current
}
