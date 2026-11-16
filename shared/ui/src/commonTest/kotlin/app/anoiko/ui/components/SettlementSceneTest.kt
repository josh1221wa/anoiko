// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Counts and positions here come from the Settlement mockup's drawing code. */
class SettlementSceneTest {
    private fun shapes(level: Int) = SettlementScene.shapes(level)

    private fun List<Shape>.count(kind: ShapeKind) = count { it.kind == kind }

    private fun List<Shape>.signature() = map { "${it.kind}:${it.block}:${it.tone}:${it.roof}:${it.lit}" }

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
    fun eachYearHasItsOwnScene() {
        val scenes = (1..10).map { shapes(it).signature() }
        assertEquals(10, scenes.toSet().size)
        scenes.forEach { assertTrue(it.isNotEmpty()) }
    }

    @Test
    fun levelsOutsideTheRangeUseTheNearestScene() {
        assertEquals(shapes(1).signature(), shapes(0).signature())
        assertEquals(shapes(10).signature(), shapes(11).signature())
    }

    @Test
    fun hearthIsATreeSmokeAChimneyAndYourHouse() {
        val s = shapes(1)
        assertEquals(70, s.size) // tree 3 + smoke 3 + chimney 4 + house (39 wall + 20 roof + 1 door)
        assertEquals(3, s.count(ShapeKind.SMOKE))
        assertEquals(2, s.count(ShapeKind.TREE))
        assertEquals(1, s.count(ShapeKind.TRUNK))
    }

    @Test
    fun hamletAddsTwoHousesBesideYours() {
        val s = shapes(2)
        assertEquals(87, s.size) // two houses of 21 and yours of 45
        assertEquals(3, s.count(ShapeKind.DOOR))
        assertEquals(0, s.count(ShapeKind.SMOKE))
    }

    @Test
    fun yourHouseIsTheOnlyOneWithGoldStonesAndALitDoor() {
        val expectedDoorCentres = listOf(130f, 130f, 100f, 46f, 52f, 70f, 130f, 130f, 30f, 36f)
        (1..10).forEach { level ->
            val s = shapes(level)
            val lit = s.filter { it.lit }
            assertEquals(1, lit.size, "lit doors at level $level")
            assertEquals(expectedDoorCentres[level - 1], lit.single().block.x + lit.single().block.w / 2f, 0.1f, "door at level $level")
            assertTrue(s.any { it.kind == ShapeKind.STONE && it.tone == Tone.OWN }, "gold stones at level $level")
        }
    }

    @Test
    fun otherPeoplesHousesAreDrawnMoreQuietlyThanYours() {
        assertTrue(Tone.OWN.alpha > Tone.SOFT.alpha)
        assertTrue(Tone.SOFT.alpha > Tone.DIM.alpha)
        val neighbours = shapes(2).filter { it.kind == ShapeKind.STONE && it.tone == Tone.DIM }
        assertTrue(neighbours.isNotEmpty())
    }

    @Test
    fun theWellAndMarketAndTheBellTowerAppearWhenTheMockupSaysSo() {
        assertTrue(shapes(3).any { it.tone == Tone.SOFT }, "a well and a house behind at level 3")
        assertEquals(1, shapes(4).count(ShapeKind.PLAZA)) // the market square
        assertTrue(shapes(5).any { it.tone == Tone.SOFT && it.block.y < 120f }, "a tall bell tower at level 5")
    }

    @Test
    fun theHillRisesAtPolisAndStaysUntilTheEnd() {
        (1..6).forEach { assertEquals(0, shapes(it).count(ShapeKind.HILL), "no hill at level $it") }
        (7..10).forEach { assertEquals(1, shapes(it).count(ShapeKind.HILL), "a hill at level $it") }
    }

    @Test
    fun theTheatreAddsAPlazaAndTheParthenonAddsItsPediment() {
        assertEquals(1, shapes(9).count(ShapeKind.PLAZA))
        val parthenon = shapes(10)
        assertTrue(parthenon.count { it.roof } > 40, "a stepped pediment of stones")
        assertTrue(parthenon.count(ShapeKind.STONE) > shapes(9).count(ShapeKind.STONE))
    }

    @Test
    fun everyShapeHasARealSize() {
        (1..10).forEach { level ->
            shapes(level).forEach { s ->
                assertTrue(s.block.w > 0f && s.block.h > 0f, "${s.kind} at level $level")
            }
        }
    }

    @Test
    fun housesAreBuiltOnTheGroundOrOnTheirHill() {
        (1..10).forEach { level ->
            shapes(level).filter { it.kind == ShapeKind.STONE }.forEach { s ->
                assertTrue(s.block.bottom <= House.GROUND + 0.5f, "a stone below the ground at level $level")
            }
        }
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

    @Test
    fun nothingIsBuiltBeforeHearth() {
        assertNotEquals(0, Settlement.level(548))
        assertEquals(WallStage.HOME, WallStages.at(547))
    }

    // ---- Lit windows: the "small detail" every 100 days ---------------------------------------

    @Test
    fun everyLevelHasWindowsToLightInYourOwnHouse() {
        (1..10).forEach { level ->
            val windows = SettlementScene.windows(level)
            assertTrue(windows.size >= 2, "level $level has ${windows.size} windows")
            assertTrue(windows.size <= Settlement.MAX_DETAILS)
        }
        // The larger houses have all four.
        assertEquals(Settlement.MAX_DETAILS, SettlementScene.windows(1).size)
        assertEquals(Settlement.MAX_DETAILS, SettlementScene.windows(4).size)
    }

    @Test
    fun aWindowIsOneOfYourOwnGoldStonesAndNeverBeside() {
        (1..10).forEach { level ->
            val shapes = SettlementScene.shapes(level)
            val ownStones = shapes.filter { it.kind == ShapeKind.STONE && it.tone == Tone.OWN && !it.roof }.map { it.block }
            val door = shapes.single { it.lit }.block
            SettlementScene.windows(level).forEach { w ->
                assertTrue(w in ownStones, "level $level: a window is not one of your stones")
                assertTrue(!w.overlaps(door), "level $level: a window sits in the doorway")
            }
        }
    }

    @Test
    fun windowsLightLeftThenRightFromTheTopRowDown() {
        val windows = SettlementScene.windows(1)
        val door = SettlementScene.shapes(1).single { it.lit }.block
        val centre = door.x + door.w / 2f
        assertTrue(windows[0].x + windows[0].w / 2f < centre, "the first is on the left")
        assertTrue(windows[1].x + windows[1].w / 2f > centre, "the second is on the right")
        assertEquals(windows[0].y, windows[1].y, "the first two share a row")
        assertTrue(windows[0].y <= windows[2].y, "the next pair is no higher")
    }

    @Test
    fun noWindowsBeforeTheFirstHundredDays() {
        assertEquals(0, Settlement.details(548))
        assertEquals(0, Settlement.details(647))
        assertEquals(1, Settlement.details(648))
    }

    // ---- The Parthenon stands straight ---------------------------------------------------------

    @Test
    fun everyRowOfTheParthenonIsCentredOnTheSameLine() {
        // The temple's stones are the gold ones above the houses on the ground (y < 175).
        val rows = SettlementScene.shapes(10)
            .filter { it.kind == ShapeKind.STONE && it.tone == Tone.OWN && it.block.y < 175f }
            .groupBy { it.block.y }
        assertTrue(rows.size >= 14, "base, columns, beam and pediment make many rows")
        rows.forEach { (y, stones) ->
            val centre = (stones.minOf { it.block.x } + stones.maxOf { it.block.right }) / 2f
            assertEquals(130f, centre, 0.15f, "the row at y=$y is centred at $centre")
        }
    }

    @Test
    fun theColumnsAreAsWideAsTheRoofAboveThem() {
        val stones = SettlementScene.shapes(10).filter { it.kind == ShapeKind.STONE && it.tone == Tone.OWN && it.block.y < 175f }
        val roofRows = stones.filter { it.roof }
        val roofLeft = roofRows.minOf { it.block.x }
        val roofRight = roofRows.maxOf { it.block.right }
        val columns = stones.filter { !it.roof && it.block.y in 100f..135f }
        assertEquals(roofLeft, columns.minOf { it.block.x }, 0.15f)
        assertEquals(roofRight, columns.maxOf { it.block.right }, 0.15f)
    }

    @Test
    fun theBaseStepsInHalfAStoneLikeCourses() {
        val base = SettlementScene.shapes(10)
            .filter { it.kind == ShapeKind.STONE && it.tone == Tone.OWN && it.block.y in 138f..156f }
            .groupBy { it.block.y }.toSortedMap(compareByDescending { it }).values.map { row -> row.minOf { it.block.x } }
        assertEquals(3, base.size)
        assertEquals(5f, base[1] - base[0], 0.15f)
        assertEquals(base[0], base[2], 0.15f)
    }
}
