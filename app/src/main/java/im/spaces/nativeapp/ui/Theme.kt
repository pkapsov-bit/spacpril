package im.spaces.nativeapp.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Палитра Spaces Native. Светлая — чистая, с мягким голубым фоном; тёмная — глубокий графит (OLED-friendly). */
object Palette {
    val Brand = Color(0xFF3B6EF5)
    val BrandDeep = Color(0xFF2448B8)
    val Accent = Color(0xFF14B8A6)
    val Danger = Color(0xFFE5484D)
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF3B6EF5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF0B2A78),
    secondary = Color(0xFF14B8A6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F5F0),
    onSecondaryContainer = Color(0xFF053F38),
    tertiary = Color(0xFF8B5CF6),
    background = Color(0xFFF5F7FC),
    onBackground = Color(0xFF12151C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF12151C),
    surfaceVariant = Color(0xFFE9EDF6),
    onSurfaceVariant = Color(0xFF5A6275),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0F3FA),
    outline = Color(0xFFB8C0D2),
    outlineVariant = Color(0xFFE1E6F1),
    error = Color(0xFFE5484D),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AA9FF),
    onPrimary = Color(0xFF0A1B52),
    primaryContainer = Color(0xFF24396F),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFF4FD8C6),
    onSecondary = Color(0xFF00201C),
    secondaryContainer = Color(0xFF12453F),
    onSecondaryContainer = Color(0xFFBFF3EC),
    tertiary = Color(0xFFB69CFF),
    background = Color(0xFF0C0F14),
    onBackground = Color(0xFFE7EAF2),
    surface = Color(0xFF141922),
    onSurface = Color(0xFFE7EAF2),
    surfaceVariant = Color(0xFF1F2632),
    onSurfaceVariant = Color(0xFF9CA6BA),
    surfaceContainer = Color(0xFF171C26),
    surfaceContainerHigh = Color(0xFF1E2430),
    outline = Color(0xFF4A5367),
    outlineVariant = Color(0xFF262D3B),
    error = Color(0xFFFF7A80),
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 11.sp, letterSpacing = 0.2.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SpacesTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
