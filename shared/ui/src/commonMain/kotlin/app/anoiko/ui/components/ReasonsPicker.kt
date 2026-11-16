// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.core.Vocabulary
import app.anoiko.ui.Labels
import app.anoiko.ui.ReasonSelection
import app.anoiko.ui.theme.Anoiko

/** Preset reason chips plus "Write your own", with a count line. Used in onboarding and Settings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReasonsPicker(selection: ReasonSelection, onChange: (ReasonSelection) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Vocabulary.REASON_PRESETS.forEach { id ->
                ChoiceChip(
                    text = Labels.reasonChip(id),
                    on = id in selection.presets,
                    onToggle = { onChange(selection.togglePreset(id)) },
                )
            }
            ChoiceChip("Write your own", on = selection.custom != null, onToggle = { onChange(selection.toggleCustom()) })
        }
        selection.custom?.let { text ->
            OutlinedTextField(
                value = text,
                onValueChange = { onChange(selection.withCustomText(it)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("In your own words, up to ${Vocabulary.REASON_TEXT_MAX} characters") },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Anoiko.colors.gold,
                    unfocusedBorderColor = Anoiko.colors.seam,
                    cursorColor = Anoiko.colors.gold,
                    focusedContainerColor = Anoiko.colors.surface,
                    unfocusedContainerColor = Anoiko.colors.surface,
                ),
            )
        }
        Text(
            "${selection.count} of ${Vocabulary.REASONS_MAX} picked",
            style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = Anoiko.colors.muted,
        )
    }
}
