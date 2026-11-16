// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class EventFactoryTest {
    private var now = Timestamps.parse("2026-11-16T10:00:00.123Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val factory = EventFactory("dev-1", "habit-1", { "Europe/Amsterdam" }, clock, Random(1))

    @Test
    fun fillsTheEnvelope() {
        val e = factory.streakStarted()
        assertEquals(EventTypes.STREAK_STARTED, e.type)
        assertEquals(1, e.v)
        assertEquals("habit-1", e.habitId)
        assertEquals("dev-1", e.deviceId)
        assertEquals("Europe/Amsterdam", e.tz)
        assertEquals(now, e.occurredAt)
        assertEquals(now, e.recordedAt)
        assertTrue(Regex("^[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$").matches(e.id))
    }

    @Test
    fun backdatingIsAllowedButNotTheFuture() {
        val earlier = Timestamps.parse("2026-11-16T07:30:00.000Z")
        assertEquals(earlier, factory.relapsed(earlier).occurredAt)
        assertFailsWith<IllegalArgumentException> {
            factory.relapsed(Timestamps.parse("2026-11-16T10:00:01.000Z"))
        }
    }

    @Test
    fun timesAreTruncatedToMilliseconds() {
        now = Instant.fromEpochSeconds(1_800_000_000, 123_456_789)
        val e = factory.streakStarted()
        assertEquals(Instant.fromEpochMilliseconds(1_800_000_000_123), e.occurredAt)
    }

    @Test
    fun relapsedUrgeAlsoWritesALinkedRelapse() {
        val events = factory.urgeLogged(4, listOf("late_night"), UrgeOutcome.RELAPSED)
        assertEquals(2, events.size)
        val (urge, relapse) = events
        assertEquals(EventTypes.URGE_LOGGED, urge.type)
        assertEquals(EventTypes.RELAPSED, relapse.type)
        assertEquals(urge.id, relapse.payloadAs<RelapsedPayload>()?.fromUrgeId)
        assertEquals(1, factory.urgeLogged(2, emptyList(), UrgeOutcome.HELD).size)
    }

    @Test
    fun rejectsInvalidInput() {
        assertFailsWith<IllegalArgumentException> { factory.habitCreated(HabitKind.PORN, "label") }
        assertFailsWith<IllegalArgumentException> { factory.habitCreated(HabitKind.OTHER, "x".repeat(41)) }
        assertFailsWith<IllegalArgumentException> { factory.urgeLogged(6, emptyList(), UrgeOutcome.HELD) }
        assertFailsWith<IllegalArgumentException> { factory.urgeLogged(3, listOf("nope"), UrgeOutcome.HELD) }
        assertFailsWith<IllegalArgumentException> {
            factory.reasonsSet(List(4) { Reason(preset = "focus") })
        }
        assertFailsWith<IllegalArgumentException> { factory.reasonsSet(listOf(Reason(preset = "focus", text = "both"))) }
    }

    @Test
    fun blankOptionalTextBecomesNull() {
        val habit = factory.habitCreated(HabitKind.OTHER, "   ")
        assertEquals(null, habit.payloadAs<HabitCreatedPayload>()?.label)
    }

    @Test
    fun idsAreUniqueAndTimeOrdered() {
        val a = factory.streakStarted()
        now = Timestamps.parse("2026-11-16T10:00:01.000Z")
        val b = factory.streakStarted()
        assertNotEquals(a.id, b.id)
        assertTrue(a.id < b.id, "UUIDv7 ids sort by creation time")
    }
}
