// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.Milestones
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MilestoneCopyTest {
    private fun milestones(vararg ids: String) = ids.map { id -> Milestones.ALL.first { it.id == id } }

    @Test
    fun everyMilestoneHasAMessage() {
        Milestones.ALL.forEach { m -> assertTrue(MilestoneCopy.message(m.id).isNotBlank(), m.id) }
        assertEquals("", MilestoneCopy.message("nonsense"))
    }

    @Test
    fun noMessageShamesOrUsesGamifiedPunishment() {
        val banned = listOf("fail", "lose", "lost", "streak broken", "shame", "weak")
        Milestones.ALL.forEach { m ->
            val text = MilestoneCopy.message(m.id).lowercase()
            assertTrue(banned.none { it in text }, m.id)
        }
    }

    @Test
    fun theWallCardMatchesTheMockup() {
        val card = MilestoneCopy.moment(milestones("first_stone", "footing", "foundation", "first_course", "wall"))!!
        assertEquals("Wall", card.name)
        assertEquals("Day 30 · milestone 5 of 19", card.dayLabel)
        assertEquals("Next: Arch at 60 days", card.nextLabel)
        assertEquals(5, card.coveredIds.size)
        assertTrue(card.message.startsWith("Thirty days, one stone on another"))
    }

    @Test
    fun theNewestUnseenMilestoneLeadsAndOlderOnesAreCovered() {
        val card = MilestoneCopy.moment(milestones("foundation", "footing"))!!
        assertEquals("Foundation", card.name)
        assertEquals(listOf("foundation", "footing"), card.coveredIds)
    }

    @Test
    fun thousandsGetSeparatorsAndTheLastStageHasNoNext() {
        val village = MilestoneCopy.moment(milestones("village"))!!
        assertEquals("Day 1,095 · milestone 12 of 19", village.dayLabel)
        assertEquals("Next: Agora at 1,460 days", village.nextLabel)

        val last = MilestoneCopy.moment(milestones("parthenon"))!!
        assertNull(last.nextLabel)
        assertEquals("Day 3,650 · milestone 19 of 19", last.dayLabel)
    }

    @Test
    fun nothingUnseenMeansNoCard() {
        assertNull(MilestoneCopy.moment(emptyList()))
    }
}
