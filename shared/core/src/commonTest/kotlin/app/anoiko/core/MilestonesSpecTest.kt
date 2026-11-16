// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MilestonesSpecTest {
    @Test
    fun kotlinListMatchesSpecFile() {
        val spec = AnoikoJson.parseToJsonElement(readSpecFile("milestones.json")).jsonObject["milestones"]!!.jsonArray
            .map { it.jsonObject }
            .map {
                Milestone(
                    id = it["id"]!!.jsonPrimitive.content,
                    name = it["name"]!!.jsonPrimitive.content,
                    days = it["days"]!!.jsonPrimitive.int,
                    stage = Stage.valueOf(it["stage"]!!.jsonPrimitive.content.uppercase()),
                )
            }
        assertEquals(spec, Milestones.ALL)
    }

    @Test
    fun nineteenLevelsInAscendingOrder() {
        assertEquals(19, Milestones.ALL.size)
        assertEquals(Milestones.ALL.sortedBy { it.days }, Milestones.ALL)
    }

    @Test
    fun nextAndReached() {
        assertEquals("first_stone", Milestones.next(0)?.id)
        assertEquals("arch", Milestones.next(47)?.id)
        assertEquals(5, Milestones.reached(47).size)
        assertEquals("keystone", Milestones.next(60)?.id)
        assertNull(Milestones.next(3650))
    }
}
