// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import app.anoiko.ui.components.WallMemory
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
    /**
     * Hours to the next milestone, rounded up, during the last day before it ("First stone in 24 h",
     * mockup 07). Null the rest of the time, when the countdown is in days.
     */
    val hoursToNext: Int? = null,
)

/**
 * Today: the counter, the wall, best streak and the next milestone, "I feel an urge" and the
 * quiet reset. Sits above the bottom tabs.
 *
 * [onReset] gets the time the reset happened (null for "just now") and whether the user also wants to
 * log what led to it.
 */
@Composable
fun TodayScreen(
    state: TodayUiState,
    onUrge: () -> Unit,
    onReset: (at: Instant?, logWhatLedToIt: Boolean) -> Unit,
    onUndoReset: () -> Unit,
    onSettings: () -> Unit,
    onDismissMilestone: () -> Unit,
    wallMemory: WallMemory = remember { WallMemory() },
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
                Text("My streak", style = Anoiko.type.title.copy(fontSize = 20.sp, fontWeight = FontWeight.Normal), color = Anoiko.colors.text, modifier = Modifier.weight(1f))
                IconAction(Icon.SETTINGS, "Settings", onSettings)
            }

            Column(
                Modifier.fillMaxWidth().padding(top = 24.dp).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("CURRENT STREAK", style = Anoiko.type.label, color = Anoiko.colors.muted)
                Text(Formatting.count(state.days), style = Anoiko.type.counter, color = Anoiko.colors.text)
                Text(if (state.days == 1) "day" else "days", style = Anoiko.type.title.copy(fontWeight = FontWeight.Normal), color = Anoiko.colors.muted)
                Text(
                    "${state.hours} h ${state.minutes.toString().padStart(2, '0')} min",
                    style = Anoiko.type.numbers,
                    color = Anoiko.colors.text,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            StoneWall(
                days = state.days,
                memory = wallMemory,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(220.dp),
            )

            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            ) {
                Stat("Best", state.bestDays, "day", "days")
                if (state.nextMilestoneName != null && state.daysToNext != null) {
                    if (state.hoursToNext != null) {
                        Stat("${state.nextMilestoneName} in", state.hoursToNext, "h", "h")
                    } else {
                        Stat("${state.nextMilestoneName} in", state.daysToNext, "day", "days")
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            PrimaryButton("I feel an urge", onUrge, icon = Icon.TARGET)
            QuietButton("Reset counter", onClick = { confirmingReset = true }, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(16.dp))
        }

        // Just above the navigation bar, over "Reset counter" (mockup 07).
        AnimatedVisibility(
            visible = state.canUndoReset,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        ) {
            UndoBar(onUndo = onUndoReset)
        }
    }

    if (confirmingReset) {
        ResetSheet(
            bestDays = maxOf(state.bestDays, state.days),
            streakStartedAt = state.streakStartedAt,
            offerLogging = true,
            onConfirm = { at, log -> confirmingReset = false; onReset(at, log) },
            onDismiss = { confirmingReset = false },
        )
    } else {
        state.milestoneMoment?.let { MilestoneMoment(it, onDismissMilestone) }
    }
}

@Composable
private fun Stat(label: String, value: Int, singular: String, plural: String) {
    Text(
        buildAnnotatedString {
            append("$label ")
            withStyle(SpanStyle(color = Anoiko.colors.text, fontWeight = FontWeight.SemiBold)) { append(Formatting.count(value)) }
            append(" ")
            append(if (value == 1) singular else plural)
        },
        style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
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
        Text("Counter reset. Build it again.", color = Anoiko.colors.background, style = Anoiko.type.body.copy(fontSize = 15.sp, lineHeight = 20.sp), modifier = Modifier.weight(1f))
        TextButton(onClick = onUndo) {
            Text("Undo", color = Anoiko.colors.background, fontWeight = FontWeight.Bold)
        }
    }
}

private enum class When { JUST_NOW, EARLIER_TODAY, PICKED }

/** Which picker is open: none, today's time, or a date and time. */
private enum class Picking { NONE, TIME_TODAY, DATE_TIME }

/**
 * Begin a new course (mockup 06): when it happened, and "Log what led to it" (on by default, when
 * [offerLogging]). Used from Today's "Reset counter" and when a relapsed urge is saved.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ResetSheet(
    bestDays: Int,
    streakStartedAt: Instant,
    offerLogging: Boolean,
    onConfirm: (at: Instant?, logWhatLedToIt: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = TimeZone.currentSystemDefault()
    var whenChoice by rememberSaveable { mutableStateOf(When.JUST_NOW) }
    var pickedMillis by rememberSaveable { mutableLongStateOf(0L) }
    var picking by rememberSaveable { mutableStateOf(Picking.NONE) }
    var logIt by rememberSaveable { mutableStateOf(true) }
    val picked = if (whenChoice == When.JUST_NOW) null else Instant.fromEpochMilliseconds(pickedMillis)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Anoiko.colors.surface,
        scrimColor = Anoiko.colors.scrim,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Begin a new course", style = Anoiko.type.display.copy(fontWeight = FontWeight.Normal), color = Anoiko.colors.text)
            Text(
                buildAnnotatedString {
                    append("The wall comes down and the counter goes back to zero. You build again from the first stone. ")
                    withStyle(SpanStyle(color = Anoiko.colors.text)) {
                        append("${Formatting.count(bestDays)} ${if (bestDays == 1) "day stays" else "days stay"} your best")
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
            if (offerLogging) {
                Row(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Checkbox) { logIt = !logIt },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(
                        checked = logIt,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = Anoiko.colors.gold,
                            checkmarkColor = Anoiko.colors.onGold,
                            uncheckedColor = Anoiko.colors.muted,
                        ),
                    )
                    Text("Log what led to it", style = Anoiko.type.body.copy(lineHeight = 22.sp), color = Anoiko.colors.text)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PrimaryButton("Begin again", { onConfirm(picked, offerLogging && logIt) })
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

/**
 * The milestone moment (mockup 08): a quiet centred card over a scrim, with a little wall, the day,
 * the building's name and what comes next. The dialog window dims the whole screen itself; a second
 * scrim here would stop at the system bars and leave lighter strips there.
 */
@Composable
private fun MilestoneMoment(moment: MilestoneMomentUi, onKeepBuilding: () -> Unit) {
    Dialog(onDismissRequest = onKeepBuilding, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClick = onKeepBuilding)) {
            Column(
                Modifier
                    .padding(start = 24.dp, end = 24.dp, top = 168.dp)
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
                    .background(Anoiko.colors.surface, RoundedCornerShape(28.dp))
                    .padding(start = 24.dp, end = 24.dp, top = 36.dp, bottom = 24.dp)
                    .semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MilestonePictogram()
                Text(moment.dayLabel.uppercase(), style = Anoiko.type.label, color = Anoiko.colors.goldText, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                Text(moment.name, style = Anoiko.type.display.copy(fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.Normal), color = Anoiko.colors.text, textAlign = TextAlign.Center)
                Text(moment.message, style = Anoiko.type.body, color = Anoiko.colors.muted, textAlign = TextAlign.Center)
                moment.nextLabel?.let { next ->
                    Text(
                        buildAnnotatedString {
                            val parts = next.removePrefix("Next: ").split(" at ", limit = 2)
                            append("Next: ")
                            withStyle(SpanStyle(color = Anoiko.colors.text, fontWeight = FontWeight.SemiBold)) { append(parts[0]) }
                            if (parts.size > 1) append(" at ${parts[1]}")
                        },
                        style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                        color = Anoiko.colors.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                PrimaryButton("Keep building", onKeepBuilding, Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** The small pyramid of stones above the milestone's name: four, three and two, the top two in gold. */
@Composable
private fun MilestonePictogram() {
    val a = Anoiko.colors.stoneA
    val b = Anoiko.colors.stoneB
    val gold = Anoiko.colors.gold
    Canvas(Modifier.size(width = 132.dp, height = 70.dp)) {
        scale(size.width / 132f, pivot = Offset.Zero) {
            fun stone(x: Float, y: Float, color: Color) = drawRoundRect(color, Offset(x, y), Size(28f, 18f), CornerRadius(4f))
            stone(4f, 48f, a); stone(36f, 48f, b); stone(68f, 48f, a); stone(100f, 48f, b)
            stone(20f, 26f, b); stone(52f, 26f, a); stone(84f, 26f, b)
            stone(36f, 4f, gold); stone(68f, 4f, gold)
        }
    }
}
