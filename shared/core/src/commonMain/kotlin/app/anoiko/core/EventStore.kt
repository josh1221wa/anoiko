// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

/**
 * Durable, device-local storage for the event log. Implementations must be append-only in
 * normal use; [replaceAll] exists only for "Replace" restores and [clear] for Delete everything.
 */
interface EventStore {
    fun all(): List<Event>
    fun append(events: List<Event>)
    fun replaceAll(events: List<Event>)
    /** Physically erases the log (Settings › Delete everything). */
    fun clear()
}

/** In-memory store for tests and previews. */
class InMemoryEventStore(initial: List<Event> = emptyList()) : EventStore {
    private val events = initial.toMutableList()
    override fun all(): List<Event> = events.toList()
    override fun append(events: List<Event>) { this.events += events }
    override fun replaceAll(events: List<Event>) { this.events.clear(); this.events += events }
    override fun clear() { events.clear() }
}
