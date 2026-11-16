// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

enum class PickProblem(val message: String) {
    IN_FUTURE("That's in the future."),
    TOO_EARLY("That time is too early."),
}

/** The rules behind the date and time picker, kept apart from the dialog so they can be tested. */
internal object PickerLogic {
    fun combine(date: LocalDate, hour: Int, minute: Int, zone: TimeZone): Instant =
        LocalDateTime(date.year, date.month.number, date.day, hour, minute).toInstant(zone)

    fun check(at: Instant, min: Instant?, max: Instant): PickProblem? = when {
        at > max -> PickProblem.IN_FUTURE
        min != null && at <= min -> PickProblem.TOO_EARLY
        else -> null
    }

    /** The calendar days that can hold a valid time. */
    fun dateRange(min: Instant?, max: Instant, zone: TimeZone): ClosedRange<LocalDate> {
        val last = max.toLocalDateTime(zone).date
        val first = min?.toLocalDateTime(zone)?.date ?: LocalDate(1970, 1, 1)
        return first..last
    }

    /** Material's date picker reports a day as UTC midnight in milliseconds. */
    fun utcMillis(date: LocalDate): Long = date.toEpochDays() * MILLIS_PER_DAY

    fun dateOf(utcMillis: Long): LocalDate = LocalDate.fromEpochDays(utcMillis.floorDiv(MILLIS_PER_DAY))

    fun isSelectable(utcMillis: Long, range: ClosedRange<LocalDate>): Boolean = dateOf(utcMillis) in range

    private const val MILLIS_PER_DAY = 86_400_000L
}
