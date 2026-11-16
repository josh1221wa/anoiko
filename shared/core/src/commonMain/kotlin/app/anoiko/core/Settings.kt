// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Instant

enum class ThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

/** The smallest key-value storage the settings need. Each platform backs it with its own store. */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
    fun clear()
}

class InMemoryKeyValueStore : KeyValueStore {
    private val values = mutableMapOf<String, String>()
    override fun getString(key: String): String? = values[key]
    override fun putString(key: String, value: String) { values[key] = value }
    override fun remove(key: String) { values.remove(key) }
    override fun clear() { values.clear() }
}

/**
 * Per-device preferences (spec/data-model.md, "What is not in the log"): theme, app lock and the
 * "milestone seen" flags. They are never backed up or synced, and Delete everything clears them.
 */
class SettingsStore(private val store: KeyValueStore) {

    var themeMode: ThemeMode
        get() = ThemeMode.fromId(store.getString(THEME))
        set(value) = store.putString(THEME, value.id)

    var appLockEnabled: Boolean
        get() = store.getString(APP_LOCK) == "1"
        set(value) = if (value) store.putString(APP_LOCK, "1") else store.remove(APP_LOCK)

    /**
     * Whether the card for [milestoneId] was already shown during the streak that began at
     * [streakStart]. Keyed by the streak, so reaching the same milestone again after a reset
     * shows the card again, while Undo (which restores the old streak) does not repeat it.
     */
    fun hasSeen(streakStart: Instant, milestoneId: String): Boolean = key(streakStart, milestoneId) in seen()

    fun markSeen(streakStart: Instant, milestoneIds: Collection<String>) {
        val updated = (seen() + milestoneIds.map { key(streakStart, it) }).takeLast(MAX_SEEN)
        store.putString(SEEN, updated.joinToString(","))
    }

    /** Erases every setting (Settings › Delete everything). */
    fun clear() = store.clear()

    private fun seen(): List<String> = store.getString(SEEN)?.split(',')?.filter { it.isNotEmpty() }.orEmpty()

    private fun key(streakStart: Instant, id: String) = "${streakStart.toEpochMilliseconds()}:$id"

    private companion object {
        const val THEME = "theme"
        const val APP_LOCK = "appLock"
        const val SEEN = "seenMilestones"
        const val MAX_SEEN = 200
    }
}
