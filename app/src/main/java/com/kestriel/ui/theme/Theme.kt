package com.kestriel.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kestriel.R

val Ember = Color(0xFFC4893A)
val Bone = Color(0xFFECEAE6)
val Ink = Color(0xFF0C0D0F)
val SurfaceDark = Color(0xFF16181C)
val SurfaceLight = Color(0xFFF6F1E7)
val MutedDark = Color(0xFF9AADBF)
val MutedLight = Color(0xFF5A6B7A)
val LineDark = Color(0xFF2A2C30)
val LineLight = Color(0xFFD4CFC4)
val Danger = Color(0xFFC45C4A)

private val DarkColors = darkColorScheme(
    primary = Ember,
    onPrimary = Ink,
    background = Ink,
    onBackground = Bone,
    surface = SurfaceDark,
    onSurface = Bone,
    surfaceVariant = Color(0xFF1E2126),
    onSurfaceVariant = MutedDark,
    secondary = MutedDark,
    onSecondary = Ink,
    error = Danger,
    onError = Bone,
    outline = LineDark,
)

private val LightColors = lightColorScheme(
    primary = Ember,
    onPrimary = Bone,
    background = Bone,
    onBackground = Ink,
    surface = SurfaceLight,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE8E2D6),
    onSurfaceVariant = MutedLight,
    secondary = MutedLight,
    onSecondary = Bone,
    error = Danger,
    onError = Bone,
    outline = LineLight,
)

/** Display: Fraunces. Body/UI: Source Sans 3. */
private val Fraunces = FontFamily(Font(R.font.fraunces_semibold, FontWeight.SemiBold))
private val SourceSans = FontFamily(
    Font(R.font.source_sans3_regular, FontWeight.Normal),
    Font(R.font.source_sans3_medium, FontWeight.Medium),
    Font(R.font.source_sans3_semibold, FontWeight.SemiBold),
)

private val KestrielTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = Fraunces,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.02).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = Fraunces,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.015).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = SourceSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = SourceSans,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = SourceSans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = SourceSans,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = SourceSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = SourceSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = SourceSans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = SourceSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = SourceSans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

private val KestrielShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Immutable
data class KestrielSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val screen: Dp = 16.dp,
    val minTouch: Dp = 48.dp,
)

val LocalKestrielSpacing = staticCompositionLocalOf { KestrielSpacing() }

val MaterialTheme.spacing: KestrielSpacing
    @Composable get() = LocalKestrielSpacing.current

@Composable
fun KestrielTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    CompositionLocalProvider(LocalKestrielSpacing provides KestrielSpacing()) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = KestrielTypography,
            shapes = KestrielShapes,
            content = content,
        )
    }
}
