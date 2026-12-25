// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.anoiko.core.Corrections
import app.anoiko.core.EditResult
import app.anoiko.core.Event
import app.anoiko.core.EventFactory
import app.anoiko.core.EventLog
import app.anoiko.core.EventStore
import app.anoiko.core.Reason
import app.anoiko.core.SettingsStore
import app.anoiko.core.Streaks
import app.anoiko.core.ThemeMode
import app.anoiko.core.TimeProblem
import app.anoiko.core.UrgeOutcome
import app.anoiko.core.Uuids
import app.anoiko.core.backup.BackupService
import app.anoiko.core.backup.ImportFailure
import app.anoiko.core.backup.ImportMode
import app.anoiko.core.backup.ImportOutcome
import app.anoiko.core.backup.PassphraseProblem
import app.anoiko.ui.Labels
import app.anoiko.ui.MarkerRowUi
import app.anoiko.ui.MilestoneCopy
import app.anoiko.ui.ProgressUiState
import app.anoiko.ui.SettingsUiState
import app.anoiko.ui.UiStates
import app.anoiko.ui.UrgeDraft
import app.anoiko.ui.UrgesUiState
import app.anoiko.ui.screens.OnboardingResult
import app.anoiko.ui.screens.TodayUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Instant

sealed interface AppState {
    data object Loading : AppState
    data object Onboarding : AppState

    /** The streak is running: everything the tabs, Steady and the settings screens need. */
    data class Ready(
        val today: TodayUiState,
        val urges: UrgesUiState,
        val progress: ProgressUiState,
        /** The user's reasons as text, for the Steady screen. */
        val reasons: List<String>,
        /** The stored reasons, for editing them in Settings. */
        val reasonList: List<Reason>,
        /** The start and every reset, for "Edit start or reset times". */
        val markers: List<MarkerRowUi>,
    ) : AppState
}

/** A backup file ready to be saved. */
class ExportedBackup(val fileName: String, val bytes: ByteArray)

/** Where a restore has got to: the picked file, then whether it is running, failed or done. */
data class RestoreState(
    val file: ByteArray? = null,
    val fileName: String? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val done: String? = null,
)

/**
 * Holds the event log in memory, appends new events to the store, and derives screen state
 * from the log. Nothing here stores derived numbers. Writes to the store are queued so they
 * always land in the order they were made.
 */
class AnoikoViewModel(
    private val store: EventStore,
    private val installId: InstallId,
    private val settingsStore: SettingsStore,
    private val backup: BackupService,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    /** Short-lived screen state that is not part of the log. */
    private data class Transient(
        /** Ids a single Undo takes back: the Relapsed event, plus its urge when it came from one. */
        val undo: List<String>? = null,
        /** The month on the Progress calendar as (year, month); null means the current month. */
        val month: Pair<Int, Int>? = null,
        val day: LocalDate? = null,
        /** Bumped when a setting that feeds the screens (milestone cards) changes. */
        val settingsVersion: Int = 0,
    )

    private val events = MutableStateFlow<List<Event>?>(null) // null while loading
    private val now = MutableStateFlow(clock.now())
    private val transient = MutableStateFlow(Transient())
    private var undoTimer: Job? = null
    private var writeQueue: Job? = null

    val state: StateFlow<AppState> = combine(events, now, transient) { log, at, local ->
        when {
            log == null -> AppState.Loading
            else -> Streaks.summarize(log, at)?.let { s ->
                val zone = timeZone()
                val unseen = s.reached.filter { !settingsStore.hasSeen(s.currentStart, it.id) }
                AppState.Ready(
                    today = TodayUiState(
                        days = s.currentDays,
                        hours = s.currentHours,
                        minutes = s.currentMinutes,
                        bestDays = s.bestDays,
                        nextMilestoneName = s.next?.name,
                        daysToNext = s.daysToNext,
                        canUndoReset = local.undo != null,
                        streakStartedAt = s.currentStart,
                        milestoneMoment = MilestoneCopy.moment(unseen),
                        hoursToNext = UiStates.hoursToNext(s),
                    ),
                    urges = UiStates.urges(log, at, zone),
                    progress = UiStates.progress(log, s, at, zone, local.month, local.day),
                    reasons = UiStates.reasons(log),
                    reasonList = EventLog.reasons(log),
                    markers = UiStates.markers(log, zone),
                )
            } ?: AppState.Onboarding
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppState.Loading)

    private val settingsFlow = MutableStateFlow(readSettings())

    /** Theme and app lock. Per-device preferences, not part of the log. */
    val settings: StateFlow<SettingsUiState> = settingsFlow

    init {
        viewModelScope.launch {
            events.value = withContext(io) { store.all() }
        }
    }

    /** Call periodically (and on resume) so the counter moves. */
    fun refreshClock() {
        now.value = clock.now()
    }

    // ---- Onboarding ------------------------------------------------------------------------

    fun completeOnboarding(result: OnboardingResult) {
        val log = events.value ?: return
        if (Streaks.boundaries(log).isNotEmpty()) return
        val make = eventsFor(Uuids.v4())
        val startedAt = result.startedAt?.takeIf { it <= clock.now() }
        val written = buildList {
            add(make.habitCreated(result.kind, result.label))
            add(make.streakStarted(startedAt))
            if (result.reasons.isNotEmpty()) add(make.reasonsSet(result.reasons))
        }
        append(written)
        if (result.appLock) setAppLock(true)
    }

    // ---- The streak ------------------------------------------------------------------------

    /**
     * Restarts the counter. [at] is when it happened, or null for just now. Returns why a time was
     * refused (and writes nothing), or null on success.
     */
    fun reset(at: Instant? = null): TimeProblem? {
        val log = events.value ?: return null
        val problem = at?.let { Corrections.resetTimeProblem(log, it, clock.now()) }
        if (problem != null) return problem
        val relapse = eventsFor(habitId(log)).relapsed(at)
        append(listOf(relapse))
        offerUndo(listOf(relapse.id))
        return null
    }

    /**
     * Saves an urge. "I relapsed" also restarts the counter (the core writes a linked `Relapsed`
     * event), and Undo then takes back both. [at] dates a relapse that happened earlier.
     */
    fun logUrge(draft: UrgeDraft, at: Instant? = draft.at): TimeProblem? {
        val log = events.value ?: return null
        val relapsed = draft.outcome == UrgeOutcome.RELAPSED
        val time = at?.takeIf { it <= clock.now() }
        val problem = if (relapsed && time != null) Corrections.resetTimeProblem(log, time, clock.now()) else null
        if (problem != null) return problem
        val written = eventsFor(habitId(log)).urgeLogged(
            strength = draft.strength,
            triggers = draft.triggers,
            outcome = draft.outcome,
            customTrigger = draft.customTrigger,
            note = draft.note,
            at = time,
        )
        append(written)
        if (relapsed) offerUndo(written.map { it.id })
        return null
    }

    fun undoReset() {
        val target = transient.value.undo ?: return
        val log = events.value ?: return
        undoTimer?.cancel()
        transient.update { it.copy(undo = null) }
        val make = eventsFor(habitId(log))
        append(target.map(make::retracted))
    }

    /** Moves the start or a reset. Returns why it was refused, or null on success. */
    fun editTime(markerId: String, at: Instant): TimeProblem? {
        val log = events.value ?: return TimeProblem.NOT_FOUND
        return when (val result = Corrections.editTime(log, markerId, at, eventsFor(habitId(log)), clock.now())) {
            is EditResult.Ok -> { append(result.events); null }
            is EditResult.Rejected -> result.problem
        }
    }

    fun setReasons(reasons: List<Reason>) {
        val log = events.value ?: return
        append(listOf(eventsFor(habitId(log)).reasonsSet(reasons)))
    }

    /** Marks the milestone card as seen, along with any earlier ones it covered. */
    fun dismissMilestone() {
        val log = events.value ?: return
        val summary = Streaks.summarize(log, clock.now()) ?: return
        settingsStore.markSeen(summary.currentStart, summary.reached.map { it.id })
        transient.update { it.copy(settingsVersion = it.settingsVersion + 1) }
    }

    // ---- Progress calendar -----------------------------------------------------------------

    /** Shows [month] (1–12) of [year] on the calendar. Months outside the streak's history are clamped. */
    fun showMonth(year: Int, month: Int) {
        transient.update { it.copy(month = year to month, day = null) }
    }

    /** Selects a calendar day, or clears the selection when null. */
    fun selectDay(date: LocalDate?) {
        transient.update { it.copy(day = date) }
    }

    // ---- Settings --------------------------------------------------------------------------

    fun setThemeMode(mode: ThemeMode) {
        settingsStore.themeMode = mode
        settingsFlow.value = readSettings()
    }

    fun setAppLock(enabled: Boolean) {
        settingsStore.appLockEnabled = enabled
        settingsFlow.value = readSettings()
    }

    // ---- Backup ----------------------------------------------------------------------------

    fun checkPassphrase(passphrase: String, repeat: String): PassphraseProblem? = backup.checkPassphrase(passphrase, repeat)

    /** Encrypts the whole log. The key derivation is slow on purpose, so it runs off the main thread. */
    suspend fun exportBackup(passphrase: String): ExportedBackup {
        val log = events.value.orEmpty()
        val at = clock.now()
        val bytes = withContext(io) { backup.export(log, passphrase, at) }
        return ExportedBackup(backup.fileName(at, timeZone()), bytes)
    }

    /** Restores [file]. On success the log on screen and on disk becomes the result. */
    suspend fun importBackup(file: ByteArray, passphrase: String, mode: ImportMode): ImportOutcome {
        writeQueue?.join()
        val local = events.value.orEmpty()
        val outcome = withContext(io) {
            backup.restore(file, passphrase, local, mode).also {
                if (it is ImportOutcome.Imported) store.replaceAll(it.events)
            }
        }
        if (outcome is ImportOutcome.Imported) {
            undoTimer?.cancel()
            events.value = outcome.events
            now.value = clock.now()
            transient.value = Transient(settingsVersion = transient.value.settingsVersion + 1)
        }
        return outcome
    }

    /** Whether the phone has anything a restore could replace or merge into. */
    val hasData: Boolean get() = events.value.orEmpty().isNotEmpty()

    /** Erases the log and every setting, then starts again from onboarding. */
    fun deleteEverything() {
        undoTimer?.cancel()
        events.value = emptyList()
        settingsStore.clear()
        installId.clear()
        settingsFlow.value = readSettings()
        transient.value = Transient(settingsVersion = transient.value.settingsVersion + 1)
        enqueueWrite { store.clear() }
    }

    // Both live here, not on the screens, so a rotation or the lock screen can't drop them.
    private var pendingExport: ExportedBackup? = null
    private val restoreFlow = MutableStateFlow(RestoreState())
    val restore: StateFlow<RestoreState> = restoreFlow

    /** Keeps [backup] while Android's picker asks where to save it. */
    fun holdExport(backup: ExportedBackup) {
        pendingExport = backup
    }

    /** The backup to write, once. Null if Android ended the app while the picker was open. */
    fun takeExport(): ExportedBackup? = pendingExport.also { pendingExport = null }

    /** The user picked a file to restore. [bytes] is null if it couldn't be read or is too large. */
    fun backupPicked(bytes: ByteArray?, fileName: String?) {
        restoreFlow.value = RestoreState(
            file = bytes,
            fileName = fileName,
            error = if (bytes == null) Labels.importFailure(ImportFailure.NOT_A_BACKUP) else null,
        )
    }

    /** Restores the picked file. It runs to the end even if the screen goes away. */
    fun startRestore(passphrase: String, mode: ImportMode) {
        val current = restoreFlow.value
        val file = current.file ?: return
        if (current.busy) return
        restoreFlow.value = current.copy(busy = true, error = null)
        viewModelScope.launch {
            val result = try {
                when (val outcome = importBackup(file, passphrase, mode)) {
                    is ImportOutcome.Imported -> current.copy(done = Labels.importDone(outcome.added, outcome.skipped), error = null)
                    is ImportOutcome.Failed -> current.copy(error = Labels.importFailure(outcome.reason))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                current.copy(error = "Couldn't restore the backup. Try again.")
            }
            restoreFlow.value = result
        }
    }

    /** Forgets the picked file when the Restore screen is closed. */
    fun endRestore() {
        restoreFlow.value = RestoreState()
    }

    // ---- Internals -------------------------------------------------------------------------

    private fun readSettings() = SettingsUiState(settingsStore.themeMode, settingsStore.appLockEnabled)

    private fun offerUndo(ids: List<String>) {
        transient.update { it.copy(undo = ids) }
        undoTimer?.cancel()
        undoTimer = viewModelScope.launch {
            delay(UNDO_WINDOW_MILLIS)
            transient.update { if (it.undo == ids) it.copy(undo = null) else it }
        }
    }

    private fun append(newEvents: List<Event>) {
        events.value = (events.value ?: emptyList()) + newEvents
        now.value = clock.now()
        enqueueWrite { store.append(newEvents) }
    }

    private fun enqueueWrite(block: () -> Unit) {
        val previous = writeQueue
        writeQueue = viewModelScope.launch {
            previous?.join()
            withContext(io) { block() }
        }
    }

    private fun habitId(log: List<Event>): String = EventLog.habit(log)?.first ?: log.firstOrNull()?.habitId.orEmpty()

    private fun eventsFor(habitId: String) = EventFactory(installId.current(), habitId, { timeZone().id }, clock)

    companion object {
        const val UNDO_WINDOW_MILLIS = 10_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { AnoikoViewModel(container.store, container.installId, container.settings, container.backup) }
        }
    }
}
