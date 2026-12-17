package com.jianfei.app.ui.theme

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

// 暖纸中性底、墨色文字、松针绿点睛；高饱和模板色与旧别名已移除，见 docs/前端视觉规范.md。
val Bg = Color(0xFFF2EEE5)
val BgDeep = Color(0xFFE9E3D6)
val Paper = Color(0xFFFFFCF6)
val SurfaceSoft = Color(0xFFF8F4EA)
val SurfaceSink = Color(0xFFEDE7DA)
val Ink = Color(0xFF1D2621)
val InkSoft = Color(0xFF35413A)
val Muted = Color(0xFF59645D)
val Faint = Color(0xFF6E7871)
val Line = Color(0xFFD8D0C1)
val Hairline = Color(0x1F2B2823)

val Green950 = Color(0xFF12362C)
val Green900 = Color(0xFF194034)
val Green800 = Color(0xFF1F5141)
val Green700 = Color(0xFF276451)
val Green600 = Color(0xFF3D7B66)
val Green100 = Color(0xFFDCE6DC)
val Green50 = Color(0xFFECF0E8)
val ApricotSoft = Color(0xFFF4E4D6)
val ApricotInk = Color(0xFF85452B)
// 图表里的历史称重读数用低饱和的赭褐，不与松针绿均线抢主次。
val Tawny = Color(0xFF8C6A4E)
val Danger = Color(0xFFA64035)
val DangerSoft = Color(0xFFF6E3DC)
// 仅用于同意页那只静态陶碗的谷物与高光，不用于界面装饰或数据着色。
val Grain = Color(0xFFE7C87A)
val CardShadow = Color(0x18212822)

val UiFont = FontFamily.SansSerif
// 大标题也用无衬线字：不使用杂志刊头、手写体或情感化衬线来制造“质感”。
val DisplayFont = UiFont

// 圆角服务内容层级：控件 12dp、紧凑按钮 8dp、卡片 16dp、大面板 18dp。
object Dimens {
    val TouchMin = 48.dp
    val Icon = 24.dp
    val ButtonHeight = 50.dp
    val CompactHeight = 36.dp
    val ActionIcon = 20.dp
    val IconButton = 48.dp
}

object AppShapes {
    val Control = RoundedCornerShape(12.dp)
    val Compact = RoundedCornerShape(8.dp)
    val Card = RoundedCornerShape(16.dp)
    val Panel = RoundedCornerShape(18.dp)
    val Small = RoundedCornerShape(6.dp)
}

private val colors = lightColorScheme(
    primary = Green800,
    onPrimary = Color.White,
    primaryContainer = Green100,
    onPrimaryContainer = Green950,
    secondary = Tawny,
    onSecondary = Color.White,
    secondaryContainer = ApricotSoft,
    onSecondaryContainer = ApricotInk,
    tertiary = Green700,
    onTertiary = Color.White,
    tertiaryContainer = Green100,
    onTertiaryContainer = Green900,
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
        fontFamily = DisplayFont, fontSize = 36.sp, lineHeight = 46.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = UiFont, fontSize = 29.sp, lineHeight = 36.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = UiFont, fontSize = 23.sp, lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = UiFont, fontSize = 19.sp, lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = UiFont, fontSize = 16.sp, lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontFamily = UiFont, fontSize = 16.sp, lineHeight = 25.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontFamily = UiFont, fontSize = 14.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontFamily = UiFont, fontSize = 13.sp, lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontFamily = UiFont, fontSize = 15.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = UiFont, fontSize = 13.sp, lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontFamily = UiFont, fontSize = 12.sp, lineHeight = 18.sp,
        fontWeight = FontWeight.Medium, letterSpacing = 0.sp,
    ),
)

@Composable
fun JianfeiTheme(content: @Composable () -> Unit) {
    // 只提供浅色暖纸主题；不把真实饮食数据反相成高对比深色模板。
    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp),
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(18.dp),
            extraLarge = RoundedCornerShape(22.dp),
        ),
        content = content,
    )
}
