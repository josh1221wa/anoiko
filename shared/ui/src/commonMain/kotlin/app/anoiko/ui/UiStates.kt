// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.Corrections
import app.anoiko.core.DayDetail
import app.anoiko.core.DayState
import app.anoiko.core.Event
import app.anoiko.core.EventLog
import app.anoiko.core.MarkerKind
import app.anoiko.core.Milestones
import app.anoiko.core.ProgressCalendar
import app.anoiko.core.StreakSummary
import app.anoiko.core.Streaks
import app.anoiko.core.TimeBucket
import app.anoiko.core.UrgeLoggedPayload
import app.anoiko.core.UrgeOutcome
import app.anoiko.core.Urges
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Turns the event log into what the Urges and Progress tabs show. Shared by every platform's app,
 * so the wording and the rules for the calendar summary stay the same everywhere.
 */
object UiStates {
    const val RECENT_URGES = 10
    private const val PATTERN_DAYS = 30

    /** The user's reasons as display text, in the order they were set. */
    fun reasons(events: List<Event>): List<String> = EventLog.reasons(events).mapNotNull(Labels::reason)

    /**
     * During the last day before a milestone, the hours left (rounded up), as in mockup 07 ("First stone
     * in 24 h"). Null at any other time, when the countdown is in days.
     */
    fun hoursToNext(summary: StreakSummary): Int? {
        val next = summary.next ?: return null
        if (summary.daysToNext != 1) return null
        val remaining = next.days * Streaks.DAY_MILLIS - summary.currentMillis
        return ((remaining + HOUR_MILLIS - 1) / HOUR_MILLIS).toInt().coerceIn(1, 24)
    }

    private const val HOUR_MILLIS = 3_600_000L

    /** The lines of "Edit start or reset times": the start, then each reset, oldest first. */
    fun markers(events: List<Event>, zone: TimeZone): List<MarkerRowUi> {
        val all = Corrections.markers(events)
        var resets = 0
        return all.mapIndexed { i, marker ->
            MarkerRowUi(
                id = marker.event.id,
                title = if (marker.kind == MarkerKind.START) "Start" else "Reset ${++resets}",
                at = marker.at,
                whenText = Formatting.dateTime(marker.at, zone),
                previousAt = all.getOrNull(i - 1)?.at,
            )
        }
    }

    fun urges(events: List<Event>, now: Instant, zone: TimeZone): UrgesUiState {
        val all = Urges.entries(events)
        val stats = Urges.stats(events, zone, since = now - PATTERN_DAYS.days)
        return UrgesUiState(
            hasAny = all.isNotEmpty(),
            total = stats.total,
            held = stats.held,
            byTimeOfDay = TimeBucket.entries.map { stats.byBucket[it] ?: 0 },
            topTriggers = stats.topTriggers.take(3).map { (id, count) -> Labels.trigger(id) to count },
            recent = all.take(RECENT_URGES).map { (event, urge) ->
                val triggers = Labels.triggers(urge).joinToString(", ")
                UrgeRowUi(
                    whenText = Formatting.whenText(event.occurredAt, now, zone),
                    detail = listOf("Strength ${urge.strength}", triggers).filter { it.isNotEmpty() }.joinToString(" · "),
                    held = urge.outcome == UrgeOutcome.HELD,
                )
            },
        )
    }

    /**
     * The Progress tab. [shown] is the month on screen as (year, month), or null for the current
     * month; it is kept between the month of the first stone and the current month.
     */
    fun progress(
        events: List<Event>,
        summary: StreakSummary,
        now: Instant,
        zone: TimeZone,
        shown: Pair<Int, Int>?,
        selected: LocalDate?,
    ): ProgressUiState {
        val today = now.toLocalDateTime(zone).date
        val current = today.year to today.month.number
        val first = summary.start.toLocalDateTime(zone).date.let { it.year to it.month.number }
        val (year, month) = (shown ?: current).coerceIn(first, current)

        val days = ProgressCalendar.month(events, year, month, zone, now)
        val tracked = days.count { it.state != DayState.NONE && it.state != DayState.FUTURE }
        val held = days.count { it.state == DayState.HELD || it.state == DayState.TODAY }
        val relapses = days.count { it.state == DayState.RELAPSED }
        val inMonth = selected?.takeIf { it.year == year && it.month.number == month }

        return ProgressUiState(
            currentDays = summary.currentDays,
            bestDays = summary.bestDays,
            year = year,
            month = month,
            monthTitle = Formatting.monthTitle(year, month),
            monthSummary = monthSummary(tracked, held, relapses, isCurrent = (year to month) == current),
            canGoBack = (year to month) > first,
            canGoForward = (year to month) < current,
            days = days,
            selectedDate = inMonth,
            dayCard = inMonth?.let { dayCard(ProgressCalendar.dayDetail(events, it, zone, now)) },
            milestones = milestones(summary.currentDays),
        )
    }

    private fun Pair<Int, Int>.coerceIn(min: Pair<Int, Int>, max: Pair<Int, Int>): Pair<Int, Int> = when {
        this < min -> min
        this > max -> max
        else -> this
    }

    private operator fun Pair<Int, Int>.compareTo(other: Pair<Int, Int>): Int =
        if (first != other.first) first.compareTo(other.first) else second.compareTo(other.second)

    private fun monthSummary(tracked: Int, held: Int, relapses: Int, isCurrent: Boolean): String {
        if (tracked == 0) return "Nothing tracked yet"
        val base = "$held of $tracked ${if (tracked == 1) "day" else "days"} held" + if (isCurrent) " so far" else ""
        return if (relapses > 0) "$base · $relapses ${if (relapses == 1) "relapse" else "relapses"}" else base
    }

    private fun milestones(currentDays: Int): List<MilestoneRowUi> {
        val next = Milestones.next(currentDays)
        val previous = Milestones.reached(currentDays).lastOrNull()?.days ?: 0
        return Milestones.ALL.map { m ->
            when {
                m.days <= currentDays -> MilestoneRowUi(m.name, Formatting.days(m.days), MilestoneStatus.REACHED)
                m == next -> MilestoneRowUi(
                    name = m.name,
                    daysText = Formatting.days(m.days),
                    status = MilestoneStatus.NEXT,
                    daysToGo = m.days - currentDays,
                    progress = ((currentDays - previous).toFloat() / (m.days - previous)).coerceIn(0f, 1f),
                )
                else -> MilestoneRowUi(m.name, Formatting.days(m.days), MilestoneStatus.AHEAD)
            }
        }
    }

    private fun dayCard(detail: DayDetail): DayCardUi {
        val headline = when (detail.state) {
            DayState.RELAPSED -> detail.endedStreakDays?.takeIf { it > 0 }
                ?.let { "Relapsed. The wall came down after ${Formatting.days(it)}." }
                ?: "Relapsed. The wall came down and you began again."
            DayState.HELD -> detail.streakLength
                ?.let { "Held. Day ${detail.streakDay} of a ${it}-day streak." }
                ?: "Held. Day ${detail.streakDay} of your current streak."
            DayState.TODAY -> "Today. Day ${detail.streakDay} of your current streak."
            DayState.NONE -> "Before your first stone."
            DayState.FUTURE -> "Still ahead."
        }
        return DayCardUi(Formatting.fullDate(detail.date), headline, urgeLine(detail.urges.map { it.second }))
    }

    private fun urgeLine(urges: List<UrgeLoggedPayload>): String? {
        if (urges.isEmpty()) return null
        val triggers = urges.flatMap(Labels::triggers).distinct().joinToString(", ")
        val lead = if (urges.size == 1) "1 urge, ${urges.single().outcome.word()}" else "${urges.size} urges logged that day"
        return if (triggers.isEmpty()) lead else "$lead · $triggers"
    }

    private fun UrgeOutcome.word() = if (this == UrgeOutcome.HELD) "held" else "relapsed"
}
