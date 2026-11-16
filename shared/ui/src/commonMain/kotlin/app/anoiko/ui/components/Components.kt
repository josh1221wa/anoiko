// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.ui.theme.Anoiko

/** Gold pill button, the one primary action on a screen. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: Icon? = null) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Anoiko.colors.gold,
            contentColor = Anoiko.colors.onGold,
            disabledContainerColor = Anoiko.colors.raised,
            disabledContentColor = Anoiko.colors.muted,
        ),
        contentPadding = PaddingValues(horizontal = 24.dp),
    ) {
        if (icon != null) {
            LineIcon(icon, LocalContentColor.current)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

/** Quiet text button, for secondary actions like "Reset counter" or "Not now". */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) {
        Text(text, color = Anoiko.colors.muted, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

/** The Anoiko mark: two stones with a gold stone laid on top. */
@Composable
fun AnoikoMark(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    val stone = Anoiko.colors.stoneB
    val gold = Anoiko.colors.gold
    Box(modifier) {
        Canvas(Modifier.size(size)) {
            val u = this.size.width / 48f
            val r = CornerRadius(3 * u)
            drawRoundRect(stone, Offset(5 * u, 27 * u), Size(18 * u, 11 * u), r)
            drawRoundRect(stone, Offset(25 * u, 27 * u), Size(18 * u, 11 * u), r)
            drawRoundRect(gold, Offset(15 * u, 13 * u), Size(18 * u, 11 * u), r)
        }
    }
}
