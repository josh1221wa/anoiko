// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import app.anoiko.core.Milestones
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How the wall looks at a given day (design: "The wall grows into a house"). One stone is still
 * one clean day; the stage only decides which parts of the house have appeared.
 */
enum class WallStage {
    /** Courses only, until day 60. */
    COURSES,
    /** An opening in the wall, framed by an arch of seven stones (day 60). */
    ARCH,
    /** The top stone locks the arch in place (day 90). */
    KEYSTONE,
    /** A stepped gable roof (day 180). */
    ROOF,
    /** A chimney and a lit doorway: the house is finished (day 365). */
    HOME,
    /** The house grows into a settlement, one level a year (day 548 and on). */
    SETTLEMENT,
}

object WallStages {
    /** What a screen reader says about the wall. */
    fun describe(days: Int): String = when (at(days)) {
        WallStage.COURSES -> "Wall of $days stones"
        WallStage.ARCH -> "Wall of $days stones with an arched doorway"
        WallStage.KEYSTONE -> "Wall of $days stones with an arched doorway and its keystone"
        WallStage.ROOF -> "House of $days stones with a roof"
        WallStage.HOME -> "House of $days stones with a chimney and a lit doorway"
        WallStage.SETTLEMENT -> "Your house and the settlement that has grown around it, after $days days"
    }

    fun at(days: Int): WallStage = when {
        days >= 548 -> WallStage.SETTLEMENT
        days >= 365 -> WallStage.HOME
        days >= 180 -> WallStage.ROOF
        days >= 90 -> WallStage.KEYSTONE
        days >= 60 -> WallStage.ARCH
        else -> WallStage.COURSES
    }
}

data class Block(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h

    fun overlaps(o: Block): Boolean = x < o.right && right > o.x && y < o.bottom && bottom > o.y
}

enum class StoneState { LAID, TODAY }

data class StoneBlock(val block: Block, val state: StoneState)

/** A stone of the arch, turned to follow the curve. */
data class ArchStone(val block: Block, val angleDegrees: Float, val isKeystone: Boolean)

/** Everything to draw for the house at one day, in the units of the size it was computed for. */
data class WallLayout(
    val stage: WallStage,
    val stones: List<StoneBlock>,
    val opening: Block?,
    val archStones: List<ArchStone>,
    val roofSteps: List<Block>,
    val chimney: Block?,
    /** True when [stones] could not hold every day because they would be too small to see. */
    val overflow: Boolean,
)

object WallGeometry {
    private const val MIN_COLS = 12
    private const val MIN_STONE_WIDTH = 3f
    private const val ROOF_SHARE = 0.30f
    private const val ROOF_STEPS = 5
    private const val ARCH_STONES = 7

    /**
     * Lays [days] stones (plus today's outlined one) inside a box of [width] × [height]. Stones
     * shrink until they fit, as the design asks, and are laid bottom-up in staggered courses.
     * Above day 60 the opening is kept clear, so nothing is laid inside the doorway.
     */
    fun compute(width: Float, height: Float, days: Int, gap: Float): WallLayout {
        val stage = WallStages.at(days).let { if (it == WallStage.SETTLEMENT) WallStage.HOME else it }
        val hasRoof = stage >= WallStage.ROOF
        val roofHeight = if (hasRoof) height * ROOF_SHARE else 0f
        val wallTop = roofHeight
        val wallHeight = height - roofHeight

        val opening = if (stage >= WallStage.ARCH) {
            val w = width * 0.2f
            val h = wallHeight * 0.5f
            Block((width - w) / 2f, height - h, w, h)
        } else {
            null
        }
        val keepClear = opening?.let { Block(it.x - gap, it.y - gap, it.w + 2 * gap, it.h + gap) }

        val total = days + 1 // plus today's outlined stone
        var cols = MIN_COLS
        var slots = emptyList<Block>()
        while (true) {
            val stoneW = (width - gap * (cols - 0.5f)) / (cols + 0.5f)
            val stoneH = stoneW * 0.55f
            val rows = floor((wallHeight + gap) / (stoneH + gap)).toInt().coerceAtLeast(1)
            // The arch is a half ring over the doorway; its stones need room too.
            val archClear = opening?.let { archClearance(it, stoneW, stoneH, gap) }
            slots = buildList {
                for (row in 0 until rows) {
                    val offset = if (row % 2 == 1) (stoneW + gap) / 2f else 0f
                    val y = wallTop + wallHeight - (row + 1) * stoneH - row * gap
                    for (col in 0 until cols) {
                        val block = Block(offset + col * (stoneW + gap), y, stoneW, stoneH)
                        val blocked = (keepClear != null && block.overlaps(keepClear)) ||
                            (archClear != null && archClear.hits(block))
                        if (!blocked) add(block)
                    }
                }
            }
            if (slots.size >= total || stoneW < MIN_STONE_WIDTH) break
            cols++
        }

        val stones = slots.take(total).mapIndexed { i, block ->
            StoneBlock(block, if (i < days) StoneState.LAID else StoneState.TODAY)
        }
        val stoneH = slots.firstOrNull()?.h ?: 0f
        val stoneW = slots.firstOrNull()?.w ?: 0f

        return WallLayout(
            stage = stage,
            stones = stones,
            opening = opening,
            archStones = if (opening != null) archAround(opening, stoneW, stoneH, stage >= WallStage.KEYSTONE) else emptyList(),
            roofSteps = if (hasRoof) roofSteps(width, roofHeight) else emptyList(),
            chimney = if (stage >= WallStage.HOME) Block(width * 0.70f, 0f, width * 0.07f, roofHeight * 0.62f) else null,
            overflow = stones.size < total,
        )
    }

    /** The half disc over the doorway that wall stones must stay out of. */
    private class ArchClearance(val cx: Float, val cy: Float, val radius: Float) {
        fun hits(b: Block): Boolean {
            if (b.y >= cy) return false // below the top of the doorway: the doorway rectangle handles it
            val dx = maxOf(b.x - cx, 0f, cx - b.right)
            val dy = maxOf(b.y - cy, 0f, cy - b.bottom)
            return dx * dx + dy * dy < radius * radius
        }
    }

    private fun archClearance(opening: Block, stoneW: Float, stoneH: Float, gap: Float): ArchClearance {
        val ringRadius = opening.w / 2f + stoneH * 0.5f
        val size = maxOf(stoneH, 2f)
        val halfStone = sqrt((stoneW * 1.1f) * (stoneW * 1.1f) + (size * 1.35f) * (size * 1.35f)) / 2f // the keystone is the biggest
        return ArchClearance(opening.x + opening.w / 2f, opening.y, ringRadius + halfStone + gap / 2f)
    }

    /** Seven stones along a half circle over the doorway. The middle one is the keystone from day 90. */
    private fun archAround(opening: Block, stoneW: Float, stoneH: Float, keystone: Boolean): List<ArchStone> {
        val centreX = opening.x + opening.w / 2f
        val radius = opening.w / 2f + stoneH * 0.5f
        val size = maxOf(stoneH, 2f)
        return (0 until ARCH_STONES).map { i ->
            val angle = PI - PI * (i + 0.5) / ARCH_STONES // from the left foot over the top to the right
            val cx = centreX + (radius * cos(angle)).toFloat()
            val cy = opening.y - (radius * sin(angle)).toFloat() + size / 2f
            val isKey = keystone && i == ARCH_STONES / 2
            val w = if (isKey) stoneW * 1.1f else stoneW * 0.8f
            val h = if (isKey) size * 1.35f else size
            ArchStone(
                block = Block(cx - w / 2f, cy - h / 2f, w, h),
                angleDegrees = (90.0 - angle * 180.0 / PI).toFloat(),
                isKeystone = isKey,
            )
        }
    }

    /** The stepped gable: wide at the bottom, one narrower step each time up to the ridge. */
    private fun roofSteps(width: Float, roofHeight: Float): List<Block> {
        val stepHeight = roofHeight / ROOF_STEPS
        val inset = width * 0.07f
        return (0 until ROOF_STEPS).map { i ->
            Block(i * inset, roofHeight - (i + 1) * stepHeight, width - 2 * i * inset, stepHeight - 1f)
        }
    }

}

/** The buildings of the settlement (design: "After Home"). Pure data; the drawing lives with the wall. */
enum class Piece {
    SMOKE, HOUSE_SMALL, WELL, MARKET, BELL_TOWER, TOWN_WALL, GATE, HILL, WATCHTOWER, HILL_WALLS, THEATRE_SEATS, PARTHENON,
}

data class Placed(val piece: Piece, val x: Float, val behind: Boolean = false)

object Settlement {
    /** Settlement levels reached at [days]: 0 before Hearth (548), 10 at Parthenon (3,650). */
    fun level(days: Int): Int = Milestones.ALL.count { it.days <= days && it.days >= 548 }

    /** Everything built beside the user's own house (which is always there, gold, with a lit door). */
    fun pieces(days: Int): List<Placed> {
        val level = level(days)
        return buildList {
            if (level >= 1) add(Placed(Piece.SMOKE, 0.5f))
            if (level >= 2) { add(Placed(Piece.HOUSE_SMALL, 0.10f)); add(Placed(Piece.HOUSE_SMALL, 0.92f)) }
            if (level >= 3) { add(Placed(Piece.WELL, 0.31f)); add(Placed(Piece.HOUSE_SMALL, 0.72f, behind = true)) }
            if (level >= 4) add(Placed(Piece.MARKET, 0.76f))
            if (level >= 5) add(Placed(Piece.BELL_TOWER, 0.22f))
            if (level >= 6) { add(Placed(Piece.TOWN_WALL, 0.5f, behind = true)); add(Placed(Piece.GATE, 0.93f, behind = true)) }
            if (level >= 7) { add(Placed(Piece.HILL, 0.5f, behind = true)); add(Placed(Piece.WATCHTOWER, 0.5f, behind = true)) }
            if (level >= 8) add(Placed(Piece.HILL_WALLS, 0.5f, behind = true))
            if (level >= 9) add(Placed(Piece.THEATRE_SEATS, 0.08f, behind = true))
            if (level >= 10) add(Placed(Piece.PARTHENON, 0.92f, behind = true))
        }
    }

    /** A small detail is added every 100 days between levels (lit windows, lamps). */
    fun details(days: Int): Int {
        val lastLevelDays = Milestones.ALL.lastOrNull { it.days <= days }?.days ?: return 0
        return ((days - lastLevelDays) / 100).coerceIn(0, MAX_DETAILS)
    }

    const val MAX_DETAILS = 4
}
