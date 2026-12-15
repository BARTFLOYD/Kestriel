package com.kestriel.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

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

val KestrielDarkColors = darkColorScheme(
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

val KestrielLightColors = lightColorScheme(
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
