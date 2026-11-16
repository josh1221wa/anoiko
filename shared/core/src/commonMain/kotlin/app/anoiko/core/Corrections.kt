// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Instant

enum class MarkerKind { START, RELAPSE }

/** The start of the streak or a reset: the times Settings › Edit start or reset times can change. */
data class TimeMarker(val event: Event, val kind: MarkerKind) {
    val at: Instant get() = event.occurredAt
}

enum class TimeProblem {
    NOT_FOUND,
    IN_FUTURE,
    /** At or before the marker (or the start) that comes before it. */
    TOO_EARLY,
    /** At or after the marker that comes after it. */
    TOO_LATE,
}

sealed interface EditResult {
    /** Events to append: the retraction of the old event, then the corrected one. */
    data class Ok(val events: List<Event>) : EditResult
    data class Rejected(val problem: TimeProblem) : EditResult
}

/** Corrections to times, written as new events (spec/data-model.md, "Corrections"). */
object Corrections {

    /** The start, then every live reset after it, oldest first. Empty before the streak starts. */
    fun markers(events: List<Event>): List<TimeMarker> {
        val live = EventLog.live(events)
        val start = live.filter { it.type == EventTypes.STREAK_STARTED }.minByOrNull { it.occurredAt }
            ?: return emptyList()
        val relapses = live
            .filter { it.type == EventTypes.RELAPSED && it.occurredAt > start.occurredAt }
            .sortedWith(EventOrder)
        return listOf(TimeMarker(start, MarkerKind.START)) + relapses.map { TimeMarker(it, MarkerKind.RELAPSE) }
    }

    /**
     * Moves a start or reset to [newTime]. A marker can't pass its neighbours, which keeps the
     * order of the streak's history intact, and can't be in the future.
     */
    fun editTime(events: List<Event>, markerId: String, newTime: Instant, factory: EventFactory, now: Instant): EditResult {
        val markers = markers(events)
        val index = markers.indexOfFirst { it.event.id == markerId }
        if (index < 0) return EditResult.Rejected(TimeProblem.NOT_FOUND)
        val at = Timestamps.truncate(newTime)
        if (at > Timestamps.truncate(now)) return EditResult.Rejected(TimeProblem.IN_FUTURE)
        val previous = markers.getOrNull(index - 1)
        val next = markers.getOrNull(index + 1)
        if (previous != null && at <= previous.at) return EditResult.Rejected(TimeProblem.TOO_EARLY)
        if (next != null && at >= next.at) return EditResult.Rejected(TimeProblem.TOO_LATE)

        val marker = markers[index]
        val replacement = when (marker.kind) {
            MarkerKind.START -> factory.streakStarted(at)
            MarkerKind.RELAPSE -> factory.relapsed(at, marker.event.payloadAs<RelapsedPayload>()?.fromUrgeId)
        }
        return EditResult.Ok(listOf(factory.retracted(marker.event.id), replacement))
    }

    /** Why a reset can't be dated [at] (the reset sheet's "Earlier today" and "Pick a time"), or null if it can. */
    fun resetTimeProblem(events: List<Event>, at: Instant, now: Instant): TimeProblem? {
        val last = markers(events).lastOrNull() ?: return TimeProblem.NOT_FOUND
        val time = Timestamps.truncate(at)
        return when {
            time > Timestamps.truncate(now) -> TimeProblem.IN_FUTURE
            time <= last.at -> TimeProblem.TOO_EARLY
            else -> null
        }
    }
}
