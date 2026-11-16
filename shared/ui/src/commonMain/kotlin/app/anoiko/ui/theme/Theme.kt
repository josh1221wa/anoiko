// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.anoiko.ui.resources.Res
import app.anoiko.ui.resources.inter_medium
import app.anoiko.ui.resources.inter_regular
import app.anoiko.ui.resources.inter_semibold
import app.anoiko.ui.resources.literata_light
import app.anoiko.ui.resources.literata_medium
import app.anoiko.ui.resources.literata_regular
import org.jetbrains.compose.resources.Font

/** Colors from the design (CLAUDE.md, Themes). Gold is the only accent; there is no red anywhere. */
@Immutable
data class AnoikoColors(
    val background: Color,
    val surface: Color,
    val raised: Color,
    val seam: Color,
    val text: Color,
    val muted: Color,
    val gold: Color,
    val goldText: Color,
    val onGold: Color,
    val dusk: Color,
    /** A lit doorway: a pale gold. */
    val lit: Color,
    /** The dim layer behind sheets and dialogs. */
    val scrim: Color,
    val stoneA: Color,
    val stoneB: Color,
)

val Night = AnoikoColors(
    background = Color(0xFF10141C),
    surface = Color(0xFF19202B),
    raised = Color(0xFF222A37),
    seam = Color(0xFF2C3443),
    text = Color(0xFFECE7DC),
    muted = Color(0xFF8A93A2),
    gold = Color(0xFFD2A85A),
    goldText = Color(0xFFD2A85A),
    onGold = Color(0xFF10141C),
    dusk = Color(0xFF6E8FA3),
    lit = Color(0xFFF3E2B8),
    scrim = Color(0xA805070A),
    stoneA = Color(0xFF3A4353),
    stoneB = Color(0xFF4A5465),
)

val Parchment = AnoikoColors(
    background = Color(0xFFF3EEE4),
    surface = Color(0xFFFBF8F2),
    raised = Color(0xFFEAE3D5),
    seam = Color(0xFFDDD3C1),
    text = Color(0xFF161B24),
    muted = Color(0xFF5E6675),
    gold = Color(0xFFC99A45),
    goldText = Color(0xFF8C6420),
    onGold = Color(0xFF161B24),
    dusk = Color(0xFF3F6479),
    lit = Color(0xFFFFF4D6),
    scrim = Color(0x6B161B24),
    stoneA = Color(0xFFC9BEA9),
    stoneB = Color(0xFFB3A68E),
)

/** Type roles: Literata for the counter and headings, Inter for the interface. */
@Immutable
data class AnoikoType(
    val counter: TextStyle,
    val display: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val numbers: TextStyle,
)

fun anoikoType(display: FontFamily, ui: FontFamily) = AnoikoType(
    counter = TextStyle(fontFamily = display, fontWeight = FontWeight.Light, fontSize = 104.sp, lineHeight = 109.sp, letterSpacing = (-3.1).sp),
    display = TextStyle(fontFamily = display, fontWeight = FontWeight.Normal, fontSize = 30.sp, lineHeight = 36.sp),
    title = TextStyle(fontFamily = display, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp),
    body = TextStyle(fontFamily = ui, fontSize = 16.sp, lineHeight = 24.sp),
    label = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.7.sp),
    numbers = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp, fontFeatureSettings = "tnum"),
)

/** The system serif and sans-serif: what shows in previews and tests, and while the fonts load. */
val DefaultType = anoikoType(FontFamily.Serif, FontFamily.SansSerif)

/** Literata (Light, Regular, Medium) for the counter and headings. */
@Composable
private fun literata() = FontFamily(
    Font(Res.font.literata_light, FontWeight.Light),
    Font(Res.font.literata_regular, FontWeight.Normal),
    Font(Res.font.literata_medium, FontWeight.Medium),
)

/** Inter (Regular, Medium, SemiBold) for the interface. */
@Composable
private fun inter() = FontFamily(
    Font(Res.font.inter_regular, FontWeight.Normal),
    Font(Res.font.inter_medium, FontWeight.Medium),
    Font(Res.font.inter_semibold, FontWeight.SemiBold),
)

val LocalAnoikoColors = staticCompositionLocalOf { Night }
val LocalAnoikoType = staticCompositionLocalOf { DefaultType }

object Anoiko {
    val colors: AnoikoColors @Composable get() = LocalAnoikoColors.current
    val type: AnoikoType @Composable get() = LocalAnoikoType.current
}

/** Follows the phone's light/dark setting unless [dark] is given (e.g. Steady is always Night). */
@Composable
fun AnoikoTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) Night else Parchment
    val display = literata()
    val ui = inter()
    val type = remember(display, ui) { anoikoType(display, ui) }
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.gold, onPrimary = c.onGold, secondary = c.dusk, onSecondary = c.background,
            background = c.background, onBackground = c.text, surface = c.surface, onSurface = c.text,
            surfaceVariant = c.raised, onSurfaceVariant = c.muted, outline = c.seam,
            error = c.dusk, onError = c.background,
        )
    } else {
        lightColorScheme(
            primary = c.gold, onPrimary = c.onGold, secondary = c.dusk, onSecondary = c.background,
            background = c.background, onBackground = c.text, surface = c.surface, onSurface = c.text,
            surfaceVariant = c.raised, onSurfaceVariant = c.muted, outline = c.seam,
            error = c.dusk, onError = c.background,
        )
    }
    CompositionLocalProvider(LocalAnoikoColors provides c, LocalAnoikoType provides type) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
