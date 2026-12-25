// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.Milestones
import kotlin.test.Test
import kotlin.test.assertEquals

class ResetCopyTest {
    private fun word(days: Int) = ResetCopy.text(days, days).lead.removePrefix("Your ").removeSuffix(" comes down. ")

    @Test
    fun aStreakUnderAYearKeepsTheUsualWords() {
        val usual = "The wall comes down and the counter goes back to zero. You build again from the first stone. "
        assertEquals("${usual}47 days stay your best, the height to beat.", ResetCopy.text(47, 47).toString())
        assertEquals("${usual}1 day stays your best, the height to beat.", ResetCopy.text(0, 1).toString())
        assertEquals(usual, ResetCopy.text(364, 364).lead)
    }

    @Test
    fun aLongStreakGetsTheGentlerWords() {
        assertEquals(
            "Your town comes down. 1,825 days stay your best, and you already know how to build one.",
            ResetCopy.text(1825, 1825).toString(),
        )
    }

    @Test
    fun theWordFollowsWhatTodayShows() {
        val expected = mapOf(
            "home" to "house", "hearth" to "house", "hamlet" to "hamlet", "village" to "village", "agora" to "village",
            "town" to "town", "walled_town" to "town", "polis" to "city", "acropolis" to "city", "theatre" to "city",
            "parthenon" to "city",
        )
        val long = Milestones.ALL.filter { it.days >= ResetCopy.LONG_STREAK_DAYS }
        assertEquals(expected, long.associate { it.id to word(it.days) })
        assertEquals("house", word(729))
        assertEquals("town", word(2554))
    }

    @Test
    fun theCurrentStreakDecidesTheWordsNotTheBest() {
        assertEquals("The wall comes down", ResetCopy.text(20, 2000).lead.take(19))
        assertEquals(
            "Your house comes down. 2,000 days stay your best, and you already know how to build one.",
            ResetCopy.text(400, 2000).toString(),
        )
    }
}
