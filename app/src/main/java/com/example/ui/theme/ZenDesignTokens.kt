package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Unified Spatial Grid (8pt / 4pt harmonic rhythm).
 * Every screen, top bar, sheet, and calendar aligns to a single 24.dp outer plumb line.
 */
object ZenSpacing {
    val pageHorizontal = 24.dp
    val maxContentWidth = 540.dp
    val topBarHeight = 56.dp

    val sectionGap = 26.dp
    val groupGap = 16.dp
    val itemGap = 8.dp
    val microGap = 4.dp
}

/**
 * Concentric Curvature Ladder (outerRadius ≈ innerRadius + padding).
 * Sheet 26dp -> Surface Card 18dp -> Recessed Tray 14dp -> Soft Field 12dp -> Pill 999dp.
 */
object ZenRadius {
    val sheetTop = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    val card = RoundedCornerShape(18.dp)
    val tray = RoundedCornerShape(14.dp)
    val field = RoundedCornerShape(12.dp)
    val micro = RoundedCornerShape(8.dp)
    val pill = CircleShape
}
