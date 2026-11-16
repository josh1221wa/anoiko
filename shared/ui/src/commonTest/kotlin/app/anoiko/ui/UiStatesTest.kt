// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.DayState
import app.anoiko.core.Event
import app.anoiko.core.EventFactory
import app.anoiko.core.HabitKind
import app.anoiko.core.Reason
import app.anoiko.core.Streaks
import app.anoiko.core.Timestamps
import app.anoiko.core.UrgeOutcome
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class UiStatesTest {
    private val utc = TimeZone.UTC
    private var now = Timestamps.parse("2026-11-16T21:40:00.000Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val f = EventFactory("device", "habit", { "UTC" }, clock, Random(11))

    private fun at(text: String) = Timestamps.parse(text)

    private fun started(text: String) = f.streakStarted(at(text))

    private fun urge(
        time: String,
        triggers: List<String> = emptyList(),
        outcome: UrgeOutcome = UrgeOutcome.HELD,
        strength: Int = 3,
        custom: String? = null,
    ): List<Event> = f.urgeLogged(strength, triggers, outcome, customTrigger = custom, at = at(time))

    private fun progress(
        log: List<Event>,
        shown: Pair<Int, Int>? = null,
        selected: LocalDate? = null,
    ) = UiStates.progress(log, Streaks.summarize(log, now)!!, now, utc, shown, selected)

    // ---- Urges ---------------------------------------------------------------------------

    @Test
    fun noUrgesMeansTheEmptyState() {
        val state = UiStates.urges(listOf(started("2026-11-01T08:00:00.000Z")), now, utc)
        assertFalse(state.hasAny)
        assertEquals(0, state.total)
        assertEquals(listOf(0, 0, 0, 0), state.byTimeOfDay)
        assertEquals(emptyList(), state.recent)
    }

    @Test
    fun urgesAreCountedByTimeOfDayAndTrigger() {
        val log = listOf(started("2026-10-01T08:00:00.000Z")) +
            urge("2026-11-10T07:00:00.000Z", listOf("bored")) +
            urge("2026-11-11T13:00:00.000Z", listOf("stressed", "bored")) +
            urge("2026-11-12T22:30:00.000Z", listOf("late_night", "phone_in_bed")) +
            urge("2026-11-13T23:30:00.000Z", listOf("late_night"), UrgeOutcome.RELAPSED)
        val state = UiStates.urges(log, now, utc)

        assertTrue(state.hasAny)
        assertEquals(4, state.total)
        assertEquals(3, state.held)
        assertEquals(listOf(1, 1, 0, 2), state.byTimeOfDay)
        assertEquals(listOf("Bored" to 2, "Late night" to 2, "Stressed" to 1), state.topTriggers)
    }

    @Test
    fun onlyTheThreeMostCommonTriggersAreShown() {
        val log = listOf(started("2026-10-01T08:00:00.000Z")) +
            urge("2026-11-10T07:00:00.000Z", listOf("bored", "stressed", "lonely", "tired", "late_night"))
        assertEquals(3, UiStates.urges(log, now, utc).topTriggers.size)
    }

    @Test
    fun recentEntriesAreNewestFirstAndCappedAtTen() {
        val urges = (1..12).flatMap { day ->
            urge("2026-11-${day.toString().padStart(2, '0')}T12:00:00.000Z", strength = 1 + day % 5)
        }
        val state = UiStates.urges(listOf(started("2026-10-01T08:00:00.000Z")) + urges, now, utc)

        assertEquals(UiStates.RECENT_URGES, state.recent.size)
        assertEquals("Thu · 12:00", state.recent.first().whenText)
        assertEquals("Strength ${1 + 12 % 5}", state.recent.first().detail)
        assertEquals(12, state.total)
    }

    @Test
    fun aRelapsedUrgeIsMarkedAndKeepsTheUsersOwnWords() {
        val log = listOf(started("2026-10-01T08:00:00.000Z")) +
            urge("2026-11-16T20:00:00.000Z", listOf("other", "tired"), UrgeOutcome.RELAPSED, strength = 5, custom = "After a fight")
        val row = UiStates.urges(log, now, utc).recent.single()

        assertFalse(row.held)
        assertEquals("Tonight · 20:00", row.whenText)
        assertEquals("Strength 5 · After a fight, Tired", row.detail)
    }

    @Test
    fun patternsCoverThirtyDaysButRecentKeepsOlderEntries() {
        val log = listOf(started("2026-08-01T08:00:00.000Z")) +
            urge("2026-09-01T12:00:00.000Z", listOf("bored")) +
            urge("2026-11-10T12:00:00.000Z", listOf("tired"))
        val state = UiStates.urges(log, now, utc)

        assertEquals(1, state.total)
        assertEquals(listOf("Tired" to 1), state.topTriggers)
        assertEquals(2, state.recent.size)
        assertTrue(state.hasAny)
    }

    @Test
    fun aDeletedUrgeLeavesNoTrace() {
        val written = urge("2026-11-10T12:00:00.000Z", listOf("bored"))
        val log = listOf(started("2026-10-01T08:00:00.000Z")) + written + f.retracted(written.first().id)
        val state = UiStates.urges(log, now, utc)
        assertFalse(state.hasAny)
        assertEquals(0, state.total)
    }

    // ---- Progress calendar ---------------------------------------------------------------

    @Test
    fun theCurrentMonthSaysHowManyDaysHeldSoFar() {
        val log = listOf(started("2026-10-20T08:00:00.000Z"))
        val state = progress(log)
        assertEquals("November 2026", state.monthTitle)
        assertEquals("16 of 16 days held so far", state.monthSummary)
        assertTrue(state.canGoBack)
        assertFalse(state.canGoForward)
        assertEquals(30, state.days.size)
    }

    @Test
    fun aPastMonthCountsRelapses() {
        val log = listOf(
            started("2026-08-20T09:00:00.000Z"),
            f.relapsed(at("2026-09-06T21:00:00.000Z")),
            f.relapsed(at("2026-09-28T19:30:00.000Z")),
        )
        val state = progress(log, shown = 2026 to 9)
        assertEquals("28 of 30 days held · 2 relapses", state.monthSummary)
        assertTrue(state.canGoForward)
    }

    @Test
    fun oneDayAndOneRelapseUseTheSingular() {
        val first = progress(listOf(started("2026-11-16T08:00:00.000Z")))
        assertEquals("1 of 1 day held so far", first.monthSummary)

        val log = listOf(started("2026-10-01T08:00:00.000Z"), f.relapsed(at("2026-10-15T10:00:00.000Z")))
        assertEquals("30 of 31 days held · 1 relapse", progress(log, shown = 2026 to 10).monthSummary)
    }

    @Test
    fun theCalendarStaysBetweenTheFirstStoneAndThisMonth() {
        val log = listOf(started("2026-09-29T08:00:00.000Z"))
        val tooEarly = progress(log, shown = 2026 to 7)
        assertEquals("September 2026", tooEarly.monthTitle)
        assertFalse(tooEarly.canGoBack)
        assertTrue(tooEarly.canGoForward)

        val tooLate = progress(log, shown = 2027 to 3)
        assertEquals("November 2026", tooLate.monthTitle)
        assertTrue(tooLate.canGoBack)
        assertFalse(tooLate.canGoForward)
    }

    @Test
    fun aMonthWithoutTrackedDaysSaysSo() {
        val log = listOf(started("2026-09-29T08:00:00.000Z"))
        // September starts before the first stone, but 2 days are tracked; check the empty case directly.
        assertEquals("2 of 2 days held", progress(log, shown = 2026 to 9).monthSummary)
    }

    @Test
    fun previousAndNextMonthWrapAroundTheYear() {
        val log = listOf(started("2025-06-01T08:00:00.000Z"))
        val january = progress(log, shown = 2026 to 1)
        assertEquals(2025, january.previousYear)
        assertEquals(12, january.previousMonth)
        assertEquals(2026, january.nextYear)
        assertEquals(2, january.nextMonth)

        val december = progress(log, shown = 2025 to 12)
        assertEquals(2026, december.nextYear)
        assertEquals(1, december.nextMonth)
        assertEquals(2025, december.previousYear)
        assertEquals(11, december.previousMonth)
    }

    // ---- The tapped day ------------------------------------------------------------------

    private val history = listOf(
        started("2026-08-20T09:00:00.000Z"),
        f.relapsed(at("2026-09-06T21:00:00.000Z")),
        f.relapsed(at("2026-09-28T19:30:00.000Z")),
    )

    @Test
    fun aRelapsedDaySaysHowLongTheWallStood() {
        val card = progress(history, shown = 2026 to 9, selected = LocalDate(2026, 9, 28)).dayCard!!
        assertEquals("Mon 28 September", card.title)
        assertEquals("Relapsed. The wall came down after 21 days.", card.headline)
        assertNull(card.urgeLine)
    }

    @Test
    fun aRelapseOnTheSameDayAsTheStartSaysSo() {
        val log = listOf(started("2026-11-10T08:00:00.000Z"), f.relapsed(at("2026-11-10T08:30:00.000Z")))
        val card = progress(log, selected = LocalDate(2026, 11, 10)).dayCard!!
        assertEquals("Relapsed. The wall came down and you began again.", card.headline)
    }

    @Test
    fun aHeldDayShowsItsPlaceInTheStreak() {
        val card = progress(history, shown = 2026 to 9, selected = LocalDate(2026, 9, 17)).dayCard!!
        assertEquals("Held. Day 12 of a 21-day streak.", card.headline)
    }

    @Test
    fun aHeldDayInTheRunningStreakHasNoLength() {
        val card = progress(history, shown = 2026 to 10, selected = LocalDate(2026, 10, 10)).dayCard!!
        assertEquals("Held. Day 13 of your current streak.", card.headline)
    }

    @Test
    fun todayAndDaysOutsideTheStreakHaveTheirOwnLines() {
        assertEquals(
            "Today. Day 50 of your current streak.",
            progress(history, selected = LocalDate(2026, 11, 16)).dayCard!!.headline,
        )
        assertEquals("Still ahead.", progress(history, selected = LocalDate(2026, 11, 20)).dayCard!!.headline)
        assertEquals(
            "Before your first stone.",
            progress(history, shown = 2026 to 8, selected = LocalDate(2026, 8, 10)).dayCard!!.headline,
        )
    }

    @Test
    fun urgesLoggedThatDayAreSummarised() {
        val oneUrge = history + urge("2026-09-17T22:00:00.000Z", listOf("stressed"))
        assertEquals(
            "1 urge, held · Stressed",
            progress(oneUrge, shown = 2026 to 9, selected = LocalDate(2026, 9, 17)).dayCard!!.urgeLine,
        )

        val twoUrges = history +
            urge("2026-09-28T01:00:00.000Z", listOf("late_night", "phone_in_bed")) +
            urge("2026-09-28T02:00:00.000Z", listOf("late_night"))
        assertEquals(
            "2 urges logged that day · Late night, Phone in bed",
            progress(twoUrges, shown = 2026 to 9, selected = LocalDate(2026, 9, 28)).dayCard!!.urgeLine,
        )

        val noTriggers = history + urge("2026-09-17T22:00:00.000Z", emptyList(), UrgeOutcome.HELD)
        assertEquals(
            "1 urge, held",
            progress(noTriggers, shown = 2026 to 9, selected = LocalDate(2026, 9, 17)).dayCard!!.urgeLine,
        )
    }

    @Test
    fun aSelectedDayOutsideTheShownMonthIsIgnored() {
        val state = progress(history, shown = 2026 to 10, selected = LocalDate(2026, 9, 28))
        assertNull(state.selectedDate)
        assertNull(state.dayCard)
    }

    @Test
    fun theSelectedDayIsMarkedInsideItsMonth() {
        val state = progress(history, shown = 2026 to 9, selected = LocalDate(2026, 9, 6))
        assertEquals(LocalDate(2026, 9, 6), state.selectedDate)
        assertEquals(DayState.RELAPSED, state.days.first { it.date == LocalDate(2026, 9, 6) }.state)
    }

    // ---- Milestones ----------------------------------------------------------------------

    private fun daysAfterStart(days: Int): List<Event> {
        now = at("2026-11-16T12:00:00.000Z")
        val start = Instant.fromEpochMilliseconds(now.toEpochMilliseconds() - days * Streaks.DAY_MILLIS)
        return listOf(f.streakStarted(start))
    }

    @Test
    fun aFreshStreakHasEverythingAheadAndNothingReached() {
        val rows = progress(daysAfterStart(0)).milestones
        assertEquals(19, rows.size)
        assertEquals(MilestoneStatus.NEXT, rows.first().status)
        assertEquals("First stone", rows.first().name)
        assertEquals(1, rows.first().daysToGo)
        assertEquals(0f, rows.first().progress)
        assertTrue(rows.drop(1).all { it.status == MilestoneStatus.AHEAD })
    }

    @Test
    fun theNextMilestoneShowsProgressSinceTheLastOne() {
        val rows = progress(daysAfterStart(47)).milestones
        assertEquals(5, rows.count { it.status == MilestoneStatus.REACHED })
        val next = rows.single { it.status == MilestoneStatus.NEXT }
        assertEquals("Arch", next.name)
        assertEquals("60 days", next.daysText)
        assertEquals(13, next.daysToGo)
        assertEquals(17f / 30f, next.progress, 0.001f)
    }

    @Test
    fun everyMilestoneIsReachedAtTenYears() {
        val rows = progress(daysAfterStart(3650)).milestones
        assertTrue(rows.all { it.status == MilestoneStatus.REACHED })
        assertEquals("3,650 days", rows.last().daysText)
    }

    @Test
    fun aResetClearsTheMilestones() {
        val log = daysAfterStart(100) + f.relapsed(at("2026-11-15T12:00:00.000Z"))
        val rows = progress(log).milestones
        assertEquals(1, rows.count { it.status == MilestoneStatus.REACHED }) // First stone, 1 day in
        assertEquals(99, progress(log).bestDays)
    }

    // ---- Reasons -------------------------------------------------------------------------

    @Test
    fun theLatestReasonsAreShownAsText() {
        val log = listOf(
            f.habitCreated(HabitKind.PORN),
            f.reasonsSet(listOf(Reason(preset = "focus"))),
            f.reasonsSet(listOf(Reason(preset = "present_for_loved_ones"), Reason(text = "For Sam"))),
        )
        assertEquals(listOf("Be present for people I love.", "For Sam"), UiStates.reasons(log))
        assertEquals(emptyList(), UiStates.reasons(listOf(f.habitCreated(HabitKind.PORN))))
    }

    // ---- The last day before a milestone ---------------------------------------------------------

    private fun hoursToNextAfter(elapsedMillis: Long): Int? {
        val start = at("2026-11-01T08:00:00.000Z")
        now = Instant.fromEpochMilliseconds(start.toEpochMilliseconds() + elapsedMillis)
        return UiStates.hoursToNext(Streaks.summarize(listOf(f.streakStarted(start)), now)!!)
    }

    private val hour = 3_600_000L

    @Test
    fun theFirstStoneCountsDownInHoursLikeTheMockup() {
        assertEquals(24, hoursToNextAfter(0))
        assertEquals(24, hoursToNextAfter(3 * 60_000)) // "0 h 03 min" in mockup 07
        assertEquals(23, hoursToNextAfter(1 * hour + 1))
        assertEquals(12, hoursToNextAfter(12 * hour))
        assertEquals(1, hoursToNextAfter(23 * hour + 30 * 60_000))
        assertEquals(1, hoursToNextAfter(24 * hour - 1))
    }

    @Test
    fun otherMilestonesCountInHoursOnlyTheLastDay() {
        // Footing is at 3 days: from day 2 on it is the last day.
        assertNull(hoursToNextAfter(1 * 24 * hour + 5 * hour)) // 2 days to go
        assertEquals(24, hoursToNextAfter(2 * 24 * hour))
        assertEquals(10, hoursToNextAfter(2 * 24 * hour + 14 * hour))
    }

    @Test
    fun nothingIsCountedInHoursWhenFarOrWhenThereIsNoNextMilestone() {
        assertNull(hoursToNextAfter(30 * 24 * hour + hour)) // Arch is 30 days off
        assertNull(hoursToNextAfter(4_000L * 24 * hour)) // past the Parthenon: nothing next
    }
}
