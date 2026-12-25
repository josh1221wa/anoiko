// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.core.HabitKind
import app.anoiko.core.Reason
import app.anoiko.core.Vocabulary
import app.anoiko.ui.Formatting
import app.anoiko.ui.ReasonSelection
import app.anoiko.ui.components.AnoikoMark
import app.anoiko.ui.components.ChoiceChip
import app.anoiko.ui.components.DateTimePickerDialog
import app.anoiko.ui.components.FieldBox
import app.anoiko.ui.components.LineIcon
import app.anoiko.ui.components.Icon
import app.anoiko.ui.components.IconAction
import app.anoiko.ui.components.PrimaryButton
import app.anoiko.ui.components.QuietButton
import app.anoiko.ui.components.ReasonsPicker
import app.anoiko.ui.components.SectionLabel
import app.anoiko.ui.theme.Anoiko
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Instant

/** Everything onboarding collects. [startedAt] is null for "right now". */
data class OnboardingResult(
    val kind: HabitKind,
    val label: String?,
    val startedAt: Instant?,
    val reasons: List<Reason>,
    val appLock: Boolean,
)

const val ONBOARDING_STEPS = 4

/**
 * First launch: Welcome → Your habit (and when the streak started) → Your reasons → Privacy and
 * app lock. The current [step] lives with the caller so system Back can move through it.
 * [onRestore] starts restoring from a backup file instead.
 */
@Composable
fun OnboardingFlow(
    step: Int,
    onStepChange: (Int) -> Unit,
    lockAvailable: Boolean,
    onRestore: () -> Unit,
    onComplete: (OnboardingResult) -> Unit,
) {
    // Nothing is chosen for the user.
    var kind by rememberSaveable { mutableStateOf<HabitKind?>(null) }
    var label by rememberSaveable { mutableStateOf("") }
    var startedMillis by rememberSaveable { mutableLongStateOf(NOW) }
    var reasons by rememberSaveable(stateSaver = ReasonSelection.Saver) { mutableStateOf(ReasonSelection()) }
    var lock by rememberSaveable { mutableStateOf(false) }

    when (step) {
        0 -> WelcomeScreen(onBegin = { onStepChange(1) }, onRestore = onRestore)
        1 -> HabitScreen(
            kind = kind, onKind = { kind = it },
            label = label, onLabel = { label = it },
            startedMillis = startedMillis, onStarted = { startedMillis = it },
            onBack = { onStepChange(0) },
            onContinue = { onStepChange(2) },
        )
        2 -> ReasonsScreen(
            selection = reasons,
            onChange = { reasons = it },
            onBack = { onStepChange(1) },
            onContinue = { onStepChange(3) },
            onSkip = { reasons = ReasonSelection(); onStepChange(3) },
        )
        else -> PrivacyScreen(
            lock = lock && lockAvailable,
            lockAvailable = lockAvailable,
            onLock = { lock = it },
            onBack = { onStepChange(2) },
            onFinish = {
                val chosen = kind
                if (chosen == null) onStepChange(1) else onComplete(
                    OnboardingResult(
                        kind = chosen,
                        label = label.trim().takeIf { chosen == HabitKind.OTHER && it.isNotEmpty() },
                        startedAt = startedMillis.takeIf { it != NOW }?.let { Instant.fromEpochMilliseconds(it) },
                        reasons = reasons.toReasons(),
                        appLock = lock && lockAvailable,
                    ),
                )
            },
        )
    }
}

private const val NOW = -1L

@Composable
fun WelcomeScreen(onBegin: () -> Unit, onRestore: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnoikoMark(size = 88.dp)
            Text("Anoiko", style = Anoiko.type.counter.copy(fontSize = 56.sp, lineHeight = 60.sp), color = Anoiko.colors.text)
            Text(
                "ανοικοδομώ · I rebuild",
                style = Anoiko.type.title.copy(fontStyle = FontStyle.Italic),
                color = Anoiko.colors.muted,
            )
            Text(
                "A quiet place to count the days you rebuild. Every clean day builds your wall.",
                style = Anoiko.type.body,
                color = Anoiko.colors.muted,
                textAlign = TextAlign.Center,
            )
        }
        PrimaryButton("Begin", onBegin)
        QuietButton("Restore from a backup file", onRestore)
    }
}

/** The frame every step after Welcome shares: a back arrow and step dots on top, a scrolling body and a bottom area. */
@Composable
private fun StepFrame(step: Int, onBack: () -> Unit, body: @Composable () -> Unit, bottom: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(start = 8.dp, end = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconAction(Icon.ARROW_LEFT, "Back", onBack)
            Spacer(Modifier.weight(1f))
            StepDots(step)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            body()
            Spacer(Modifier.height(8.dp))
        }
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            bottom()
        }
    }
}

private val habitOptions = listOf(
    HabitKind.PORN to "Porn / PMO",
    HabitKind.SOCIAL_MEDIA to "Social media",
    HabitKind.ALCOHOL to "Alcohol",
    HabitKind.SMOKING to "Smoking or vaping",
    HabitKind.OTHER to "Something else",
)

/** Continue needs a habit, and "Something else" also needs a name. */
internal fun habitChosen(kind: HabitKind?, label: String): Boolean =
    kind != null && (kind != HabitKind.OTHER || label.isNotBlank())

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HabitScreen(
    kind: HabitKind?,
    onKind: (HabitKind) -> Unit,
    label: String,
    onLabel: (String) -> Unit,
    startedMillis: Long,
    onStarted: (Long) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val zone = TimeZone.currentSystemDefault()

    StepFrame(
        step = 1,
        onBack = onBack,
        body = {
            Text("What are you rebuilding from?", style = Anoiko.type.display, color = Anoiko.colors.text)
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                habitOptions.forEach { (option, text) ->
                    val isSelected = option == kind
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(Anoiko.colors.surface, RoundedCornerShape(14.dp))
                            .then(
                                if (isSelected) Modifier.border(1.5.dp, Anoiko.colors.gold, RoundedCornerShape(14.dp))
                                else Modifier,
                            )
                            .selectable(selected = isSelected, onClick = { onKind(option) }, role = Role.RadioButton)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = Anoiko.colors.gold, unselectedColor = Anoiko.colors.muted),
                        )
                        Text(text, style = Anoiko.type.body, color = Anoiko.colors.text, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                if (kind == HabitKind.OTHER) {
                    FieldBox(
                        value = label,
                        onChange = { onLabel(it.take(Vocabulary.HABIT_LABEL_MAX)) },
                        placeholder = "Name it in your own words",
                    )
                }
            }
            Text(
                if (kind == HabitKind.OTHER) "Up to ${Vocabulary.HABIT_LABEL_MAX} characters. Only you see this."
                else "Only you see this. It tunes the suggested triggers.",
                style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = Anoiko.colors.muted,
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("This streak started")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("Right now", on = startedMillis == NOW, onToggle = { onStarted(NOW) })
                    ChoiceChip(
                        text = if (startedMillis == NOW) "Pick a date & time" else Formatting.dateTime(Instant.fromEpochMilliseconds(startedMillis), zone),
                        on = startedMillis != NOW,
                        onToggle = { picking = true },
                    )
                }
            }
        },
        bottom = { PrimaryButton("Continue", onContinue, enabled = habitChosen(kind, label)) },
    )

    if (picking) {
        val now = Clock.System.now()
        DateTimePickerDialog(
            initial = if (startedMillis == NOW) now else Instant.fromEpochMilliseconds(startedMillis),
            min = null,
            max = now,
            timeOnly = false,
            onConfirm = { onStarted(it.toEpochMilliseconds()); picking = false },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun ReasonsScreen(
    selection: ReasonSelection,
    onChange: (ReasonSelection) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
) {
    StepFrame(
        step = 2,
        onBack = onBack,
        body = {
            Text("Why are you rebuilding?", style = Anoiko.type.display, color = Anoiko.colors.text)
            Text(
                "Tap up to three. Anoiko shows them back to you when an urge hits.",
                style = Anoiko.type.body,
                color = Anoiko.colors.muted,
            )
            ReasonsPicker(selection, onChange, countSuffix = " · change them any time in Settings.")
        },
        bottom = {
            PrimaryButton("Continue", onContinue, enabled = selection.toReasons().isNotEmpty())
            QuietButton("Skip for now", onSkip, Modifier.align(Alignment.CenterHorizontally))
        },
    )
}

@Composable
private fun PrivacyScreen(
    lock: Boolean,
    lockAvailable: Boolean,
    onLock: (Boolean) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
) {
    StepFrame(
        step = 3,
        onBack = onBack,
        body = {
            Text("Everything stays on this phone.", style = Anoiko.type.display, color = Anoiko.colors.text)
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(
                    Icon.SHIELD to "No account and no sign-up.",
                    Icon.OFFLINE to "No servers, analytics or ads. The app never goes online.",
                    Icon.DOWNLOAD to "Back up to an encrypted file that only your passphrase opens.",
                ).forEach { (icon, text) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                        LineIcon(icon, Anoiko.colors.goldText)
                        Text(text, style = Anoiko.type.body, color = Anoiko.colors.text)
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Anoiko.colors.surface, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Lock with fingerprint or PIN", style = Anoiko.type.body.copy(lineHeight = 22.sp), color = Anoiko.colors.text)
                    Text(
                        if (lockAvailable) "Asked each time the app opens. Also hides the preview in recent apps."
                        else "Set a screen lock or fingerprint in your phone's settings first, then turn this on from Settings.",
                        style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = Anoiko.colors.muted,
                    )
                }
                Switch(
                    checked = lock,
                    onCheckedChange = onLock,
                    enabled = lockAvailable,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = Anoiko.colors.gold,
                        checkedThumbColor = Anoiko.colors.onGold,
                        uncheckedTrackColor = Anoiko.colors.raised,
                        uncheckedThumbColor = Anoiko.colors.muted,
                        uncheckedBorderColor = Anoiko.colors.seam,
                    ),
                )
            }
        },
        bottom = { PrimaryButton("Lay the first stone", onFinish) },
    )
}

/** Three small bars: the steps so far in gold, the rest in seam colour. */
@Composable
private fun StepDots(step: Int) {
    Row(Modifier.semantics { contentDescription = "Step $step of 3" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(3) { i ->
            Box(Modifier.size(width = 20.dp, height = 4.dp).background(if (i < step) Anoiko.colors.gold else Anoiko.colors.seam, RoundedCornerShape(2.dp)))
        }
    }
}
