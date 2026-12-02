package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Core Obsidian Dark Financial Terminal Palette
val ObsidianCanvas = Color(0xFF0B0E14)
val ObsidianSurface = Color(0xFF131722)
val ObsidianSurfaceElevated = Color(0xFF1E222D)
val ObsidianBorder = Color(0xFF2A2E39)
val ObsidianGrid = Color(0xFF1C202B)
val ObsidianTextPrimary = Color(0xFFD1D4DC)
val ObsidianTextSecondary = Color(0xFF787B86)

// Crisp Daylight Financial Terminal Palette
val DaylightCanvas = Color(0xFFF4F6FA)
val DaylightSurface = Color(0xFFFFFFFF)
val DaylightSurfaceElevated = Color(0xFFEBEFF7)
val DaylightBorder = Color(0xFFDCE1EC)
val DaylightGrid = Color(0xFFECEFF6)
val DaylightTextPrimary = Color(0xFF131722)
val DaylightTextSecondary = Color(0xFF6A6D78)

// Shared Institutional Accents
val TerminalBlue = Color(0xFF2962FF)
val TerminalBlueSoft = Color(0xFF3B82F6)
val BullEmerald = Color(0xFF00D084)
val BullEmeraldLight = Color(0xFF089981)
val BearCrimson = Color(0xFFF23645)
val AmberAlert = Color(0xFFFF9800)
val CyanSignal = Color(0xFF00BCD4)
val VioletSignal = Color(0xFFAB47BC)

@Immutable
data class MarketColors(
    val canvasBackground: Color,
    val panelSurface: Color,
    val panelElevated: Color,
    val border: Color,
    val gridLine: Color,
    val crosshair: Color,
    val bull: Color,
    val bullAlpha: Color,
    val bear: Color,
    val bearAlpha: Color,
    val accent: Color,
    val warning: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val isDark: Boolean
)

val DarkMarketColors = MarketColors(
    canvasBackground = ObsidianCanvas,
    panelSurface = ObsidianSurface,
    panelElevated = ObsidianSurfaceElevated,
    border = ObsidianBorder,
    gridLine = ObsidianGrid,
    crosshair = Color(0xFF9598A1),
    bull = BullEmerald,
    bullAlpha = BullEmerald.copy(alpha = 0.22f),
    bear = BearCrimson,
    bearAlpha = BearCrimson.copy(alpha = 0.22f),
    accent = TerminalBlue,
    warning = AmberAlert,
    textPrimary = ObsidianTextPrimary,
    textSecondary = ObsidianTextSecondary,
    isDark = true
)

val LightMarketColors = MarketColors(
    canvasBackground = DaylightCanvas,
    panelSurface = DaylightSurface,
    panelElevated = DaylightSurfaceElevated,
    border = DaylightBorder,
    gridLine = DaylightGrid,
    crosshair = Color(0xFF5D606B),
    bull = BullEmeraldLight,
    bullAlpha = BullEmeraldLight.copy(alpha = 0.18f),
    bear = BearCrimson,
    bearAlpha = BearCrimson.copy(alpha = 0.18f),
    accent = TerminalBlue,
    warning = AmberAlert,
    textPrimary = DaylightTextPrimary,
    textSecondary = DaylightTextSecondary,
    isDark = false
)

val LocalMarketColors = staticCompositionLocalOf { DarkMarketColors }
