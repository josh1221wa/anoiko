// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.ui.components.Card
import app.anoiko.ui.components.Icon
import app.anoiko.ui.components.IconAction
import app.anoiko.ui.components.PrimaryButton
import app.anoiko.ui.components.QuietButton
import app.anoiko.ui.components.SectionLabel
import app.anoiko.ui.theme.Anoiko
import app.anoiko.ui.theme.AnoikoTheme
import kotlin.time.Clock

/** One breath is 4 s in, 4 s hold, 6 s out. */
internal enum class BreathPhase(val label: String, val millis: Long) {
    IN("Breathe in", 4_000),
    HOLD("Hold", 4_000),
    OUT("Breathe out", 6_000),
}

internal data class Breath(val phase: BreathPhase, val secondsLeft: Int, val scale: Float)

internal object Breathing {
    const val CYCLE_MILLIS = 14_000L
    private const val SMALL = 0.62f

    fun at(elapsedMillis: Long): Breath {
        var t = elapsedMillis.coerceAtLeast(0) % CYCLE_MILLIS
        for (phase in BreathPhase.entries) {
            if (t < phase.millis) {
                val f = t.toFloat() / phase.millis
                val scale = when (phase) {
                    BreathPhase.IN -> SMALL + (1f - SMALL) * ease(f)
                    BreathPhase.HOLD -> 1f
                    BreathPhase.OUT -> 1f - (1f - SMALL) * ease(f)
                }
                return Breath(phase, ((phase.millis - t + 999) / 1000).toInt(), scale)
            }
            t -= phase.millis
        }
        return Breath(BreathPhase.IN, 4, SMALL)
    }

    /** Smoothstep: slow at both ends, so the circle never seems to jerk. */
    private fun ease(f: Float) = f * f * (3 - 2 * f)
}

internal const val RIDE_IT_OUT_MILLIS = 10 * 60 * 1000L

internal fun clockText(millis: Long): String {
    val totalSeconds = ((millis + 999) / 1000).coerceAtLeast(0)
    return "${(totalSeconds / 60).toString().padStart(2, '0')}:${(totalSeconds % 60).toString().padStart(2, '0')}"
}

/**
 * The panic screen: breathing, the user's own reasons and a ten-minute timer. Always Night, to
 * keep stimulation low. "It passed" leads on to Log an urge; "Close" just leaves.
 */
@Composable
fun SteadyScreen(reasons: List<String>, onPassed: () -> Unit, onClose: () -> Unit) {
    AnoikoTheme(dark = true) {
        // The start time survives rotation, so the timer keeps counting.
        val startedAt = rememberSaveable { Clock.System.now().toEpochMilliseconds() }
        var elapsed by remember { mutableLongStateOf(0L) }
        LaunchedEffect(startedAt) {
            while (true) {
                withFrameMillis {
                    elapsed = (Clock.System.now().toEpochMilliseconds() - startedAt).coerceAtLeast(0)
                }
            }
        }
        val breath = Breathing.at(elapsed)
        val left = (RIDE_IT_OUT_MILLIS - elapsed).coerceAtLeast(0)

        Column(Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(Icon.CLOSE, "Close", onClose)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { SectionLabel("Steady") }
                Spacer(Modifier.width(48.dp))
            }

            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.size(216.dp).border(1.dp, Anoiko.colors.dusk, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(168.dp)
                            .graphicsLayer { scaleX = breath.scale; scaleY = breath.scale }
                            .background(Anoiko.colors.dusk.copy(alpha = 0.16f), CircleShape),
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            breath.phase.label,
                            style = Anoiko.type.title.copy(fontSize = 26.sp, lineHeight = 32.sp),
                            color = Anoiko.colors.text,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        Text(breath.secondsLeft.toString(), style = Anoiko.type.numbers, color = Anoiko.colors.muted)
                    }
                }
                Text("In 4 · hold 4 · out 6", style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp), color = Anoiko.colors.muted)

                Spacer(Modifier.height(2.dp))
                if (reasons.isNotEmpty()) {
                    Card {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionLabel("Your reasons")
                            reasons.forEach { Text(it, style = Anoiko.type.title.copy(fontSize = 18.sp, lineHeight = 26.sp), color = Anoiko.colors.text) }
                        }
                    }
                }
                Card {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                            SectionLabel("Ride it out", Modifier.weight(1f))
                            Text(clockText(left), style = Anoiko.type.numbers.copy(fontSize = 20.sp, lineHeight = 28.sp), color = Anoiko.colors.text)
                        }
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Anoiko.colors.raised)) {
                            Box(
                                Modifier
                                    .fillMaxWidth((elapsed.toFloat() / RIDE_IT_OUT_MILLIS).coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .background(Anoiko.colors.dusk),
                            )
                        }
                        Text(
                            if (left == 0L) "Ten minutes have passed. Well held." else "Urges rise, peak and pass. Give this one ten minutes.",
                            style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
                            color = Anoiko.colors.muted,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PrimaryButton("It passed", onPassed)
                QuietButton("Close", onClose, Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}
