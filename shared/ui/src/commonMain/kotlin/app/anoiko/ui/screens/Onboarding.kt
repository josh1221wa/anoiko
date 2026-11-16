// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.core.HabitKind
import app.anoiko.core.Vocabulary
import app.anoiko.ui.components.AnoikoMark
import app.anoiko.ui.components.PrimaryButton
import app.anoiko.ui.theme.Anoiko

/**
 * First launch. Built so far: Welcome → Your habit (streak starts "right now").
 * Still to come from the design: picking a past start time, Your reasons, Privacy & app lock.
 */
@Composable
fun OnboardingFlow(onComplete: (HabitKind, String?) -> Unit) {
    var step by rememberSaveable { mutableStateOf(0) }
    when (step) {
        0 -> WelcomeScreen(onBegin = { step = 1 })
        else -> HabitScreen(onContinue = onComplete)
    }
}

@Composable
fun WelcomeScreen(onBegin: () -> Unit) {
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
                "A quiet place to count the days you rebuild. One clean day lays one stone. Build your wall, day by day.",
                style = Anoiko.type.body,
                color = Anoiko.colors.muted,
                textAlign = TextAlign.Center,
            )
        }
        PrimaryButton("Begin", onBegin)
    }
}

private val habitOptions = listOf(
    HabitKind.PORN to "Porn / PMO",
    HabitKind.SOCIAL_MEDIA to "Social media",
    HabitKind.ALCOHOL to "Alcohol",
    HabitKind.SMOKING to "Smoking or vaping",
    HabitKind.OTHER to "Something else",
)

@Composable
fun HabitScreen(onContinue: (HabitKind, String?) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(HabitKind.PORN) }
    var label by rememberSaveable { mutableStateOf("") }
    val labelOk = selected != HabitKind.OTHER || label.isNotBlank()

    Column(
        Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding().padding(24.dp),
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Text("What are you rebuilding from?", style = Anoiko.type.display, color = Anoiko.colors.text)
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                habitOptions.forEach { (kind, text) ->
                    val isSelected = kind == selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(Anoiko.colors.surface, RoundedCornerShape(14.dp))
                            .then(
                                if (isSelected) Modifier.border(1.5.dp, Anoiko.colors.gold, RoundedCornerShape(14.dp))
                                else Modifier,
                            )
                            .selectable(selected = isSelected, onClick = { selected = kind }, role = Role.RadioButton)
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
                if (selected == HabitKind.OTHER) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it.take(Vocabulary.HABIT_LABEL_MAX) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Name it in your own words") },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Anoiko.colors.gold,
                            unfocusedBorderColor = Anoiko.colors.seam,
                            cursorColor = Anoiko.colors.gold,
                        ),
                    )
                }
            }
            Text(
                if (selected == HabitKind.OTHER) "Up to ${Vocabulary.HABIT_LABEL_MAX} characters. Only you see this."
                else "Only you see this. It tunes the suggested triggers.",
                style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = Anoiko.colors.muted,
            )
        }
        PrimaryButton(
            text = "Continue",
            enabled = labelOk,
            onClick = { onContinue(selected, label.trim().takeIf { selected == HabitKind.OTHER && it.isNotEmpty() }) },
        )
    }
}
