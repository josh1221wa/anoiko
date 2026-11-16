// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Runs every case in spec/test-vectors/streak.json. */
class StreakVectorsTest {
    private val doc = AnoikoJson.parseToJsonElement(readSpecFile("test-vectors/streak.json")).jsonObject
    private val cases = doc["cases"]!!.jsonArray.map { it.jsonObject }

    @Test
    fun hasCases() = assertTrue(cases.size >= 8, "expected the shared streak cases")

    @Test
    fun everyCaseMatches() {
        val failures = cases.mapNotNull { c ->
            val name = c["name"]!!.jsonPrimitive.content
            val events = (c["events"] as JsonArray).map { AnoikoJson.decodeFromJsonElement<Event>(it) }
            val now = Timestamps.parse(c["now"]!!.jsonPrimitive.content)
            val expected = c["expected"]!!.jsonObject
            val s = Streaks.summarize(events, now) ?: return@mapNotNull "$name: no streak derived"

            val got = mapOf(
                "currentDays" to s.currentDays,
                "currentHours" to s.currentHours,
                "currentMinutes" to s.currentMinutes,
                "bestDays" to s.bestDays,
                "milestonesReached" to s.reached.size,
                "nextMilestone" to s.next?.id,
                "daysToNext" to s.daysToNext,
            )
            val want = expected.mapValues { (_, v) ->
                when {
                    v is JsonNull -> null
                    v.jsonPrimitive.isString -> v.jsonPrimitive.content
                    else -> v.jsonPrimitive.int
                }
            }
            if (got == want) null else "$name:\n  want $want\n  got  $got"
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun noStreakBeforeStart() {
        assertEquals(null, Streaks.summarize(emptyList(), Timestamps.parse("2026-01-01T00:00:00.000Z")))
    }

    @Test
    fun derivationIgnoresStorageOrder() {
        val events = (cases[1]["events"] as JsonArray).map { AnoikoJson.decodeFromJsonElement<Event>(it) }
        val now = Timestamps.parse(cases[1]["now"]!!.jsonPrimitive.content)
        val forward = Streaks.summarize(events, now)
        val backward = Streaks.summarize(events.reversed(), now)
        assertEquals(forward, backward)
    }
}
