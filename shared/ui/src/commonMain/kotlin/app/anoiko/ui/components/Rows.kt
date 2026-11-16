// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.ui.theme.Anoiko

/** Top bar of a screen opened from Settings: a back arrow and the title. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(64.dp).padding(start = 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        IconAction(Icon.CHEVRON_LEFT, "Back", onBack)
        Text(title, style = Anoiko.type.title.copy(fontSize = 22.sp), color = Anoiko.colors.text, modifier = Modifier.padding(start = 4.dp))
    }
}

/** A group of rows on one surface, with a label above it. */
@Composable
fun SettingsGroup(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(label, Modifier.padding(start = 4.dp))
        Column(Modifier.fillMaxWidth().background(Anoiko.colors.surface, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))) {
            content()
        }
    }
}

/** One tappable row: a title, optional detail text and an optional trailing value. */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Anoiko.type.body.copy(fontWeight = FontWeight.Medium), color = Anoiko.colors.text)
            if (detail != null) {
                Text(detail, style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp), color = Anoiko.colors.muted)
            }
        }
        if (value != null) {
            Text(value, style = Anoiko.type.body.copy(fontSize = 14.sp), color = Anoiko.colors.muted)
        }
        if (onClick != null) {
            LineIcon(Icon.CHEVRON_RIGHT, Anoiko.colors.muted, size = 20.dp)
        }
    }
}

/** A row with an on/off switch. */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Anoiko.type.body.copy(fontWeight = FontWeight.Medium), color = Anoiko.colors.text)
            if (detail != null) {
                Text(detail, style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp), color = Anoiko.colors.muted)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Anoiko.colors.gold,
                checkedThumbColor = Anoiko.colors.onGold,
                uncheckedTrackColor = Anoiko.colors.raised,
                uncheckedThumbColor = Anoiko.colors.muted,
                uncheckedBorderColor = Anoiko.colors.seam,
            ),
        )
    }
}

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 18.dp).height(1.dp).background(Anoiko.colors.seam))
}

/** A text field styled like the rest of the app; [secret] hides what is typed. */
@Composable
fun AnoikoTextField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = if (secret) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Anoiko.colors.gold,
            unfocusedBorderColor = Anoiko.colors.seam,
            cursorColor = Anoiko.colors.gold,
            focusedLabelColor = Anoiko.colors.goldText,
            focusedContainerColor = Anoiko.colors.surface,
            unfocusedContainerColor = Anoiko.colors.surface,
        ),
    )
}
