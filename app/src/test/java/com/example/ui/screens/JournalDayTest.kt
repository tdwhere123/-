package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone
import java.util.TreeSet

class JournalDayTest {
    @Test
    fun `month paging clamps without skipping a short month`() {
        assertEquals(DayKey(2024, 1, 29), DayKey(2024, 0, 31).shiftMonth(1))
        assertEquals(DayKey(2025, 1, 28), DayKey(2025, 2, 31).shiftMonth(-1))
        assertEquals(DayKey(2025, 0, 7), DayKey(2024, 11, 7).shiftMonth(1))
        assertEquals(DayKey(2024, 11, 7), DayKey(2025, 0, 7).shiftMonth(-1))
    }

    @Test
    fun `record jumps skip empty months and do not match the selected day`() {
        val old = DayKey(2023, 11, 31)
        val recent = DayKey(2025, 6, 5)
        val records = TreeSet(listOf(recent, old, recent))
        assertEquals(old, records.lower(DayKey(2024, 0, 1)))
        assertEquals(recent, records.higher(old))
        assertEquals(old, records.lower(recent))
        assertNull(records.lower(old))
        assertNull(records.higher(recent))
    }

    @Test
    fun `a record near midnight belongs to its local day, not the UTC day`() {
        val local = GregorianCalendar(TimeZone.getTimeZone("Asia/Shanghai")).apply {
            clear()
            set(2024, Calendar.MARCH, 1, 0, 5)
        }
        val utc = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply { timeInMillis = local.timeInMillis }
        assertEquals(DayKey(2024, 2, 1), DayKey.from(local))
        assertEquals(DayKey(2024, 1, 29), DayKey.from(utc))
    }
}
