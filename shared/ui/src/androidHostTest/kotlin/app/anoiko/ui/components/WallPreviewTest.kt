// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.ui.graphics.Color
import app.anoiko.core.Milestones
import app.anoiko.ui.theme.AnoikoColors
import app.anoiko.ui.theme.Night
import app.anoiko.ui.theme.Parchment
import java.io.File
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Builds `design/wall-by-day.html`: a page with a day slider that shows the wall, the house and the
 * settlement exactly as the app lays them out. The page's data comes from the app's own code
 * ([House], [SettlementScene], [Settlement] and the theme colours), so it can't drift from the app:
 * this test fails if the committed page is out of date.
 *
 * Regenerate with `./gradlew :shared:ui:testAndroidHostTest -PupdateDesign=true`.
 */
class WallPreviewTest {
    private val designDir = File(System.getProperty("anoiko.designDir") ?: error("anoiko.designDir is not set"))
    private val template = File(designDir, "wall-by-day.template.html")
    private val output = File(designDir, "wall-by-day.html")

    private fun num(v: Float): String = ((v * 10f).roundToInt() / 10f).toString()

    private fun hex(c: Color): String {
        fun part(v: Float) = (v * 255f).roundToInt().coerceIn(0, 255).toString(16).padStart(2, '0')
        return "#" + part(c.red) + part(c.green) + part(c.blue)
    }

    private fun colorsJson(c: AnoikoColors) = listOf(
        "bg" to c.background, "surface" to c.surface, "raised" to c.raised, "seam" to c.seam, "text" to c.text,
        "muted" to c.muted, "gold" to c.gold, "goldText" to c.goldText, "onGold" to c.onGold, "dusk" to c.dusk, "lit" to c.lit,
    ).joinToString(",", "{", "}") { (name, color) -> "\"$name\":\"${hex(color)}\"" }

    private fun kindCode(kind: StoneKind) = when (kind) {
        StoneKind.WALL -> "W"
        StoneKind.ARCH -> "A"
        StoneKind.KEYSTONE -> "K"
        StoneKind.ROOF -> "R"
        StoneKind.CHIMNEY -> "C"
    }

    private fun shapeCode(kind: ShapeKind) = when (kind) {
        ShapeKind.STONE -> "S"
        ShapeKind.DOOR -> "D"
        ShapeKind.SMOKE -> "M"
        ShapeKind.TREE -> "T"
        ShapeKind.TRUNK -> "X"
        ShapeKind.PLAZA -> "P"
        ShapeKind.HILL -> "H"
    }

    private fun slotsJson(slots: List<House.PlanSlot>): String = slots.joinToString(",", "[", "]") { s ->
        val b = s.block
        "[${num(b.x)},${num(b.y)},${num(b.w)},${num(b.h)},${num(s.rotation)},\"${kindCode(s.kind)}\"]"
    }

    /** Everything the page needs, computed by calling the app's code. */
    private fun dataJson(): String {
        val maxDay = 4_100
        val finished = 365

        // Which drawing (or settlement level) each stretch of days uses.
        val timeline = ArrayList<String>()
        var last = ""
        for (day in 0..maxDay) {
            val stage = WallStages.at(day)
            val param = if (stage == WallStage.SETTLEMENT) Settlement.level(day).toString() else "\"${House.planKindAt(day).name}\""
            val entry = "\"${stage.name}\",$param"
            if (entry != last) {
                timeline += "[$day,$entry]"
                last = entry
            }
        }

        // The stones laid on each day of the first year; every later day shows the finished house.
        val counts = (0..finished).joinToString(",", "[", "]") { House.stonesAt(it).toString() }
        val plans = PlanKind.entries.joinToString(",", "{", "}") { kind -> "\"${kind.name}\":${slotsJson(House.slotsOf(kind))}" }
        val glow = House.compute(finished).doorGlow!!.let { "[${num(it.x)},${num(it.y)},${num(it.w)},${num(it.h)}]" }

        val settlement = (1..10).joinToString(",", "{", "}") { level ->
            "\"$level\":" + SettlementScene.shapes(level).joinToString(",", "[", "]") { s ->
                val b = s.block
                "[\"${shapeCode(s.kind)}\",${num(b.x)},${num(b.y)},${num(b.w)},${num(b.h)},${s.tone.ordinal},${if (s.roof) 1 else 0},${if (s.lit) 1 else 0}]"
            }
        }

        // The screen-reader description of each stage, with its number (stones, or days in the settlement) left as {n}.
        val labels = listOf(14 to "COURSES", 60 to "ARCH", 90 to "KEYSTONE", 180 to "ROOF", 365 to "HOME", 548 to "SETTLEMENT")
            .joinToString(",", "{", "}") { (day, stage) ->
                val number = if (stage == "SETTLEMENT") day else House.stonesAt(day)
                "\"$stage\":\"${WallStages.describe(day).replaceFirst(number.toString(), "{n}")}\""
            }

        val milestones = Milestones.ALL.joinToString(",", "[", "]") { "{\"name\":\"${it.name}\",\"days\":${it.days},\"stage\":\"${it.stage}\"}" }

        return buildString {
            append("{\"scene\":{\"w\":${num(House.SCENE_WIDTH)},\"h\":${num(House.SCENE_HEIGHT)},\"ground\":${num(House.GROUND)}},")
            append("\"maxDay\":$maxDay,\"finished\":$finished,")
            append("\"colors\":{\"night\":${colorsJson(Night)},\"parchment\":${colorsJson(Parchment)}},")
            append("\"milestones\":$milestones,\"labels\":$labels,\"counts\":$counts,\"glow\":$glow,")
            append("\"timeline\":${timeline.joinToString(",", "[", "]")},")
            append("\"plans\":$plans,")
            append("\"settlement\":$settlement}")
        }
    }

    private fun build(): String = template.readText().replace("/*DATA*/null", dataJson())

    private fun normalise(text: String) = text.replace("\r\n", "\n")

    @Test
    fun theWallPreviewMatchesTheApp() {
        assertTrue(template.exists(), "Missing ${template.path}")
        val html = build()
        if (System.getProperty("anoiko.updateDesign") != null) {
            output.writeText(html)
        } else {
            assertTrue(output.exists(), "design/wall-by-day.html is missing. Run: ./gradlew :shared:ui:testAndroidHostTest -PupdateDesign=true")
            assertEquals(
                normalise(html), normalise(output.readText()),
                "design/wall-by-day.html is out of date with the app's wall code. " +
                    "Run: ./gradlew :shared:ui:testAndroidHostTest -PupdateDesign=true",
            )
        }
    }

    @Test
    fun theTimelineCoversEveryStageInOrder() {
        val data = dataJson()
        val stages = Regex("\"(COURSES|ARCH|KEYSTONE|ROOF|HOME|SETTLEMENT)\",").findAll(data.substringAfter("\"timeline\":").substringBefore("\"plans\"")).map { it.groupValues[1] }.toList().distinct()
        assertEquals(listOf("COURSES", "ARCH", "KEYSTONE", "ROOF", "HOME", "SETTLEMENT"), stages)
    }

    @Test
    fun theDataHasEverythingThePageNeeds() {
        val data = dataJson()
        listOf("\"night\"", "\"parchment\"", "\"COURSES\":[", "\"ARCH_WALL\":[", "\"ROOFED\":[", "\"HOME\":[", "\"counts\":[0,1,2,", "\"settlement\":{\"1\":", "\"10\":", "Parthenon").forEach {
            assertTrue(data.contains(it), "missing $it")
        }
        assertTrue(data.length < 500_000, "the page data is ${data.length} characters; it should stay small")
    }

    @Test
    fun theStoneCountsRunUpToTheFinishedHouse() {
        val data = dataJson()
        val counts = data.substringAfter("\"counts\":[").substringBefore("]").split(",").map { it.toInt() }
        assertEquals(366, counts.size)
        assertEquals(80, counts.last())
        assertEquals(counts.sorted(), counts)
    }
}
