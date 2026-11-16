// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Which picture of the wall a day belongs to (design/mockups, "The wall grows into a house"). Each
 * stage starts on its milestone day with exactly the mockup's drawing.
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
    fun describe(days: Int): String {
        val stones = House.stonesAt(days)
        return when (at(days)) {
            WallStage.COURSES -> "Wall of $stones stones"
            WallStage.ARCH -> "Wall of $stones stones with an arched doorway"
            WallStage.KEYSTONE -> "Wall of $stones stones with an arched doorway and its keystone"
            WallStage.ROOF -> "House of $stones stones with a roof"
            WallStage.HOME -> "House of $stones stones with a chimney and a lit doorway"
            WallStage.SETTLEMENT -> "Your house and the settlement that has grown around it, after $days days"
        }
    }
}

data class Block(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h

    fun overlaps(o: Block): Boolean = x < o.right && right > o.x && y < o.bottom && bottom > o.y
}

enum class StoneKind { WALL, ARCH, KEYSTONE, ROOF, CHIMNEY }

/** A stone is laid, or it is the next one to be laid (outlined). Spots further on are not drawn. */
enum class StoneState { LAID, TODAY }

class PlanStone(val block: Block, val rotationDegrees: Float, val kind: StoneKind, val state: StoneState)

/** The drawing a plan is filled from. Each one contains the one before it, so the wall only ever grows. */
enum class PlanKind {
    /** Plain courses, as many as the days need. */
    COURSES,
    /** The wall with its arched opening, up to the keystone: the Arch card's drawing, plus the row above. */
    ARCH_WALL,
    /** The same wall with the keystone set and a roof of stones. */
    ROOFED,
    /** The finished house: the chimney as well. */
    HOME,
}

/** The house for one day, in the mockup's 260 × 220 scene units. */
class HousePlan(
    val stage: WallStage,
    val kind: PlanKind,
    /** Stones laid at this day. */
    val laid: Int,
    /** The laid stones, then the next one outlined while the plan still has room. */
    val stones: List<PlanStone>,
    /** The warm glow of the lit doorway, from day 365. */
    val doorGlow: Block?,
)

/**
 * The house plan, from the Stages mockup: a wall with an arched opening, a stepped roof of stones and a
 * two-stone chimney, drawn with the mockup's own stones (24 × 12) at every size of streak.
 *
 * The mockup's cards give the stone count at each milestone (14, 30, 47, 55, 78, 80). The wall is filled
 * bottom-up and grows toward the next card across the days between, so each milestone arrives with its
 * drawing finished: one stone a day for the first 30 days, then slower.
 */
object House {
    const val SCENE_WIDTH = 260f
    const val SCENE_HEIGHT = 220f
    const val GROUND = 210f

    /** (day, stones) from the mockup cards. The count grows in a straight line between them. */
    private val ANCHORS = listOf(
        0 to 0, 1 to 1, 3 to 3, 7 to 7, 14 to 14, 30 to 30, 60 to 47, 90 to 55, 180 to 78, 365 to 80,
    )

    /** How many stones are laid on [days]. */
    fun stonesAt(days: Int): Int {
        val d = days.coerceAtLeast(0)
        val last = ANCHORS.last()
        if (d >= last.first) return last.second
        val i = ANCHORS.indexOfLast { it.first <= d }
        val (d0, n0) = ANCHORS[i]
        val (d1, n1) = ANCHORS[i + 1]
        val span = d1 - d0
        return n0 + (((n1 - n0) * (d - d0) * 2 + span) / (span * 2)) // rounded to the nearest stone
    }

    /** The drawing a day is filled into. */
    fun planKindAt(days: Int): PlanKind = when {
        days >= 180 -> PlanKind.HOME
        days >= 90 -> PlanKind.ROOFED
        days >= 60 -> PlanKind.ARCH_WALL
        else -> PlanKind.COURSES
    }

    fun compute(days: Int): HousePlan {
        val stage = WallStages.at(days).let { if (it == WallStage.SETTLEMENT) WallStage.HOME else it }
        val kind = planKindAt(days)
        val target = stonesAt(days)
        val slots = if (kind == PlanKind.COURSES) courses(target + 1) else slotsOf(kind)
        val laid = minOf(target, slots.size)
        val stones = slots.take(minOf(laid + 1, slots.size)).mapIndexed { i, s ->
            PlanStone(s.block, s.rotation, s.kind, if (i < laid) StoneState.LAID else StoneState.TODAY)
        }
        val glow = if (days >= 365) Block(OPENING_LEFT, 123f, OPENING_RIGHT - OPENING_LEFT, GROUND - 123f) else null
        return HousePlan(stage, kind, laid, stones, glow)
    }

    /** Every spot of a finished drawing, in the order they are filled. */
    fun slotsOf(kind: PlanKind): List<PlanSlot> = when (kind) {
        PlanKind.COURSES -> courses(60)
        PlanKind.ARCH_WALL -> wallAndArch(keystoneSet = false)
        PlanKind.ROOFED -> wallAndArch(keystoneSet = true) + roof()
        PlanKind.HOME -> wallAndArch(keystoneSet = true) + roof() + chimney()
    }

    class PlanSlot(val block: Block, val rotation: Float, val kind: StoneKind)


    // ---- The mockup's geometry (24 x 12 stones, 3 apart, a wall 240 wide from x = 10) ------------------

    private const val STONE_W = 24f
    private const val STONE_H = 12f
    private const val PITCH = 27f
    private const val ROW_STEP = 15f
    private const val WALL_LEFT = 10f
    private const val COLUMNS = 9
    private const val CENTRE_X = 130f
    private const val ARCH_CENTRE_Y = 153f
    private const val ARCH_RADIUS = 36f
    private const val OPENING_LEFT = 100f
    private const val OPENING_RIGHT = 160f
    private const val OPENING_TOP = 150f
    private const val RING_CLEARANCE = 46f
    private const val CHIMNEY_X = 176f
    private val ROOF_ROWS = intArrayOf(8, 6, 5, 3, 1)

    private fun rowTop(row: Int) = GROUND - (row + 1) * ROW_STEP + 3f

    private fun wallRow(row: Int): List<PlanSlot> {
        val odd = row % 2 == 1
        val count = if (odd) COLUMNS - 1 else COLUMNS
        val left = WALL_LEFT + if (odd) PITCH / 2f else 0f
        return (0 until count).map { PlanSlot(Block(left + it * PITCH, rowTop(row), STONE_W, STONE_H), 0f, StoneKind.WALL) }
    }

    /** Plain courses: nine stones, then eight half a stone in, and so on. [count] stones in all. */
    private fun courses(count: Int): List<PlanSlot> {
        val slots = ArrayList<PlanSlot>()
        var row = 0
        while (slots.size < count) slots += wallRow(row++)
        return slots.take(count)
    }

    /** The doorway, and the ring around the arch that wall stones keep out of. */
    private fun isCut(block: Block): Boolean {
        val centreY = block.y + block.h / 2f
        if (centreY >= OPENING_TOP) return block.right > OPENING_LEFT && block.x < OPENING_RIGHT
        return hypot(block.x + block.w / 2f - CENTRE_X, centreY - ARCH_CENTRE_Y) < RING_CLEARANCE
    }

    private fun arch(keystoneSet: Boolean): List<PlanSlot> = (0 until 7).map { j ->
        val angle = 180.0 - 30.0 * j
        val rad = angle * PI / 180.0
        val cx = CENTRE_X + ARCH_RADIUS * cos(rad).toFloat()
        val cy = ARCH_CENTRE_Y - ARCH_RADIUS * sin(rad).toFloat()
        val isKey = keystoneSet && j == 3
        val w = if (isKey) 14f else 12f
        val h = if (isKey) 17f else 13f
        PlanSlot(Block(cx - w / 2f, cy - h / 2f, w, h), (90.0 - angle).toFloat(), if (isKey) StoneKind.KEYSTONE else StoneKind.ARCH)
    }

    /**
     * Wall rows 0 to 6 around the doorway, then the arch (the Arch card: 47 stones), then the row above
     * it (the Keystone card: 55). The keystone is set in parchment only once the whole wall is up.
     */
    private fun wallAndArch(keystoneSet: Boolean): List<PlanSlot> {
        val slots = ArrayList<PlanSlot>()
        for (row in 0..6) slots += wallRow(row).filter { !isCut(it.block) }
        slots += arch(keystoneSet)
        slots += wallRow(7).filter { !isCut(it.block) }
        return slots
    }

    /** The stepped gable above the wall: 8, 6, 5, 3 and 1 stones, each row centred. */
    private fun roof(): List<PlanSlot> = ROOF_ROWS.flatMapIndexed { j, count ->
        val left = CENTRE_X - (count * PITCH - 3f) / 2f
        (0 until count).map { PlanSlot(Block(left + it * PITCH, rowTop(8 + j), STONE_W, STONE_H), 0f, StoneKind.ROOF) }
    }

    /** Two stones beside the top of the roof. */
    private fun chimney(): List<PlanSlot> = listOf(3, 4).map { j ->
        PlanSlot(Block(CHIMNEY_X, rowTop(8 + j), STONE_W, STONE_H), 0f, StoneKind.CHIMNEY)
    }

}
