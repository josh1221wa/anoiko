// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class CorrectionsTest {
    private val now = Timestamps.parse("2026-11-16T12:00:00.000Z")
    private val clock = object : kotlin.time.Clock {
        override fun now() = now
    }
    private val f = EventFactory("d", "h", { "UTC" }, clock, Random(5))

    private val start = f.streakStarted(Timestamps.parse("2026-10-01T08:00:00.000Z"))
    private val firstReset = f.relapsed(Timestamps.parse("2026-10-20T20:00:00.000Z"))
    private val secondReset = f.relapsed(Timestamps.parse("2026-11-05T09:00:00.000Z"))
    private val log = listOf(f.habitCreated(HabitKind.PORN), start, secondReset, firstReset)

    private fun at(text: String) = Timestamps.parse(text)

    private fun edit(id: String, time: String) = Corrections.editTime(log, id, at(time), f, now)

    @Test
    fun markersListTheStartThenEveryResetInOrder() {
        val markers = Corrections.markers(log)
        assertEquals(listOf(MarkerKind.START, MarkerKind.RELAPSE, MarkerKind.RELAPSE), markers.map { it.kind })
        assertEquals(listOf(start.id, firstReset.id, secondReset.id), markers.map { it.event.id })
    }

    @Test
    fun retractedAndEarlierResetsAreNotMarkers() {
        val beforeStart = f.relapsed(Timestamps.parse("2026-09-01T00:00:00.000Z"))
        val withRetraction = log + beforeStart + f.retracted(firstReset.id)
        assertEquals(listOf(start.id, secondReset.id), Corrections.markers(withRetraction).map { it.event.id })
        assertEquals(emptyList(), Corrections.markers(emptyList()))
    }

    @Test
    fun editingAResetRetractsTheOldEventAndWritesANewOne() {
        val result = assertIs<EditResult.Ok>(edit(firstReset.id, "2026-10-22T18:30:00.000Z"))
        assertEquals(listOf(EventTypes.EVENT_RETRACTED, EventTypes.RELAPSED), result.events.map { it.type })
        assertEquals(firstReset.id, result.events[0].payloadAs<EventRetractedPayload>()?.targetId)
        assertEquals(at("2026-10-22T18:30:00.000Z"), result.events[1].occurredAt)

        val corrected = Streaks.boundaries(log + result.events)
        assertEquals(at("2026-10-22T18:30:00.000Z"), corrected[1])
        assertEquals(3, corrected.size)
    }

    @Test
    fun editingTheStartMovesTheWholeHistory() {
        val result = assertIs<EditResult.Ok>(edit(start.id, "2026-09-25T07:00:00.000Z"))
        assertEquals(EventTypes.STREAK_STARTED, result.events[1].type)
        assertEquals(at("2026-09-25T07:00:00.000Z"), Streaks.boundaries(log + result.events).first())
    }

    @Test
    fun aResetKeepsItsLinkToTheUrgeItCameFrom() {
        val urge = f.urgeLogged(4, listOf("bored"), UrgeOutcome.RELAPSED, at = at("2026-11-10T22:00:00.000Z"))
        val linked = urge[1]
        val result = assertIs<EditResult.Ok>(
            Corrections.editTime(log + urge, linked.id, at("2026-11-10T22:30:00.000Z"), f, now),
        )
        assertEquals(urge[0].id, result.events[1].payloadAs<RelapsedPayload>()?.fromUrgeId)
    }

    @Test
    fun aMarkerCannotPassItsNeighboursOrReachTheFuture() {
        assertEquals(EditResult.Rejected(TimeProblem.TOO_EARLY), edit(firstReset.id, "2026-10-01T08:00:00.000Z"))
        assertEquals(EditResult.Rejected(TimeProblem.TOO_EARLY), edit(firstReset.id, "2026-09-30T00:00:00.000Z"))
        assertEquals(EditResult.Rejected(TimeProblem.TOO_LATE), edit(firstReset.id, "2026-11-05T09:00:00.000Z"))
        assertEquals(EditResult.Rejected(TimeProblem.TOO_LATE), edit(start.id, "2026-10-21T00:00:00.000Z"))
        assertEquals(EditResult.Rejected(TimeProblem.IN_FUTURE), edit(secondReset.id, "2026-11-17T00:00:00.000Z"))
        assertEquals(EditResult.Rejected(TimeProblem.NOT_FOUND), edit("missing", "2026-10-10T00:00:00.000Z"))
    }

    @Test
    fun theLastResetCanMoveRightUpToNow() {
        assertIs<EditResult.Ok>(edit(secondReset.id, "2026-11-16T12:00:00.000Z"))
    }

    @Test
    fun aNewResetMustFallAfterTheCurrentStreakStartedAndNotInTheFuture() {
        assertNull(Corrections.resetTimeProblem(log, at("2026-11-16T11:00:00.000Z"), now))
        assertNull(Corrections.resetTimeProblem(log, now, now))
        assertEquals(TimeProblem.TOO_EARLY, Corrections.resetTimeProblem(log, secondReset.occurredAt, now))
        assertEquals(TimeProblem.TOO_EARLY, Corrections.resetTimeProblem(log, at("2026-11-01T00:00:00.000Z"), now))
        assertEquals(TimeProblem.IN_FUTURE, Corrections.resetTimeProblem(log, at("2026-11-16T12:00:01.000Z"), now))
        assertEquals(TimeProblem.NOT_FOUND, Corrections.resetTimeProblem(emptyList(), now, now))
    }
}
