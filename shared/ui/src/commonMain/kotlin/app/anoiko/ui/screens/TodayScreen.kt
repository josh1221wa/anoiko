// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.ui.components.AnoikoMark
import app.anoiko.ui.components.PrimaryButton
import app.anoiko.ui.components.QuietButton
import app.anoiko.ui.components.StoneWall
import app.anoiko.ui.components.tabContentInsets
import app.anoiko.ui.theme.Anoiko

/** What the Today screen shows. Built from the core's StreakSummary by the app. */
data class TodayUiState(
    val days: Int,
    val hours: Int,
    val minutes: Int,
    val bestDays: Int,
    val nextMilestoneName: String?,
    val daysToNext: Int?,
    /** True for 10 seconds after a reset, while Undo is offered. */
    val canUndoReset: Boolean,
)

/**
 * Today: the counter, the wall, best streak and the next milestone, "I feel an urge" and the
 * quiet reset. Sits above the bottom tabs. Still to come from the design: Settings.
 */
@Composable
fun TodayScreen(
    state: TodayUiState,
    onUrge: () -> Unit,
    onReset: () -> Unit,
    onUndoReset: () -> Unit,
) {
    var confirmingReset by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Anoiko.colors.background)) {
        Column(Modifier.fillMaxSize().tabContentInsets().padding(horizontal = 24.dp)) {
            Row(
                Modifier.fillMaxWidth().height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AnoikoMark()
                Text("My streak", style = Anoiko.type.title.copy(fontSize = 20.sp), color = Anoiko.colors.text)
            }

            Column(
                Modifier.fillMaxWidth().padding(top = 24.dp).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("CURRENT STREAK", style = Anoiko.type.label, color = Anoiko.colors.muted)
                Text(state.days.toString(), style = Anoiko.type.counter, color = Anoiko.colors.text)
                Text(if (state.days == 1) "day" else "days", style = Anoiko.type.title, color = Anoiko.colors.muted)
                Text(
                    "${state.hours} h ${state.minutes.toString().padStart(2, '0')} min",
                    style = Anoiko.type.numbers,
                    color = Anoiko.colors.text,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            StoneWall(
                laidStones = state.days,
                modifier = Modifier.fillMaxWidth().padding(top = 28.dp).height(160.dp),
            )

            Row(
                Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            ) {
                Stat("Best", state.bestDays)
                if (state.nextMilestoneName != null && state.daysToNext != null) {
                    Stat("${state.nextMilestoneName} in", state.daysToNext)
                }
            }

            Spacer(Modifier.weight(1f))
            PrimaryButton("I feel an urge", onUrge)
            QuietButton("Reset counter", onClick = { confirmingReset = true }, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(8.dp))
        }

        AnimatedVisibility(
            visible = state.canUndoReset,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        ) {
            UndoBar(onUndo = onUndoReset)
        }
    }

    if (confirmingReset) {
        ResetSheet(
            bestDays = maxOf(state.bestDays, state.days),
            onConfirm = { confirmingReset = false; onReset() },
            onDismiss = { confirmingReset = false },
        )
    }
}

@Composable
private fun Stat(label: String, days: Int) {
    Text(
        buildAnnotatedString {
            append("$label ")
            withStyle(SpanStyle(color = Anoiko.colors.text, fontWeight = FontWeight.SemiBold)) { append(days.toString()) }
            append(if (days == 1) " day" else " days")
        },
        style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
        color = Anoiko.colors.muted,
    )
}

@Composable
private fun UndoBar(onUndo: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(Anoiko.colors.text, RoundedCornerShape(14.dp))
            .padding(start = 16.dp, end = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Counter reset. Build it again.", color = Anoiko.colors.background, style = Anoiko.type.body.copy(fontSize = 15.sp), modifier = Modifier.weight(1f))
        TextButton(onClick = onUndo) {
            Text("Undo", color = Anoiko.colors.background, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResetSheet(bestDays: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Anoiko.colors.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Begin a new course", style = Anoiko.type.display, color = Anoiko.colors.text)
            Text(
                buildAnnotatedString {
                    append("The wall comes down and the counter goes back to zero. You build again from the first stone. ")
                    withStyle(SpanStyle(color = Anoiko.colors.text)) {
                        append("$bestDays ${if (bestDays == 1) "day stays" else "days stays"} your best")
                    }
                    append(", the height to beat.")
                },
                style = Anoiko.type.body,
                color = Anoiko.colors.muted,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PrimaryButton("Begin again", onConfirm)
                QuietButton("Not now", onDismiss, Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}
