// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.anoiko.ui.theme.Anoiko
import kotlin.math.ceil

/**
 * The wall: one gold stone per clean day, laid bottom-up in staggered courses, plus an outlined
 * stone for the day in progress. Stones shrink as the wall grows so it always fits.
 *
 * This draws the plain-courses stage. The arch, keystone, roof and settlement shapes
 * (design/mockups, wall and settlement stages) come later.
 */
@Composable
fun StoneWall(laidStones: Int, modifier: Modifier = Modifier) {
    val gold = Anoiko.colors.gold
    Canvas(
        modifier.semantics { contentDescription = "Wall of $laidStones stones" },
    ) {
        val gap = 4.dp.toPx()
        val total = laidStones + 1 // + today's outlined stone

        // Start with 12 stones per course; add stones per course until the wall fits the height.
        var cols = 12
        var stoneW = 0f
        var stoneH = 0f
        while (true) {
            stoneW = (size.width - gap * (cols - 0.5f)) / (cols + 0.5f)
            stoneH = stoneW * 0.55f
            val rows = ceil(total / cols.toFloat()).toInt()
            if (rows * stoneH + (rows - 1) * gap <= size.height || stoneW < 3f) break
            cols++
        }

        val radius = CornerRadius(stoneH * 0.25f)
        for (i in 0 until total) {
            val row = i / cols
            val col = i % cols
            val offset = if (row % 2 == 1) (stoneW + gap) / 2f else 0f
            val topLeft = Offset(
                x = offset + col * (stoneW + gap),
                y = size.height - (row + 1) * stoneH - row * gap,
            )
            if (i < laidStones) {
                drawRoundRect(gold, topLeft, Size(stoneW, stoneH), radius)
            } else {
                val stroke = 1.5.dp.toPx()
                drawRoundRect(
                    color = gold,
                    topLeft = topLeft + Offset(stroke / 2, stroke / 2),
                    size = Size(stoneW - stroke, stoneH - stroke),
                    cornerRadius = radius,
                    style = Stroke(width = stroke),
                )
            }
        }
    }
}
