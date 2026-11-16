// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.Timestamps
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

class FormattingTest {
    private val utc = TimeZone.UTC
    private val now = Timestamps.parse("2026-11-16T21:40:00.000Z") // a Monday evening

    private fun whenText(at: String, zone: TimeZone = utc) = Formatting.whenText(Timestamps.parse(at), now, zone)

    @Test
    fun countsUseThousandsSeparators() {
        assertEquals("0", Formatting.count(0))
        assertEquals("999", Formatting.count(999))
        assertEquals("1,095", Formatting.count(1095))
        assertEquals("3,650", Formatting.count(3650))
        assertEquals("1,234,567", Formatting.count(1234567))
    }

    @Test
    fun daysAreSingularForOne() {
        assertEquals("1 day", Formatting.days(1))
        assertEquals("0 days", Formatting.days(0))
        assertEquals("1,460 days", Formatting.days(1460))
    }

    @Test
    fun monthsAndWeekdaysHaveNames() {
        assertEquals("January", Formatting.monthName(1))
        assertEquals("December", Formatting.monthName(12))
        assertEquals("November 2026", Formatting.monthTitle(2026, 11))
        assertEquals(
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
            DayOfWeek.entries.map(Formatting::weekdayShort),
        )
    }

    @Test
    fun fullDateReadsLikeTheMockup() {
        assertEquals("Mon 28 September", Formatting.fullDate(LocalDate(2026, 9, 28)))
        assertEquals("Thu 17 September", Formatting.fullDate(LocalDate(2026, 9, 17)))
    }

    @Test
    fun timesAreTwentyFourHour() {
        assertEquals("21:40", Formatting.time(now, utc))
        assertEquals("22:40", Formatting.time(now, TimeZone.of("Europe/Amsterdam")))
        assertEquals("05:05", Formatting.time(Timestamps.parse("2026-11-16T05:05:00.000Z"), utc))
        assertEquals("Mon 16 Nov 2026, 21:40", Formatting.dateTime(now, utc))
    }

    @Test
    fun recentUrgesSayWhen() {
        assertEquals("Tonight · 23:40", whenText("2026-11-16T23:40:00.000Z"))
        assertEquals("Today · 08:05", whenText("2026-11-16T08:05:00.000Z"))
        assertEquals("Yesterday · 22:15", whenText("2026-11-15T22:15:00.000Z"))
        assertEquals("Sat · 22:15", whenText("2026-11-14T22:15:00.000Z"))
        assertEquals("Tue · 13:05", whenText("2026-11-10T13:05:00.000Z"))
        assertEquals("9 Nov · 13:05", whenText("2026-11-09T13:05:00.000Z"))
        assertEquals("12 Sep · 13:05", whenText("2026-09-12T13:05:00.000Z"))
    }

    @Test
    fun theUrgeCaptionUsesACommaLikeTheMockup() {
        assertEquals("Tonight, 23:40", Formatting.urgeCaption(Timestamps.parse("2026-11-16T23:40:00.000Z"), now, utc))
        assertEquals("Yesterday, 22:15", Formatting.urgeCaption(Timestamps.parse("2026-11-15T22:15:00.000Z"), now, utc))
        assertEquals("Sat, 22:15", Formatting.urgeCaption(Timestamps.parse("2026-11-14T22:15:00.000Z"), now, utc))
    }

    @Test
    fun whenUsesTheLocalDayNotUtc() {
        // 23:30 UTC on the 15th is already the 16th in Amsterdam, so it is today there.
        assertEquals("Today · 00:30", whenText("2026-11-15T23:30:00.000Z", TimeZone.of("Europe/Amsterdam")))
    }
}
