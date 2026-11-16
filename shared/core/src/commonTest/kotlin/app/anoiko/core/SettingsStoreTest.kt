// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsStoreTest {
    private val kv = InMemoryKeyValueStore()
    private val settings = SettingsStore(kv)
    private val streakA = Timestamps.parse("2026-10-01T08:00:00.000Z")
    private val streakB = Timestamps.parse("2026-11-01T08:00:00.000Z")

    @Test
    fun defaultsAreFollowSystemAndNoLock() {
        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertFalse(settings.appLockEnabled)
    }

    @Test
    fun themeAndLockAreRemembered() {
        settings.themeMode = ThemeMode.DARK
        settings.appLockEnabled = true
        val reopened = SettingsStore(kv)
        assertEquals(ThemeMode.DARK, reopened.themeMode)
        assertTrue(reopened.appLockEnabled)

        reopened.appLockEnabled = false
        assertFalse(SettingsStore(kv).appLockEnabled)
        assertNull(kv.getString("appLock"))
    }

    @Test
    fun anUnknownThemeFallsBackToSystem() {
        kv.putString("theme", "sepia")
        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId(null))
    }

    @Test
    fun seenMilestonesBelongToOneStreak() {
        assertFalse(settings.hasSeen(streakA, "wall"))
        settings.markSeen(streakA, listOf("first_stone", "wall"))

        assertTrue(settings.hasSeen(streakA, "wall"))
        assertTrue(settings.hasSeen(streakA, "first_stone"))
        assertFalse(settings.hasSeen(streakA, "arch"))
        // After a reset the streak has a new start, so the same milestone is new again.
        assertFalse(settings.hasSeen(streakB, "wall"))
    }

    @Test
    fun theSeenListDoesNotGrowWithoutLimit() {
        repeat(30) { i ->
            val start = plusDays(Timestamps.parse("2026-01-01T00:00:00.000Z"), i)
            settings.markSeen(start, Milestones.ALL.map { it.id })
        }
        val stored = kv.getString("seenMilestones")!!.split(',')
        assertEquals(200, stored.size)
    }

    @Test
    fun clearErasesEverything() {
        settings.themeMode = ThemeMode.LIGHT
        settings.appLockEnabled = true
        settings.markSeen(streakA, listOf("wall"))

        settings.clear()

        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertFalse(settings.appLockEnabled)
        assertFalse(settings.hasSeen(streakA, "wall"))
    }


    private fun plusDays(base: kotlin.time.Instant, days: Int) =
        kotlin.time.Instant.fromEpochMilliseconds(base.toEpochMilliseconds() + days * Streaks.DAY_MILLIS)
}
