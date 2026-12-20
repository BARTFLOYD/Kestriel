package com.kestriel.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * themeMode ids match [ThemeWorlds] plus "custom".
 * Custom uses CMYK strings in color60/30/10 as "c,m,y,k" (0–100 preferred).
 * Hex #RRGGBB still accepted for custom.
 */
@Composable
fun KestrielTheme(
    themeMode: String = "lambo",
    color60: String = "",
    color30: String = "",
    color10: String = "",
    content: @Composable () -> Unit,
) {
    val scheme = when {
        themeMode == "custom" -> {
            val d = resolveRole(color60, ThemeWorlds.egg.dominant)
            val s = resolveRole(color30, ThemeWorlds.egg.secondary)
            val a = resolveRole(color10, ThemeWorlds.egg.accent)
            schemeFromRoles(d, s, a)
        }
        themeMode == "light" -> ThemeWorlds.egg.toScheme()
        ThemeWorlds.byId(themeMode) != null -> ThemeWorlds.byId(themeMode)!!.toScheme()
        themeMode in setOf("dark", "system") -> ThemeWorlds.lambo.toScheme()
        else -> ThemeWorlds.lambo.toScheme()
    }
    CompositionLocalProvider(LocalKestrielSpacing provides KestrielSpacing()) {
        MaterialTheme(
            colorScheme = scheme,
            typography = KestrielTypography,
            shapes = KestrielShapes,
            content = content,
        )
    }
}

private fun resolveRole(raw: String, fallback: Cmyk): androidx.compose.ui.graphics.Color {
    val t = raw.trim()
    if (t.startsWith("#")) return parseHexColor(t, fallback.toColor())
    if (t.contains(',')) return Cmyk.parse(t, fallback).toColor()
    return fallback.toColor()
}

object CustomThemeDefaults {
    private fun cmyk100(c: Cmyk): String =
        listOf(c.c, c.m, c.y, c.k).joinToString(",") { v -> (v * 100f).toInt().toString() }

    val color60: String = cmyk100(ThemeWorlds.egg.dominant)
    val color30: String = cmyk100(ThemeWorlds.egg.secondary)
    val color10: String = cmyk100(ThemeWorlds.egg.accent)
}
