package com.example.ui.theme

import androidx.compose.ui.graphics.Color

val ObsidianBg = Color(0xFF080F1F)
val ObsidianSurface = Color(0xFF0F172A)
val ObsidianCard = Color(0xFF162038)
val ObsidianCardElevated = Color(0xFF1E293B)
val ObsidianOutline = Color(0xFF2D3B55)

val ElectricCyan = Color(0xFF00E5FF)
val NeonViolet = Color(0xFFA855F7)
val CyberCoral = Color(0xFFFF5E7E)
val PulseEmerald = Color(0xFF10B981)
val SolarAmber = Color(0xFFF59E0B)

val LightBg = Color(0xFFF4F7FC)
val LightSurface = Color(0xFFFFFFFF)
val LightCard = Color(0xFFEAF0FA)
val LightOutline = Color(0xFFCBD5E1)
val DeepIndigo = Color(0xFF0F172A)
val CyanDeep = Color(0xFF008394)
val VioletDeep = Color(0xFF7E22CE)
val CoralDeep = Color(0xFFE11D48)

val BotAccentPalette = listOf(
    "#00E5FF",
    "#A855F7",
    "#FF5E7E",
    "#10B981",
    "#F59E0B",
    "#38BDF8",
    "#F472B6",
    "#818CF8",
    "#34D399",
    "#FB7185"
)

fun parseHexColor(hex: String, fallback: Color = ElectricCyan): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
