// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

/** Operations on a whole log. The log itself is just a list of [Event]s, in any order. */
object EventLog {
    /** Union by id. Merging the same events twice changes nothing (spec: sync and Merge restore). */
    fun merge(vararg logs: List<Event>): List<Event> = logs.asList().flatten().distinctBy { it.id }

    /** Ids withdrawn by an `EventRetracted`. Retractions themselves can't be withdrawn. */
    fun retractedIds(events: List<Event>): Set<String> = events
        .asSequence()
        .filter { it.type == EventTypes.EVENT_RETRACTED }
        .mapNotNull { it.payloadAs<EventRetractedPayload>()?.targetId }
        .toSet()

    /**
     * Events that count for derivation: not retracted, not a retraction, and of a schema
     * version this build understands. Unknown types pass through; callers filter by type.
     */
    fun live(events: List<Event>): List<Event> {
        val retracted = retractedIds(events)
        return events.filter {
            it.type != EventTypes.EVENT_RETRACTED && it.id !in retracted && it.v <= SUPPORTED_EVENT_VERSION
        }.sortedWith(EventOrder)
    }

    /** The habit set up during onboarding, if any. */
    fun habit(events: List<Event>): Pair<String, HabitCreatedPayload>? = live(events)
        .firstOrNull { it.type == EventTypes.HABIT_CREATED }
        ?.let { e -> e.payloadAs<HabitCreatedPayload>()?.let { e.habitId to it } }

    /** The most recent `ReasonsSet`, or an empty list. */
    fun reasons(events: List<Event>): List<Reason> = live(events)
        .lastOrNull { it.type == EventTypes.REASONS_SET }
        ?.payloadAs<ReasonsSetPayload>()?.reasons
        .orEmpty()
}
