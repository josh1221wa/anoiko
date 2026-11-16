// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.ui.graphics.vector.PathParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IconsTest {
    @Test
    fun everyIconHasSomethingToDraw() {
        Icon.entries.forEach { icon ->
            val drawn = icon.pathData.size + icon.circles.size + icon.rects.size
            assertTrue(drawn > 0, "$icon has nothing to draw")
        }
    }

    @Test
    fun everyPathParsesAsSvgPathData() {
        Icon.entries.forEach { icon ->
            icon.pathData.forEach { d ->
                val nodes = PathParser().parsePathString(d).toNodes()
                assertTrue(nodes.isNotEmpty(), "$icon: $d")
            }
        }
    }

    @Test
    fun theIconsTheMockupsNameAreAllThere() {
        val names = Icon.entries.map { it.name }.toSet()
        listOf(
            "TODAY", "URGES", "PROGRESS", "CLOSE", "PLUS", "ARROW_LEFT", "CHEVRON_RIGHT", "SETTINGS", "TARGET", "CHECK",
            "DOWNLOAD", "UPLOAD", "TRASH", "CODE", "SHIELD", "OFFLINE", "LOCK", "FINGERPRINT",
        ).forEach { assertTrue(it in names, it) }
    }

    @Test
    fun theSettingsIconIsTwoSlidersAsInTheMockup() {
        assertEquals(2, Icon.SETTINGS.circles.size)
        assertEquals(listOf(Triple(15f, 7f, 2f), Triple(9f, 17f, 2f)), Icon.SETTINGS.circles)
    }

    @Test
    fun theUrgeIconIsTwoRings() {
        assertEquals(listOf(Triple(12f, 12f, 3f), Triple(12f, 12f, 8f)), Icon.TARGET.circles)
    }
}
