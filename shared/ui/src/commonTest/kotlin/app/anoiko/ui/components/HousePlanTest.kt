// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The numbers here come from the Stages mockup's cards: 24 × 12 stones, 3 apart, and 14, 30, 47, 55, 78 and 80 stones. */
class HousePlanTest {
    private fun close(expected: Float, actual: Float, what: String = "") = assertEquals(expected, actual, 0.01f, what)

    private fun List<PlanStone>.laid() = filter { it.state == StoneState.LAID }

    private fun List<PlanStone>.ofKind(kind: StoneKind) = filter { it.kind == kind }

    private val sampleDays = listOf(0, 1, 7, 14, 30, 45, 59, 60, 75, 89, 90, 135, 179, 180, 270, 364, 365, 547)

    // ---- Stages and the stone count ----------------------------------------------------------

    @Test
    fun theWallGrowsIntoAHouseAtTheMilestoneDays() {
        assertEquals(WallStage.COURSES, WallStages.at(59))
        assertEquals(WallStage.ARCH, WallStages.at(60))
        assertEquals(WallStage.ARCH, WallStages.at(89))
        assertEquals(WallStage.KEYSTONE, WallStages.at(90))
        assertEquals(WallStage.ROOF, WallStages.at(180))
        assertEquals(WallStage.ROOF, WallStages.at(364))
        assertEquals(WallStage.HOME, WallStages.at(365))
        assertEquals(WallStage.HOME, WallStages.at(547))
        assertEquals(WallStage.SETTLEMENT, WallStages.at(548))
    }

    @Test
    fun theStoneCountMatchesTheMockupCardsOnTheirDays() {
        val cards = mapOf(0 to 0, 1 to 1, 3 to 3, 7 to 7, 14 to 14, 30 to 30, 60 to 47, 90 to 55, 180 to 78, 365 to 80)
        cards.forEach { (day, stones) -> assertEquals(stones, House.stonesAt(day), "day $day") }
        assertEquals(80, House.stonesAt(547))
        assertEquals(80, House.stonesAt(100_000))
    }

    @Test
    fun theFirstThirtyDaysLayOneStoneADay() {
        (0..30).forEach { assertEquals(it, House.stonesAt(it), "day $it") }
    }

    @Test
    fun afterThatTheWallGrowsTowardTheNextCardNeverShrinkingAndNeverFasterThanADay() {
        (0 until 600).forEach { d ->
            val step = House.stonesAt(d + 1) - House.stonesAt(d)
            assertTrue(step in 0..1, "day $d to ${d + 1}: $step stones")
        }
    }

    @Test
    fun theSlowerPeriodsAddTheStonesTheCardsNeed() {
        // 30 to 60: 17 stones; 60 to 90: 8; 90 to 180: the 23 stones of the roof; 180 to 365: the 2 of the chimney.
        assertEquals(17, House.stonesAt(60) - House.stonesAt(30))
        assertEquals(8, House.stonesAt(90) - House.stonesAt(60))
        assertEquals(23, House.stonesAt(180) - House.stonesAt(90))
        assertEquals(2, House.stonesAt(365) - House.stonesAt(180))
    }

    @Test
    fun screenReadersGetADescriptionForEveryStage() {
        assertEquals("Wall of 14 stones", WallStages.describe(14))
        assertEquals("Wall of 47 stones with an arched doorway", WallStages.describe(60))
        assertEquals("Wall of 55 stones with an arched doorway and its keystone", WallStages.describe(90))
        assertEquals("House of 78 stones with a roof", WallStages.describe(180))
        assertEquals("House of 80 stones with a chimney and a lit doorway", WallStages.describe(365))
        assertTrue(WallStages.describe(900).startsWith("Your house and the settlement"))
    }

    @Test
    fun eachDayBelongsToOneDrawing() {
        assertEquals(PlanKind.COURSES, House.planKindAt(0))
        assertEquals(PlanKind.COURSES, House.planKindAt(59))
        assertEquals(PlanKind.ARCH_WALL, House.planKindAt(60))
        assertEquals(PlanKind.ARCH_WALL, House.planKindAt(89))
        assertEquals(PlanKind.ROOFED, House.planKindAt(90))
        assertEquals(PlanKind.ROOFED, House.planKindAt(179))
        assertEquals(PlanKind.HOME, House.planKindAt(180))
        assertEquals(PlanKind.HOME, House.planKindAt(547))
    }

    // ---- Courses (before day 60) -------------------------------------------------------------

    @Test
    fun theFirstCourseMatchesTheMockup() {
        // Mockup: 14 stones in 2 rows; the bottom row has 9 stones from x = 10 and the next 8 from x = 23.5.
        val plan = House.compute(14)
        assertEquals(PlanKind.COURSES, plan.kind)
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
    fun theFirstStoneIsJustAnOutlineOnTheGroundAtTheLeft() {
        val only = House.compute(0).stones.single()
        assertEquals(StoneState.TODAY, only.state) // mockup 07
        close(10f, only.block.x)
        close(House.GROUND, only.block.bottom)
    }

    @Test
    fun theWallGainsARowAboutEveryEightOrNineStones() {
        fun rows(days: Int) = House.compute(days).stones.map { it.block.y }.distinct().size
        assertEquals(1, rows(0))
        assertEquals(2, rows(14)) // the mockup's first course
        assertEquals(4, rows(30)) // the mockup's wall
        assertEquals(6, rows(59)) // 46 stones and the next outlined
    }

    // ---- The cards at their milestone ----------------------------------------------------------

    @Test
    fun theSpotsInEachDrawingMatchTheMockup() {
        assertEquals(55, House.slotsOf(PlanKind.ARCH_WALL).size)  // 47 of the Arch card + the row above
        assertEquals(78, House.slotsOf(PlanKind.ROOFED).size)     // + 8, 6, 5, 3 and 1 roof stones
        assertEquals(80, House.slotsOf(PlanKind.HOME).size)       // + 2 chimney stones
    }

    @Test
    fun theFirstFortySevenStonesOfTheWallAreTheArchCard() {
        val kinds = House.slotsOf(PlanKind.ARCH_WALL).map { it.kind }
        assertEquals(List(40) { StoneKind.WALL }, kinds.take(40))        // rows 0 to 6 around the doorway
        assertEquals(List(7) { StoneKind.ARCH }, kinds.subList(40, 47))   // the arch of seven stones
        assertEquals(List(8) { StoneKind.WALL }, kinds.drop(47))          // then the row above
    }

    @Test
    fun theArchCardAtDaySixty() {
        val plan = House.compute(60)
        assertEquals(47, plan.laid)
        val laid = plan.stones.laid()
        assertEquals(40, laid.ofKind(StoneKind.WALL).size)
        assertEquals(7, laid.ofKind(StoneKind.ARCH).size)
        assertEquals(0, laid.ofKind(StoneKind.KEYSTONE).size, "no keystone yet")
        assertNull(plan.doorGlow)

        val ring = laid.filter { it.kind == StoneKind.ARCH }
        // The left foot: centre (94, 153), 12 × 13, turned a quarter turn. The top stone is the same size as the rest.
        close(88f, ring.first().block.x); close(146.5f, ring.first().block.y); close(12f, ring.first().block.w); close(13f, ring.first().block.h)
        close(-90f, ring.first().rotationDegrees)
        close(124f, ring[3].block.x); close(110.5f, ring[3].block.y); close(12f, ring[3].block.w); close(13f, ring[3].block.h)
        close(90f, ring.last().rotationDegrees)
    }

    @Test
    fun theKeystoneCardAtDayNinety() {
        val plan = House.compute(90)
        assertEquals(55, plan.laid)
        val key = plan.stones.laid().ofKind(StoneKind.KEYSTONE).single()
        // The keystone: centre (130, 117), 14 × 17, upright, set in parchment.
        close(123f, key.block.x); close(108.5f, key.block.y); close(14f, key.block.w); close(17f, key.block.h)
        close(0f, key.rotationDegrees)
        assertEquals(48, plan.stones.laid().ofKind(StoneKind.WALL).size)
        assertEquals(0, plan.stones.laid().ofKind(StoneKind.ROOF).size)
    }

    @Test
    fun theKeystoneLocksInOnTheNinetiethDayAndNotBefore() {
        assertEquals(0, House.compute(89).stones.ofKind(StoneKind.KEYSTONE).size)
        assertEquals(1, House.compute(90).stones.ofKind(StoneKind.KEYSTONE).size)
    }

    @Test
    fun theRoofCardAtDayOneEighty() {
        val plan = House.compute(180)
        assertEquals(78, plan.laid)
        val roof = plan.stones.laid().ofKind(StoneKind.ROOF)
        assertEquals(23, roof.size)
        val rows = roof.groupBy { it.block.y }.toSortedMap(compareByDescending { it })
        assertEquals(listOf(8, 6, 5, 3, 1), rows.values.map { it.size })
        listOf(78f, 63f, 48f, 33f, 18f).zip(rows.keys.toList()).forEach { (expected, actual) -> close(expected, actual) }
        close(23.5f, rows.values.first().minOf { it.block.x }) // the bottom row: 8 stones from x = 23.5
        assertEquals(0, plan.stones.laid().ofKind(StoneKind.CHIMNEY).size)
    }

    @Test
    fun theHomeCardAtDayThreeSixtyFive() {
        val plan = House.compute(365)
        assertEquals(80, plan.laid)
        val chimney = plan.stones.laid().ofKind(StoneKind.CHIMNEY)
        assertEquals(2, chimney.size)
        chimney.forEach { close(176f, it.block.x) }
        listOf(18f, 33f).zip(chimney.map { it.block.y }.sorted()).forEach { (expected, actual) -> close(expected, actual) }
        // Complete: nothing left to lay.
        assertEquals(0, plan.stones.count { it.state == StoneState.TODAY })
        // And the doorway glows.
        val glow = assertNotNull(plan.doorGlow)
        close(100f, glow.x); close(123f, glow.y); close(60f, glow.w); close(87f, glow.h)
        assertEquals(House.GROUND, glow.bottom)
    }

    @Test
    fun theDoorwayGlowsOnlyOnceTheHouseIsFinished() {
        assertNull(House.compute(364).doorGlow)
        assertNotNull(House.compute(365).doorGlow)
        assertNotNull(House.compute(547).doorGlow)
    }

    @Test
    fun theChimneyIsBuiltDuringTheSecondHalfOfTheFirstYear() {
        assertEquals(0, House.compute(180).stones.laid().ofKind(StoneKind.CHIMNEY).size)
        assertEquals(1, House.compute(270).stones.laid().ofKind(StoneKind.CHIMNEY).size)
        assertEquals(2, House.compute(364).stones.laid().ofKind(StoneKind.CHIMNEY).size)
    }

    // ---- Growing, never shrinking -----------------------------------------------------------------

    @Test
    fun everyDayLaysExactlyTheCountedStonesAndNextOutlinesTheFollowingOne() {
        sampleDays.forEach { days ->
            val plan = House.compute(days)
            assertEquals(House.stonesAt(days), plan.laid, "laid at day $days")
            val outlined = plan.stones.count { it.state == StoneState.TODAY }
            val full = plan.laid == House.slotsOf(plan.kind).size // nothing left to lay (day 89 holds the whole wall, waiting for the keystone)
            assertEquals(if (full) 0 else 1, outlined, "outline at day $days")
            // Only laid stones and, at most, the one outlined stone are drawn.
            assertEquals(plan.laid + outlined, plan.stones.size)
        }
    }

    @Test
    fun spotsFillInOrderLaidThenTheNextOne() {
        val states = House.compute(200).stones.map { it.state }
        assertEquals(states.sortedBy { it.ordinal }, states)
    }

    @Test
    fun stonesNeverShrinkOrGrow() {
        sampleDays.forEach { days ->
            House.compute(days).stones.filter { it.kind == StoneKind.WALL || it.kind == StoneKind.ROOF || it.kind == StoneKind.CHIMNEY }.forEach {
                close(24f, it.block.w, "width at day $days")
                close(12f, it.block.h, "height at day $days")
            }
        }
    }

    @Test
    fun theWallOnlyGrowsWithinADrawing() {
        listOf(60 to 89, 90 to 179, 180 to 547).forEach { (from, to) ->
            val earlier = House.compute(from).stones.laid().map { it.block }
            val later = House.compute(to).stones.laid().map { it.block }
            assertEquals(earlier, later.take(earlier.size), "from day $from to $to")
        }
    }

    @Test
    fun theKeystoneIsTheOnlyStoneThatChangesWhenItLocksIn() {
        val before = House.compute(89).stones.laid()
        val after = House.compute(90).stones.laid()
        val changed = before.indices.filter { before[it].block != after[it].block }
        assertEquals(1, changed.size)
        assertEquals(StoneKind.KEYSTONE, after[changed.single()].kind)
    }

    @Test
    fun theWallKeepsClearOfTheDoorwayAndTheArch() {
        sampleDays.filter { it >= 60 }.forEach { days ->
            val plan = House.compute(days)
            val doorway = Block(100f, 150f, 60f, 60f)
            plan.stones.ofKind(StoneKind.WALL).forEach { wall ->
                assertFalse(wall.block.overlaps(doorway), "a wall stone is in the doorway at day $days")
                val cx = wall.block.x + wall.block.w / 2f
                val cy = wall.block.y + wall.block.h / 2f
                if (cy < 150f) assertTrue(hypot(cx - 130f, cy - 153f) >= 46f - 0.01f, "a wall stone is inside the arch at day $days")
            }
        }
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
    fun aHugeStreakStillGivesTheFinishedHouse() {
        val plan = House.compute(5_000_000)
        assertEquals(80, plan.laid)
        assertEquals(80, plan.stones.size)
    }

    @Test
    fun blocksKnowWhenTheyOverlap() {
        val a = Block(0f, 0f, 10f, 10f)
        assertTrue(a.overlaps(Block(5f, 5f, 10f, 10f)))
        assertFalse(a.overlaps(Block(10f, 0f, 10f, 10f))) // touching edges don't overlap
        assertFalse(a.overlaps(Block(0f, 20f, 5f, 5f)))
    }
}
