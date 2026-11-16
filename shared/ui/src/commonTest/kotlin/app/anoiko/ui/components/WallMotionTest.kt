// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class WallMotionTest {
    @Test
    fun aResetBringsTheWallDown() {
        assertEquals(WallMotion.FALL, WallMotions.between(before = 100, after = 0))
        assertEquals(WallMotion.FALL, WallMotions.between(before = 1, after = 0))
        assertEquals(WallMotion.FALL, WallMotions.between(before = 40, after = 12)) // a reset dated earlier
    }

    @Test
    fun everyDayOfTheFirstMonthSetsAStone() {
        (0 until 30).forEach { assertEquals(WallMotion.SETTLE, WallMotions.between(it, it + 1), "day $it") }
    }

    @Test
    fun afterTheFirstMonthOnlyTheDaysThatAddAStoneSetOne() {
        // From day 90 to 180 the roof's 23 stones are laid, so 23 of those 90 days set a stone.
        val settling = (90 until 180).count { WallMotions.between(it, it + 1) == WallMotion.SETTLE }
        assertEquals(23, settling)
        (90 until 180).forEach {
            val adds = House.stonesAt(it + 1) > House.stonesAt(it)
            assertEquals(if (adds) WallMotion.SETTLE else WallMotion.NONE, WallMotions.between(it, it + 1), "day $it")
        }
    }

    @Test
    fun nothingMovesWhenTheDaysAreTheSameOrTheHouseIsFinished() {
        assertEquals(WallMotion.NONE, WallMotions.between(before = 50, after = 50))
        assertEquals(WallMotion.NONE, WallMotions.between(before = 0, after = 0))
        assertEquals(WallMotion.NONE, WallMotions.between(before = 400, after = 401))
    }

    @Test
    fun undoAndRestoresJustShowTheNewWall() {
        assertEquals(WallMotion.NONE, WallMotions.between(before = 0, after = 100)) // Undo brings the old wall back
        assertEquals(WallMotion.NONE, WallMotions.between(before = 3, after = 40))
    }

    @Test
    fun aFreshMemoryHasNothingInIt() {
        assertEquals(WallMemory.NONE, WallMemory().days)
    }

    @Test
    fun aWallComingBackAfterARelapseLoggedFromTheFormFalls() {
        // The wall last showed 100 days, the form was on top, and the streak is now 0 when Today returns.
        val memory = WallMemory().also { it.days = 100 }
        val before = memory.days.takeIf { it != WallMemory.NONE } ?: 0
        assertEquals(WallMotion.FALL, WallMotions.between(before, after = 0))
    }
}
