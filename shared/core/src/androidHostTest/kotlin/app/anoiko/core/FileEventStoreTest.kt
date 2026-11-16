// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Clock
import kotlin.time.Instant
import java.io.File
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class FileEventStoreTest {
    private val dir: File = Files.createTempDirectory("anoiko-store").toFile()
    private val file = File(dir, "events.jsonl")
    private val clock = object : Clock {
        override fun now(): Instant = Timestamps.parse("2026-11-16T10:00:00.000Z")
    }
    private val f = EventFactory("d", "h", { "UTC" }, clock, Random(9))

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    @Test
    fun appendsAndReadsBack() {
        val store = FileEventStore(file)
        assertEquals(emptyList(), store.all())
        val first = listOf(f.habitCreated(HabitKind.ALCOHOL), f.streakStarted())
        store.append(first)
        val second = listOf(f.relapsed())
        store.append(second)
        assertEquals(first + second, FileEventStore(file).all(), "a fresh store sees the same log")
    }

    @Test
    fun skipsATornLastLine() {
        val store = FileEventStore(file)
        val events = listOf(f.streakStarted())
        store.append(events)
        file.appendText("{\"id\":\"half-writ", Charsets.UTF_8)
        assertEquals(events, store.all())

        // Appending after the torn line must not glue the new event onto it.
        val next = listOf(f.relapsed())
        store.append(next)
        assertEquals(events + next, store.all())
    }

    @Test
    fun replaceAllAndClear() {
        val store = FileEventStore(file)
        store.append(listOf(f.streakStarted()))
        val replacement = listOf(f.habitCreated(HabitKind.SMOKING))
        store.replaceAll(replacement)
        assertEquals(replacement, store.all())
        store.clear()
        assertFalse(file.exists())
        assertEquals(emptyList(), store.all())
    }

    @Test
    fun keepsNonAsciiText() {
        val store = FileEventStore(file)
        val event = f.reasonsSet(listOf(Reason(text = "Ανοικοδομώ")))
        store.append(listOf(event))
        assertEquals(listOf(event), store.all())
    }
}
