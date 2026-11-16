// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.ui.theme.Anoiko

/** The three main tabs. */
enum class Tab(val title: String, val icon: Icon) {
    TODAY("Today", Icon.TODAY),
    URGES("Urges", Icon.URGES),
    PROGRESS("Progress", Icon.PROGRESS),
}

/** Bottom navigation: Today · Urges · Progress. */
@Composable
fun BottomNav(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Anoiko.colors.surface)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        Tab.entries.forEach { tab ->
            val on = tab == selected
            Column(
                Modifier
                    .width(96.dp)
                    .selectable(selected = on, onClick = { onSelect(tab) }, role = Role.Tab)
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier
                        .size(width = 64.dp, height = 32.dp)
                        .background(if (on) Anoiko.colors.raised else Color.Transparent, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(tab.icon, if (on) Anoiko.colors.goldText else Anoiko.colors.muted)
                }
                Text(
                    tab.title,
                    style = Anoiko.type.body.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
                    color = if (on) Anoiko.colors.text else Anoiko.colors.muted,
                )
            }
        }
    }
}

/** A round icon-only button with a 48dp touch target. */
@Composable
fun IconAction(
    icon: Icon,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Anoiko.colors.muted,
    enabled: Boolean = true,
    size: Dp = 48.dp,
) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size / 2))
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(icon, if (enabled) tint else tint.copy(alpha = 0.35f), size = if (size < 48.dp) 20.dp else 24.dp)
    }
}

/**
 * A choice chip; several can be on at once. [leading] is a small icon before the text (a check on a
 * picked reason, a plus on "Other"). [dashed] draws the quiet dashed outline of "Write your own".
 */
@Composable
fun ChoiceChip(
    text: String,
    on: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    leading: Icon? = null,
    dashed: Boolean = false,
) {
    val shape = RoundedCornerShape(20.dp)
    val seam = Anoiko.colors.seam
    Row(
        modifier
            .height(40.dp)
            .then(if (on) Modifier.background(Anoiko.colors.raised, shape) else Modifier)
            .then(
                if (dashed && !on) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            seam, cornerRadius = CornerRadius(20.dp.toPx()),
                            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                        )
                    }
                } else {
                    Modifier.border(if (on) 1.5.dp else 1.dp, if (on) Anoiko.colors.gold else seam, shape)
                },
            )
            .clip(shape)
            .toggleable(value = on, onValueChange = onToggle, role = Role.Checkbox)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val muted = dashed && !on
        val color = if (muted) Anoiko.colors.muted else Anoiko.colors.text
        if (leading != null) LineIcon(leading, if (on) Anoiko.colors.goldText else color, size = 18.dp)
        Text(text, style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium), color = color)
    }
}

/** A small label above a group, in the uppercase label style. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = Anoiko.type.label, color = Anoiko.colors.muted, modifier = modifier)
}

/** Rounded surface used for grouped content. */
@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().background(Anoiko.colors.surface, RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 16.dp)) {
        content()
    }
}

/**
 * Padding for a tab's content: keeps clear of the status bar, display cutouts and the sides.
 * The bottom is left to [BottomNav], which handles the navigation bar itself.
 */
@Composable
fun Modifier.tabContentInsets(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
