package com.kestriel.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration

/**
 * Compact / Medium / Expanded from current configuration width.
 * Tablet is the primary device; Expanded unlocks denser chrome and dual panes later.
 *
 * Uses configuration dp so we avoid Activity dependency in pure composables.
 * When multi-pane lands, prefer Activity-level
 * `androidx.compose.material3.windowsizeclass.calculateWindowSizeClass`.
 */
enum class KestrielWidthClass {
    Compact,  // < 600dp phones
    Medium,   // 600–839dp foldables / portrait tablets
    Expanded, // ≥ 840dp landscape tablets / desktop
}

@Composable
fun rememberKestrielWidthClass(): KestrielWidthClass {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return remember(widthDp) {
        when {
            widthDp < 600 -> KestrielWidthClass.Compact
            widthDp < 840 -> KestrielWidthClass.Medium
            else -> KestrielWidthClass.Expanded
        }
    }
}
