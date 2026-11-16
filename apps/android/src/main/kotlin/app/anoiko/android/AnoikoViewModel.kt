// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.anoiko.core.Event
import app.anoiko.core.EventFactory
import app.anoiko.core.EventLog
import app.anoiko.core.EventStore
import app.anoiko.core.HabitKind
import app.anoiko.core.Streaks
import app.anoiko.core.UrgeOutcome
import app.anoiko.core.Uuids
import app.anoiko.ui.ProgressUiState
import app.anoiko.ui.UiStates
import app.anoiko.ui.UrgeDraft
import app.anoiko.ui.UrgesUiState
import app.anoiko.ui.screens.TodayUiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.time.Clock

sealed interface AppState {
    data object Loading : AppState
    data object Onboarding : AppState

    /** The streak is running: everything the three tabs and the Steady screen need. */
    data class Ready(
        val today: TodayUiState,
        val urges: UrgesUiState,
        val progress: ProgressUiState,
        /** The user's reasons as text, for the Steady screen. */
        val reasons: List<String>,
    ) : AppState
}

/**
 * Holds the event log in memory, appends new events to the store, and derives screen state
 * from the log. Nothing here stores derived numbers.
 */
class AnoikoViewModel(
    private val store: EventStore,
    private val deviceId: String,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val events = MutableStateFlow<List<Event>?>(null) // null while loading
    private val now = MutableStateFlow(clock.now())
    /** Ids a single Undo takes back: the Relapsed event, plus its urge when it came from one. */
    private val undoTarget = MutableStateFlow<List<String>?>(null)
    private var undoTimer: Job? = null

    /** The month on the Progress calendar as (year, month); null means the current month. */
    private val shownMonth = MutableStateFlow<Pair<Int, Int>?>(null)
    private val selectedDay = MutableStateFlow<LocalDate?>(null)

    val state: StateFlow<AppState> = combine(events, now, undoTarget, shownMonth, selectedDay) { log, at, undo, month, day ->
        when {
            log == null -> AppState.Loading
            else -> Streaks.summarize(log, at)?.let { s ->
                val zone = timeZone()
                AppState.Ready(
                    today = TodayUiState(
                        days = s.currentDays,
                        hours = s.currentHours,
                        minutes = s.currentMinutes,
                        bestDays = s.bestDays,
                        nextMilestoneName = s.next?.name,
                        daysToNext = s.daysToNext,
                        canUndoReset = undo != null,
                    ),
                    urges = UiStates.urges(log, at, zone),
                    progress = UiStates.progress(log, s, at, zone, month, day),
                    reasons = UiStates.reasons(log),
                )
            } ?: AppState.Onboarding
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppState.Loading)

    init {
        viewModelScope.launch {
            events.value = withContext(io) { store.all() }
        }
    }

    /** Call periodically (and on resume) so the counter moves. */
    fun refreshClock() {
        now.value = clock.now()
    }

    fun completeOnboarding(kind: HabitKind, label: String?) {
        val log = events.value ?: return
        if (Streaks.boundaries(log).isNotEmpty()) return
        val make = eventsFor(Uuids.v4())
        append(listOf(make.habitCreated(kind, label), make.streakStarted()))
    }

    fun reset() {
        val log = events.value ?: return
        val relapse = eventsFor(habitId(log)).relapsed()
        append(listOf(relapse))
        offerUndo(listOf(relapse.id))
    }

    /**
     * Saves an urge. "I relapsed" also restarts the counter (the core writes a linked `Relapsed`
     * event), and Undo then takes back both.
     */
    fun logUrge(draft: UrgeDraft) {
        val log = events.value ?: return
        val written = eventsFor(habitId(log)).urgeLogged(
            strength = draft.strength,
            triggers = draft.triggers,
            outcome = draft.outcome,
            customTrigger = draft.customTrigger,
            note = draft.note,
        )
        append(written)
        if (draft.outcome == UrgeOutcome.RELAPSED) offerUndo(written.map { it.id })
    }

    fun undoReset() {
        val target = undoTarget.value ?: return
        val log = events.value ?: return
        undoTimer?.cancel()
        undoTarget.value = null
        val make = eventsFor(habitId(log))
        append(target.map(make::retracted))
    }

    /** Shows [month] (1–12) of [year] on the calendar. Months outside the streak's history are clamped. */
    fun showMonth(year: Int, month: Int) {
        shownMonth.value = year to month
        selectedDay.value = null
    }

    /** Selects a calendar day, or clears the selection when null. */
    fun selectDay(date: LocalDate?) {
        selectedDay.value = date
    }

    private fun offerUndo(ids: List<String>) {
        undoTarget.value = ids
        undoTimer?.cancel()
        undoTimer = viewModelScope.launch {
            delay(UNDO_WINDOW_MILLIS)
            if (undoTarget.value == ids) undoTarget.value = null
        }
    }

    private fun append(newEvents: List<Event>) {
        events.value = (events.value ?: emptyList()) + newEvents
        now.value = clock.now()
        viewModelScope.launch { withContext(io) { store.append(newEvents) } }
    }

    private fun habitId(log: List<Event>): String = EventLog.habit(log)?.first ?: log.firstOrNull()?.habitId.orEmpty()

    private fun eventsFor(habitId: String) = EventFactory(deviceId, habitId, { timeZone().id }, clock)

    companion object {
        const val UNDO_WINDOW_MILLIS = 10_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { AnoikoViewModel(container.store, container.deviceId) }
        }
    }
}
