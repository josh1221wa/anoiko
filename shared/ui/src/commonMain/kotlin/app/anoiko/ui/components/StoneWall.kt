// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.anoiko.ui.theme.AnoikoColors
import app.anoiko.ui.theme.Anoiko

/**
 * The wall: one gold stone per clean day, laid bottom-up in staggered courses, plus an outlined
 * stone for the day in progress. As the days pass it grows into a house (arch at 60, keystone at
 * 90, roof at 180, chimney and a lit doorway at 365) and then into a settlement. Stones shrink as
 * it grows so it always fits. The layout itself is in [WallGeometry]; this only draws it.
 */
@Composable
fun StoneWall(days: Int, modifier: Modifier = Modifier) {
    val colors = Anoiko.colors
    Canvas(modifier.semantics { contentDescription = WallStages.describe(days) }) {
        val gap = 4.dp.toPx()
        if (WallStages.at(days) == WallStage.SETTLEMENT) {
            drawSettlement(days, colors, gap)
        } else {
            drawHouse(WallGeometry.compute(size.width, size.height, days, gap), colors, showToday = true)
        }
    }
}

private fun DrawScope.drawHouse(layout: WallLayout, colors: AnoikoColors, showToday: Boolean) {
    val roofColor = colors.stoneB
    layout.roofSteps.forEach { step ->
        drawRoundRect(roofColor, Offset(step.x, step.y), Size(step.w, step.h), CornerRadius(step.h * 0.25f))
    }
    layout.chimney?.let { drawRoundRect(colors.stoneA, Offset(it.x, it.y), Size(it.w, it.h), CornerRadius(it.w * 0.2f)) }

    layout.opening?.let { door ->
        if (layout.stage >= WallStage.HOME) {
            // The doorway is lit: a warm glow, with a stronger line along its edge.
            drawRoundRect(colors.gold.copy(alpha = 0.30f), Offset(door.x, door.y), Size(door.w, door.h), CornerRadius(door.w * 0.3f))
        } else {
            drawRoundRect(
                colors.seam, Offset(door.x, door.y), Size(door.w, door.h), CornerRadius(door.w * 0.3f),
                style = Stroke(1.dp.toPx()),
            )
        }
    }

    val radius = layout.stones.firstOrNull()?.block?.h?.times(0.25f) ?: 0f
    layout.stones.forEach { stone ->
        val b = stone.block
        when (stone.state) {
            StoneState.LAID -> drawRoundRect(colors.gold, Offset(b.x, b.y), Size(b.w, b.h), CornerRadius(radius))
            StoneState.TODAY -> if (showToday) {
                val stroke = 1.5.dp.toPx()
                drawRoundRect(
                    color = colors.gold,
                    topLeft = Offset(b.x + stroke / 2, b.y + stroke / 2),
                    size = Size(b.w - stroke, b.h - stroke),
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(width = stroke),
                )
            }
        }
    }

    layout.archStones.forEach { stone ->
        val b = stone.block
        rotate(stone.angleDegrees, pivot = Offset(b.x + b.w / 2f, b.y + b.h / 2f)) {
            // The keystone is set in parchment so it stands out.
            drawRoundRect(if (stone.isKeystone) colors.text else colors.gold, Offset(b.x, b.y), Size(b.w, b.h), CornerRadius(b.h * 0.25f))
        }
    }
}

/**
 * The settlement after Home: the user's own house stays gold with a lit door, and everything built
 * around it is quieter. Pieces are simple shapes on a unit of one tenth of the height.
 */
private fun DrawScope.drawSettlement(days: Int, colors: AnoikoColors, gap: Float) {
    val u = size.height / 12f
    val ground = size.height
    val pieces = Settlement.pieces(days)
    val wall = colors.stoneB
    val roof = colors.stoneA

    pieces.filter { it.behind }.forEach { drawPiece(it, size.width * it.x, ground, u, wall, roof) }
    pieces.filter { !it.behind && it.piece != Piece.SMOKE }.forEach { drawPiece(it, size.width * it.x, ground, u, wall, roof) }

    // Your house, in the middle, with its finished plan of 365 stones.
    val houseWidth = size.width * 0.30f
    val houseHeight = size.height * 0.72f
    val house = WallGeometry.compute(houseWidth, houseHeight, 365, gap * 0.6f)
    val left = (size.width - houseWidth) / 2f
    val top = ground - houseHeight
    // An opaque wall behind the stones, so nothing built behind the house shows through the gaps.
    val wallTop = house.stones.minOfOrNull { it.block.y } ?: (houseHeight * 0.3f)
    drawRect(colors.background, Offset(left, top + wallTop - gap * 0.3f), Size(houseWidth, houseHeight - wallTop + gap * 0.3f))
    translate(left, top) { drawHouse(house, colors, showToday = false) }

    // Details added every 100 days: small lamps along the front of the house.
    repeat(Settlement.details(days)) { i ->
        val x = left + houseWidth * (0.12f + 0.24f * i)
        drawCircle(colors.gold, radius = u * 0.12f, center = Offset(x, ground - u * 0.25f))
    }

    house.chimney?.takeIf { pieces.any { it.piece == Piece.SMOKE } }?.let { chimney ->
        val sx = left + chimney.x + chimney.w / 2f
        val sy = top + chimney.y
        listOf(0.3f to 0.18f, 0.7f to 0.24f, 1.2f to 0.30f).forEachIndexed { i, (rise, r) ->
            drawCircle(wall.copy(alpha = 0.55f - 0.12f * i), radius = u * r, center = Offset(sx + u * 0.15f * i, sy - u * rise))
        }
    }
}

private fun DrawScope.drawPiece(placed: Placed, cx: Float, ground: Float, u: Float, wall: Color, roof: Color) {
    when (placed.piece) {
        Piece.SMOKE -> Unit // drawn with the chimney
        Piece.HOUSE_SMALL -> {
            val lift = if (placed.behind) u * 0.9f else 0f
            drawRect(wall, Offset(cx - u * 1.7f, ground - u * 3.2f - lift), Size(u * 3.4f, u * 3.2f))
            drawPath(triangle(cx - u * 2.0f, ground - u * 3.2f - lift, cx + u * 2.0f, ground - u * 3.2f - lift, cx, ground - u * 5.0f - lift), roof)
            drawRect(roof, Offset(cx - u * 0.35f, ground - u * 1.6f - lift), Size(u * 0.7f, u * 1.6f))
        }
        Piece.WELL -> {
            drawRect(wall, Offset(cx - u * 0.8f, ground - u * 1.1f), Size(u * 1.6f, u * 1.1f))
            drawRect(roof, Offset(cx - u * 1.0f, ground - u * 2.2f), Size(u * 2.0f, u * 0.25f))
            drawRect(roof, Offset(cx - u * 0.75f, ground - u * 2.2f), Size(u * 0.15f, u * 1.1f))
            drawRect(roof, Offset(cx + u * 0.6f, ground - u * 2.2f), Size(u * 0.15f, u * 1.1f))
        }
        Piece.MARKET -> {
            repeat(3) { i ->
                val x = cx - u * 2.4f + i * u * 1.7f
                drawRect(wall, Offset(x, ground - u * 1.2f), Size(u * 1.4f, u * 1.2f))
                drawRect(roof, Offset(x - u * 0.1f, ground - u * 2.0f), Size(u * 1.6f, u * 0.6f))
            }
        }
        Piece.BELL_TOWER -> {
            drawRect(wall, Offset(cx - u * 0.8f, ground - u * 6.0f), Size(u * 1.6f, u * 6.0f))
            drawPath(triangle(cx - u * 1.1f, ground - u * 6.0f, cx + u * 1.1f, ground - u * 6.0f, cx, ground - u * 7.6f), roof)
            drawRect(roof, Offset(cx - u * 0.3f, ground - u * 5.2f), Size(u * 0.6f, u * 0.9f))
        }
        Piece.TOWN_WALL -> {
            drawRect(roof, Offset(0f, ground - u * 1.4f), Size(size.width, u * 1.4f))
            var x = 0f
            while (x < size.width) { drawRect(roof, Offset(x, ground - u * 1.9f), Size(u * 0.5f, u * 0.5f)); x += u * 1.0f }
        }
        Piece.GATE -> {
            drawRect(wall, Offset(cx - u * 1.1f, ground - u * 2.8f), Size(u * 2.2f, u * 2.8f))
            drawRoundRect(roof, Offset(cx - u * 0.55f, ground - u * 1.9f), Size(u * 1.1f, u * 1.9f), CornerRadius(u * 0.55f))
        }
        Piece.HILL -> {
            val path = Path().apply {
                moveTo(size.width * 0.18f, ground)
                cubicTo(size.width * 0.34f, ground - u * 1.0f, size.width * 0.40f, ground - u * 6.2f, cx, ground - u * 6.2f)
                cubicTo(size.width * 0.60f, ground - u * 6.2f, size.width * 0.66f, ground - u * 1.0f, size.width * 0.82f, ground)
                close()
            }
            drawPath(path, roof.copy(alpha = 0.55f))
        }
        Piece.WATCHTOWER -> {
            drawRect(wall, Offset(cx - u * 0.6f, ground - u * 8.8f), Size(u * 1.2f, u * 2.6f))
            drawPath(triangle(cx - u * 0.9f, ground - u * 8.8f, cx + u * 0.9f, ground - u * 8.8f, cx, ground - u * 9.8f), roof)
        }
        Piece.HILL_WALLS -> {
            var x = size.width * 0.32f
            while (x < size.width * 0.68f) {
                val crest = ground - u * 5.7f + kotlin.math.abs(x - cx) * 0.02f
                drawRect(roof, Offset(x, crest), Size(u * 0.5f, u * 0.5f)); x += u * 0.9f
            }
            drawRect(wall, Offset(size.width * 0.31f, ground - u * 5.6f), Size(u * 0.9f, u * 1.4f))
            drawRect(wall, Offset(size.width * 0.69f - u * 0.9f, ground - u * 5.6f), Size(u * 0.9f, u * 1.4f))
        }
        Piece.THEATRE_SEATS -> {
            repeat(4) { i ->
                val r = u * (1.0f + 0.6f * i)
                drawArc(roof, 180f, 180f, false, Offset(cx - r, ground - r * 1.0f), Size(r * 2, r * 2), style = Stroke(u * 0.18f))
            }
        }
        Piece.PARTHENON -> {
            drawRect(roof, Offset(cx - u * 2.2f, ground - u * 0.5f), Size(u * 4.4f, u * 0.5f))
            repeat(5) { i -> drawRect(wall, Offset(cx - u * 1.9f + i * u * 0.9f, ground - u * 2.8f), Size(u * 0.35f, u * 2.3f)) }
            drawPath(triangle(cx - u * 2.1f, ground - u * 2.8f, cx + u * 2.1f, ground - u * 2.8f, cx, ground - u * 3.8f), roof)
        }
    }
}

private fun triangle(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) = Path().apply {
    moveTo(x1, y1); lineTo(x2, y2); lineTo(x3, y3); close()
}
