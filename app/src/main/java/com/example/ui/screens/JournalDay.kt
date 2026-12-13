package com.example.ui.screens

import java.io.Serializable
import java.util.Calendar
import java.util.GregorianCalendar

/** A civil date, not a UTC instant. The native picker and the journal both use zero-based months. */
internal data class DayKey(val year: Int, val monthZero: Int, val day: Int) :
    Comparable<DayKey>, Serializable {

    // Don't let Calendar leniency roll Jan 31 forward into March.
    fun shiftMonth(amount: Int): DayKey {
        val first = GregorianCalendar(year, monthZero, 1, 12, 0).apply { add(Calendar.MONTH, amount) }
        return from(first).copy(day = day.coerceAtMost(first.getActualMaximum(Calendar.DAY_OF_MONTH)))
    }

    override fun compareTo(other: DayKey) =
        compareValuesBy(this, other, DayKey::year, DayKey::monthZero, DayKey::day)

    companion object {
        fun from(calendar: Calendar) = DayKey(
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }
}
