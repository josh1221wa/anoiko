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
import app.anoiko.core.Uuids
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
import kotlin.time.Clock
import kotlinx.datetime.TimeZone

sealed interface AppState {
    data object Loading : AppState
    data object Onboarding : AppState
    data class Today(val today: TodayUiState) : AppState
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
    private val undoTarget = MutableStateFlow<String?>(null)
    private var undoTimer: Job? = null

    val state: StateFlow<AppState> = combine(events, now, undoTarget) { log, at, undo ->
        when {
            log == null -> AppState.Loading
            else -> Streaks.summarize(log, at)?.let { s ->
                AppState.Today(
                    TodayUiState(
                        days = s.currentDays,
                        hours = s.currentHours,
                        minutes = s.currentMinutes,
                        bestDays = s.bestDays,
                        nextMilestoneName = s.next?.name,
                        daysToNext = s.daysToNext,
                        canUndoReset = undo != null,
                    ),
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
        undoTarget.value = relapse.id
        undoTimer?.cancel()
        undoTimer = viewModelScope.launch {
            delay(UNDO_WINDOW_MILLIS)
            if (undoTarget.value == relapse.id) undoTarget.value = null
        }
    }

    fun undoReset() {
        val target = undoTarget.value ?: return
        val log = events.value ?: return
        undoTimer?.cancel()
        undoTarget.value = null
        append(listOf(eventsFor(habitId(log)).retracted(target)))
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
