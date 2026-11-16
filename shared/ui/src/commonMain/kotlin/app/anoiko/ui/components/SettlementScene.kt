// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import app.anoiko.core.Milestones
import kotlin.math.roundToInt

enum class ShapeKind { STONE, DOOR, SMOKE, TREE, TRUNK, PLAZA, HILL }

/** How strongly a building is drawn: your own house is gold; everything else is quieter. */
enum class Tone(val alpha: Float) {
    /** Full gold: your own house. */
    OWN(1f),
    /** Stone seen softly (the mockup's "s"). */
    SOFT(0.75f),
    /** Stone seen dimly (the mockup's "o"): other people's houses. */
    DIM(0.42f),
}

class Shape(
    val kind: ShapeKind,
    val block: Block,
    val tone: Tone = Tone.OWN,
    /** Roof stones are a little lighter than wall stones. */
    val roof: Boolean = false,
    /** A lit doorway (your own house). */
    val lit: Boolean = false,
)

/**
 * The ten settlement scenes (design/mockups, "After Home"), ported from the mockup one for one.
 * Each is a fixed picture in the same 260 × 220 scene as the house; a new one comes every year.
 */
object SettlementScene {
    /** The scene for [level] (1 = Hearth at day 548 … 10 = Parthenon at day 3,650). */
    /** The scene for [level] (1 = Hearth at day 548 … 10 = Parthenon at day 3,650). */
    fun shapes(level: Int): List<Shape> = build(level).shapes

    /** Your own house in a level's scene: the centre, the ground it stands on, its stones across and rows, and the stone pitch. */
    class OwnHouse(val cx: Float, val base: Float, val cols: Int, val rows: Int, val p: Float)

    /** A scene as it is built: the shapes, and where your own house is. */
    class Scene {
        val shapes = ArrayList<Shape>()
        var own: OwnHouse? = null
    }

    private fun build(level: Int): Scene {
        val o = Scene()
        when (level.coerceIn(1, 10)) {
            1 -> hearth(o)
            2 -> hamlet(o)
            3 -> village(o)
            4 -> agora(o)
            5 -> town(o)
            6 -> walled(o)
            7 -> polis(o)
            8 -> acropolis(o)
            9 -> theatre(o)
            else -> parthenon(o)
        }
        return o
    }

    /**
     * The stones of your own house that light up as windows, one more for every 100 days between
     * levels, in the order they light: from the top row down, a left stone then a right stone, never
     * beside the door's own opening. At most [Settlement.MAX_DETAILS], and fewer in a small house.
     */
    fun windows(level: Int): List<Block> {
        val scene = build(level)
        val own = scene.own ?: return emptyList()
        val rh = (own.p * 0.7f).roundToInt().toFloat()
        val sw = own.p - 2f
        val sh = rh - 2f
        val left = own.cx - (own.cols * own.p - 2f) / 2f
        val doorWidth = (own.p * 1.2f).roundToInt().toFloat()
        val doorHeight = minOf(own.rows * rh - 3f, (own.p * 1.9f).roundToInt().toFloat())
        val door = Block(own.cx - doorWidth / 2f, own.base - doorHeight, doorWidth, doorHeight)

        val order = ArrayList<Block>()
        for (row in own.rows - 1 downTo 0) {
            val odd = row % 2 == 1
            val count = if (odd) own.cols - 1 else own.cols
            val x0 = left + if (odd) own.p / 2f else 0f
            val y = own.base - (row + 1) * rh + 2f
            val free = (0 until count)
                .map { Block(r(x0 + it * own.p), r(y), r(sw), r(sh)) }
                .filter { !it.overlaps(door) }
            val (lefts, rights) = free.partition { it.x + it.w / 2f < own.cx }
            for (i in 0 until maxOf(lefts.size, rights.size)) {
                lefts.getOrNull(i)?.let { order += it }
                rights.getOrNull(i)?.let { order += it }
            }
        }
        return order.take(Settlement.MAX_DETAILS)
    }

    private fun r(v: Float) = (v * 10f).roundToInt() / 10f

    private fun add(o: Scene, kind: ShapeKind, x: Float, y: Float, w: Float, h: Float, tone: Tone = Tone.OWN, roof: Boolean = false, lit: Boolean = false) {
        o.shapes += Shape(kind, Block(r(x), r(y), r(w), r(h)), tone, roof, lit)
    }

    private class HouseOptions(val own: Boolean = false, val tone: Tone = Tone.DIM, val roof: Boolean = true, val door: Boolean = true)

    /** A stone house: [rows] courses of [cols] stones, a stepped roof two stones narrower each row, and a door. */
    private fun house(o: Scene, cx: Float, base: Float, cols: Int, rows: Int, p: Float, opt: HouseOptions = HouseOptions()) {
        val tone = if (opt.own) Tone.OWN else opt.tone
        val rh = (p * 0.7f).roundToInt().toFloat()
        val sh = rh - 2f
        val sw = p - 2f
        val left = cx - (cols * p - 2f) / 2f
        for (row in 0 until rows) {
            val odd = row % 2 == 1
            val n = if (odd) cols - 1 else cols
            val x0 = left + if (odd) p / 2f else 0f
            val y = base - (row + 1) * rh + 2f
            for (i in 0 until n) add(o, ShapeKind.STONE, x0 + i * p, y, sw, sh, tone)
        }
        if (opt.roof) {
            var n = cols + 1
            var rr = 0
            while (n >= 1) {
                val y = base - (rows + rr + 1) * rh + 2f
                val x0 = cx - (n * p - 2f) / 2f
                for (i in 0 until n) add(o, ShapeKind.STONE, x0 + i * p, y, sw, sh, tone, roof = true)
                n -= 2
                rr++
            }
        }
        if (opt.door) {
            val dw = (p * 1.2f).roundToInt().toFloat()
            val dh = minOf(rows * rh - 3f, (p * 1.9f).roundToInt().toFloat())
            add(o, ShapeKind.DOOR, cx - dw / 2f, base - dh, dw, dh, lit = opt.own)
        }
    }

    private fun course(o: Scene, x0: Float, x1: Float, base: Float, rows: Int, p: Float, tone: Tone) {
        val rh = (p * 0.7f).roundToInt().toFloat()
        for (row in 0 until rows) {
            val y = base - (row + 1) * rh + 2f
            var x = x0 + if (row % 2 == 1) p / 2f else 0f
            while (x + p - 2f <= x1) {
                add(o, ShapeKind.STONE, x, y, p - 2f, rh - 2f, tone)
                x += p
            }
        }
    }

    private fun tree(o: Scene, cx: Float, base: Float, s: Float) {
        add(o, ShapeKind.TRUNK, cx - 1.5f, base - s * 0.7f, 3f, s * 0.7f)
        add(o, ShapeKind.TREE, cx - s / 2f, base - s * 1.55f, s, s)
        add(o, ShapeKind.TREE, cx - s * 0.1f, base - s * 1.25f, s * 0.7f, s * 0.7f)
    }

    private fun own(o: Scene, cx: Float, base: Float, cols: Int, rows: Int, p: Float) {
        o.own = OwnHouse(cx, base, cols, rows, p)
        house(o, cx, base, cols, rows, p, HouseOptions(own = true))
    }

    /** A door cut into a building drawn without its own. */
    private fun door(o: Scene, x: Float, y: Float, w: Float, h: Float) =
        add(o, ShapeKind.DOOR, x, y, w, h)

    private val soft get() = HouseOptions(tone = Tone.SOFT, door = false)

    // Hearth, day 548: smoke rises from the chimney; the house is lived in.
    private fun hearth(o: Scene) {
        tree(o, 44f, 210f, 30f)
        add(o, ShapeKind.SMOKE, 154f, 104f, 10f, 10f); add(o, ShapeKind.SMOKE, 162f, 86f, 14f, 14f); add(o, ShapeKind.SMOKE, 172f, 64f, 18f, 18f)
        for (row in 7..10) add(o, ShapeKind.STONE, 150f, 210f - (row + 1) * 8f + 2f, 10f, 6f)
        own(o, 130f, 210f, 7, 6, 12f)
    }

    // Hamlet, day 730: two more houses beside yours.
    private fun hamlet(o: Scene) {
        house(o, 46f, 210f, 4, 3, 12f)
        house(o, 214f, 210f, 4, 3, 12f)
        own(o, 130f, 210f, 6, 5, 12f)
    }

    // Village, day 1,095: a well joins the houses, and a fourth appears behind.
    private fun village(o: Scene) {
        house(o, 205f, 172f, 3, 2, 10f)
        house(o, 30f, 210f, 3, 3, 12f)
        house(o, 232f, 210f, 3, 3, 12f)
        own(o, 100f, 210f, 5, 4, 12f)
        add(o, ShapeKind.STONE, 154f, 172f, 4f, 30f, Tone.SOFT); add(o, ShapeKind.STONE, 180f, 172f, 4f, 30f, Tone.SOFT)
        add(o, ShapeKind.STONE, 150f, 166f, 38f, 6f, Tone.SOFT)
        course(o, 152f, 188f, 210f, 1, 12f, Tone.SOFT)
    }

    // Agora, day 1,460: a market square with stalls opens beside your house.
    private fun agora(o: Scene) {
        add(o, ShapeKind.PLAZA, 92f, 198f, 168f, 12f)
        house(o, 128f, 206f, 3, 1, 12f, HouseOptions(door = false))
        house(o, 186f, 206f, 3, 1, 12f, HouseOptions(door = false))
        house(o, 236f, 210f, 2, 3, 12f)
        own(o, 46f, 210f, 5, 4, 12f)
    }

    // Town, day 1,825: a bell tower rises beside your house.
    private fun town(o: Scene) {
        house(o, 214f, 210f, 4, 3, 12f)
        house(o, 130f, 210f, 3, 10, 12f, soft)
        door(o, 125f, 146f, 10f, 14f)
        own(o, 52f, 210f, 4, 4, 12f)
    }

    // Walled town, day 2,190: a low town wall with an arched gate keeps what you built.
    private fun walled(o: Scene) {
        house(o, 222f, 188f, 3, 2, 12f)
        house(o, 176f, 188f, 3, 8, 12f, soft)
        door(o, 171f, 140f, 10f, 14f)
        own(o, 70f, 188f, 4, 3, 12f)
        course(o, 4f, 256f, 210f, 3, 12f, Tone.SOFT)
        door(o, 112f, 184f, 36f, 26f)
    }

    // Polis, day 2,555: a city on a hill, with a watchtower at its crown.
    private fun polis(o: Scene) {
        add(o, ShapeKind.HILL, -40f, 140f, 340f, 200f)
        house(o, 130f, 150f, 3, 6, 10f, soft)
        door(o, 126f, 122f, 8f, 12f)
        house(o, 62f, 176f, 3, 2, 10f); house(o, 198f, 176f, 3, 2, 10f)
        house(o, 40f, 210f, 3, 2, 12f); house(o, 220f, 210f, 3, 2, 12f)
        own(o, 130f, 210f, 4, 3, 12f)
    }

    // Acropolis, day 2,920: walls and towers crown the hill above the city.
    private fun acropolis(o: Scene) {
        add(o, ShapeKind.HILL, -40f, 130f, 340f, 220f)
        house(o, 80f, 150f, 2, 6, 10f, soft)
        house(o, 180f, 150f, 2, 6, 10f, soft)
        course(o, 88f, 172f, 150f, 3, 10f, Tone.SOFT)
        door(o, 118f, 134f, 24f, 16f)
        house(o, 60f, 200f, 3, 2, 12f); house(o, 200f, 200f, 3, 2, 12f)
        own(o, 130f, 210f, 4, 3, 12f)
    }

    // Theatre, day 3,285: tiers of stone seats are cut into the hillside.
    private fun theatre(o: Scene) {
        add(o, ShapeKind.HILL, -40f, 120f, 340f, 240f)
        listOf(60f, 96f, 132f, 168f, 204f).forEachIndexed { k, w ->
            course(o, 130f - w / 2f, 130f + w / 2f, 196f - k * 10f, 1, 10f, Tone.SOFT)
        }
        add(o, ShapeKind.PLAZA, 100f, 197f, 60f, 13f)
        own(o, 30f, 210f, 3, 3, 12f)
        house(o, 232f, 210f, 3, 2, 12f)
    }

    // Parthenon, day 3,650: the final stage.
    private fun parthenon(o: Scene) {
        add(o, ShapeKind.HILL, -40f, 150f, 340f, 200f)
        // Every row is centred on the same line, x = 130, so the temple stands straight. (The mockup's own
        // numbers put the base and top beam a few units left of the columns and roof.)
        val axis = 130f
        fun centredRow(count: Int, y: Float, roof: Boolean = false) {
            val x0 = axis - (count * 10f - 2f) / 2f
            for (i in 0 until count) add(o, ShapeKind.STONE, x0 + i * 10f, y, 8f, 5f, Tone.OWN, roof = roof)
        }
        // The base: three courses, 16, 15 and 16 stones, each half a stone in from the one below.
        for (row in 0 until 3) centredRow(if (row % 2 == 1) 15 else 16, 158f - (row + 1) * 7f + 2f)
        // Eight columns of five stones, with the same width as the roof above them.
        val columnsLeft = axis - (7 * 20f + 8f) / 2f
        for (i in 0 until 8) for (k in 0 until 5) add(o, ShapeKind.STONE, columnsLeft + i * 20f, 139f - (k + 1) * 7f + 2f, 8f, 5f)
        // The top beam, and the stepped pediment above it.
        centredRow(16, 104f - 7f + 2f)
        var n = 15
        var rr = 0
        while (n >= 1) {
            centredRow(n, 97f - (rr + 1) * 7f + 2f, roof = true)
            n -= 2
            rr++
        }
        own(o, 36f, 210f, 3, 2, 12f)
        house(o, 224f, 210f, 3, 2, 12f)
    }
}

object Settlement {
    /** Settlement levels reached at [days]: 0 before Hearth (548), 10 at Parthenon (3,650). */
    fun level(days: Int): Int = Milestones.ALL.count { it.days <= days && it.days >= 548 }

    /** A small detail is added every 100 days between levels: one more lit window in your own house. */
    fun details(days: Int): Int {
        val lastLevelDays = Milestones.ALL.lastOrNull { it.days <= days }?.days ?: return 0
        return ((days - lastLevelDays) / 100).coerceIn(0, MAX_DETAILS)
    }

    const val MAX_DETAILS = 4
}
