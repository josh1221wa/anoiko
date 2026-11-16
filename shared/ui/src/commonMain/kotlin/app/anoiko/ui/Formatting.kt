// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Plain English dates and numbers. Replaced by locale-aware formatting when translations arrive. */
internal object Formatting {
    private val monthNames = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    fun monthName(month: Int): String = monthNames[month - 1]

    fun monthTitle(year: Int, month: Int): String = "${monthName(month)} $year"

    fun weekdayShort(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
        DayOfWeek.SUNDAY -> "Sun"
    }

    /** "Mon 28 September". */
    fun fullDate(date: LocalDate): String = "${weekdayShort(date.dayOfWeek)} ${date.day} ${monthName(date.month.number)}"

    /** "1,095". */
    fun count(n: Int): String {
        val digits = n.toString()
        return digits.reversed().chunked(3).joinToString(",").reversed()
    }

    fun days(n: Int): String = "${count(n)} ${if (n == 1) "day" else "days"}"

    /** "19:30". */
    fun time(at: Instant, zone: TimeZone): String {
        val local = at.toLocalDateTime(zone)
        return "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
    }

    /** "Mon 28 Sep 2026, 19:30". */
    fun dateTime(at: Instant, zone: TimeZone): String {
        val local = at.toLocalDateTime(zone)
        val time = "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
        return "${weekdayShort(local.date.dayOfWeek)} ${local.date.day} ${monthName(local.date.month.number).take(3)} ${local.date.year}, $time"
    }

    /** The Log an urge caption: "Tonight, 23:40", "Yesterday, 08:05", "Sat, 22:15". */
    fun urgeCaption(at: Instant, now: Instant, zone: TimeZone): String = whenText(at, now, zone).replace(" · ", ", ")

    /** "Tonight · 23:40", "Yesterday · 08:05", "Sat · 22:15", "12 Sep · 13:05". */
    fun whenText(at: Instant, now: Instant, zone: TimeZone): String {
        val local = at.toLocalDateTime(zone)
        val today = now.toLocalDateTime(zone).date
        val time = "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
        val day = when {
            local.date == today -> if (local.hour >= 18) "Tonight" else "Today"
            local.date == today.minus(DatePeriod(days = 1)) -> "Yesterday"
            local.date > today.minus(DatePeriod(days = 7)) -> weekdayShort(local.date.dayOfWeek)
            else -> "${local.date.day} ${monthName(local.date.month.number).take(3)}"
        }
        return "$day · $time"
    }
}
