package com.kestriel.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt

/**
 * Source-of-truth colour model for Kestriel themes.
 * UI still renders sRGB; every preset is authored in CMYK then converted once.
 *
 * Components are 0f..1f (not 0–100).
 */
data class Cmyk(
    val c: Float,
    val m: Float,
    val y: Float,
    val k: Float,
) {
    init {
        require(c in 0f..1f && m in 0f..1f && y in 0f..1f && k in 0f..1f) {
            "CMYK components must be 0..1"
        }
    }

    fun toColor(): Color {
        val r = ((1f - c) * (1f - k)).coerceIn(0f, 1f)
        val g = ((1f - m) * (1f - k)).coerceIn(0f, 1f)
        val b = ((1f - y) * (1f - k)).coerceIn(0f, 1f)
        return Color(red = r, green = g, blue = b)
    }

    /** Print-style string: C M Y K as 0–100. */
    fun toLabel(): String {
        fun p(v: Float) = (v * 100f).roundToInt()
        return "C${p(c)} M${p(m)} Y${p(y)} K${p(k)}"
    }

    companion object {
        fun fromRgb(color: Color): Cmyk {
            val r = color.red
            val g = color.green
            val b = color.blue
            val k = 1f - maxOf(r, g, b)
            if (k >= 0.999f) return Cmyk(0f, 0f, 0f, 1f)
            val c = (1f - r - k) / (1f - k)
            val m = (1f - g - k) / (1f - k)
            val y = (1f - b - k) / (1f - k)
            return Cmyk(
                c.coerceIn(0f, 1f),
                m.coerceIn(0f, 1f),
                y.coerceIn(0f, 1f),
                k.coerceIn(0f, 1f),
            )
        }

        /** Parse "c,m,y,k" with 0–100 or 0–1 values. */
        fun parse(raw: String?, fallback: Cmyk): Cmyk {
            val parts = raw?.split(',')?.map { it.trim() } ?: return fallback
            if (parts.size != 4) return fallback
            return try {
                val nums = parts.map { it.toFloat() }
                val scale = if (nums.any { it > 1.01f }) 100f else 1f
                Cmyk(
                    (nums[0] / scale).coerceIn(0f, 1f),
                    (nums[1] / scale).coerceIn(0f, 1f),
                    (nums[2] / scale).coerceIn(0f, 1f),
                    (nums[3] / scale).coerceIn(0f, 1f),
                )
            } catch (_: Exception) {
                fallback
            }
        }
    }
}

/** One theme world: three CMYK roles at 60 / 30 / 10. */
data class ThemeWorld(
    val id: String,
    val label: String,
    val dominant: Cmyk,
    val secondary: Cmyk,
    val accent: Cmyk,
) {
    fun toScheme() = schemeFromRoles(
        dominant = dominant.toColor(),
        secondary = secondary.toColor(),
        accent = accent.toColor(),
    )
}

object ThemeWorlds {
    /** Egg: Navy 60 · Egg shell 30 · Blood 10 */
    val egg = ThemeWorld(
        id = "egg",
        label = "Egg",
        dominant = Cmyk(0.75f, 0.55f, 0.20f, 0.72f),
        secondary = Cmyk(0.02f, 0.06f, 0.18f, 0.04f),
        accent = Cmyk(0.05f, 0.95f, 0.80f, 0.25f),
    )

    /** Lambo: Charcoal 60 · Chrome 30 · Gold 10 */
    val lambo = ThemeWorld(
        id = "lambo",
        label = "Lambo",
        dominant = Cmyk(0.05f, 0.05f, 0.05f, 0.92f),
        secondary = Cmyk(0.08f, 0.05f, 0.02f, 0.12f),
        accent = Cmyk(0.05f, 0.18f, 0.85f, 0.12f),
    )

    /** Combo 1: Obsidian / Ice / Ember */
    val obsidian = ThemeWorld(
        id = "obsidian",
        label = "Obsidian",
        dominant = Cmyk(0.55f, 0.45f, 0.35f, 0.85f),
        secondary = Cmyk(0.18f, 0.08f, 0.05f, 0.10f),
        accent = Cmyk(0.00f, 0.65f, 0.95f, 0.05f),
    )

    /** Combo 2: Forest / Mist / Amber */
    val forest = ThemeWorld(
        id = "forest",
        label = "Forest",
        dominant = Cmyk(0.70f, 0.30f, 0.55f, 0.78f),
        secondary = Cmyk(0.12f, 0.05f, 0.15f, 0.12f),
        accent = Cmyk(0.05f, 0.25f, 0.90f, 0.08f),
    )

    val all: List<ThemeWorld> = listOf(egg, lambo, obsidian, forest)

    fun byId(id: String): ThemeWorld? = all.firstOrNull { it.id == id }
}
