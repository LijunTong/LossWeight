package com.joont.loseweight.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 应用语义色板。界面只读语义名，具体色值由中性色、状态色和强调色分别决定。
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
    val lineStrong: Color,
    val hairline: Color,
    val cardShadow: Color,
    val accent: Color,
    val accentDeep: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val brandSurface: Color,
    val onBrand: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val info: Color,
    val infoSoft: Color,
    val infoInk: Color,
    val warm: Color,
    val warmSoft: Color,
    val warmInk: Color,
    val highlight: Color,
    val highlightStrong: Color,
    val highlightInk: Color,
    val protein: Color,
    val proteinDeep: Color,
    val carbs: Color,
    val carbsDeep: Color,
    val fat: Color,
    val fatDeep: Color,
)

private val LightNeutralColors = LwColors(
    bg = Color(0xFFF5F6F2),
    bgDeep = Color(0xFFECEFEA),
    paper = Color(0xFFFFFFFF),
    surfaceSoft = Color(0xFFF2F4F0),
    surfaceSink = Color(0xFFE7EBE5),
    ink = Color(0xFF17211E),
    inkSoft = Color(0xFF3A4A45),
    muted = Color(0xFF5B6C66),
    faint = Color(0xFF87938E),
    line = Color(0xFFE1E6E0),
    lineStrong = Color(0xFFCCD5CE),
    hairline = Color(0x14000000),
    cardShadow = Color(0x14000000),
    accent = Color(0xFF9A4F1E),
    accentDeep = Color(0xFF7A3D16),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFF6E7DC),
    brandSurface = Color(0xFF7A3D16),
    onBrand = Color(0xFFFFFFFF),
    success = Color(0xFF2F6F57),
    successSoft = Color(0xFFE1EFE7),
    warning = Color(0xFF8A5A18),
    warningSoft = Color(0xFFF7E9CF),
    danger = Color(0xFFA33D34),
    dangerSoft = Color(0xFFF8E3DF),
    info = Color(0xFF3F7885),
    infoSoft = Color(0xFFE2EFF2),
    infoInk = Color(0xFF2F6570),
    warm = Color(0xFF9D5738),
    warmSoft = Color(0xFFF5E5DC),
    warmInk = Color(0xFF8C4B31),
    highlight = Color(0xFFA9BA74),
    highlightStrong = Color(0xFF96AA60),
    highlightInk = Color(0xFF24321D),
    protein = Color(0xFF6FB39C),
    proteinDeep = Color(0xFF2F725F),
    carbs = Color(0xFFB9CF82),
    carbsDeep = Color(0xFF637D2E),
    fat = Color(0xFFEF9B72),
    fatDeep = Color(0xFFA35632),
)

private val DarkNeutralColors = LwColors(
    bg = Color(0xFF101312),
    bgDeep = Color(0xFF090B0A),
    paper = Color(0xFF171B19),
    surfaceSoft = Color(0xFF1D221F),
    surfaceSink = Color(0xFF242A27),
    ink = Color(0xFFEEF1EC),
    inkSoft = Color(0xFFCBD2CC),
    muted = Color(0xFF96A19A),
    faint = Color(0xFF66716B),
    line = Color(0xFF2C3430),
    lineStrong = Color(0xFF3B4640),
    hairline = Color(0x1AFFFFFF),
    cardShadow = Color(0x66000000),
    accent = Color(0xFFD7A064),
    accentDeep = Color(0xFFB8854E),
    onAccent = Color(0xFF25170B),
    accentSoft = Color(0xFF2B2118),
    brandSurface = Color(0xFFD7A064),
    onBrand = Color(0xFF25170B),
    success = Color(0xFF86BCA7),
    successSoft = Color(0xFF173027),
    warning = Color(0xFFD7AD70),
    warningSoft = Color(0xFF302619),
    danger = Color(0xFFE58B80),
    dangerSoft = Color(0xFF34201E),
    info = Color(0xFF80B4C0),
    infoSoft = Color(0xFF172C33),
    infoInk = Color(0xFFB7D4DB),
    warm = Color(0xFFD49A78),
    warmSoft = Color(0xFF33241E),
    warmInk = Color(0xFFEAC0A8),
    highlight = Color(0xFFB5C783),
    highlightStrong = Color(0xFFC4D192),
    highlightInk = Color(0xFF1C2919),
    protein = Color(0xFF8FC6B4),
    proteinDeep = Color(0xFF66A995),
    carbs = Color(0xFFC4D493),
    carbsDeep = Color(0xFF99AD63),
    fat = Color(0xFFE3A17F),
    fatDeep = Color(0xFFB77555),
)

val LightLwColors = LightNeutralColors.copy()

val DarkLwColors = DarkNeutralColors.copy()

val LightClayLwColors = LightNeutralColors.copy(
    accent = Color(0xFF8A4A36),
    accentDeep = Color(0xFF6E3829),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFF4E5DE),
    brandSurface = Color(0xFF6E3829),
    onBrand = Color(0xFFFFFFFF),
)

val DarkClayLwColors = DarkNeutralColors.copy(
    accent = Color(0xFFC58F79),
    accentDeep = Color(0xFFA26F5C),
    onAccent = Color(0xFF24130E),
    accentSoft = Color(0xFF2D201B),
    brandSurface = Color(0xFFC58F79),
    onBrand = Color(0xFF24130E),
)

val LightTealLwColors = LightNeutralColors.copy(
    accent = Color(0xFF176B73),
    accentDeep = Color(0xFF0F545C),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFE1EFF0),
    brandSurface = Color(0xFF0F545C),
    onBrand = Color(0xFFFFFFFF),
)

val DarkTealLwColors = DarkNeutralColors.copy(
    accent = Color(0xFF6DB7BC),
    accentDeep = Color(0xFF4A9AA1),
    onAccent = Color(0xFF071E21),
    accentSoft = Color(0xFF153034),
    brandSurface = Color(0xFF6DB7BC),
    onBrand = Color(0xFF071E21),
)

val LightSageLwColors = LightNeutralColors.copy(
    accent = Color(0xFF4F6B54),
    accentDeep = Color(0xFF3D5542),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFE3ECE2),
    brandSurface = Color(0xFF3D5542),
    onBrand = Color(0xFFFFFFFF),
)

val DarkSageLwColors = DarkNeutralColors.copy(
    accent = Color(0xFF9EBD9E),
    accentDeep = Color(0xFF7F9E80),
    onAccent = Color(0xFF112013),
    accentSoft = Color(0xFF1D2A1F),
    brandSurface = Color(0xFF9EBD9E),
    onBrand = Color(0xFF112013),
)

val LocalLwColors = compositionLocalOf { LightLwColors }

/** 按用户选的强调色与深浅色取色板；中性色、状态色和营养数据色保持同一结构。 */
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
