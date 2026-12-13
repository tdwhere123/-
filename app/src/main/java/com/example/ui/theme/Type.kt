package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * East-Asian Literati Zen Typography (`东方书卷与雕塑数字字体体系`):
 * 1. `ZenSerifFamily` (`FontFamily.Serif` / Android CJK Songti 宋体):
 *    Gives Chinese titles, top navigation (`静坐` · `记录`), Buddhist observances,
 *    ceremony titles (`止静圆满`), and reflection notes authentic literati warmth and poise.
 * 2. `ZenNumeralFamily` (Bundled `Outfit` variable font, Light/Normal):
 *    Clean, open geometric bowls that echo the Zen Ensō circle with strict `"tnum"` alignment.
 * 3. `ZenSansFamily` (Bundled `Plus Jakarta Sans` + CJK Sans fallback):
 *    Airy, unobtrusive secondary UI labels and controls with generous breathing tracking.
 */
val ZenNumeralFamily = FontFamily(
    Font(R.font.outfit, FontWeight.Light),
    Font(R.font.outfit, FontWeight.Normal),
    Font(R.font.outfit, FontWeight.Medium)
)

val ZenSerifFamily = FontFamily.Serif

val ZenSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium)
)

val ZenEditorialNumeralFamily = FontFamily(
    Font(R.font.cormorant_garamond, FontWeight.Normal)
)

val Typography = Typography(
    // Tier 0 · Sculptural Enso Numerals (64sp / 54sp, airy Light weight, open round curves)
    displayLarge = TextStyle(
        fontFamily = ZenNumeralFamily,
        fontWeight = FontWeight.Light,
        fontSize = 64.sp,
        lineHeight = 70.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = ZenNumeralFamily,
        fontWeight = FontWeight.Light,
        fontSize = 54.sp,
        lineHeight = 60.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum"
    ),
    // Tier 1 · Metric & Ceremony Display Numerals/Titles
    headlineMedium = TextStyle(
        fontFamily = ZenNumeralFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    // Tier 2 · Literati Songti Titles (`静坐` / `记录` / Month Header / Sheet Title)
    titleLarge = TextStyle(
        fontFamily = ZenSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        letterSpacing = 2.0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = ZenSerifFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.8.sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontFamily = ZenSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.6.sp,
        fontFeatureSettings = "tnum"
    ),
    // Tier 3 · Journal Note Reading & Clean UI Rows
    bodyLarge = TextStyle(
        fontFamily = ZenSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.4.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = ZenSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.3.sp,
        fontFeatureSettings = "tnum"
    ),
    // Tier 4 · Quiet Captions, Ritual Summary & Buddhist Date Line
    bodySmall = TextStyle(
        fontFamily = ZenSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum"
    ),
    // Tier 5 · Poised Action Pill & Calendar Micro Labels
    labelLarge = TextStyle(
        fontFamily = ZenSerifFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        letterSpacing = 2.2.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = ZenSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum"
    )
)
