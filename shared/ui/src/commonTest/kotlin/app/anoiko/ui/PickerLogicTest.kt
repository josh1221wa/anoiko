// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.Timestamps
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PickerLogicTest {
    private val utc = TimeZone.UTC
    private val amsterdam = TimeZone.of("Europe/Amsterdam")
    private val now = Timestamps.parse("2026-11-16T12:00:00.000Z")
    private val streakStart = Timestamps.parse("2026-11-10T08:00:00.000Z")

    @Test
    fun aDateAndTimeBecomeAnInstantInTheGivenZone() {
        assertEquals(Timestamps.parse("2026-11-16T09:30:00.000Z"), PickerLogic.combine(LocalDate(2026, 11, 16), 9, 30, utc))
        assertEquals(Timestamps.parse("2026-11-16T08:30:00.000Z"), PickerLogic.combine(LocalDate(2026, 11, 16), 9, 30, amsterdam))
    }

    @Test
    fun aTimeMustFallAfterTheMinimumAndNotPastNow() {
        assertNull(PickerLogic.check(Timestamps.parse("2026-11-12T10:00:00.000Z"), streakStart, now))
        assertNull(PickerLogic.check(now, streakStart, now))
        assertEquals(PickProblem.IN_FUTURE, PickerLogic.check(Timestamps.parse("2026-11-16T12:00:01.000Z"), streakStart, now))
        assertEquals(PickProblem.TOO_EARLY, PickerLogic.check(streakStart, streakStart, now))
        assertEquals(PickProblem.TOO_EARLY, PickerLogic.check(Timestamps.parse("2026-11-01T00:00:00.000Z"), streakStart, now))
        assertNull(PickerLogic.check(Timestamps.parse("2000-01-01T00:00:00.000Z"), null, now))
    }

    @Test
    fun theSelectableDaysRunFromTheMinimumDayToToday() {
        val range = PickerLogic.dateRange(streakStart, now, utc)
        assertEquals(LocalDate(2026, 11, 10)..LocalDate(2026, 11, 16), range)
        assertEquals(LocalDate(1970, 1, 1), PickerLogic.dateRange(null, now, utc).start)
    }

    @Test
    fun theDatePickersUtcMillisRoundTrip() {
        val date = LocalDate(2026, 11, 16)
        assertEquals(date, PickerLogic.dateOf(PickerLogic.utcMillis(date)))
        assertEquals(LocalDate(1969, 12, 31), PickerLogic.dateOf(-1L))
        assertEquals(LocalDate(1970, 1, 1), PickerLogic.dateOf(0L))
    }

    @Test
    fun onlyDaysInsideTheRangeCanBeSelected() {
        val range = LocalDate(2026, 11, 10)..LocalDate(2026, 11, 16)
        assertTrue(PickerLogic.isSelectable(PickerLogic.utcMillis(LocalDate(2026, 11, 10)), range))
        assertTrue(PickerLogic.isSelectable(PickerLogic.utcMillis(LocalDate(2026, 11, 16)), range))
        assertFalse(PickerLogic.isSelectable(PickerLogic.utcMillis(LocalDate(2026, 11, 9)), range))
        assertFalse(PickerLogic.isSelectable(PickerLogic.utcMillis(LocalDate(2026, 11, 17)), range))
    }
}
