package com.kestriel.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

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
            colorScheme = if (darkTheme) KestrielDarkColors else KestrielLightColors,
            typography = KestrielTypography,
            shapes = KestrielShapes,
            content = content,
        )
    }
}
