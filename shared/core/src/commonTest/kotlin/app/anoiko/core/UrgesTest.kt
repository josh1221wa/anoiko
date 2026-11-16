// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class UrgesTest {
    private val clock = object : Clock {
        override fun now(): Instant = Timestamps.parse("2026-11-16T12:00:00.000Z")
    }
    private val f = EventFactory("d", "h", { "UTC" }, clock, Random(5))

    private fun urge(at: String, vararg triggers: String, outcome: UrgeOutcome = UrgeOutcome.HELD) =
        f.urgeLogged(3, triggers.toList(), outcome, at = Timestamps.parse(at))

    @Test
    fun bucketBoundaries() {
        assertEquals(TimeBucket.NIGHT, Urges.bucket(4))
        assertEquals(TimeBucket.MORNING, Urges.bucket(5))
        assertEquals(TimeBucket.AFTERNOON, Urges.bucket(12))
        assertEquals(TimeBucket.EVENING, Urges.bucket(17))
        assertEquals(TimeBucket.NIGHT, Urges.bucket(22))
    }

    @Test
    fun countsPatterns() {
        val urges = urge("2026-11-10T23:40:00.000Z", "late_night", "phone_in_bed") +
            urge("2026-11-11T23:10:00.000Z", "late_night") +
            urge("2026-11-12T13:05:00.000Z", "stressed") +
            urge("2026-11-13T08:00:00.000Z", "bored", outcome = UrgeOutcome.RELAPSED)
        val stats = Urges.stats(urges, TimeZone.UTC)
        assertEquals(4, stats.total)
        assertEquals(3, stats.held)
        assertEquals(1, stats.relapsed)
        assertEquals(2, stats.byBucket[TimeBucket.NIGHT])
        assertEquals(1, stats.byBucket[TimeBucket.AFTERNOON])
        assertEquals(1, stats.byBucket[TimeBucket.MORNING])
        assertEquals(0, stats.byBucket[TimeBucket.EVENING])
        assertEquals("late_night" to 2, stats.topTriggers.first())
    }

    @Test
    fun deletedUrgesDontCount() {
        val kept = urge("2026-11-10T20:00:00.000Z", "tired")
        val deleted = urge("2026-11-11T20:00:00.000Z", "bored").single()
        val stats = Urges.stats(kept + deleted + f.retracted(deleted.id), TimeZone.UTC)
        assertEquals(1, stats.total)
    }

    @Test
    fun entriesAreNewestFirst() {
        val events = urge("2026-11-10T20:00:00.000Z") + urge("2026-11-12T20:00:00.000Z")
        val times = Urges.entries(events).map { it.first.occurredAt }
        assertEquals(times.sortedDescending(), times)
    }
}
