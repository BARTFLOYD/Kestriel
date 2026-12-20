package com.kestriel.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * RGB helpers only. Authored colour lives in [Cmyk] / [ThemeWorlds].
 * Roles: 60 dominant · 30 secondary · 10 accent.
 */

fun schemeFromRoles(
    dominant: Color,
    secondary: Color,
    accent: Color,
): ColorScheme {
    val bg = if (dominant.luminance() > 0.35f) dominant.blendToward(Color.Black, 0.72f) else dominant
    val surface = bg.blendToward(secondary, 0.12f).blendToward(Color.White, 0.04f)
    val surfaceVar = bg.blendToward(secondary, 0.22f)
    val onBg = if (bg.luminance() > 0.45f) Color(0xFF121212) else secondary.blendToward(Color.White, 0.15f)
    val onSurface = onBg
    val onVariant = secondary.blendToward(onBg, 0.25f)
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF101010) else Color(0xFFF5F5F5)
    val outline = surfaceVar.blendToward(secondary, 0.35f)

    return darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accent.blendToward(bg, 0.35f),
        onPrimaryContainer = onAccent,
        secondary = secondary,
        onSecondary = if (secondary.luminance() > 0.5f) Color(0xFF101010) else Color(0xFFF0F0F0),
        secondaryContainer = surfaceVar,
        onSecondaryContainer = onSurface,
        tertiary = secondary.blendToward(accent, 0.25f),
        onTertiary = onAccent,
        background = bg,
        onBackground = onBg,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVar,
        onSurfaceVariant = onVariant,
        error = Color(0xFFE07070),
        onError = Color(0xFF1A0000),
        outline = outline,
        outlineVariant = surfaceVar,
    )
}

fun parseHexColor(raw: String?, fallback: Color): Color {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty()) return fallback
    val hex = s.removePrefix("#")
    return try {
        when (hex.length) {
            6, 8 -> Color(android.graphics.Color.parseColor("#$hex"))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

fun Color.toHexArgb(): String {
    val r = (red * 255).toInt().coerceIn(0, 255)
    val g = (green * 255).toInt().coerceIn(0, 255)
    val b = (blue * 255).toInt().coerceIn(0, 255)
    return String.format("#%02X%02X%02X", r, g, b)
}

private fun Color.blendToward(other: Color, t: Float): Color {
    val x = t.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * x,
        green = green + (other.green - green) * x,
        blue = blue + (other.blue - blue) * x,
        alpha = alpha + (other.alpha - alpha) * x,
    )
}

// Convenience aliases from CMYK worlds (for defaults / legacy)
val EggBloodColors: ColorScheme get() = ThemeWorlds.egg.toScheme()
val LamboGoldColors: ColorScheme get() = ThemeWorlds.lambo.toScheme()
val NavyDeep: Color get() = ThemeWorlds.egg.dominant.toColor()
val EggShell: Color get() = ThemeWorlds.egg.secondary.toColor()
val BloodRed: Color get() = ThemeWorlds.egg.accent.toColor()
val GoldShine: Color get() = ThemeWorlds.lambo.accent.toColor()
val LamboBlack: Color get() = ThemeWorlds.lambo.dominant.toColor()
val Ember: Color get() = GoldShine
val Bone: Color get() = EggShell
val Ink: Color get() = LamboBlack
val SurfaceDark: Color get() = ThemeWorlds.lambo.dominant.toColor()
val Danger: Color get() = BloodRed
