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

/** 配色主题「陶土」：暖白纸底，强调色是低饱和的陶土橙。 */
val LightClayLwColors = LightLwColors.copy(
    bgDeep = Color(0xFFF5F4F1),
    surfaceSoft = Color(0xFFF5F4F1),
    surfaceSink = Color(0xFFEAE8E3),
    line = Color(0xFFE5E3DE),
    accent = Color(0xFFB4532A),
    accentDeep = Color(0xFF8F3F1F),
    accentSoft = Color(0xFFFBF0E8),
)

val DarkClayLwColors = DarkLwColors.copy(
    accent = Color(0xFFD9A05E),
    accentDeep = Color(0xFFBC8446),
    accentSoft = Color(0xFF2A2118),
)

/** 配色主题「青绿」：冷调纸底，强调色是深青。 */
val LightTealLwColors = LightLwColors.copy(
    bg = Color(0xFFF6FAFA),
    bgDeep = Color(0xFFEDF3F3),
    surfaceSoft = Color(0xFFEDF3F3),
    surfaceSink = Color(0xFFE2EAEA),
    ink = Color(0xFF10262A),
    inkSoft = Color(0xFF34565B),
    muted = Color(0xFF5B7377),
    faint = Color(0xFF8DA1A4),
    line = Color(0xFFE0E9E9),
    accent = Color(0xFF0E7490),
    accentDeep = Color(0xFF0B5A70),
    accentSoft = Color(0xFFE4F2F4),
)

val DarkTealLwColors = DarkLwColors.copy(
    bg = Color(0xFF0B1213),
    bgDeep = Color(0xFF070D0E),
    paper = Color(0xFF121A1B),
    surfaceSoft = Color(0xFF16201F),
    surfaceSink = Color(0xFF1B2625),
    ink = Color(0xFFE9F1EF),
    inkSoft = Color(0xFFC2CFCC),
    muted = Color(0xFF8FA09D),
    faint = Color(0xFF63736F),
    line = Color(0xFF25302E),
    accent = Color(0xFF5FBDCE),
    accentDeep = Color(0xFF3F98A8),
    onAccent = Color(0xFF06232A),
    accentSoft = Color(0xFF102B2F),
)

/** 配色主题「鼠尾草」：偏绿的暖中性底，强调色是柔和草绿。 */
val LightSageLwColors = LightLwColors.copy(
    bg = Color(0xFFF7F8F4),
    bgDeep = Color(0xFFF0F2EC),
    surfaceSoft = Color(0xFFF0F2EC),
    surfaceSink = Color(0xFFE7E9E1),
    ink = Color(0xFF1B211C),
    inkSoft = Color(0xFF44503F),
    muted = Color(0xFF66705F),
    faint = Color(0xFF949C8D),
    line = Color(0xFFE4E7DD),
    accent = Color(0xFF5F7F5C),
    accentDeep = Color(0xFF47624A),
    accentSoft = Color(0xFFEDF2E9),
)

val DarkSageLwColors = DarkLwColors.copy(
    bg = Color(0xFF0F120F),
    bgDeep = Color(0xFF0A0C0A),
    paper = Color(0xFF161A16),
    surfaceSoft = Color(0xFF1A1F1A),
    surfaceSink = Color(0xFF1F251E),
    ink = Color(0xFFECEFE7),
    inkSoft = Color(0xFFC6CCBE),
    muted = Color(0xFF98A08F),
    faint = Color(0xFF6B7264),
    line = Color(0xFF283026),
    accent = Color(0xFFA8C6A0),
    accentDeep = Color(0xFF7FA079),
    onAccent = Color(0xFF17200F),
    accentSoft = Color(0xFF1E261C),
)

/** 按用户选的配色主题与深浅色取色板；未知值回退到琥珀。 */
fun lwColors(palette: String, dark: Boolean): LwColors = when (palette) {
    "CLAY" -> if (dark) DarkClayLwColors else LightClayLwColors
    "TEAL" -> if (dark) DarkTealLwColors else LightTealLwColors
    "SAGE" -> if (dark) DarkSageLwColors else LightSageLwColors
    else -> if (dark) DarkLwColors else LightLwColors
}

object LwTheme {
    val colors: LwColors
        @androidx.compose.runtime.Composable
        @ReadOnlyComposable
        get() = LocalLwColors.current
}
