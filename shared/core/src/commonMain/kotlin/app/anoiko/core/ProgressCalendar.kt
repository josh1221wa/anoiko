// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlinx.datetime.DatePeriod
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

enum class DayState { NONE, HELD, RELAPSED, TODAY, FUTURE }

data class CalendarDay(val date: LocalDate, val state: DayState)

/** The Progress calendar (spec/data-model.md, "Progress calendar"). Driven by resets only. */
object ProgressCalendar {
    /** Every day of [month] (1–12) in [year], in the device's current [zone]. */
    fun month(events: List<Event>, year: Int, month: Int, zone: TimeZone, now: Instant): List<CalendarDay> {
        val first = LocalDate(year, month, 1)
        val nextMonth = first.plus(DatePeriod(months = 1))
        val days = generateSequence(first) { it.plus(DatePeriod(days = 1)) }.takeWhile { it < nextMonth }

        val boundaries = Streaks.boundaries(events)
        val today = now.toLocalDateTime(zone).date
        val startDate = boundaries.firstOrNull()?.toLocalDateTime(zone)?.date
        val relapseDates = boundaries.drop(1).map { it.toLocalDateTime(zone).date }.toSet()

        return days.map { date ->
            val state = when {
                date in relapseDates -> DayState.RELAPSED
                date == today -> DayState.TODAY
                date > today -> DayState.FUTURE
                startDate == null || date < startDate -> DayState.NONE
                else -> DayState.HELD
            }
            CalendarDay(date, state)
        }.toList()
    }
}
