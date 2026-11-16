// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.EventFactory
import app.anoiko.core.HabitKind
import app.anoiko.core.Timestamps
import kotlinx.datetime.TimeZone
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

class ScreenTextTest {
    @Test
    fun thePassphraseHintGuidesWithoutScolding() {
        assertEquals("At least 8 characters. A few random words work well.", PassphraseHint.text(""))
        assertEquals("7 more characters to go.", PassphraseHint.text("a"))
        assertEquals("1 more character to go.", PassphraseHint.text("1234567"))
        assertEquals("That works. A longer phrase is stronger.", PassphraseHint.text("12345678"))
        assertEquals("That works. A longer phrase is stronger.", PassphraseHint.text("123456789012345"))
        assertEquals("Strong.", PassphraseHint.text("correct horse battery"))
    }

    @Test
    fun aFinishedRestoreSaysWhatWasAdded() {
        assertEquals("Added 12 entries.", Labels.importDone(12, 0))
        assertEquals("Added 1 entry.", Labels.importDone(1, 0))
        assertEquals("Everything in the file was already here.", Labels.importDone(0, 0))
        assertEquals("Added 3 entries. 2 entries in the file couldn't be read and were skipped.", Labels.importDone(3, 2))
        assertEquals("Added 3 entries. 1 entry in the file couldn't be read and was skipped.", Labels.importDone(3, 1))
    }

    @Test
    fun theTimesEditorListsTheStartThenEachReset() {
        val now = Timestamps.parse("2026-11-16T12:00:00.000Z")
        val clock = object : Clock {
            override fun now(): Instant = now
        }
        val f = EventFactory("d", "h", { "UTC" }, clock, Random(4))
        val start = f.streakStarted(Timestamps.parse("2026-10-01T08:00:00.000Z"))
        val first = f.relapsed(Timestamps.parse("2026-10-20T20:00:00.000Z"))
        val second = f.relapsed(Timestamps.parse("2026-11-05T09:30:00.000Z"))
        val log = listOf(f.habitCreated(HabitKind.PORN), second, start, first)

        val rows = UiStates.markers(log, TimeZone.UTC)

        assertEquals(listOf("Start", "Reset 1", "Reset 2"), rows.map { it.title })
        assertEquals(listOf(start.id, first.id, second.id), rows.map { it.id })
        assertEquals("Thu 1 Oct 2026, 08:00", rows[0].whenText)
        assertEquals("Thu 5 Nov 2026, 09:30", rows[2].whenText)
        assertNull(rows[0].previousAt)
        assertEquals(start.occurredAt, rows[1].previousAt)
        assertEquals(first.occurredAt, rows[2].previousAt)
    }

    @Test
    fun noStartMeansNoRows() {
        assertEquals(emptyList(), UiStates.markers(emptyList(), TimeZone.UTC))
    }
}
