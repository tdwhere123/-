package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ZenPalette(
    val isDark: Boolean,
    val canvas: Color,
    val canvasGlow: Color,
    val rail: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val softFill: Color,
    val softFillPressed: Color,
    val fieldBg: Color,
    val hairlineBorder: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val actionBg: Color,
    val actionFg: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val glassSpecular: Color,
    val error: Color
)

// 1. 宣纸暖白（默认东方温润米白配赭朱砂微点缀）
val EmberPalette = ZenPalette(
    isDark = false,
    canvas = Color(0xFFF6F3EC),
    canvasGlow = Color(0xFFFCFBF7),
    rail = Color(0xFFEEE9DF),
    surface = Color(0xFFFCFBF8),
    surfaceSubtle = Color(0xFFEDE7DC),
    softFill = Color(0x0E241F1A),
    softFillPressed = Color(0x19241F1A),
    fieldBg = Color(0x0B241F1A),
    hairlineBorder = Color(0x162C241B),
    text = Color(0xFF231F1B),
    textMuted = Color(0xFF6A6056),
    accent = Color(0xFF8E4A32),
    accentSoft = Color(0x1C8E4A32),
    actionBg = Color(0xFF25211C),
    actionFg = Color(0xFFFAF7F1),
    glassSurface = Color(0xE6FCFBF8),
    glassBorder = Color(0x162C241B),
    glassSpecular = Color(0xB3FFFFFF),
    error = Color(0xFFB33B33)
)

// 2. 竹青松绿（温润茶白配松烟竹青）
val GrovePalette = ZenPalette(
    isDark = false,
    canvas = Color(0xFFF3F5F0),
    canvasGlow = Color(0xFFFAFCF8),
    rail = Color(0xFFE8ECE4),
    surface = Color(0xFFFAFCFA),
    surfaceSubtle = Color(0xFFE4EAE1),
    softFill = Color(0x0E1B241F),
    softFillPressed = Color(0x191B241F),
    fieldBg = Color(0x0B1B241F),
    hairlineBorder = Color(0x161B2A21),
    text = Color(0xFF1C241F),
    textMuted = Color(0xFF58665D),
    accent = Color(0xFF356852),
    accentSoft = Color(0x1C356852),
    actionBg = Color(0xFF1E2722),
    actionFg = Color(0xFFF6FAF7),
    glassSurface = Color(0xE6FAFCFA),
    glassBorder = Color(0x161B2A21),
    glassSpecular = Color(0xB3FFFFFF),
    error = Color(0xFFB33B33)
)

// 3. 远山青霭（素绢微青配黛蓝）
val OceanPalette = ZenPalette(
    isDark = false,
    canvas = Color(0xFFF3F5F7),
    canvasGlow = Color(0xFFFAFCFE),
    rail = Color(0xFFE8EDF2),
    surface = Color(0xFFFAFCFE),
    surfaceSubtle = Color(0xFFE3EAF0),
    softFill = Color(0x0E1B222A),
    softFillPressed = Color(0x191B222A),
    fieldBg = Color(0x0B1B222A),
    hairlineBorder = Color(0x16182432),
    text = Color(0xFF1B222A),
    textMuted = Color(0xFF586573),
    accent = Color(0xFF3B6184),
    accentSoft = Color(0x1C3B6184),
    actionBg = Color(0xFF1D252E),
    actionFg = Color(0xFFF7F9FC),
    glassSurface = Color(0xE6FAFCFE),
    glassBorder = Color(0x16182432),
    glassSpecular = Color(0xB3FFFFFF),
    error = Color(0xFFB33B33)
)

// 4. 玄墨暗夜（沉静松烟黑配温润竹青）
val PureDarkPalette = ZenPalette(
    isDark = true,
    canvas = Color(0xFF0B0B0A),
    canvasGlow = Color(0xFF141412),
    rail = Color(0xFF060605),
    surface = Color(0xFF131311),
    surfaceSubtle = Color(0xFF1B1B18),
    softFill = Color(0x12EAE6DE),
    softFillPressed = Color(0x1FEAE6DE),
    fieldBg = Color(0x0DEAE6DE),
    hairlineBorder = Color(0x15FFFFFF),
    text = Color(0xFFEAE6DE),
    textMuted = Color(0xFF9D978E),
    accent = Color(0xFF86B89B),
    accentSoft = Color(0x2286B89B),
    actionBg = Color(0xFFEAE6DE),
    actionFg = Color(0xFF151412),
    glassSurface = Color(0xE0151513),
    glassBorder = Color(0x18FFFFFF),
    glassSpecular = Color(0x22FFFFFF),
    error = Color(0xFFE5645E)
)

val LocalZenPalette = staticCompositionLocalOf { EmberPalette }
