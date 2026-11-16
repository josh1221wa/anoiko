// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WallGeometryTest {
    private val width = 1080f
    private val height = 480f
    private val gap = 12f

    private fun layout(days: Int) = WallGeometry.compute(width, height, days, gap)

    private val sampleDays = listOf(0, 1, 14, 30, 59, 60, 89, 90, 179, 180, 364, 365, 547)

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
    fun everyDayIsOneStoneAndTodaysStoneIsTheNextOne() {
        sampleDays.forEach { days ->
            val l = layout(days)
            assertFalse(l.overflow, "day $days")
            assertEquals(days, l.stones.count { it.state == StoneState.LAID }, "laid at day $days")
            assertEquals(1, l.stones.count { it.state == StoneState.TODAY }, "today at day $days")
            assertEquals(StoneState.TODAY, l.stones.last().state)
        }
    }

    @Test
    fun stonesStayInsideTheBoxAndNeverOverlap() {
        sampleDays.forEach { days ->
            val stones = layout(days).stones.map { it.block }
            stones.forEach { b ->
                assertTrue(b.x >= -0.01f && b.right <= width + 0.01f, "x at day $days")
                assertTrue(b.y >= -0.01f && b.bottom <= height + 0.01f, "y at day $days")
            }
            for (i in stones.indices) for (j in i + 1 until stones.size) {
                assertFalse(stones[i].overlaps(stones[j]), "stones $i and $j overlap at day $days")
            }
        }
    }

    @Test
    fun theFirstCourseSitsOnTheGround() {
        val bottoms = layout(14).stones.map { it.block.bottom }
        assertEquals(height, bottoms.max(), 0.01f)
    }

    @Test
    fun stonesShrinkAsTheHouseGrows() {
        val early = layout(14).stones.first().block.w
        val later = layout(180).stones.first().block.w
        val finished = layout(365).stones.first().block.w
        assertTrue(early > later, "$early > $later")
        assertTrue(later > finished, "$later > $finished")
    }

    @Test
    fun theDoorwayAppearsAtSixtyAndStaysClear() {
        assertNull(layout(59).opening)
        sampleDays.filter { it >= 60 }.forEach { days ->
            val l = layout(days)
            val door = assertNotNull(l.opening, "opening at day $days")
            assertEquals(height, door.bottom, 0.01f)
            assertTrue(l.stones.none { it.block.overlaps(door) }, "a stone is in the doorway at day $days")
            assertEquals(width / 2f, door.x + door.w / 2f, 0.01f)
        }
    }

    @Test
    fun theArchHasSevenStonesAndTheKeystoneComesAtNinety() {
        assertEquals(emptyList(), layout(59).archStones)
        assertEquals(7, layout(60).archStones.size)
        assertEquals(0, layout(60).archStones.count { it.isKeystone })
        assertEquals(0, layout(89).archStones.count { it.isKeystone })
        val keyed = layout(90).archStones
        assertEquals(7, keyed.size)
        assertEquals(1, keyed.count { it.isKeystone })
        assertTrue(keyed[3].isKeystone, "the keystone is the middle stone")
    }

    @Test
    fun theArchRisesOverTheDoorwayAndTurnsWithTheCurve() {
        val l = layout(90)
        val door = l.opening!!
        val arch = l.archStones
        // The middle stone is the highest and the feet are the lowest.
        assertTrue(arch[3].block.y < arch[0].block.y)
        assertTrue(arch[3].block.y < arch[6].block.y)
        // Left of the keystone leans one way, right of it the other, and the keystone stands upright.
        assertTrue(arch[0].angleDegrees < 0f && arch[6].angleDegrees > 0f)
        assertEquals(0f, arch[3].angleDegrees, 0.5f)
        // It is centred over the doorway.
        val centre = arch.map { it.block.x + it.block.w / 2f }.average().toFloat()
        assertEquals(door.x + door.w / 2f, centre, 1f)
    }

    @Test
    fun noWallStoneTouchesTheArch() {
        listOf(60, 89, 90, 179, 180, 364, 365, 547).forEach { days ->
            val l = layout(days)
            l.archStones.forEach { arch ->
                // The stones are turned, so test against a box a little larger than the stone itself.
                val reach = arch.block.w.coerceAtLeast(arch.block.h) / 2f
                val cx = arch.block.x + arch.block.w / 2f
                val cy = arch.block.y + arch.block.h / 2f
                val zone = Block(cx - reach, cy - reach, 2 * reach, 2 * reach)
                assertTrue(l.stones.none { it.block.overlaps(zone) }, "a stone touches the arch at day $days")
            }
        }
    }

    @Test
    fun theRoofComesAtOneEightyAsFiveNarrowingSteps() {
        assertEquals(emptyList(), layout(179).roofSteps)
        val steps = layout(180).roofSteps
        assertEquals(5, steps.size)
        steps.zipWithNext().forEach { (lower, upper) ->
            assertTrue(upper.w < lower.w, "each step is narrower")
            assertTrue(upper.y < lower.y, "each step sits higher")
            assertTrue(upper.x > lower.x)
        }
        steps.forEach { assertTrue(it.x >= 0f && it.right <= width && it.y >= 0f) }
    }

    @Test
    fun theRoofLeavesLessRoomForStonesSoTheyShrink() {
        val beforeRoof = layout(179).stones.first().block
        val withRoof = layout(180).stones.first().block
        assertTrue(withRoof.w < beforeRoof.w)
        assertTrue(layout(180).stones.all { it.block.y >= layout(180).roofSteps.first().bottom - 1f })
    }

    @Test
    fun theChimneyAndLitDoorwayMarkAFinishedHouse() {
        assertNull(layout(364).chimney)
        val home = layout(365)
        val chimney = assertNotNull(home.chimney)
        assertTrue(chimney.y >= 0f && chimney.right <= width)
        assertEquals(WallStage.HOME, home.stage)
    }

    @Test
    fun theSettlementStillDrawsYourFinishedHouse() {
        val l = layout(1000)
        assertEquals(WallStage.HOME, l.stage)
        assertEquals(365, WallGeometry.compute(width, height, 365, gap).stones.count { it.state == StoneState.LAID })
    }

    @Test
    fun anImpossiblySmallBoxReportsOverflowInsteadOfFailing() {
        val l = WallGeometry.compute(width = 40f, height = 20f, days = 300, gap = 4f)
        assertTrue(l.overflow)
        assertTrue(l.stones.isNotEmpty())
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

    @Test
    fun blocksKnowWhenTheyOverlap() {
        val a = Block(0f, 0f, 10f, 10f)
        assertTrue(a.overlaps(Block(5f, 5f, 10f, 10f)))
        assertFalse(a.overlaps(Block(10f, 0f, 10f, 10f))) // touching edges don't overlap
        assertFalse(a.overlaps(Block(0f, 20f, 5f, 5f)))
    }

    // ---- Settlement ----------------------------------------------------------------------

    @Test
    fun settlementLevelsStartAtHearthAndEndAtTheParthenon() {
        assertEquals(0, Settlement.level(0))
        assertEquals(0, Settlement.level(365))
        assertEquals(0, Settlement.level(547))
        assertEquals(1, Settlement.level(548))
        assertEquals(2, Settlement.level(730))
        assertEquals(5, Settlement.level(1825))
        assertEquals(9, Settlement.level(3285))
        assertEquals(10, Settlement.level(3650))
        assertEquals(10, Settlement.level(9999))
    }

    @Test
    fun eachYearAddsSomethingAndNothingIsEverRemoved() {
        val days = listOf(548, 730, 1095, 1460, 1825, 2190, 2555, 2920, 3285, 3650)
        var previous = emptySet<Piece>()
        days.forEachIndexed { i, d ->
            val now = Settlement.pieces(d).map { it.piece }.toSet()
            assertTrue(now.containsAll(previous), "level ${i + 1} lost a piece")
            if (i > 0) assertTrue(now.size > previous.size || Settlement.pieces(d).size > Settlement.pieces(days[i - 1]).size, "level ${i + 1} added nothing")
            previous = now
        }
    }

    @Test
    fun theMockupsDescribeWhatEachLevelAdds() {
        assertEquals(emptyList(), Settlement.pieces(547))
        assertEquals(listOf(Piece.SMOKE), Settlement.pieces(548).map { it.piece })
        assertEquals(2, Settlement.pieces(730).count { it.piece == Piece.HOUSE_SMALL })
        assertTrue(Settlement.pieces(1095).any { it.piece == Piece.WELL })
        assertEquals(3, Settlement.pieces(1095).count { it.piece == Piece.HOUSE_SMALL }) // a fourth house in all, with yours
        assertTrue(Settlement.pieces(1460).any { it.piece == Piece.MARKET })
        assertTrue(Settlement.pieces(1825).any { it.piece == Piece.BELL_TOWER })
        assertTrue(Settlement.pieces(2190).any { it.piece == Piece.TOWN_WALL })
        assertTrue(Settlement.pieces(2190).any { it.piece == Piece.GATE })
        assertTrue(Settlement.pieces(2555).any { it.piece == Piece.HILL })
        assertTrue(Settlement.pieces(2555).any { it.piece == Piece.WATCHTOWER })
        assertTrue(Settlement.pieces(2920).any { it.piece == Piece.HILL_WALLS })
        assertTrue(Settlement.pieces(3285).any { it.piece == Piece.THEATRE_SEATS })
        assertTrue(Settlement.pieces(3650).any { it.piece == Piece.PARTHENON })
    }

    @Test
    fun everyPieceStaysInsideTheScene() {
        Settlement.pieces(3650).forEach { assertTrue(it.x in 0f..1f, "${it.piece} at ${it.x}") }
    }

    @Test
    fun aSmallDetailIsAddedEveryHundredDaysBetweenLevels() {
        assertEquals(0, Settlement.details(0))
        assertEquals(0, Settlement.details(365))
        assertEquals(0, Settlement.details(464))
        assertEquals(1, Settlement.details(465))
        assertEquals(1, Settlement.details(547))
        assertEquals(0, Settlement.details(548)) // a new level starts the count again
        assertEquals(0, Settlement.details(647))
        assertEquals(1, Settlement.details(648))
        assertEquals(Settlement.MAX_DETAILS, Settlement.details(4_050))
    }
}
