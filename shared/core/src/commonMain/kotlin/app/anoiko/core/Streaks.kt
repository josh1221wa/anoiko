// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Instant

/** Everything the Today and Progress screens show about streaks, derived from the log. */
data class StreakSummary(
    /** Start of the whole history (the first live `StreakStarted`). */
    val start: Instant,
    /** Start of the current streak (the start, or the last relapse). */
    val currentStart: Instant,
    val currentMillis: Long,
    val currentDays: Int,
    val currentHours: Int,
    val currentMinutes: Int,
    val bestDays: Int,
    val reached: List<Milestone>,
    val next: Milestone?,
    val daysToNext: Int?,
    /** Every boundary in order: the start, then each relapse. */
    val boundaries: List<Instant>,
)

/** Streak derivation exactly as in spec/data-model.md, "Derivation". */
object Streaks {
    const val DAY_MILLIS = 86_400_000L
    private const val HOUR_MILLIS = 3_600_000L
    private const val MINUTE_MILLIS = 60_000L

    /** The start, then every live relapse after it, ascending. Empty if the streak never started. */
    fun boundaries(events: List<Event>): List<Instant> {
        val live = EventLog.live(events)
        val start = live.filter { it.type == EventTypes.STREAK_STARTED }.minOfOrNull { it.occurredAt }
            ?: return emptyList()
        val relapses = live
            .filter { it.type == EventTypes.RELAPSED && it.occurredAt > start }
            .map { it.occurredAt }
            .sorted()
        return listOf(start) + relapses
    }

    /** Null until a streak has been started. */
    fun summarize(events: List<Event>, now: Instant): StreakSummary? {
        val b = boundaries(events)
        if (b.isEmpty()) return null
        val currentStart = b.last()
        val current = (now.toEpochMilliseconds() - currentStart.toEpochMilliseconds()).coerceAtLeast(0)
        val completed = b.zipWithNext { a, z -> z.toEpochMilliseconds() - a.toEpochMilliseconds() }
        val best = (completed + current).max()
        val days = (current / DAY_MILLIS).toInt()
        val next = Milestones.next(days)
        return StreakSummary(
            start = b.first(),
            currentStart = currentStart,
            currentMillis = current,
            currentDays = days,
            currentHours = ((current % DAY_MILLIS) / HOUR_MILLIS).toInt(),
            currentMinutes = ((current % HOUR_MILLIS) / MINUTE_MILLIS).toInt(),
            bestDays = (best / DAY_MILLIS).toInt(),
            reached = Milestones.reached(days),
            next = next,
            daysToNext = next?.let { it.days - days },
            boundaries = b,
        )
    }

    /** The last live relapse, for the reset Undo. */
    fun lastRelapse(events: List<Event>): Event? = EventLog.live(events).lastOrNull { it.type == EventTypes.RELAPSED }
}
