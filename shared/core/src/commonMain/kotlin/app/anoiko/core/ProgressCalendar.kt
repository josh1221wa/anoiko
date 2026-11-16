// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

enum class DayState { NONE, HELD, RELAPSED, TODAY, FUTURE }

data class CalendarDay(val date: LocalDate, val state: DayState)

/** What tapping a calendar day shows. */
data class DayDetail(
    val date: LocalDate,
    val state: DayState,
    /** Held days and today: which day of its streak this was (1 = the first day). */
    val streakDay: Int? = null,
    /** Held days: the length in days of the streak it belongs to, or null while that streak is still running. */
    val streakLength: Int? = null,
    /** Relapsed days: the length in days of the streak that ended that day. */
    val endedStreakDays: Int? = null,
    /** Urges logged that day, newest first. */
    val urges: List<Pair<Event, UrgeLoggedPayload>> = emptyList(),
)

/** The Progress calendar (spec/data-model.md, "Progress calendar"). Driven by resets only. */
object ProgressCalendar {
    /** Every day of [month] (1–12) in [year], in the device's current [zone]. */
    fun month(events: List<Event>, year: Int, month: Int, zone: TimeZone, now: Instant): List<CalendarDay> {
        val first = LocalDate(year, month, 1)
        val nextMonth = first.plus(DatePeriod(months = 1))
        val days = generateSequence(first) { it.plus(DatePeriod(days = 1)) }.takeWhile { it < nextMonth }
        val ctx = Context(events, zone, now)
        return days.map { CalendarDay(it, ctx.stateOf(it)) }.toList()
    }

    /**
     * Details for one [date]. A day's number counts the day in progress, so the day a streak
     * starts is day 1 and Today shows "day 48" once 47 full days are done.
     */
    fun dayDetail(events: List<Event>, date: LocalDate, zone: TimeZone, now: Instant): DayDetail {
        val ctx = Context(events, zone, now)
        val state = ctx.stateOf(date)
        val dayStart = date.atStartOfDayIn(zone)
        val dayEnd = date.plus(DatePeriod(days = 1)).atStartOfDayIn(zone)
        val urges = Urges.entries(events).filter { it.first.occurredAt >= dayStart && it.first.occurredAt < dayEnd }
        val b = ctx.boundaries

        return when (state) {
            DayState.RELAPSED -> {
                val i = b.indexOfLast { it >= dayStart && it < dayEnd }
                DayDetail(date, state, endedStreakDays = days(b[i - 1], b[i]), urges = urges)
            }
            DayState.HELD, DayState.TODAY -> {
                val ref = if (now < dayEnd) now else dayEnd
                val i = b.indexOfLast { it <= ref }
                val next = b.getOrNull(i + 1)
                DayDetail(
                    date = date,
                    state = state,
                    streakDay = days(b[i], ref) + 1,
                    streakLength = next?.let { days(b[i], it) },
                    urges = urges,
                )
            }
            DayState.NONE, DayState.FUTURE -> DayDetail(date, state, urges = urges)
        }
    }

    private fun days(from: Instant, to: Instant): Int =
        ((to.toEpochMilliseconds() - from.toEpochMilliseconds()) / Streaks.DAY_MILLIS).toInt()

    private class Context(events: List<Event>, zone: TimeZone, now: Instant) {
        val boundaries = Streaks.boundaries(events)
        private val today = now.toLocalDateTime(zone).date
        private val startDate = boundaries.firstOrNull()?.toLocalDateTime(zone)?.date
        private val relapseDates = boundaries.drop(1).map { it.toLocalDateTime(zone).date }.toSet()

        fun stateOf(date: LocalDate): DayState = when {
            date in relapseDates -> DayState.RELAPSED
            date == today -> DayState.TODAY
            date > today -> DayState.FUTURE
            startDate == null || date < startDate -> DayState.NONE
            else -> DayState.HELD
        }
    }
}
