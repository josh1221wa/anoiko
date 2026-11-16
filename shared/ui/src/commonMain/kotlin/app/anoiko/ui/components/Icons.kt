// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** What an icon is made of, on the mockups' 24-unit grid. */
private class IconShape(
    val paths: List<String> = emptyList(),
    val circles: List<Triple<Float, Float, Float>> = emptyList(),
    /** x, y, width, height, corner radius */
    val rects: List<List<Float>> = emptyList(),
)

/**
 * The line icons of the mockups (24 dp, 1.75 stroke), taken from their SVG paths so each one looks
 * the same as in the design. Drawn on a Canvas, so no icon library is needed.
 */
enum class Icon(private val shape: IconShape) {
    TODAY(IconShape(rects = listOf(listOf(3f, 13f, 8f, 6f, 1.5f), listOf(13f, 13f, 8f, 6f, 1.5f), listOf(8f, 5f, 8f, 6f, 1.5f)))),
    URGES(IconShape(paths = listOf("M2 14c2.5 0 2.5-6 5-6s2.5 8 5 8 2.5-8 5-8 2.5 6 5 6"))),
    PROGRESS(IconShape(paths = listOf("M3 20h5v-5h5v-5h5V5h3"))),
    CLOSE(IconShape(paths = listOf("M6 6l12 12M18 6L6 18"))),
    PLUS(IconShape(paths = listOf("M12 5v14M5 12h14"))),
    CHEVRON_LEFT(IconShape(paths = listOf("M15 6l-6 6 6 6"))),
    CHEVRON_RIGHT(IconShape(paths = listOf("M9 6l6 6-6 6"))),
    /** The back arrow of the sub-screens. */
    ARROW_LEFT(IconShape(paths = listOf("M19 12H5M11 18l-6-6 6-6"))),
    SETTINGS(IconShape(paths = listOf("M4 7h9M17 7h3M4 17h3M11 17h9"), circles = listOf(Triple(15f, 7f, 2f), Triple(9f, 17f, 2f)))),
    /** "I feel an urge". */
    TARGET(IconShape(circles = listOf(Triple(12f, 12f, 3f), Triple(12f, 12f, 8f)))),
    CHECK(IconShape(paths = listOf("M5 12.5l4.5 4.5L19 7.5"))),
    DOWNLOAD(IconShape(paths = listOf("M12 3v12M7 10l5 5 5-5M4 17v2a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-2"))),
    UPLOAD(IconShape(paths = listOf("M12 15V3M7 8l5-5 5 5M4 17v2a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-2"))),
    TRASH(IconShape(paths = listOf("M4 7h16M10 11v6M14 11v6M6 7l1 13a1 1 0 0 0 1 1h8a1 1 0 0 0 1-1l1-13M9 7V4h6v3"))),
    CODE(IconShape(paths = listOf("M16 18l6-6-6-6M8 6l-6 6 6 6"))),
    SHIELD(IconShape(paths = listOf("M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"))),
    /** "No servers": a crossed-out eye. */
    OFFLINE(IconShape(paths = listOf("M3 3l18 18", "M8 5.5A9 9 0 0 1 21 12a9 9 0 0 1-1.6 5M16.5 19A9 9 0 0 1 3 12a9 9 0 0 1 2-5.6"))),
    LOCK(IconShape(paths = listOf("M7 11V8a5 5 0 0 1 10 0v3"), rects = listOf(listOf(4f, 11f, 16f, 10f, 2f)))),
    FINGERPRINT(
        IconShape(
            paths = listOf(
                "M12 11v4a7 7 0 0 1-1.2 4", "M8.5 19.5A10 10 0 0 0 9 15v-3a3 3 0 0 1 6 0v2",
                "M5.5 16.5A13 13 0 0 0 6 12a6 6 0 0 1 12 0v2.5", "M17.5 18.5c.3-1 .5-2 .5-3", "M4 9a8.5 8.5 0 0 1 16 0",
            ),
        ),
    );

    internal fun parsedPaths(): List<Path> = shape.paths.map { PathParser().parsePathString(it).toPath() }
    internal val pathData: List<String> get() = shape.paths
    internal val circles get() = shape.circles
    internal val rects get() = shape.rects
}

@Composable
fun LineIcon(icon: Icon, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp, strokeWidth: Float = 1.75f) {
    val paths = remember(icon) { icon.parsedPaths() }
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            val stroke = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            paths.forEach { drawPath(it, tint, style = stroke) }
            icon.circles.forEach { (x, y, r) -> drawCircle(tint, r, Offset(x, y), style = stroke) }
            icon.rects.forEach { (x, y, w, h, r) -> drawRoundRect(tint, Offset(x, y), Size(w, h), CornerRadius(r), style = stroke) }
        }
    }
}
