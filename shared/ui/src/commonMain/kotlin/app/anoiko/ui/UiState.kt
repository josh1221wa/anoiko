// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.CalendarDay
import app.anoiko.core.UrgeOutcome
import kotlinx.datetime.LocalDate

/** What the Log an urge screen hands back when the user taps Save. */
data class UrgeDraft(
    val strength: Int,
    val triggers: List<String>,
    val customTrigger: String?,
    val outcome: UrgeOutcome,
    val note: String?,
)

data class UrgeRowUi(val whenText: String, val detail: String, val held: Boolean)

/** The Urges tab: patterns over the last 30 days, then recent entries. */
data class UrgesUiState(
    /** Any urge ever logged. False shows the empty state. */
    val hasAny: Boolean,
    val total: Int,
    val held: Int,
    /** Urges per time of day: morning, afternoon, evening, night. */
    val byTimeOfDay: List<Int>,
    /** Trigger text and count, most common first. */
    val topTriggers: List<Pair<String, Int>>,
    val recent: List<UrgeRowUi>,
)

enum class MilestoneStatus { REACHED, NEXT, AHEAD }

data class MilestoneRowUi(
    val name: String,
    val daysText: String,
    val status: MilestoneStatus,
    /** For the next milestone: days still to go and how far along it is, 0..1. */
    val daysToGo: Int? = null,
    val progress: Float = 0f,
)

/** The tapped calendar day. */
data class DayCardUi(
    val title: String,
    val headline: String,
    val urgeLine: String?,
)

/** The Progress tab. */
data class ProgressUiState(
    val currentDays: Int,
    val bestDays: Int,
    val year: Int,
    val month: Int,
    val monthTitle: String,
    val monthSummary: String,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val days: List<CalendarDay>,
    val selectedDate: LocalDate?,
    val dayCard: DayCardUi?,
    val milestones: List<MilestoneRowUi>,
) {
    val previousYear: Int get() = if (month == 1) year - 1 else year
    val previousMonth: Int get() = if (month == 1) 12 else month - 1
    val nextYear: Int get() = if (month == 12) year + 1 else year
    val nextMonth: Int get() = if (month == 12) 1 else month + 1
}
