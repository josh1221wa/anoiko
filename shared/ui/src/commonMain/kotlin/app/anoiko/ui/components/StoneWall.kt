// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.anoiko.ui.theme.Anoiko
import app.anoiko.ui.theme.AnoikoColors

/**
 * The wall: one gold stone per clean day, laid bottom-up in staggered courses and, as the days pass,
 * into the house of the design mockups (arch at 60, keystone at 90, roof at 180, chimney and a lit
 * doorway at 365) and then a settlement, one level a year. The layout is in [House] and
 * [SettlementScene]; this only draws it, centred in the box at the mockup's proportions.
 *
 * Two quiet motions, from the Foundations board: a stone that has just been laid fills in gently, and
 * when the streak resets the wall comes down in a short fall and fade.
 */
@Composable
fun StoneWall(days: Int, modifier: Modifier = Modifier, memory: WallMemory = remember { WallMemory() }) {
    val colors = Anoiko.colors
    // Start from what the wall last showed, if the screen keeps a memory, so a change made while it was
    // off screen (a relapse logged from the urge form) still plays when it comes back.
    var shownDays by remember { mutableIntStateOf(memory.days.takeIf { it != WallMemory.NONE } ?: days) }
    var fallingFrom by remember { mutableIntStateOf(-1) }
    val settle = remember { Animatable(1f) }
    val fall = remember { Animatable(0f) }

    LaunchedEffect(days) {
        val before = shownDays
        shownDays = days
        memory.days = days
        fallingFrom = -1 // a change while one is still falling (for example Undo) ends that fall
        when (WallMotions.between(before, days)) {
            WallMotion.FALL -> {
                // A reset: the wall that stood comes down while the new first stone waits.
                fallingFrom = before
                fall.snapTo(0f)
                fall.animateTo(1f, tween(FALL_MILLIS, easing = FastOutLinearInEasing))
                fallingFrom = -1
            }
            WallMotion.SETTLE -> {
                // Today's stone sets: a gentle fill, no sound.
                settle.snapTo(0f)
                settle.animateTo(1f, tween(SETTLE_MILLIS, easing = LinearEasing))
            }
            WallMotion.NONE -> Unit
        }
    }

    Canvas(modifier.semantics { contentDescription = WallStages.describe(days) }) {
        val s = minOf(size.width / House.SCENE_WIDTH, size.height / House.SCENE_HEIGHT)
        val left = (size.width - House.SCENE_WIDTH * s) / 2f
        val top = (size.height - House.SCENE_HEIGHT * s) / 2f
        val pixel = 1.dp.toPx() / s // one device-independent pixel, in scene units
        translate(left, top) {
            scale(s, pivot = Offset.Zero) {
                clipRect(0f, 0f, House.SCENE_WIDTH, House.SCENE_HEIGHT) {
                    drawRect(colors.seam, Offset(0f, House.GROUND), Size(House.SCENE_WIDTH, pixel))
                    if (fallingFrom >= 0) draw(fallingFrom, colors, pixel, settle = 1f, fall = fall.value)
                    draw(days, colors, pixel, settle = settle.value, fall = 0f)
                }
            }
        }
    }
}

private const val FALL_MILLIS = 900
private const val SETTLE_MILLIS = 800

private fun DrawScope.draw(days: Int, colors: AnoikoColors, pixel: Float, settle: Float, fall: Float) {
    if (WallStages.at(days) == WallStage.SETTLEMENT) {
        // The whole settlement settles down and fades together.
        translate(0f, fall * fall * 60f) { drawSettlement(days, colors, 1f - fall) }
    } else {
        drawHouse(House.compute(days), colors, pixel, settleIndex = days - 1, settle = settle, fall = fall)
    }
}

/** A repeatable 0..1 value for each stone, so the fall looks scattered but is the same every time. */
private fun jitter(index: Int): Float = ((index * 2654435761L ushr 8) and 1023L) / 1023f

private fun DrawScope.drawHouse(plan: HousePlan, colors: AnoikoColors, pixel: Float, settleIndex: Int, settle: Float, fall: Float) {
    val fade = 1f - fall
    plan.doorGlow?.let { door ->
        val glow = Path().apply {
            addRoundRect(RoundRect(door.x, door.y, door.right, door.bottom, CornerRadius(30f), CornerRadius(30f), CornerRadius.Zero, CornerRadius.Zero))
        }
        drawPath(glow, colors.gold.copy(alpha = 0.27f * fade))
    }
    plan.stones.forEachIndexed { index, stone ->
        val b = stone.block
        val radius = CornerRadius(b.w * 0.125f)
        val j = jitter(index)
        val dy = fall * fall * (40f + 120f * j)
        val dx = (j - 0.5f) * 14f * fall
        translate(dx, dy) {
            rotate(stone.rotationDegrees + (j - 0.5f) * 50f * fall, pivot = Offset(b.x + b.w / 2f, b.y + b.h / 2f)) {
                when (stone.state) {
                    StoneState.LAID -> {
                        val color = when (stone.kind) {
                            StoneKind.KEYSTONE -> colors.text // set in parchment so it stands out
                            StoneKind.ROOF -> colors.gold.copy(alpha = 0.8f)
                            else -> colors.gold
                        }
                        val alpha = fade * if (index == settleIndex) settle else 1f
                        drawRoundRect(color.copy(alpha = color.alpha * alpha), Offset(b.x, b.y), Size(b.w, b.h), radius)
                    }
                    // The next stone, outlined, until it sets.
                    StoneState.TODAY -> drawRoundRect(
                        colors.gold.copy(alpha = fade), Offset(b.x, b.y), Size(b.w, b.h), radius,
                        style = Stroke(1.5f * pixel),
                    )
                    // The spots still to fill, drawn faintly so the whole house can be seen.
                    StoneState.WAITING -> drawRoundRect(
                        colors.seam.copy(alpha = fade), Offset(b.x, b.y), Size(b.w, b.h), radius,
                        style = Stroke(pixel),
                    )
                }
            }
        }
    }
}

/** Your own house stays gold with a lit door; everything built around it is quieter. */
private fun DrawScope.drawSettlement(days: Int, colors: AnoikoColors, fade: Float) {
    SettlementScene.shapes(Settlement.level(days)).forEach { shape ->
        val b = shape.block
        val at = Offset(b.x, b.y)
        val size = Size(b.w, b.h)
        when (shape.kind) {
            ShapeKind.STONE -> {
                val alpha = if (shape.tone == Tone.OWN && shape.roof) 0.85f else shape.tone.alpha
                drawRoundRect(colors.gold.copy(alpha = alpha * fade), at, size, CornerRadius(2f))
            }
            ShapeKind.DOOR -> {
                val arch = Path().apply {
                    addRoundRect(RoundRect(b.x, b.y, b.right, b.bottom, CornerRadius(b.w / 2f), CornerRadius(b.w / 2f), CornerRadius(1f), CornerRadius(1f)))
                }
                val color = if (shape.lit) colors.lit else colors.background
                drawPath(arch, color.copy(alpha = color.alpha * fade))
            }
            ShapeKind.SMOKE -> drawOval(colors.muted.copy(alpha = 0.3f * fade), at, size)
            ShapeKind.TREE -> drawOval(colors.dusk.copy(alpha = 0.55f * fade), at, size)
            ShapeKind.TRUNK -> drawRoundRect(colors.dusk.copy(alpha = 0.55f * fade), at, size, CornerRadius(2f))
            ShapeKind.PLAZA -> drawRoundRect(colors.raised.copy(alpha = fade), at, size, CornerRadius(7f))
            ShapeKind.HILL -> drawOval(colors.raised.copy(alpha = fade), at, size)
        }
    }
    // Small details, one more every 100 days between levels: lit lamps along the ground.
    LAMPS.take(Settlement.details(days)).forEach { drawCircle(colors.lit.copy(alpha = fade), radius = 1.8f, center = it) }
}

private val LAMPS = listOf(Offset(20f, 207f), Offset(240f, 207f), Offset(78f, 207f), Offset(186f, 207f))

/**
 * What the wall last showed. The screen that owns the wall keeps one, so the wall can tell that the
 * streak changed while it was off screen (for example a relapse logged from the urge form).
 */
class WallMemory {
    var days: Int = NONE

    companion object {
        const val NONE = -1
    }
}

enum class WallMotion { NONE, FALL, SETTLE }

object WallMotions {
    /** A reset brings the wall down; one more day sets today's stone; anything else (Undo, a restore) just shows the new wall. */
    fun between(before: Int, after: Int): WallMotion = when {
        after < before -> WallMotion.FALL
        after == before + 1 -> WallMotion.SETTLE
        else -> WallMotion.NONE
    }
}
