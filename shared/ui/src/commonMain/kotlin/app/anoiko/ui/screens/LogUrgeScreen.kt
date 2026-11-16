// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Instant
import app.anoiko.core.UrgeOutcome
import app.anoiko.core.Vocabulary
import app.anoiko.ui.Labels
import app.anoiko.ui.UrgeDraft
import app.anoiko.ui.Formatting
import app.anoiko.ui.components.ChoiceChip
import app.anoiko.ui.components.DateTimePickerDialog
import app.anoiko.ui.components.FieldBox
import app.anoiko.ui.components.Icon
import app.anoiko.ui.components.IconAction
import app.anoiko.ui.components.PrimaryButton
import app.anoiko.ui.components.SectionLabel
import app.anoiko.ui.theme.Anoiko

/**
 * Log an urge: when, strength, what was going on, what happened, and an optional note. Reached from
 * the Steady screen's "It passed" or the + on the Urges tab. Saving "I relapsed" opens
 * the reset sheet ("Begin a new course"), as in the mockup. The time can be changed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogUrgeScreen(
    streakStartedAt: Instant,
    onSave: (UrgeDraft) -> Unit,
    onClose: () -> Unit,
    initiallyRelapsed: Boolean = false,
) {
    var atMillis by rememberSaveable { mutableLongStateOf(-1L) } // -1 = now
    var changing by rememberSaveable { mutableStateOf(false) }
    val zone = TimeZone.currentSystemDefault()
    val chosenAt = atMillis.takeIf { it >= 0 }?.let { Instant.fromEpochMilliseconds(it) }
    var strength by rememberSaveable { mutableIntStateOf(3) }
    var picked by rememberSaveable { mutableStateOf("") } // trigger ids, comma-separated
    var custom by rememberSaveable { mutableStateOf("") }
    var relapsed by rememberSaveable { mutableStateOf(initiallyRelapsed) }
    var note by rememberSaveable { mutableStateOf("") }

    val triggers = picked.split(',').filter { it.isNotEmpty() }
    val hasOther = "other" in triggers

    Column(Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icon.CLOSE, "Close", onClose)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text("Log an urge", style = Anoiko.type.title.copy(fontSize = 20.sp, lineHeight = 28.sp), color = Anoiko.colors.text)
            }
            Spacer(Modifier.width(48.dp))
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                val now = Clock.System.now()
                Text(
                    buildAnnotatedString {
                        append(Formatting.urgeCaption(chosenAt ?: now, now, zone))
                        append(" · ")
                        withStyle(SpanStyle(color = Anoiko.colors.goldText)) { append("Change") }
                    },
                    style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                    color = Anoiko.colors.muted,
                    modifier = Modifier.clickable(role = Role.Button) { changing = true }.padding(vertical = 8.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("How strong?")
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Vocabulary.STRENGTH_RANGE.forEach { n ->
                        val on = n == strength
                        val shape = RoundedCornerShape(14.dp)
                        Box(
                            Modifier
                                .size(width = 56.dp, height = 48.dp)
                                .clip(shape)
                                .then(
                                    if (on) Modifier.background(Anoiko.colors.gold, shape)
                                    else Modifier.border(1.dp, Anoiko.colors.seam, shape),
                                )
                                .selectable(selected = on, onClick = { strength = n }, role = Role.RadioButton),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                n.toString(),
                                style = Anoiko.type.numbers.copy(fontWeight = FontWeight.SemiBold),
                                color = if (on) Anoiko.colors.onGold else Anoiko.colors.text,
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val small = Anoiko.type.body.copy(fontSize = 12.sp, lineHeight = 16.sp)
                    Text("Passing thought", style = small, color = Anoiko.colors.muted)
                    Text("Very strong", style = small, color = Anoiko.colors.muted)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("What was going on?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Vocabulary.TRIGGERS.forEach { id ->
                        ChoiceChip(
                            text = Labels.trigger(id),
                            on = id in triggers,
                            onToggle = { on -> picked = (if (on) triggers + id else triggers - id).joinToString(",") },
                            leading = if (id == "other") Icon.PLUS else null,
                        )
                    }
                }
                if (hasOther) {
                    FormField(custom, { custom = it.take(Vocabulary.CUSTOM_TRIGGER_MAX) }, "In your own words", singleLine = true)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("What happened?")
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutcomeCard("I held steady", "The counter keeps going", on = !relapsed, onClick = { relapsed = false }, Modifier.weight(1f))
                    OutcomeCard("I relapsed", "Opens “Begin a new course”", on = relapsed, onClick = { relapsed = true }, Modifier.weight(1f))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Note (optional)")
                FormField(note, { note = it.take(Vocabulary.URGE_NOTE_MAX) }, "One line, if it helps", singleLine = false)
            }
        }

        Box(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp)) {
            PrimaryButton(
                text = "Save",
                onClick = {
                    onSave(
                        UrgeDraft(
                            strength = strength,
                            triggers = triggers,
                            customTrigger = custom.trim().takeIf { hasOther && it.isNotEmpty() },
                            outcome = if (relapsed) UrgeOutcome.RELAPSED else UrgeOutcome.HELD,
                            note = note.trim().takeIf { it.isNotEmpty() },
                            at = chosenAt,
                        ),
                    )
                },
            )
        }

    if (changing) {
        val now = Clock.System.now()
        DateTimePickerDialog(
            initial = chosenAt ?: now,
            min = if (relapsed) streakStartedAt else null, // a relapse cannot come before the streak began
            max = now,
            timeOnly = false,
            onConfirm = { atMillis = it.toEpochMilliseconds(); changing = false },
            onDismiss = { changing = false },
        )
    }
    }
}

@Composable
private fun OutcomeCard(title: String, caption: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .heightIn(min = 72.dp)
            .clip(shape)
            .background(if (on) Anoiko.colors.raised else Anoiko.colors.surface, shape)
            .border(if (on) 1.5.dp else 1.dp, if (on) Anoiko.colors.gold else Anoiko.colors.seam, shape)
            .selectable(selected = on, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = Anoiko.type.body.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold), color = Anoiko.colors.text)
        Text(caption, style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp), color = Anoiko.colors.muted)
    }
}

@Composable
private fun FormField(value: String, onChange: (String) -> Unit, placeholder: String, singleLine: Boolean) {
    FieldBox(value, onChange, placeholder = placeholder, singleLine = singleLine, maxLines = 3)
}
