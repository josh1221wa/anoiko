// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

enum class TimeBucket { MORNING, AFTERNOON, EVENING, NIGHT }

data class UrgeStats(
    val total: Int,
    val held: Int,
    val relapsed: Int,
    val byBucket: Map<TimeBucket, Int>,
    /** Trigger id to count, most common first; ties keep vocabulary order. */
    val topTriggers: List<Pair<String, Int>>,
)

/** The Urges tab's patterns (spec/data-model.md, "Urge patterns"). */
object Urges {
    /** Morning 05–12, afternoon 12–17, evening 17–22, night 22–05, local time. */
    fun bucket(hour: Int): TimeBucket = when (hour) {
        in 5..11 -> TimeBucket.MORNING
        in 12..16 -> TimeBucket.AFTERNOON
        in 17..21 -> TimeBucket.EVENING
        else -> TimeBucket.NIGHT
    }

    /** Live urges, newest first. */
    fun entries(events: List<Event>): List<Pair<Event, UrgeLoggedPayload>> = EventLog.live(events)
        .filter { it.type == EventTypes.URGE_LOGGED }
        .mapNotNull { e -> e.payloadAs<UrgeLoggedPayload>()?.let { e to it } }
        .reversed()

    /** Stats over urges at or after [since] (all urges when null). */
    fun stats(events: List<Event>, zone: TimeZone, since: Instant? = null): UrgeStats {
        val urges = entries(events).filter { since == null || it.first.occurredAt >= since }
        val byBucket = TimeBucket.entries.associateWith { 0 }.toMutableMap()
        val triggerCounts = mutableMapOf<String, Int>()
        for ((event, payload) in urges) {
            val bucket = bucket(event.occurredAt.toLocalDateTime(zone).hour)
            byBucket[bucket] = byBucket.getValue(bucket) + 1
            payload.triggers.forEach { triggerCounts[it] = (triggerCounts[it] ?: 0) + 1 }
        }
        val order = Vocabulary.TRIGGERS.withIndex().associate { it.value to it.index }
        return UrgeStats(
            total = urges.size,
            held = urges.count { it.second.outcome == UrgeOutcome.HELD },
            relapsed = urges.count { it.second.outcome == UrgeOutcome.RELAPSED },
            byBucket = byBucket,
            topTriggers = triggerCounts.entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { order[it.key] ?: Int.MAX_VALUE })
                .map { it.key to it.value },
        )
    }
}
