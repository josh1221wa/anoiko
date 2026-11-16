// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.mutableLongStateOf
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
import app.anoiko.ui.Formatting
import app.anoiko.ui.MilestoneMomentUi
import app.anoiko.ui.components.AnoikoMark
import app.anoiko.ui.components.ChoiceChip
import app.anoiko.ui.components.DateTimePickerDialog
import app.anoiko.ui.components.Icon
import app.anoiko.ui.components.IconAction
import app.anoiko.ui.components.PrimaryButton
import app.anoiko.ui.components.QuietButton
import app.anoiko.ui.components.SectionLabel
import app.anoiko.ui.components.StoneWall
import app.anoiko.ui.components.tabContentInsets
import app.anoiko.ui.theme.Anoiko
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Instant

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
    /** When the current streak began. A reset can't be dated before this. */
    val streakStartedAt: Instant = Instant.fromEpochMilliseconds(0),
    /** A milestone just reached and not yet shown. */
    val milestoneMoment: MilestoneMomentUi? = null,
)

/**
 * Today: the counter, the wall, best streak and the next milestone, "I feel an urge" and the
 * quiet reset. Sits above the bottom tabs.
 *
 * [onReset] gets the time the reset happened, or null for "just now".
 * [onLogWhatLedToIt] opens Log an urge preset to "I relapsed" (it writes the reset itself).
 */
@Composable
fun TodayScreen(
    state: TodayUiState,
    onUrge: () -> Unit,
    onReset: (Instant?) -> Unit,
    onUndoReset: () -> Unit,
    onLogWhatLedToIt: (Instant?) -> Unit,
    onSettings: () -> Unit,
    onDismissMilestone: () -> Unit,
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
                Text("My streak", style = Anoiko.type.title.copy(fontSize = 20.sp), color = Anoiko.colors.text, modifier = Modifier.weight(1f))
                IconAction(Icon.SETTINGS, "Settings", onSettings)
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
                days = state.days,
                // A house has more to show than a few courses, so it gets more room.
                modifier = Modifier.fillMaxWidth().padding(top = 28.dp).height(if (state.days >= 60) 230.dp else 160.dp),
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
            // Above "I feel an urge" and "Reset counter", so it never covers them.
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = UNDO_BAR_LIFT),
        ) {
            UndoBar(onUndo = onUndoReset)
        }
    }

    if (confirmingReset) {
        ResetSheet(
            bestDays = maxOf(state.bestDays, state.days),
            streakStartedAt = state.streakStartedAt,
            onConfirm = { at -> confirmingReset = false; onReset(at) },
            onLogWhatLedToIt = { at -> confirmingReset = false; onLogWhatLedToIt(at) },
            onDismiss = { confirmingReset = false },
        )
    } else {
        state.milestoneMoment?.let { MilestoneSheet(it, onDismissMilestone) }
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

private enum class When { JUST_NOW, EARLIER_TODAY, PICKED }

/** Which picker is open: none, today's time, or a date and time. */
private enum class Picking { NONE, TIME_TODAY, DATE_TIME }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ResetSheet(
    bestDays: Int,
    streakStartedAt: Instant,
    onConfirm: (Instant?) -> Unit,
    onLogWhatLedToIt: (Instant?) -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = TimeZone.currentSystemDefault()
    var whenChoice by rememberSaveable { mutableStateOf(When.JUST_NOW) }
    var pickedMillis by rememberSaveable { mutableLongStateOf(0L) }
    var picking by rememberSaveable { mutableStateOf(Picking.NONE) }
    val picked = if (whenChoice == When.JUST_NOW) null else Instant.fromEpochMilliseconds(pickedMillis)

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
                        append("$bestDays ${if (bestDays == 1) "day stays" else "days stay"} your best")
                    }
                    append(", the height to beat.")
                },
                style = Anoiko.type.body,
                color = Anoiko.colors.muted,
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("When did it happen?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("Just now", on = whenChoice == When.JUST_NOW, onToggle = { whenChoice = When.JUST_NOW })
                    ChoiceChip(
                        text = if (whenChoice == When.EARLIER_TODAY && picked != null) "Earlier today · ${Formatting.time(picked, zone)}" else "Earlier today",
                        on = whenChoice == When.EARLIER_TODAY,
                        onToggle = { picking = Picking.TIME_TODAY },
                    )
                    ChoiceChip(
                        text = if (whenChoice == When.PICKED && picked != null) Formatting.dateTime(picked, zone) else "Pick a time",
                        on = whenChoice == When.PICKED,
                        onToggle = { picking = Picking.DATE_TIME },
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PrimaryButton("Begin again", { onConfirm(picked) })
                QuietButton("Log what led to it", { onLogWhatLedToIt(picked) }, Modifier.align(Alignment.CenterHorizontally))
                QuietButton("Not now", onDismiss, Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }

    if (picking != Picking.NONE) {
        val now = Clock.System.now()
        DateTimePickerDialog(
            initial = picked ?: now,
            min = streakStartedAt,
            max = now,
            timeOnly = picking == Picking.TIME_TODAY,
            onConfirm = { at ->
                pickedMillis = at.toEpochMilliseconds()
                whenChoice = if (picking == Picking.TIME_TODAY) When.EARLIER_TODAY else When.PICKED
                picking = Picking.NONE
            },
            onDismiss = { picking = Picking.NONE },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MilestoneSheet(moment: MilestoneMomentUi, onKeepBuilding: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onKeepBuilding,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Anoiko.colors.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionLabel(moment.dayLabel)
            Text(moment.name, style = Anoiko.type.display, color = Anoiko.colors.text)
            Text(moment.message, style = Anoiko.type.body, color = Anoiko.colors.muted)
            moment.nextLabel?.let {
                Text(it, style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp), color = Anoiko.colors.goldText)
            }
            PrimaryButton("Keep building", onKeepBuilding)
        }
    }
}

/** The two buttons at the bottom of Today are about this tall together, plus their spacing. */
private val UNDO_BAR_LIFT = 128.dp
