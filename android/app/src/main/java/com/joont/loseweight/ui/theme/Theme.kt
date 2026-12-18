package com.joont.loseweight.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// 与 M0 原型 design/tokens.css 对齐的暖纸、松针绿视觉变量。
val Bg = Color(0xFFEEF2E9)
val BgDeep = Color(0xFFE4EADF)
val Paper = Color(0xFFFFFDF7)
val SurfaceSoft = Color(0xFFF7F6EE)
val SurfaceSink = Color(0xFFEDF1E7)
val Ink = Color(0xFF16261F)
val InkSoft = Color(0xFF34463D)
val Muted = Color(0xFF65756C)
val Faint = Color(0xFF8C9991)
val Line = Color(0xFFDCE4D9)
val Hairline = Color(0x1A1B3A2D)

val Green950 = Color(0xFF0E2E25)
val Green900 = Color(0xFF143E33)
val Green800 = Color(0xFF1B5041)
val Green700 = Color(0xFF236654)
val Green600 = Color(0xFF32806B)
val Green100 = Color(0xFFDCEBE1)
val Green50 = Color(0xFFEAF3EC)
val Lime = Color(0xFFD8E8AB)
val LimeStrong = Color(0xFFC5DD88)
val LimeInk = Color(0xFF263D22)

val Apricot = Color(0xFFEF9368)
val ApricotStrong = Color(0xFFE47E50)
val ApricotSoft = Color(0xFFFBE6D7)
val ApricotInk = Color(0xFF8A4426)
val Mist = Color(0xFFDBE8EA)
val MistStrong = Color(0xFF9DC3C8)
val MistInk = Color(0xFF2E5960)
val Butter = Color(0xFFF4E7B8)
val ButterInk = Color(0xFF6B531C)
val Warning = Color(0xFFA8751F)
val Danger = Color(0xFFB64A3D)
val DangerSoft = Color(0xFFFBEBE7)

val Protein = Color(0xFF6FB39C)
val ProteinDeep = Color(0xFF2F725F)
val Carbs = Color(0xFFB9CF82)
val CarbsDeep = Color(0xFF637D2E)
val Fat = Color(0xFFEF9B72)
val FatDeep = Color(0xFFA35632)

// 语义别名，供页面表达保持在同一套色彩里。
val Pine = Green700
val PineDeep = Green950
val Leaf = Green600
val Sage = Green100
val Cream = Bg
val Clay = FatDeep
val Sun = Color(0xFFF5D887)
val CardShadow = Color(0x1F234235)

val DisplayFont = FontFamily.Serif
val UiFont = FontFamily.SansSerif

// 原生控件尺寸与形状：普通交互用明确圆角，胶囊留给标签、选择 chip 与悬浮底部导航。
object Dimens {
    val TouchMin = 48.dp
    val Icon = 24.dp
    val ButtonHeight = 52.dp
    val CompactHeight = 36.dp
    val ActionIcon = 20.dp
    val IconButton = 48.dp
    val FloatingNavHeight = 56.dp
    val FloatingNavBottomGap = 14.dp
    val FloatingNavSideInset = 36.dp
    val FloatingNavPlusOverhang = 8.dp
    val FloatingNavPlusSize = 48.dp
    val FloatingNavQuickMenuGap = 10.dp
    val FloatingNavQuickMenuBottom = FloatingNavHeight + FloatingNavBottomGap + FloatingNavPlusOverhang + FloatingNavQuickMenuGap
    val FloatingNavClearance = FloatingNavHeight + FloatingNavBottomGap + FloatingNavPlusOverhang + 32.dp
}

object AppShapes {
    val Control = RoundedCornerShape(12.dp)
    val Compact = RoundedCornerShape(9.dp)
    val FloatingNav = RoundedCornerShape(18.dp)
    val FloatingNavIndicator = RoundedCornerShape(12.dp)
}

private val colors = lightColorScheme(
    primary = Green700,
    onPrimary = Color.White,
    primaryContainer = Green100,
    onPrimaryContainer = Green950,
    secondary = ApricotStrong,
    onSecondary = Color.White,
    secondaryContainer = ApricotSoft,
    onSecondaryContainer = ApricotInk,
    tertiary = MistInk,
    onTertiary = Color.White,
    tertiaryContainer = Mist,
    onTertiaryContainer = MistInk,
    background = Bg,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = SurfaceSink,
    onSurfaceVariant = Muted,
    outline = Line,
    outlineVariant = Hairline,
    error = Danger,
    onError = Color.White,
    errorContainer = DangerSoft,
    onErrorContainer = Danger,
    surfaceContainer = Paper,
    surfaceContainerLow = SurfaceSoft,
    surfaceContainerHigh = Paper,
)

private val typography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFont, fontSize = 44.sp, lineHeight = 54.sp,
        fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFont, fontSize = 34.sp, lineHeight = 44.sp,
        fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFont, fontSize = 27.sp, lineHeight = 36.sp,
        fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = UiFont, fontSize = 20.sp, lineHeight = 28.sp,
        fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = UiFont, fontSize = 16.sp, lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontFamily = UiFont, fontSize = 15.sp, lineHeight = 25.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontFamily = UiFont, fontSize = 14.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontFamily = UiFont, fontSize = 12.sp, lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontFamily = UiFont, fontSize = 15.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = UiFont, fontSize = 13.sp, lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontFamily = UiFont, fontSize = 12.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp,
    ),
)

@Composable
fun LoseWeightTheme(content: @Composable () -> Unit) {
    // M0 只确认了浅色暖纸视觉；不强行把浅色图表反相成高对比深色。
    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(18.dp),
            extraLarge = RoundedCornerShape(22.dp),
        ),
        content = content,
    )
}
