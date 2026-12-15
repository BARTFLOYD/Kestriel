package com.kestriel.util

import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

object Format {
    fun bytes(value: Long): String {
        if (value < 0) return "—"
        if (value < 1024) return "$value B"
        val exp = (ln(value.toDouble()) / ln(1024.0)).toInt().coerceAtMost(4)
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val v = value / 1024.0.pow(exp.toDouble())
        return String.format(Locale.US, "%.1f %s", v, units[exp])
    }

    fun durationMs(ms: Long): String {
        if (ms <= 0) return "0:00"
        val totalSec = ms / 1000
        val m = totalSec / 60
        val s = totalSec % 60
        val h = m / 60
        val mm = m % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, mm, s)
        else String.format(Locale.US, "%d:%02d", mm, s)
    }
}
