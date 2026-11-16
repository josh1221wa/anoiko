// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * How the wall looks at a given day (design/mockups, "The wall grows into a house"). One stone is
 * still one clean day; the stage only decides which parts of the house have appeared.
 */
enum class WallStage {
    /** Courses only, until day 60. */
    COURSES,
    /** An opening in the wall, framed by an arch of seven stones (day 60). */
    ARCH,
    /** The top stone locks the arch in place, set in parchment (day 90). */
    KEYSTONE,
    /** A stepped gable roof of stones (day 180). */
    ROOF,
    /** A chimney and a warm, lit doorway: the house is finished (day 365). */
    HOME,
    /** The house grows into a settlement, one level a year (day 548 and on). */
    SETTLEMENT,
}

object WallStages {
    fun at(days: Int): WallStage = when {
        days >= 548 -> WallStage.SETTLEMENT
        days >= 365 -> WallStage.HOME
        days >= 180 -> WallStage.ROOF
        days >= 90 -> WallStage.KEYSTONE
        days >= 60 -> WallStage.ARCH
        else -> WallStage.COURSES
    }

    /** What a screen reader says about the wall. */
    fun describe(days: Int): String = when (at(days)) {
        WallStage.COURSES -> "Wall of $days stones"
        WallStage.ARCH -> "Wall of $days stones with an arched doorway"
        WallStage.KEYSTONE -> "Wall of $days stones with an arched doorway and its keystone"
        WallStage.ROOF -> "House of $days stones with a roof"
        WallStage.HOME -> "House of $days stones with a chimney and a lit doorway"
        WallStage.SETTLEMENT -> "Your house and the settlement that has grown around it, after $days days"
    }
}

data class Block(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h

    fun overlaps(o: Block): Boolean = x < o.right && right > o.x && y < o.bottom && bottom > o.y
}

enum class StoneKind { WALL, ARCH, KEYSTONE, ROOF, CHIMNEY }

/**
 * A stone is laid (a clean day), today's (the next day, outlined), or still a spot in the plan that
 * later days will fill (drawn faintly).
 */
enum class StoneState { LAID, TODAY, WAITING }

class PlanStone(val block: Block, val rotationDegrees: Float, val kind: StoneKind, val state: StoneState)

/** The house for one day, in the mockup's 260 × 220 scene units. */
class HousePlan(
    val stage: WallStage,
    /** The columns in a full row at the mockup's size: 9, or more as stones shrink. */
    val columns: Int,
    val stones: List<PlanStone>,
    /** The warm glow of the lit doorway, from day 365. */
    val doorGlow: Block?,
) {
    val laid: Int get() = stones.count { it.state == StoneState.LAID }
}

/**
 * The house plan, ported from the Stages mockup. A fixed silhouette (wall with an arched opening,
 * stepped roof, chimney) is filled bottom-up, one stone per day. When the days outgrow its spots the
 * same house is drawn again with smaller stones, so each new stone fills the next spot and the
 * house always fits.
 */
object House {
    const val SCENE_WIDTH = 260f
    const val SCENE_HEIGHT = 220f
    const val GROUND = 210f

    private const val BASE_COLUMNS = 9
    private const val WALL_WIDTH = 240f
    private const val WALL_LEFT = 10f
    private const val CENTRE_X = 130f
    private const val ARCH_CENTRE_Y = 153f
    private const val ARCH_RADIUS = 36f
    private const val OPENING_LEFT = 100f
    private const val OPENING_RIGHT = 160f
    private const val OPENING_TOP = 150f
    private const val CHIMNEY_X = 176f
    private val ROOF_ROWS = intArrayOf(8, 6, 5, 3, 1)
    private const val MAX_COLUMNS = 90

    /** Stones are measured at the mockup's size (24 × 12, 3 apart) and shrink with the column count. */
    private class Grid(val columns: Int) {
        val pitch = WALL_WIDTH / (columns - 1f / 9f)
        val width = pitch * 8f / 9f
        val height = width / 2f
        val gap = pitch - width
        val rowStep = height + gap
        val shrink = BASE_COLUMNS.toFloat() / columns

        fun rowTop(row: Int) = GROUND - (row + 1) * rowStep + gap
    }

    fun compute(days: Int): HousePlan {
        val stage = WallStages.at(days).let { if (it == WallStage.SETTLEMENT) WallStage.HOME else it }
        if (stage == WallStage.COURSES) return courses(days)

        var columns = BASE_COLUMNS
        while (build(stage, columns).size < days + 1 && columns < MAX_COLUMNS) columns++
        return planFor(stage, columns, days)
    }

    /** The house at a fixed size, for [days] laid stones. [compute] picks the size; tests pin it. */
    internal fun planFor(stage: WallStage, columns: Int, days: Int): HousePlan {
        if (stage == WallStage.COURSES) return courses(days)
        val slots = build(stage, columns)
        return HousePlan(
            stage = stage,
            columns = columns,
            stones = slots.mapIndexed { i, s -> PlanStone(s.block, s.rotation, s.kind, stateOf(i, days)) },
            doorGlow = if (stage >= WallStage.HOME) Block(OPENING_LEFT, 123f, OPENING_RIGHT - OPENING_LEFT, GROUND - 123f) else null,
        )
    }

    /** The spots of the full house for [stage], at [columns] stones across, in the order days fill them. */
    fun slotsAt(stage: WallStage, columns: Int): Int = build(stage, columns).size

    private fun stateOf(index: Int, days: Int) = when {
        index < days -> StoneState.LAID
        index == days -> StoneState.TODAY
        else -> StoneState.WAITING
    }

    /** Before day 60 the wall is plain courses, as many as the days need. */
    private fun courses(days: Int): HousePlan {
        val grid = Grid(BASE_COLUMNS)
        val stones = ArrayList<PlanStone>()
        var row = 0
        while (stones.size < days + 1) {
            val odd = row % 2 == 1
            val count = if (odd) BASE_COLUMNS - 1 else BASE_COLUMNS
            val left = WALL_LEFT + if (odd) grid.pitch / 2f else 0f
            for (i in 0 until count) {
                if (stones.size >= days + 1) break
                stones += PlanStone(
                    Block(left + i * grid.pitch, grid.rowTop(row), grid.width, grid.height),
                    0f, StoneKind.WALL, stateOf(stones.size, days),
                )
            }
            row++
        }
        return HousePlan(WallStage.COURSES, BASE_COLUMNS, stones, null)
    }

    private class Slot(val block: Block, val rotation: Float, val kind: StoneKind)

    private fun build(stage: WallStage, columns: Int): List<Slot> {
        val grid = Grid(columns)
        val slots = ArrayList<Slot>()
        val wallRows = ((if (stage == WallStage.ARCH) 7 else 8) * columns / BASE_COLUMNS.toFloat()).roundToInt()
        val ringClearance = ARCH_RADIUS + 10f * grid.shrink

        for (row in 0 until wallRows) {
            val odd = row % 2 == 1
            val count = if (odd) columns - 1 else columns
            val left = WALL_LEFT + if (odd) grid.pitch / 2f else 0f
            for (i in 0 until count) {
                val block = Block(left + i * grid.pitch, grid.rowTop(row), grid.width, grid.height)
                if (stage >= WallStage.ARCH && isCut(block, ringClearance)) continue
                slots += Slot(block, 0f, StoneKind.WALL)
            }
        }

        if (stage >= WallStage.ARCH) {
            val count = oddAtLeast7((7 * columns / BASE_COLUMNS.toFloat()).roundToInt())
            for (j in 0 until count) {
                val angle = 180.0 - 180.0 * j / (count - 1)
                val rad = angle * PI / 180.0
                val cx = CENTRE_X + ARCH_RADIUS * cos(rad).toFloat()
                val cy = ARCH_CENTRE_Y - ARCH_RADIUS * sin(rad).toFloat()
                val isKey = stage >= WallStage.KEYSTONE && j == count / 2
                val w = (if (isKey) 14f else 12f) * grid.shrink
                val h = (if (isKey) 17f else 13f) * grid.shrink
                slots += Slot(
                    Block(cx - w / 2f, cy - h / 2f, w, h),
                    (90.0 - angle).toFloat(),
                    if (isKey) StoneKind.KEYSTONE else StoneKind.ARCH,
                )
            }
        }

        if (stage >= WallStage.ROOF) {
            val roofRows = (5 * columns / BASE_COLUMNS.toFloat()).roundToInt()
            for (j in 0 until roofRows) {
                val base = ROOF_ROWS[minOf(ROOF_ROWS.size - 1, j * ROOF_ROWS.size / roofRows)]
                val count = maxOf(1, (base * columns / BASE_COLUMNS.toFloat()).roundToInt())
                val left = CENTRE_X - (count * grid.pitch - grid.gap) / 2f
                for (i in 0 until count) {
                    slots += Slot(Block(left + i * grid.pitch, grid.rowTop(wallRows + j), grid.width, grid.height), 0f, StoneKind.ROOF)
                }
            }
            if (stage >= WallStage.HOME) {
                // Two stones in the mockup: the top rows of the roof's right side.
                for (j in (3 * roofRows / 5f).roundToInt() until roofRows) {
                    slots += Slot(Block(CHIMNEY_X, grid.rowTop(wallRows + j), grid.width, grid.height), 0f, StoneKind.CHIMNEY)
                }
            }
        }
        return slots
    }

    /** The doorway, and the ring around the arch that wall stones keep out of. */
    private fun isCut(block: Block, ringClearance: Float): Boolean {
        val centreY = block.y + block.h / 2f
        if (centreY >= OPENING_TOP) return block.right > OPENING_LEFT && block.x < OPENING_RIGHT
        return hypot(block.x + block.w / 2f - CENTRE_X, centreY - ARCH_CENTRE_Y) < ringClearance
    }

    private fun oddAtLeast7(n: Int): Int = maxOf(7, if (n % 2 == 0) n + 1 else n)
}
