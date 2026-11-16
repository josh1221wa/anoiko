// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The numbers here were worked out by hand from the Stages mockup's drawing code (24 × 12 stones, 3 apart). */
class HousePlanTest {
    private val sampleDays = listOf(0, 1, 14, 30, 59, 60, 89, 90, 179, 180, 364, 365, 547)

    private fun close(expected: Float, actual: Float, what: String = "") = assertEquals(expected, actual, 0.01f, what)

    private fun List<PlanStone>.ofKind(kind: StoneKind) = filter { it.kind == kind }

    // ---- Stages ------------------------------------------------------------------------------

    @Test
    fun theWallGrowsIntoAHouseAtTheMilestoneDays() {
        assertEquals(WallStage.COURSES, WallStages.at(0))
        assertEquals(WallStage.COURSES, WallStages.at(59))
        assertEquals(WallStage.ARCH, WallStages.at(60))
        assertEquals(WallStage.ARCH, WallStages.at(89))
        assertEquals(WallStage.KEYSTONE, WallStages.at(90))
        assertEquals(WallStage.KEYSTONE, WallStages.at(179))
        assertEquals(WallStage.ROOF, WallStages.at(180))
        assertEquals(WallStage.ROOF, WallStages.at(364))
        assertEquals(WallStage.HOME, WallStages.at(365))
        assertEquals(WallStage.HOME, WallStages.at(547))
        assertEquals(WallStage.SETTLEMENT, WallStages.at(548))
        assertEquals(WallStage.SETTLEMENT, WallStages.at(3650))
    }

    @Test
    fun screenReadersGetADescriptionForEveryStage() {
        assertEquals("Wall of 14 stones", WallStages.describe(14))
        assertEquals("Wall of 60 stones with an arched doorway", WallStages.describe(60))
        assertEquals("Wall of 90 stones with an arched doorway and its keystone", WallStages.describe(90))
        assertEquals("House of 180 stones with a roof", WallStages.describe(180))
        assertEquals("House of 365 stones with a chimney and a lit doorway", WallStages.describe(365))
        assertTrue(WallStages.describe(900).startsWith("Your house and the settlement"))
    }

    // ---- Courses (before day 60) -------------------------------------------------------------

    @Test
    fun theFirstCourseMatchesTheMockup() {
        // Mockup: 14 stones in 2 rows; the bottom row has 9 stones from x = 10 and the next 8 from x = 23.5.
        val plan = House.compute(14)
        assertEquals(WallStage.COURSES, plan.stage)
        assertEquals(14, plan.laid)
        assertEquals(15, plan.stones.size)
        assertEquals(StoneState.TODAY, plan.stones.last().state)

        val first = plan.stones[0].block
        close(10f, first.x); close(198f, first.y); close(24f, first.w); close(12f, first.h)
        assertEquals(9, plan.stones.count { it.block.y == first.y })
        close(226f, plan.stones[8].block.x)
        val second = plan.stones[9].block
        close(23.5f, second.x); close(183f, second.y)
    }

    @Test
    fun courseStonesAreOneForEachDayAndNothingWaits() {
        (0..59).forEach { days ->
            val plan = House.compute(days)
            assertEquals(days, plan.laid, "laid at day $days")
            assertEquals(1, plan.stones.count { it.state == StoneState.TODAY })
            assertEquals(0, plan.stones.count { it.state == StoneState.WAITING })
            assertEquals(null, plan.doorGlow)
        }
    }

    @Test
    fun theWallGainsARowAboutEveryEightOrNineDays() {
        fun rows(days: Int) = House.compute(days).stones.map { it.block.y }.distinct().size
        assertEquals(1, rows(0))
        assertEquals(2, rows(14)) // the mockup's first course
        assertEquals(4, rows(30)) // the mockup's wall
        assertEquals(7, rows(59))
    }

    @Test
    fun theFirstStoneOfTheStreakSitsOnTheGroundAtTheLeft() {
        val only = House.compute(0).stones.single()
        assertEquals(StoneState.TODAY, only.state)
        close(10f, only.block.x)
        close(House.GROUND, only.block.bottom, "sits on the ground line")
    }

    // ---- The full house at the mockup's size --------------------------------------------------

    @Test
    fun theSpotsInEachStageMatchTheMockup() {
        // Wall rows minus the doorway and the ring around the arch, plus the arch, roof and chimney.
        assertEquals(47, House.slotsAt(WallStage.ARCH, 9))      // 40 wall + 7 arch
        assertEquals(55, House.slotsAt(WallStage.KEYSTONE, 9))  // 48 wall + 7 arch
        assertEquals(78, House.slotsAt(WallStage.ROOF, 9))      // + 8, 6, 5, 3 and 1 roof stones
        assertEquals(80, House.slotsAt(WallStage.HOME, 9))      // + 2 chimney stones
    }

    @Test
    fun theWallLeavesAGapForTheDoorway() {
        val plan = House.planFor(WallStage.KEYSTONE, 9, days = 54)
        assertEquals(48, plan.stones.ofKind(StoneKind.WALL).size)
        val doorway = Block(100f, 150f, 60f, 60f)
        assertTrue(plan.stones.ofKind(StoneKind.WALL).none { it.block.overlaps(doorway) })
    }

    @Test
    fun theArchIsSevenStonesAndTheKeystoneIsSetApart() {
        val arch = House.planFor(WallStage.ARCH, 9, days = 46)
        assertEquals(7, arch.stones.ofKind(StoneKind.ARCH).size)
        assertEquals(0, arch.stones.ofKind(StoneKind.KEYSTONE).size)

        val plan = House.planFor(WallStage.KEYSTONE, 9, days = 54)
        val ring = plan.stones.filter { it.kind == StoneKind.ARCH || it.kind == StoneKind.KEYSTONE }
        assertEquals(7, ring.size)

        // The left foot: centre (94, 153), 12 × 13, turned a quarter turn.
        val foot = ring.first().block
        close(88f, foot.x); close(146.5f, foot.y); close(12f, foot.w); close(13f, foot.h)
        close(-90f, ring.first().rotationDegrees)
        // The keystone: centre (130, 117), 14 × 17, upright.
        val key = plan.stones.ofKind(StoneKind.KEYSTONE).single()
        close(123f, key.block.x); close(108.5f, key.block.y); close(14f, key.block.w); close(17f, key.block.h)
        close(0f, key.rotationDegrees)
        // The right foot mirrors the left.
        close(90f, ring.last().rotationDegrees)
        close(166f - 6f, ring.last().block.x)
    }

    @Test
    fun theArchSitsOverTheDoorwayAndWallStonesKeepOutOfIt() {
        sampleDays.filter { it >= 60 }.forEach { days ->
            val plan = House.compute(days)
            val clearance = 36f + 10f * 9f / plan.columns
            plan.stones.ofKind(StoneKind.WALL).forEach { wall ->
                val cx = wall.block.x + wall.block.w / 2f
                val cy = wall.block.y + wall.block.h / 2f
                if (cy < 150f) assertTrue(hypot(cx - 130f, cy - 153f) >= clearance - 0.01f, "a wall stone is inside the arch at day $days")
            }
        }
    }

    @Test
    fun theRoofIsSteppedStonesInRowsOfEightSixFiveThreeAndOne() {
        val plan = House.planFor(WallStage.HOME, 9, days = 79)
        val roof = plan.stones.ofKind(StoneKind.ROOF)
        assertEquals(23, roof.size)
        val rows = roof.groupBy { it.block.y }.toSortedMap(compareByDescending { it })
        assertEquals(listOf(8, 6, 5, 3, 1), rows.values.map { it.size })
        listOf(78f, 63f, 48f, 33f, 18f).zip(rows.keys.toList()).forEach { (expected, actual) -> close(expected, actual) }
        // The bottom row is centred on the house: 8 stones from x = 23.5.
        close(23.5f, rows.values.first().minOf { it.block.x })
    }

    @Test
    fun theChimneyIsTwoStonesBesideTheTopOfTheRoof() {
        val plan = House.planFor(WallStage.HOME, 9, days = 79)
        val chimney = plan.stones.ofKind(StoneKind.CHIMNEY)
        assertEquals(2, chimney.size)
        chimney.forEach { close(176f, it.block.x) }
        listOf(18f, 33f).zip(chimney.map { it.block.y }.sorted()).forEach { (expected, actual) -> close(expected, actual) }
        assertEquals(0, House.planFor(WallStage.ROOF, 9, days = 77).stones.ofKind(StoneKind.CHIMNEY).size)
    }

    @Test
    fun theDoorwayGlowsOnlyOnceTheHouseIsFinished() {
        assertNull(House.compute(364).doorGlow)
        val glow = assertNotNull(House.compute(365).doorGlow)
        close(100f, glow.x); close(123f, glow.y); close(60f, glow.w); close(87f, glow.h)
        assertEquals(House.GROUND, glow.bottom)
    }

    @Test
    fun roofStonesAndChimneyAppearOnlyInTheirStages() {
        assertEquals(0, House.compute(179).stones.ofKind(StoneKind.ROOF).size)
        assertTrue(House.compute(180).stones.ofKind(StoneKind.ROOF).isNotEmpty())
        assertEquals(0, House.compute(364).stones.ofKind(StoneKind.CHIMNEY).size)
        assertTrue(House.compute(365).stones.ofKind(StoneKind.CHIMNEY).isNotEmpty())
        assertEquals(0, House.compute(89).stones.ofKind(StoneKind.KEYSTONE).size)
        assertEquals(1, House.compute(90).stones.ofKind(StoneKind.KEYSTONE).size)
    }

    // ---- One stone a day, and the house always fits ---------------------------------------------

    @Test
    fun everyDayFillsTheNextSpotAndTheRestWaitFaintly() {
        sampleDays.filter { it >= 60 }.forEach { days ->
            val plan = House.compute(days)
            assertTrue(plan.stones.size >= days + 1, "room for every day at $days")
            assertEquals(days, plan.laid, "laid at day $days")
            assertEquals(1, plan.stones.count { it.state == StoneState.TODAY })
            assertEquals(plan.stones.size - days - 1, plan.stones.count { it.state == StoneState.WAITING })
        }
    }

    @Test
    fun spotsFillInOrderLaidThenTodayThenWaiting() {
        val states = House.compute(200).stones.map { it.state }
        assertEquals(states.sortedBy { it.ordinal }, states)
    }

    @Test
    fun theHouseFillsFromTheGroundUpWallFirstThenArchRoofAndChimney() {
        // Wall spots come before arch, keystone, roof and chimney spots.
        val order = House.compute(547).stones.map { it.kind }.distinct()
        assertEquals(listOf(StoneKind.WALL, StoneKind.ARCH, StoneKind.KEYSTONE, StoneKind.ROOF, StoneKind.CHIMNEY), order)
    }

    @Test
    fun stonesShrinkAsTheHouseGrowsButItsShapeStaysTheSame() {
        val widths = listOf(60, 90, 180, 365, 547).map { House.compute(it).stones.first().block.w }
        widths.zipWithNext().forEach { (before, after) -> assertTrue(after < before, "$after should be smaller than $before") }

        sampleDays.filter { it >= 365 }.forEach { days ->
            val wall = House.compute(days).stones.ofKind(StoneKind.WALL).map { it.block }
            close(10f, wall.minOf { it.x }, "left edge at day $days")
            assertEquals(250f, wall.maxOf { it.right }, 0.5f, "right edge at day $days")
            val roofTop = House.compute(days).stones.ofKind(StoneKind.ROOF).minOf { it.block.y }
            assertTrue(roofTop in 8f..25f, "roof top $roofTop at day $days")
        }
    }

    @Test
    fun theNumberOfColumnsOnlyGrowsWithTheDays() {
        listOf(60, 90, 180, 365, 547).map { House.compute(it).columns }.zipWithNext().forEach { (a, b) -> assertTrue(b >= a) }
        assertEquals(9, House.compute(14).columns)
    }

    @Test
    fun everythingStaysInsideTheSceneAndAboveTheGround() {
        sampleDays.forEach { days ->
            House.compute(days).stones.forEach { s ->
                val b = s.block
                assertTrue(b.x >= -0.5f && b.right <= House.SCENE_WIDTH + 0.5f, "x at day $days")
                assertTrue(b.y >= -0.5f && b.bottom <= House.GROUND + 0.5f, "y at day $days")
            }
        }
    }

    @Test
    fun wallAndRoofStonesNeverOverlapEachOther() {
        listOf(14, 59, 60, 180, 365, 547).forEach { days ->
            val stones = House.compute(days).stones.filter { it.kind == StoneKind.WALL || it.kind == StoneKind.ROOF }.map { it.block }
            for (i in stones.indices) for (j in i + 1 until stones.size) {
                assertFalse(stones[i].overlaps(stones[j]), "stones $i and $j overlap at day $days")
            }
        }
    }

    @Test
    fun aHugeStreakStillGivesAPlanInsteadOfFailing() {
        val plan = House.compute(5_000_000)
        assertTrue(plan.stones.isNotEmpty())
    }

    @Test
    fun blocksKnowWhenTheyOverlap() {
        val a = Block(0f, 0f, 10f, 10f)
        assertTrue(a.overlaps(Block(5f, 5f, 10f, 10f)))
        assertFalse(a.overlaps(Block(10f, 0f, 10f, 10f))) // touching edges don't overlap
        assertFalse(a.overlaps(Block(0f, 20f, 5f, 5f)))
    }
}
