// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EventLogTest {
    private var now = Timestamps.parse("2026-11-16T10:00:00.000Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val phone = EventFactory("phone", "h", { "UTC" }, clock, Random(1))
    private val tablet = EventFactory("tablet", "h", { "UTC" }, clock, Random(2))

    @Test
    fun mergeIsAUnionById() {
        val start = phone.streakStarted(Timestamps.parse("2026-10-01T00:00:00.000Z"))
        val a = listOf(start, phone.urgeLogged(2, listOf("bored"), UrgeOutcome.HELD).single())
        val b = listOf(start, tablet.relapsed(Timestamps.parse("2026-11-01T00:00:00.000Z")))
        val merged = EventLog.merge(a, b)
        assertEquals(3, merged.size)
        assertEquals(merged.toSet(), EventLog.merge(b, a).toSet(), "order of merging doesn't matter")
        assertEquals(merged, EventLog.merge(merged, merged), "merging twice changes nothing")
    }

    @Test
    fun retractionsHideTheirTarget() {
        val start = phone.streakStarted(Timestamps.parse("2026-10-01T00:00:00.000Z"))
        val relapse = phone.relapsed()
        val undo = phone.retracted(relapse.id)
        val live = EventLog.live(listOf(start, relapse, undo))
        assertEquals(listOf(start), live)
    }

    @Test
    fun aRetractionCantBeRetracted() {
        val start = phone.streakStarted(Timestamps.parse("2026-10-01T00:00:00.000Z"))
        val relapse = phone.relapsed()
        val undo = phone.retracted(relapse.id)
        val undoTheUndo = phone.retracted(undo.id)
        assertEquals(listOf(start), EventLog.live(listOf(start, relapse, undo, undoTheUndo)))
    }

    @Test
    fun unknownTypesAndNewerVersionsAreKeptButIgnored() {
        val start = phone.streakStarted(Timestamps.parse("2026-10-01T00:00:00.000Z"))
        val future = start.copy(id = "future-1", type = "SomethingNew", payload = buildJsonObject { put("x", JsonPrimitive(1)) })
        val newer = phone.relapsed().copy(id = "newer-1", v = 2)
        val log = listOf(start, future, newer)

        // Survives a JSON round trip untouched.
        val json = AnoikoJson.encodeToString(kotlinx.serialization.builtins.ListSerializer(Event.serializer()), log)
        assertEquals(log, AnoikoJson.decodeFromString(kotlinx.serialization.builtins.ListSerializer(Event.serializer()), json))

        // A v2 relapse doesn't end the streak for a v1 app.
        assertEquals(listOf(Timestamps.parse("2026-10-01T00:00:00.000Z")), Streaks.boundaries(log))
        assertTrue(EventLog.live(log).any { it.type == "SomethingNew" })
    }

    @Test
    fun timestampsAreWrittenWithMilliseconds() {
        val e = phone.streakStarted(Timestamps.parse("2026-10-01T08:00:00Z"))
        val json = AnoikoJson.encodeToString(Event.serializer(), e)
        assertTrue("\"occurredAt\":\"2026-10-01T08:00:00.000Z\"" in json, json)
    }

    @Test
    fun habitAndLatestReasons() {
        val habit = phone.habitCreated(HabitKind.SOCIAL_MEDIA)
        val first = phone.reasonsSet(listOf(Reason(preset = "focus")))
        now = Timestamps.parse("2026-11-16T11:00:00.000Z")
        val second = phone.reasonsSet(listOf(Reason(text = "My own words"), Reason(preset = "sleep")))
        val log = listOf(second, habit, first)
        assertEquals(HabitKind.SOCIAL_MEDIA, EventLog.habit(log)?.second?.kind)
        assertEquals(listOf(Reason(text = "My own words"), Reason(preset = "sleep")), EventLog.reasons(log))
    }
}
