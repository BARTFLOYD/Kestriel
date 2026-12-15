package com.kestriel.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class KestrielSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val screen: Dp = 20.dp,
    val minTouch: Dp = 48.dp,
    /** Inline progress / secondary icons */
    val iconSm: Dp = 22.dp,
    val stroke: Dp = 2.dp,
    /** Theater stage minimum height on phones; tablets use fraction instead */
    val playerMin: Dp = 220.dp,
)

val LocalKestrielSpacing = staticCompositionLocalOf { KestrielSpacing() }

val MaterialTheme.spacing: KestrielSpacing
    @Composable get() = LocalKestrielSpacing.current
