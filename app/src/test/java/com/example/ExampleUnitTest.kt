package com.example

import com.example.data.BuiltInSounds
import com.example.data.ZenPreferences
import com.example.data.ZenRepository
import com.example.ui.screens.formatClockTime
import com.example.ui.screens.formatDurationSubCaption
import com.example.ui.screens.formatHumanReadableDuration
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `default ritual sounds use Wooden Fish Three Strikes at start and Yinqing at end`() {
        val prefs = ZenPreferences()
        assertEquals(BuiltInSounds.ID_WOODEN_FISH_3, prefs.startBellSoundId)
        assertEquals(BuiltInSounds.ID_YINQING, prefs.endBellSoundId)
    }

    @Test
    fun `formatClockTime formats minutes and multi-hour sessions properly`() {
        assertEquals("20:00", formatClockTime(1200))
        assertEquals("00:09", formatClockTime(9))
        assertEquals("1:05:30", formatClockTime(3930))
        assertEquals("2:00:00", formatClockTime(7200))
    }

    @Test
    fun `formatDurationSubCaption clarifies durations of 60 minutes and above`() {
        assertEquals("分钟", formatDurationSubCaption(45, "分钟"))
        assertEquals("1 小时", formatDurationSubCaption(60, "分钟"))
        assertEquals("1 小时 30 分", formatDurationSubCaption(90, "分钟"))
        assertEquals("2 小时", formatDurationSubCaption(120, "分钟"))
    }

    @Test
    fun `formatHumanReadableDuration formats Chinese short and multi-hour strings`() {
        assertEquals("45 秒", formatHumanReadableDuration(45))
        assertEquals("15 分钟", formatHumanReadableDuration(900))
        assertEquals("1 小时 30 分", formatHumanReadableDuration(5400))
    }

    @Test
    fun `calculateCurrentStreak counts consecutive meditation days`() {
        val dayMs = 86_400_000L
        val baseNow = 1_750_000_000_000L
        val sessions = listOf(
            baseNow - 10_000L,
            baseNow - dayMs,
            baseNow - 2 * dayMs,
            baseNow - 5 * dayMs
        )
        assertEquals(3, ZenRepository.calculateCurrentStreak(sessions, baseNow))
    }
}
