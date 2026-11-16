// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.ui.UrgeRowUi
import app.anoiko.ui.UrgesUiState
import app.anoiko.ui.components.Card
import app.anoiko.ui.components.Icon
import app.anoiko.ui.components.IconAction
import app.anoiko.ui.components.LineIcon
import app.anoiko.ui.components.SectionLabel
import app.anoiko.ui.components.tabContentInsets
import app.anoiko.ui.theme.Anoiko

private val timeOfDay = listOf("Morning", "Afternoon", "Evening", "Night")

/** The Urges tab: when and why urges show up, then the most recent entries. Logging is optional. */
@Composable
fun UrgesScreen(state: UrgesUiState, onLog: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Anoiko.colors.background).tabContentInsets()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Urges", style = Anoiko.type.display.copy(fontSize = 28.sp, lineHeight = 36.sp), color = Anoiko.colors.text, modifier = Modifier.weight(1f))
            IconAction(Icon.PLUS, "Log an urge", onLog, tint = Anoiko.colors.goldText)
        }
        if (!state.hasAny) EmptyUrges(onLog) else Patterns(state, Modifier.weight(1f))
    }
}

@Composable
private fun EmptyUrges(onLog: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(88.dp).background(Anoiko.colors.surface, CircleShape), contentAlignment = Alignment.Center) {
            LineIcon(Icon.URGES, Anoiko.colors.dusk, size = 40.dp, strokeWidth = 1.5f)
        }
        Text("No urges logged yet", style = Anoiko.type.display.copy(fontSize = 24.sp, lineHeight = 30.sp), color = Anoiko.colors.text, textAlign = TextAlign.Center)
        Text(
            "When one comes, tap + to note it, even after it passes. Over time you'll see when and why they show up.",
            style = Anoiko.type.body.copy(fontSize = 15.sp, lineHeight = 22.sp),
            color = Anoiko.colors.muted,
            textAlign = TextAlign.Center,
        )
        Text(
            "Logging is optional. Your streak and calendar work without it.",
            style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = Anoiko.colors.muted,
            textAlign = TextAlign.Center,
        )
        Box(
            Modifier
                .padding(top = 8.dp)
                .height(52.dp)
                .border(1.dp, Anoiko.colors.seam, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .clickable(role = Role.Button, onClick = onLog)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Log an urge", style = Anoiko.type.body.copy(fontWeight = FontWeight.SemiBold), color = Anoiko.colors.text)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Patterns(state: UrgesUiState, modifier: Modifier = Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    SectionLabel("Last 30 days", Modifier.weight(1f))
                    Text(
                        buildAnnotatedString {
                            append("${state.total} ${if (state.total == 1) "urge" else "urges"}")
                            if (state.total > 0) {
                                append(" · ")
                                withStyle(SpanStyle(color = Anoiko.colors.text, fontWeight = FontWeight.SemiBold)) {
                                    append(
                                        when {
                                            state.held == state.total && state.total == 1 -> "held"
                                            state.held == state.total -> "all ${state.total} held"
                                            else -> "${state.held} held"
                                        },
                                    )
                                }
                            }
                        },
                        style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
                        color = Anoiko.colors.muted,
                    )
                }
                TimeOfDayBars(state.byTimeOfDay)
            }
        }

        if (state.topTriggers.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Most common")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.topTriggers.forEach { (label, count) ->
                        Box(
                            Modifier.height(40.dp).background(Anoiko.colors.surface, RoundedCornerShape(20.dp)).padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("$label ×$count", style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium), color = Anoiko.colors.text)
                        }
                    }
                }
            }
        }

        Column {
            SectionLabel("Recent", Modifier.padding(bottom = 2.dp))
            state.recent.forEachIndexed { i, row -> UrgeRow(row, last = i == state.recent.lastIndex) }
        }
    }
}

@Composable
private fun TimeOfDayBars(counts: List<Int>) {
    val peak = counts.maxOrNull() ?: 0
    val description = "Urges by time of day: " + timeOfDay.zip(counts).joinToString(", ") { (name, n) -> "${name.lowercase()} $n" }
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
            counts.forEach { n ->
                val isPeak = peak > 0 && n == peak
                Column(Modifier.weight(1f).clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        n.toString(),
                        style = Anoiko.type.body.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = if (isPeak) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (isPeak) Anoiko.colors.text else Anoiko.colors.muted,
                    )
                    val barHeight = if (peak == 0 || n == 0) 4.dp else (66.dp * n / peak)
                    Box(Modifier.fillMaxWidth().height(barHeight).background(if (isPeak) Anoiko.colors.gold else Anoiko.colors.stoneB, RoundedCornerShape(4.dp)))
                }
            }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            timeOfDay.forEach {
                Text(it, Modifier.weight(1f), style = Anoiko.type.body.copy(fontSize = 12.sp, lineHeight = 16.sp), color = Anoiko.colors.muted, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

@Composable
private fun UrgeRow(row: UrgeRowUi, last: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.whenText, style = Anoiko.type.body.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium), color = Anoiko.colors.text)
            Text(row.detail, style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp), color = Anoiko.colors.muted)
        }
        Box(Modifier.height(26.dp).background(Anoiko.colors.raised, RoundedCornerShape(13.dp)).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Text(
                if (row.held) "Held" else "Relapsed",
                style = Anoiko.type.body.copy(fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
                color = if (row.held) Anoiko.colors.goldText else Anoiko.colors.dusk,
            )
        }
    }
    if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(Anoiko.colors.seam))
}
