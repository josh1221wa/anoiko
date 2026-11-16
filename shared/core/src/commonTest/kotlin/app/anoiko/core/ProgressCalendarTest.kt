// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class ProgressCalendarTest {
    private val now = Timestamps.parse("2026-11-15T12:00:00.000Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val f = EventFactory("d", "h", { "UTC" }, clock, Random(3))
    private val utc = TimeZone.UTC

    private fun stateOn(days: List<CalendarDay>, day: Int) = days.first { it.date.day == day }.state

    @Test
    fun matchesTheSeptemberMockup() {
        // Relapses on 6 and 28 September, held otherwise (mockup 13b).
        val events = listOf(
            f.streakStarted(Timestamps.parse("2026-08-20T09:00:00.000Z")),
            f.relapsed(Timestamps.parse("2026-09-06T21:00:00.000Z")),
            f.relapsed(Timestamps.parse("2026-09-28T19:30:00.000Z")),
        )
        val sep = ProgressCalendar.month(events, 2026, 9, utc, now)
        assertEquals(30, sep.size)
        assertEquals(LocalDate(2026, 9, 1), sep.first().date)
        assertEquals(DayState.RELAPSED, stateOn(sep, 6))
        assertEquals(DayState.RELAPSED, stateOn(sep, 28))
        assertEquals(28, sep.count { it.state == DayState.HELD })
    }

    @Test
    fun currentMonthHasTodayAndFuture() {
        val events = listOf(f.streakStarted(Timestamps.parse("2026-09-29T21:40:00.000Z")))
        val nov = ProgressCalendar.month(events, 2026, 11, utc, now)
        assertEquals(DayState.HELD, stateOn(nov, 14))
        assertEquals(DayState.TODAY, stateOn(nov, 15))
        assertEquals(DayState.FUTURE, stateOn(nov, 16))
        assertEquals(14, nov.count { it.state == DayState.HELD })
    }

    @Test
    fun daysBeforeTheStartAreEmpty() {
        val events = listOf(f.streakStarted(Timestamps.parse("2026-11-10T08:00:00.000Z")))
        val nov = ProgressCalendar.month(events, 2026, 11, utc, now)
        assertEquals(DayState.NONE, stateOn(nov, 9))
        assertEquals(DayState.HELD, stateOn(nov, 10))
    }

    @Test
    fun usesTheDevicesTimeZone() {
        // 23:30 UTC on 1 Nov is already 2 Nov in Amsterdam.
        val events = listOf(
            f.streakStarted(Timestamps.parse("2026-10-01T00:00:00.000Z")),
            f.relapsed(Timestamps.parse("2026-11-01T23:30:00.000Z")),
        )
        val amsterdam = TimeZone.of("Europe/Amsterdam")
        val nov = ProgressCalendar.month(events, 2026, 11, amsterdam, now)
        assertEquals(DayState.HELD, stateOn(nov, 1))
        assertEquals(DayState.RELAPSED, stateOn(nov, 2))
    }

    @Test
    fun undoneRelapseDoesNotShow() {
        val relapse = f.relapsed(Timestamps.parse("2026-11-05T10:00:00.000Z"))
        val events = listOf(
            f.streakStarted(Timestamps.parse("2026-10-01T00:00:00.000Z")),
            relapse,
            f.retracted(relapse.id),
        )
        assertEquals(DayState.HELD, stateOn(ProgressCalendar.month(events, 2026, 11, utc, now), 5))
    }

    // Mockup 13b/13c: relapses on 6 Sep (21:00) and 28 Sep (19:30).
    private val september = listOf(
        f.streakStarted(Timestamps.parse("2026-08-20T09:00:00.000Z")),
        f.relapsed(Timestamps.parse("2026-09-06T21:00:00.000Z")),
        f.relapsed(Timestamps.parse("2026-09-28T19:30:00.000Z")),
    )

    @Test
    fun heldDayKnowsItsPlaceInTheStreak() {
        val d = ProgressCalendar.dayDetail(september, LocalDate(2026, 9, 17), utc, now)
        assertEquals(DayState.HELD, d.state)
        // By the end of 17 Sep, 11 full days had passed since 6 Sep 21:00, so it was day 12.
        assertEquals(12, d.streakDay)
        assertEquals(21, d.streakLength) // 6 Sep 21:00 → 28 Sep 19:30
    }

    @Test
    fun relapseDayKnowsTheStreakThatEnded() {
        val d = ProgressCalendar.dayDetail(september, LocalDate(2026, 9, 28), utc, now)
        assertEquals(DayState.RELAPSED, d.state)
        assertEquals(21, d.endedStreakDays)
        assertEquals(null, d.streakDay)
    }

    @Test
    fun todayIsTheDayInProgress() {
        // now = 15 Nov 12:00; the current streak began 28 Sep 19:30 → 47 full days, so day 48.
        val d = ProgressCalendar.dayDetail(september, LocalDate(2026, 11, 15), utc, now)
        assertEquals(DayState.TODAY, d.state)
        assertEquals(48, d.streakDay)
        assertEquals(null, d.streakLength, "the current streak is still running")
    }

    @Test
    fun dayDetailIncludesThatDaysUrges() {
        val urge = f.urgeLogged(4, listOf("late_night"), UrgeOutcome.HELD, at = Timestamps.parse("2026-09-17T23:40:00.000Z"))
        val other = f.urgeLogged(2, listOf("bored"), UrgeOutcome.HELD, at = Timestamps.parse("2026-09-18T08:00:00.000Z"))
        val d = ProgressCalendar.dayDetail(september + urge + other, LocalDate(2026, 9, 17), utc, now)
        assertEquals(listOf(urge.single().id), d.urges.map { it.first.id })
    }

    @Test
    fun daysBeforeTheStartHaveNoDetail() {
        val d = ProgressCalendar.dayDetail(september, LocalDate(2026, 8, 1), utc, now)
        assertEquals(DayState.NONE, d.state)
        assertEquals(null, d.streakDay)
    }
}
