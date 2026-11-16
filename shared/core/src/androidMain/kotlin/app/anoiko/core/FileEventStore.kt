// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile

/**
 * The event log as a JSON Lines file in app-private storage: one event per line, appended.
 * A line torn by a crash mid-write is skipped on read, so earlier events are never lost.
 *
 * Simple and robust for the expected size (thousands of events). It sits behind [EventStore],
 * so it can be swapped for a database later without touching the rest of the app.
 */
class FileEventStore(private val file: File) : EventStore {

    @Synchronized
    override fun all(): List<Event> {
        if (!file.exists()) return emptyList()
        return file.readLines(Charsets.UTF_8)
            .asSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line -> runCatching { AnoikoJson.decodeFromString(Event.serializer(), line) }.getOrNull() }
            .toList()
    }

    @Synchronized
    override fun append(events: List<Event>) {
        if (events.isEmpty()) return
        file.parentFile?.mkdirs()
        // If a crash left a torn last line, start on a fresh line so the new events stay readable.
        val needsNewline = file.length() > 0 && RandomAccessFile(file, "r").use { raf ->
            raf.seek(raf.length() - 1)
            raf.read() != '\n'.code
        }
        FileOutputStream(file, true).use { out ->
            val text = (if (needsNewline) "\n" else "") + events.joinToString(separator = "") { encode(it) + "\n" }
            out.write(text.toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
    }

    @Synchronized
    override fun replaceAll(events: List<Event>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(events.joinToString(separator = "") { encode(it) + "\n" }.toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        if (!tmp.renameTo(file)) {
            file.delete()
            check(tmp.renameTo(file)) { "Couldn't replace the event log" }
        }
    }

    @Synchronized
    override fun clear() {
        file.delete()
        File(file.parentFile, file.name + ".tmp").delete()
    }

    private fun encode(event: Event): String = AnoikoJson.encodeToString(Event.serializer(), event)
}
