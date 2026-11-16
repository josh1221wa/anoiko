// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.core.Vocabulary
import app.anoiko.ui.Labels
import app.anoiko.ui.ReasonSelection
import app.anoiko.ui.theme.Anoiko

/**
 * Preset reason chips (a check when picked) plus a dashed "Write your own", with a count line. Used in
 * onboarding and Settings. [countSuffix] continues the count line, as in "2 of 3 picked · change them
 * any time in Settings."
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReasonsPicker(
    selection: ReasonSelection,
    onChange: (ReasonSelection) -> Unit,
    modifier: Modifier = Modifier,
    countSuffix: String = "",
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Vocabulary.REASON_PRESETS.forEach { id ->
                val on = id in selection.presets
                ChoiceChip(
                    text = Labels.reasonChip(id),
                    on = on,
                    onToggle = { onChange(selection.togglePreset(id)) },
                    leading = if (on) Icon.CHECK else null,
                )
            }
            val customOn = selection.custom != null
            ChoiceChip(
                text = "Write your own",
                on = customOn,
                onToggle = { onChange(selection.toggleCustom()) },
                leading = if (customOn) Icon.CHECK else Icon.PLUS,
                dashed = true,
            )
        }
        selection.custom?.let { text ->
            FieldBox(
                value = text,
                onChange = { onChange(selection.withCustomText(it)) },
                placeholder = "In your own words, up to ${Vocabulary.REASON_TEXT_MAX} characters",
            )
        }
        Text(
            "${selection.count} of ${Vocabulary.REASONS_MAX} picked$countSuffix",
            style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = Anoiko.colors.muted,
        )
    }
}
