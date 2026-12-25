// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.core.CalendarDay
import app.anoiko.core.DayState
import app.anoiko.ui.Formatting
import app.anoiko.ui.MilestoneRowUi
import app.anoiko.ui.MilestoneStatus
import app.anoiko.ui.ProgressUiState
import app.anoiko.ui.components.Icon
import app.anoiko.ui.components.IconAction
import app.anoiko.ui.components.SectionLabel
import app.anoiko.ui.components.tabContentInsets
import app.anoiko.ui.theme.Anoiko
import kotlinx.datetime.LocalDate

/**
 * The Progress tab: current and best streak, a month calendar (swipe or use the arrows), the
 * tapped day, and the milestone list. The calendar is driven by resets only.
 */
@Composable
fun ProgressScreen(
    state: ProgressUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (LocalDate?) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Anoiko.colors.background).tabContentInsets()) {
        Box(Modifier.fillMaxWidth().height(64.dp).padding(start = 24.dp), contentAlignment = Alignment.CenterStart) {
            Text("Progress", style = Anoiko.type.display.copy(fontSize = 28.sp, lineHeight = 36.sp), color = Anoiko.colors.text)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Same height for both, also when large text wraps one of the labels.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Current streak", state.currentDays, Modifier.weight(1f).fillMaxHeight())
                StatCard("Best streak", state.bestDays, Modifier.weight(1f).fillMaxHeight())
            }
            CalendarCard(state, onPreviousMonth, onNextMonth, onSelectDay)
            state.dayCard?.let { card ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Anoiko.colors.surface, RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SectionLabel(card.title)
                    Text(card.headline, style = Anoiko.type.body.copy(lineHeight = 22.sp), color = Anoiko.colors.text)
                    card.urgeLine?.let {
                        Text(it, style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp), color = Anoiko.colors.muted)
                    }
                }
            }
            Milestones(state.milestones)
        }
    }
}

@Composable
private fun StatCard(label: String, days: Int, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(Anoiko.colors.surface, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SectionLabel(label)
        Text(
            buildAnnotatedString {
                append(Formatting.count(days))
                withStyle(SpanStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Anoiko.colors.muted)) {
                    append(if (days == 1) "  day" else "  days")
                }
            },
            style = Anoiko.type.display.copy(fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Light),
            color = Anoiko.colors.text,
        )
    }
}

@Composable
private fun CalendarCard(
    state: ProgressUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelectDay: (LocalDate?) -> Unit,
) {
    var drag by remember { mutableFloatStateOf(0f) }
    Column(
        Modifier
            .fillMaxWidth()
            .background(Anoiko.colors.surface, RoundedCornerShape(18.dp))
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp)
            .pointerInput(state.year, state.month, state.canGoBack, state.canGoForward) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        if (drag > SWIPE_DISTANCE && state.canGoBack) onPrevious()
                        else if (drag < -SWIPE_DISTANCE && state.canGoForward) onNext()
                    },
                    onHorizontalDrag = { _, dx -> drag += dx },
                )
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icon.CHEVRON_LEFT, "Previous month", onPrevious, enabled = state.canGoBack, size = 40.dp)
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(state.monthTitle, style = Anoiko.type.title.copy(fontSize = 17.sp, lineHeight = 22.sp), color = Anoiko.colors.text)
                Text(state.monthSummary, style = Anoiko.type.body.copy(fontSize = 12.sp, lineHeight = 16.sp), color = Anoiko.colors.muted)
            }
            IconAction(Icon.CHEVRON_RIGHT, "Next month", onNext, enabled = state.canGoForward, size = 40.dp)
        }

        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, Modifier.weight(1f), style = Anoiko.type.label.copy(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.sp), color = Anoiko.colors.muted, textAlign = TextAlign.Center)
            }
        }

        // Weeks start on Monday, as in the design.
        val leading = state.days.firstOrNull()?.date?.dayOfWeek?.ordinal ?: 0
        val cells: List<CalendarDay?> = List(leading) { null } + state.days
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 0 until 7) {
                        val day = week.getOrNull(i)
                        if (day == null) Spacer(Modifier.weight(1f).height(30.dp))
                        else DayCell(day, selected = day.date == state.selectedDate, modifier = Modifier.weight(1f)) {
                            onSelectDay(if (day.date == state.selectedDate) null else day.date)
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
            LegendItem("Held") { Box(Modifier.size(12.dp).background(Anoiko.colors.gold, RoundedCornerShape(3.dp))) }
            LegendItem("Relapsed") { Box(Modifier.size(12.dp).border(1.5.dp, Anoiko.colors.dusk, RoundedCornerShape(3.dp))) }
            LegendItem("Today") { Box(Modifier.size(12.dp).border(1.5.dp, Anoiko.colors.gold, RoundedCornerShape(3.dp))) }
        }
    }
}

private const val SWIPE_DISTANCE = 80f

@Composable
private fun LegendItem(text: String, swatch: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        swatch()
        Text(text, style = Anoiko.type.body.copy(fontSize = 12.sp, lineHeight = 16.sp), color = Anoiko.colors.muted)
    }
}

@Composable
private fun DayCell(day: CalendarDay, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = Anoiko.colors
    val shape = RoundedCornerShape(8.dp)
    val (fill, textColor, weight) = when (day.state) {
        DayState.HELD -> Triple(colors.gold, colors.onGold, FontWeight.Medium)
        DayState.RELAPSED -> Triple(null, colors.dusk, FontWeight.SemiBold)
        DayState.TODAY -> Triple(null, colors.text, FontWeight.SemiBold)
        else -> Triple(null, colors.muted, FontWeight.Medium)
    }
    val outline = when {
        selected -> colors.text to 2.dp
        day.state == DayState.RELAPSED -> colors.dusk to 1.5.dp
        day.state == DayState.TODAY -> colors.gold to 1.5.dp
        else -> null
    }
    val status = when (day.state) {
        DayState.HELD -> "held"
        DayState.RELAPSED -> "relapsed"
        DayState.TODAY -> "today"
        DayState.NONE -> "before your first stone"
        DayState.FUTURE -> "still ahead"
    }
    Box(
        modifier
            .height(30.dp)
            .alpha(if (day.state == DayState.FUTURE) 0.45f else 1f)
            .clip(shape)
            .then(if (fill != null) Modifier.background(fill, shape) else Modifier)
            .then(if (outline != null) Modifier.border(outline.second, outline.first, shape) else Modifier)
            .selectable(selected = selected, onClick = onClick, role = Role.Button)
            .semantics { contentDescription = "${Formatting.fullDate(day.date)}, $status" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.date.day.toString(),
            style = Anoiko.type.numbers.copy(fontSize = 12.sp, lineHeight = 14.sp, fontWeight = weight),
            color = textColor,
        )
    }
}

@Composable
private fun Milestones(rows: List<MilestoneRowUi>) {
    Column {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
            SectionLabel("Milestones", Modifier.weight(1f))
            Text("This streak · reset clears them", style = Anoiko.type.body.copy(fontSize = 12.sp, lineHeight = 16.sp), color = Anoiko.colors.muted)
        }
        rows.forEachIndexed { i, row ->
            MilestoneRow(row)
            if (i != rows.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Anoiko.colors.seam))
        }
    }
}

@Composable
private fun MilestoneRow(row: MilestoneRowUi) {
    val shape = RoundedCornerShape(3.dp)
    val marker = Modifier.size(width = 20.dp, height = 12.dp).let {
        when (row.status) {
            MilestoneStatus.REACHED -> it.background(Anoiko.colors.gold, shape)
            MilestoneStatus.NEXT -> it.border(1.5.dp, Anoiko.colors.gold, shape)
            MilestoneStatus.AHEAD -> it.border(1.dp, Anoiko.colors.seam, shape)
        }
    }
    Column(
        Modifier.fillMaxWidth().heightIn(min = if (row.status == MilestoneStatus.NEXT) 58.dp else 42.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(marker)
            Text(
                buildAnnotatedString {
                    append(row.name)
                    withStyle(SpanStyle(color = Anoiko.colors.muted, fontWeight = FontWeight.Normal)) { append("  ${row.daysText}") }
                },
                style = Anoiko.type.body.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                color = if (row.status == MilestoneStatus.NEXT) Anoiko.colors.goldText else Anoiko.colors.text,
                modifier = Modifier.weight(1f),
            )
            Text(
                when (row.status) {
                    MilestoneStatus.REACHED -> "Reached"
                    MilestoneStatus.NEXT -> "${row.daysToGo} ${if (row.daysToGo == 1) "day" else "days"} to go"
                    MilestoneStatus.AHEAD -> "Ahead"
                },
                style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
                color = if (row.status == MilestoneStatus.NEXT) Anoiko.colors.text else Anoiko.colors.muted,
            )
        }
        if (row.status == MilestoneStatus.NEXT) {
            Box(Modifier.padding(start = 34.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Anoiko.colors.raised)) {
                Box(Modifier.fillMaxWidth(row.progress).height(4.dp).background(Anoiko.colors.gold))
            }
        }
    }
}
