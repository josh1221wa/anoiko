// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.ui.theme.Anoiko

/** Top bar of a screen opened from Settings: a back arrow and the title (Literata 20). */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(64.dp).padding(start = 8.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconAction(Icon.ARROW_LEFT, "Back", onBack)
        Text(title, style = Anoiko.type.title.copy(fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Anoiko.colors.text)
    }
}

/** A group of rows on one surface, with a label above it (the mockup's "group": radius 18, 16 dp sides). */
@Composable
fun SettingsGroup(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(label, Modifier.padding(start = 4.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Anoiko.colors.surface).padding(horizontal = 16.dp),
        ) {
            content()
        }
    }
}

/** One row: an optional icon, a 15 sp title, optional 13 sp detail, an optional value and a chevron when it can be tapped. */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    value: String? = null,
    leading: Icon? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (leading != null) LineIcon(leading, Anoiko.colors.muted)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Anoiko.type.body.copy(fontSize = 15.sp, lineHeight = 20.sp), color = Anoiko.colors.text)
            if (detail != null) {
                Text(detail, style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp), color = Anoiko.colors.muted)
            }
        }
        if (value != null) {
            Text(value, style = Anoiko.type.body.copy(fontSize = 14.sp), color = Anoiko.colors.muted)
        }
        if (onClick != null && leading == null) {
            LineIcon(Icon.CHEVRON_RIGHT, Anoiko.colors.muted)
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
        modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Anoiko.type.body.copy(fontSize = 15.sp, lineHeight = 20.sp), color = Anoiko.colors.text)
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
    Box(Modifier.fillMaxWidth().height(1.dp).background(Anoiko.colors.seam))
}

/**
 * The mockup's text field: 52 dp tall, radius 14, on the surface with a 1 dp seam outline that turns
 * gold when focused. [secret] hides what is typed and spaces the dots out, as in the design.
 */
@Composable
fun FieldBox(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    secret: Boolean = false,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    maxLines: Int = 1,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else maxLines,
        textStyle = Anoiko.type.body.copy(color = Anoiko.colors.text, letterSpacing = if (secret) 1.9.sp else 0.sp),
        cursorBrush = SolidColor(Anoiko.colors.gold),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = if (secret) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(Anoiko.colors.surface, shape)
            .border(if (focused) 1.5.dp else 1.dp, if (focused) Anoiko.colors.gold else Anoiko.colors.seam, shape)
            .onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty() && placeholder != null) {
                    Text(placeholder, style = Anoiko.type.body, color = Anoiko.colors.muted)
                }
                inner()
            }
        },
    )
}

/** A label above a [FieldBox], in the mockup's uppercase label style. */
@Composable
fun AnoikoTextField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
    enabled: Boolean = true,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(label)
        FieldBox(value, onChange, secret = secret, enabled = enabled)
    }
}
