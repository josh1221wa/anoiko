// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The few line icons the app needs, drawn on a 24-unit grid so no icon library is required. */
enum class Icon { TODAY, URGES, PROGRESS, CLOSE, PLUS, CHEVRON_LEFT, CHEVRON_RIGHT, SETTINGS }

@Composable
fun LineIcon(icon: Icon, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp, strokeWidth: Float = 1.75f) {
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            val stroke = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (icon) {
                Icon.TODAY -> {
                    block(tint, stroke, 3f, 13f, 8f, 6f)
                    block(tint, stroke, 13f, 13f, 8f, 6f)
                    block(tint, stroke, 8f, 5f, 8f, 6f)
                }
                Icon.URGES -> drawPath(
                    Path().apply {
                        moveTo(2f, 14f)
                        relativeCubicTo(2.5f, 0f, 2.5f, -6f, 5f, -6f)
                        relativeCubicTo(2.5f, 0f, 2.5f, 8f, 5f, 8f)
                        relativeCubicTo(2.5f, 0f, 2.5f, -8f, 5f, -8f)
                        relativeCubicTo(2.5f, 0f, 2.5f, 6f, 5f, 6f)
                    },
                    tint, style = stroke,
                )
                Icon.PROGRESS -> drawPath(
                    Path().apply {
                        moveTo(3f, 20f); lineTo(8f, 20f); lineTo(8f, 15f); lineTo(13f, 15f)
                        lineTo(13f, 10f); lineTo(18f, 10f); lineTo(18f, 5f); lineTo(21f, 5f)
                    },
                    tint, style = stroke,
                )
                Icon.CLOSE -> drawPath(
                    Path().apply { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) },
                    tint, style = stroke,
                )
                Icon.PLUS -> drawPath(
                    Path().apply { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) },
                    tint, style = stroke,
                )
                Icon.CHEVRON_LEFT -> drawPath(
                    Path().apply { moveTo(15f, 6f); lineTo(9f, 12f); lineTo(15f, 18f) },
                    tint, style = stroke,
                )
                Icon.CHEVRON_RIGHT -> drawPath(
                    Path().apply { moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f) },
                    tint, style = stroke,
                )
                Icon.SETTINGS -> {
                    // Three sliders: a line with a knob each.
                    drawPath(
                        Path().apply {
                            moveTo(4f, 7f); lineTo(7f, 7f); moveTo(11f, 7f); lineTo(20f, 7f)
                            moveTo(4f, 12f); lineTo(13f, 12f); moveTo(17f, 12f); lineTo(20f, 12f)
                            moveTo(4f, 17f); lineTo(6f, 17f); moveTo(10f, 17f); lineTo(20f, 17f)
                        },
                        tint, style = stroke,
                    )
                    drawCircle(tint, 2f, Offset(9f, 7f), style = stroke)
                    drawCircle(tint, 2f, Offset(15f, 12f), style = stroke)
                    drawCircle(tint, 2f, Offset(8f, 17f), style = stroke)
                }
            }
        }
    }
}

private fun DrawScope.block(color: Color, stroke: Stroke, x: Float, y: Float, w: Float, h: Float) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(1.5f), style = stroke)
