// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import app.anoiko.core.EventTypes
import app.anoiko.core.HabitKind
import app.anoiko.core.InMemoryEventStore
import app.anoiko.core.InMemoryKeyValueStore
import app.anoiko.core.Reason
import app.anoiko.core.SettingsStore
import app.anoiko.core.ThemeMode
import app.anoiko.core.TimeProblem
import app.anoiko.core.Timestamps
import app.anoiko.core.UrgeOutcome
import app.anoiko.core.backup.BackupService
import app.anoiko.core.backup.ImportFailure
import app.anoiko.core.backup.ImportMode
import app.anoiko.core.backup.ImportOutcome
import app.anoiko.core.backup.KdfParams
import app.anoiko.core.backup.PassphraseProblem
import app.anoiko.ui.MilestoneStatus
import app.anoiko.ui.UrgeDraft
import app.anoiko.ui.screens.OnboardingResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AnoikoViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var now = Timestamps.parse("2026-09-29T21:40:00.000Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val store = InMemoryEventStore()
    private val kv = InMemoryKeyValueStore()
    private val settings = SettingsStore(kv)
    private val idStore = InMemoryKeyValueStore()
    private val installId = InstallId(idStore)
    private val backup = BackupService(appLabel = "test", kdf = KdfParams(memoryKiB = 8_192, iterations = 1, parallelism = 1))

    private fun viewModel(
        eventStore: InMemoryEventStore = store,
        settingsStore: SettingsStore = settings,
    ) = AnoikoViewModel(eventStore, installId, settingsStore, backup, clock, { TimeZone.UTC }, dispatcher)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun AnoikoViewModel.ready() = assertIs<AppState.Ready>(state.value)

    private fun AnoikoViewModel.today() = ready().today

    private fun advance(duration: Duration) {
        now = Instant.fromEpochMilliseconds(now.toEpochMilliseconds() + duration.inWholeMilliseconds)
    }

    private fun onboarding(
        kind: HabitKind = HabitKind.PORN,
        label: String? = null,
        startedAt: Instant? = null,
        reasons: List<Reason> = emptyList(),
        appLock: Boolean = false,
    ) = OnboardingResult(kind, label, startedAt, reasons, appLock)

    private fun TestScope.startedViewModel(result: OnboardingResult = onboarding()): AnoikoViewModel {
        val vm = viewModel()
        advanceUntilIdle()
        vm.completeOnboarding(result)
        advanceUntilIdle()
        return vm
    }

    private fun draft(
        strength: Int = 3,
        triggers: List<String> = emptyList(),
        outcome: UrgeOutcome = UrgeOutcome.HELD,
        customTrigger: String? = null,
        note: String? = null,
    ) = UrgeDraft(strength, triggers, customTrigger, outcome, note)

    // ---- Start-up and onboarding ---------------------------------------------------------

    @Test
    fun theFirstStoneCountsDownInHoursRightAfterTheStreakStarts() = runTest(dispatcher) {
        val vm = startedViewModel()
        assertEquals(24, vm.today().hoursToNext)
        advance(5.hours)
        vm.refreshClock()
        advanceUntilIdle()
        assertEquals(19, vm.today().hoursToNext)
        advance(1.days)
        vm.refreshClock()
        advanceUntilIdle()
        assertEquals(null, vm.today().hoursToNext)
    }

    @Test
    fun newUserSeesOnboarding() = runTest(dispatcher) {
        val vm = viewModel()
        assertEquals(AppState.Loading, vm.state.value)
        advanceUntilIdle()
        assertEquals(AppState.Onboarding, vm.state.value)
        assertFalse(vm.hasData)
    }

    @Test
    fun onboardingStartsTheStreak() = runTest(dispatcher) {
        val vm = startedViewModel(onboarding(HabitKind.OTHER, "Late-night gaming"))

        assertEquals(0, vm.today().days)
        assertEquals(listOf(EventTypes.HABIT_CREATED, EventTypes.STREAK_STARTED), store.all().map { it.type })
        assertEquals("First stone", vm.today().nextMilestoneName)
        assertEquals("1 of 1 day held so far", vm.ready().progress.monthSummary)
        assertTrue(vm.hasData)
    }

    @Test
    fun onboardingCanStartTheStreakInThePastAndSetReasons() = runTest(dispatcher) {
        val started = Timestamps.parse("2026-09-19T21:40:00.000Z")
        val reasons = listOf(Reason(preset = "focus"), Reason(text = "For Sam"))
        val vm = startedViewModel(onboarding(startedAt = started, reasons = reasons))

        assertEquals(10, vm.today().days)
        assertEquals(started, vm.today().streakStartedAt)
        assertEquals(listOf("Better focus.", "For Sam"), vm.ready().reasons)
        assertEquals(reasons, vm.ready().reasonList)
        assertEquals(
            listOf(EventTypes.HABIT_CREATED, EventTypes.STREAK_STARTED, EventTypes.REASONS_SET),
            store.all().map { it.type },
        )
    }

    @Test
    fun aStartTimeInTheFutureBecomesRightNow() = runTest(dispatcher) {
        val vm = startedViewModel(onboarding(startedAt = Timestamps.parse("2026-10-30T00:00:00.000Z")))
        assertEquals(0, vm.today().days)
        assertEquals(now, vm.today().streakStartedAt)
    }

    @Test
    fun onboardingCanTurnTheAppLockOn() = runTest(dispatcher) {
        assertFalse(viewModel().settings.value.appLockEnabled)
        val vm = startedViewModel(onboarding(appLock = true))
        assertTrue(vm.settings.value.appLockEnabled)
        assertTrue(settings.appLockEnabled)
    }

    @Test
    fun onboardingTwiceDoesNothingTheSecondTime() = runTest(dispatcher) {
        val vm = startedViewModel()
        vm.completeOnboarding(onboarding(HabitKind.ALCOHOL))
        advanceUntilIdle()
        assertEquals(2, store.all().size)
    }

    @Test
    fun counterFollowsTheClock() = runTest(dispatcher) {
        val vm = startedViewModel()

        advance(47.days + 6.hours + 12.minutes)
        vm.refreshClock()
        advanceUntilIdle()

        val today = vm.today()
        assertEquals(47, today.days)
        assertEquals(6, today.hours)
        assertEquals(12, today.minutes)
        assertEquals("Arch", today.nextMilestoneName)
        assertEquals(13, today.daysToNext)
    }

    @Test
    fun aRestartedAppReadsTheSavedLog() = runTest(dispatcher) {
        startedViewModel()
        val second = viewModel()
        advanceUntilIdle()
        assertIs<AppState.Ready>(second.state.value)
    }

    // ---- Reset, undo -----------------------------------------------------------------------

    @Test
    fun resetThenUndo() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(10.days)
        vm.refreshClock()

        assertNull(vm.reset())
        advanceTimeBy(1_000)
        assertEquals(0, vm.today().days)
        assertEquals(10, vm.today().bestDays)
        assertTrue(vm.today().canUndoReset)

        vm.undoReset()
        advanceUntilIdle()
        assertEquals(10, vm.today().days)
        assertFalse(vm.today().canUndoReset)
        assertEquals(
            listOf(EventTypes.HABIT_CREATED, EventTypes.STREAK_STARTED, EventTypes.RELAPSED, EventTypes.EVENT_RETRACTED),
            store.all().map { it.type },
        )
    }

    @Test
    fun undoExpiresAfterTenSeconds() = runTest(dispatcher) {
        val vm = startedViewModel()
        vm.reset()
        advanceTimeBy(AnoikoViewModel.UNDO_WINDOW_MILLIS - 1)
        assertTrue(vm.today().canUndoReset)
        advanceTimeBy(2)
        assertFalse(vm.today().canUndoReset)

        vm.undoReset() // too late: nothing happens
        advanceUntilIdle()
        assertEquals(EventTypes.RELAPSED, store.all().last().type)
    }

    @Test
    fun aResetCanBeDatedEarlierThanNow() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(10.days)
        vm.refreshClock()
        val earlier = Instant.fromEpochMilliseconds(now.toEpochMilliseconds() - 3.hours.inWholeMilliseconds)

        assertNull(vm.reset(earlier))
        advanceUntilIdle()

        assertEquals(0, vm.today().days)
        assertEquals(3, vm.today().hours)
        assertEquals(earlier, vm.today().streakStartedAt)
        assertEquals(earlier, store.all().last().occurredAt)
    }

    @Test
    fun aResetCannotPrecedeTheStreakOrReachTheFuture() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(2.days)
        vm.refreshClock()
        val before = store.all().size

        assertEquals(TimeProblem.TOO_EARLY, vm.reset(Timestamps.parse("2026-09-20T00:00:00.000Z")))
        assertEquals(TimeProblem.IN_FUTURE, vm.reset(Instant.fromEpochMilliseconds(now.toEpochMilliseconds() + 60_000)))
        advanceUntilIdle()

        assertEquals(before, store.all().size)
        assertFalse(vm.today().canUndoReset)
    }

    // ---- Urges -----------------------------------------------------------------------------

    @Test
    fun aHeldUrgeIsLoggedAndTheCounterKeepsGoing() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(5.days)
        vm.refreshClock()

        assertNull(vm.logUrge(draft(strength = 4, triggers = listOf("late_night"), note = "  Phone was in bed  ")))
        advanceUntilIdle()

        assertEquals(5, vm.today().days)
        assertFalse(vm.today().canUndoReset)
        assertEquals(listOf(EventTypes.HABIT_CREATED, EventTypes.STREAK_STARTED, EventTypes.URGE_LOGGED), store.all().map { it.type })
        val urges = vm.ready().urges
        assertTrue(urges.hasAny)
        assertEquals(1, urges.total)
        assertEquals(1, urges.held)
        assertEquals("Strength 4 · Late night", urges.recent.single().detail)
    }

    @Test
    fun aRelapsedUrgeRestartsTheCounterAndUndoTakesBackBothEvents() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(10.days)
        vm.refreshClock()

        vm.logUrge(draft(strength = 5, triggers = listOf("stressed"), outcome = UrgeOutcome.RELAPSED))
        advanceTimeBy(1_000)

        assertEquals(0, vm.today().days)
        assertEquals(10, vm.today().bestDays)
        assertTrue(vm.today().canUndoReset)
        assertEquals(1, vm.ready().urges.total)
        assertFalse(vm.ready().urges.recent.single().held)

        vm.undoReset()
        advanceUntilIdle()

        assertEquals(10, vm.today().days)
        assertFalse(vm.today().canUndoReset)
        assertFalse(vm.ready().urges.hasAny)
        assertEquals(
            listOf(
                EventTypes.HABIT_CREATED, EventTypes.STREAK_STARTED, EventTypes.URGE_LOGGED, EventTypes.RELAPSED,
                EventTypes.EVENT_RETRACTED, EventTypes.EVENT_RETRACTED,
            ),
            store.all().map { it.type },
        )
    }

    @Test
    fun aRelapsedUrgeCanBeDatedEarlier() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(4.days)
        vm.refreshClock()
        val earlier = Instant.fromEpochMilliseconds(now.toEpochMilliseconds() - 2.hours.inWholeMilliseconds)

        assertNull(vm.logUrge(draft(outcome = UrgeOutcome.RELAPSED), earlier))
        advanceUntilIdle()

        assertEquals(2, vm.today().hours)
        assertEquals(earlier, vm.today().streakStartedAt)
    }

    @Test
    fun aRelapsedUrgeBeforeTheStreakIsRefusedAndNothingIsWritten() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(1.days)
        vm.refreshClock()
        val before = store.all().size

        assertEquals(
            TimeProblem.TOO_EARLY,
            vm.logUrge(draft(outcome = UrgeOutcome.RELAPSED), Timestamps.parse("2026-09-01T00:00:00.000Z")),
        )
        advanceUntilIdle()
        assertEquals(before, store.all().size)
    }

    @Test
    fun urgePatternsCountTimeOfDayAndTriggers() = runTest(dispatcher) {
        val vm = startedViewModel()
        assertFalse(vm.ready().urges.hasAny)

        vm.logUrge(draft(strength = 4, triggers = listOf("stressed", "phone_in_bed"))) // 21:40, evening
        advance(3.hours)
        vm.refreshClock()
        vm.logUrge(draft(strength = 2, triggers = listOf("late_night", "stressed"))) // 00:40, night
        advanceUntilIdle()

        val urges = vm.ready().urges
        assertEquals(2, urges.total)
        assertEquals(2, urges.held)
        assertEquals(listOf(0, 0, 1, 1), urges.byTimeOfDay)
        assertEquals(listOf("Stressed" to 2, "Late night" to 1, "Phone in bed" to 1), urges.topTriggers)
        assertEquals(listOf("Today · 00:40", "Yesterday · 21:40"), urges.recent.map { it.whenText })
        assertEquals("Strength 4 · Stressed, Phone in bed", urges.recent[1].detail)
    }

    @Test
    fun urgesOlderThanThirtyDaysLeaveThePatternsButStayInRecent() = runTest(dispatcher) {
        val vm = startedViewModel()
        vm.logUrge(draft(triggers = listOf("bored")))
        advance(31.days)
        vm.refreshClock()
        advanceUntilIdle()

        val urges = vm.ready().urges
        assertEquals(0, urges.total)
        assertTrue(urges.hasAny)
        assertEquals(1, urges.recent.size)
    }

    // ---- Calendar --------------------------------------------------------------------------

    @Test
    fun theCalendarMovesBetweenMonthsAndShowsADay() = runTest(dispatcher) {
        val vm = startedViewModel() // Sep 29 21:40
        advance(20.days) // Oct 19 21:40
        vm.refreshClock()
        vm.reset()
        advance(28.days) // Nov 16 21:40
        vm.refreshClock()
        advanceUntilIdle()

        val november = vm.ready().progress
        assertEquals("November 2026", november.monthTitle)
        assertEquals("16 of 16 days held so far", november.monthSummary)
        assertTrue(november.canGoBack)
        assertFalse(november.canGoForward)
        assertEquals(28, november.currentDays)
        assertEquals(28, november.bestDays) // the current streak has passed the 20-day one
        assertNull(november.dayCard)

        vm.showMonth(november.previousYear, november.previousMonth)
        advanceUntilIdle()
        val october = vm.ready().progress
        assertEquals("October 2026", october.monthTitle)
        assertEquals("30 of 31 days held · 1 relapse", october.monthSummary)

        vm.selectDay(LocalDate(2026, 10, 19))
        advanceUntilIdle()
        assertEquals("Relapsed. The wall came down after 20 days.", vm.ready().progress.dayCard?.headline)
        assertEquals("Mon 19 October", vm.ready().progress.dayCard?.title)

        vm.selectDay(LocalDate(2026, 10, 25))
        advanceUntilIdle()
        assertEquals("Held. Day 7 of your current streak.", vm.ready().progress.dayCard?.headline)

        vm.selectDay(null)
        advanceUntilIdle()
        assertNull(vm.ready().progress.dayCard)
    }

    @Test
    fun theCalendarStaysWithinTheStreaksHistory() = runTest(dispatcher) {
        val vm = startedViewModel() // Sep 29
        advance(50.days) // Nov 18
        vm.refreshClock()

        vm.showMonth(2026, 7) // before the first stone
        advanceUntilIdle()
        assertEquals("September 2026", vm.ready().progress.monthTitle)
        assertFalse(vm.ready().progress.canGoBack)

        vm.showMonth(2027, 3) // in the future
        advanceUntilIdle()
        assertEquals("November 2026", vm.ready().progress.monthTitle)
    }

    @Test
    fun changingMonthClearsTheSelectedDay() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(40.days)
        vm.refreshClock()
        vm.selectDay(LocalDate(2026, 11, 2))
        advanceUntilIdle()
        assertEquals(LocalDate(2026, 11, 2), vm.ready().progress.selectedDate)

        vm.showMonth(2026, 10)
        advanceUntilIdle()
        assertNull(vm.ready().progress.selectedDate)
    }

    @Test
    fun milestonesFollowTheCurrentStreak() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(47.days)
        vm.refreshClock()
        advanceUntilIdle()

        val rows = vm.ready().progress.milestones
        assertEquals(19, rows.size)
        assertEquals(5, rows.count { it.status == MilestoneStatus.REACHED }) // through Wall (30)
        val next = rows.single { it.status == MilestoneStatus.NEXT }
        assertEquals("Arch", next.name)
        assertEquals(13, next.daysToGo)
        assertEquals(17f / 30f, next.progress, 0.001f)
        assertEquals("3,650 days", rows.last().daysText)
    }

    // ---- Milestone cards ---------------------------------------------------------------------

    @Test
    fun aMilestoneCardAppearsOnceAndStaysGoneAfterItIsDismissed() = runTest(dispatcher) {
        val vm = startedViewModel()
        assertNull(vm.today().milestoneMoment)

        advance(1.days)
        vm.refreshClock()
        advanceUntilIdle()
        assertEquals("First stone", vm.today().milestoneMoment?.name)

        vm.dismissMilestone()
        advanceUntilIdle()
        assertNull(vm.today().milestoneMoment)

        advance(2.days) // day 3: Footing
        vm.refreshClock()
        advanceUntilIdle()
        val footing = vm.today().milestoneMoment
        assertEquals("Footing", footing?.name)
        assertEquals(listOf("footing"), footing?.coveredIds)
    }

    @Test
    fun theSameMilestoneShowsAgainAfterAResetButNotAfterUndo() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(1.days + 1.hours)
        vm.refreshClock()
        advanceUntilIdle()
        vm.dismissMilestone()

        vm.reset()
        advance(1.days + 1.hours)
        vm.refreshClock()
        advanceTimeBy(100) // stays inside the 10-second Undo window
        assertEquals("First stone", vm.today().milestoneMoment?.name) // a new streak, a new card
        vm.dismissMilestone()

        vm.undoReset() // the old streak is back, and its card was already seen
        advanceTimeBy(100)
        assertNull(vm.today().milestoneMoment)
    }

    @Test
    fun severalUnseenMilestonesShareOneCard() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(8.days)
        vm.refreshClock()
        advanceUntilIdle()

        val card = vm.today().milestoneMoment!!
        assertEquals("Foundation", card.name)
        assertEquals(3, card.coveredIds.size)
        vm.dismissMilestone()
        advanceUntilIdle()
        assertNull(vm.today().milestoneMoment)
    }

    // ---- Reasons and corrections -------------------------------------------------------------

    @Test
    fun reasonsCanBeChangedLaterAndTheLatestWins() = runTest(dispatcher) {
        val vm = startedViewModel(onboarding(reasons = listOf(Reason(preset = "focus"))))
        advance(1.minutes) // later edits happen later, so "the latest wins" is unambiguous
        vm.setReasons(listOf(Reason(preset = "trust_myself"), Reason(text = "My daughter")))
        advanceUntilIdle()

        assertEquals(listOf("Trust myself again.", "My daughter"), vm.ready().reasons)
        advance(1.minutes)
        vm.setReasons(emptyList())
        advanceUntilIdle()
        assertEquals(emptyList(), vm.ready().reasons)
    }

    @Test
    fun theStartAndEachResetCanBeEdited() = runTest(dispatcher) {
        val vm = startedViewModel() // Sep 29 21:40
        advance(10.days)
        vm.refreshClock()
        vm.reset() // Oct 9 21:40
        advance(10.days)
        vm.refreshClock()
        advanceUntilIdle()

        assertEquals(listOf("Start", "Reset 1"), vm.ready().markers.map { it.title })
        assertEquals("Tue 29 Sep 2026, 21:40", vm.ready().markers[0].whenText)
        val resetId = vm.ready().markers[1].id

        val moved = Timestamps.parse("2026-10-11T08:00:00.000Z")
        assertNull(vm.editTime(resetId, moved))
        advanceUntilIdle()

        assertEquals(moved, vm.today().streakStartedAt)
        assertEquals(moved, vm.ready().markers[1].at)
        assertEquals(1, vm.ready().markers.count { it.title == "Reset 1" })
    }

    @Test
    fun editingATimeIsRefusedWhenItBreaksTheOrder() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(10.days)
        vm.refreshClock()
        vm.reset()
        advanceUntilIdle()
        val startId = vm.ready().markers[0].id
        val resetId = vm.ready().markers[1].id
        val before = store.all().size

        assertEquals(TimeProblem.TOO_LATE, vm.editTime(startId, now))
        assertEquals(TimeProblem.TOO_EARLY, vm.editTime(resetId, Timestamps.parse("2026-09-01T00:00:00.000Z")))
        assertEquals(TimeProblem.IN_FUTURE, vm.editTime(resetId, Instant.fromEpochMilliseconds(now.toEpochMilliseconds() + 1_000)))
        assertEquals(TimeProblem.NOT_FOUND, vm.editTime("missing", now))
        advanceUntilIdle()
        assertEquals(before, store.all().size)
    }

    // ---- Settings --------------------------------------------------------------------------

    @Test
    fun themeAndAppLockAreRememberedOnThisDevice() = runTest(dispatcher) {
        val vm = startedViewModel()
        assertEquals(ThemeMode.SYSTEM, vm.settings.value.themeMode)

        vm.setThemeMode(ThemeMode.DARK)
        vm.setAppLock(true)
        assertEquals(ThemeMode.DARK, vm.settings.value.themeMode)
        assertTrue(vm.settings.value.appLockEnabled)

        val reopened = viewModel()
        advanceUntilIdle()
        assertEquals(ThemeMode.DARK, reopened.settings.value.themeMode)
        assertTrue(reopened.settings.value.appLockEnabled)

        vm.setAppLock(false)
        assertFalse(vm.settings.value.appLockEnabled)
    }

    // ---- Backup ----------------------------------------------------------------------------

    @Test
    fun anExportRestoresOnAnotherPhone() = runTest(dispatcher) {
        val vm = startedViewModel(onboarding(reasons = listOf(Reason(preset = "values"))))
        advance(12.days)
        vm.refreshClock()
        vm.logUrge(draft(triggers = listOf("tired")))
        advanceUntilIdle()

        val exported = vm.exportBackup("correct horse battery")
        assertEquals("anoiko-backup-2026-10-11.anoiko", exported.fileName)

        val otherStore = InMemoryEventStore()
        val other = viewModel(otherStore, SettingsStore(InMemoryKeyValueStore()))
        advanceUntilIdle()
        assertEquals(AppState.Onboarding, other.state.value)

        val outcome = assertIs<ImportOutcome.Imported>(other.importBackup(exported.bytes, "correct horse battery", ImportMode.MERGE))
        advanceUntilIdle()

        assertEquals(4, outcome.added)
        assertEquals(12, other.today().days)
        assertEquals(listOf("Live by my values."), other.ready().reasons)
        assertEquals(1, other.ready().urges.total)
        assertEquals(store.all().map { it.id }.toSet(), otherStore.all().map { it.id }.toSet())
    }

    @Test
    fun aWrongPassphraseLeavesEverythingAsItWas() = runTest(dispatcher) {
        val vm = startedViewModel()
        val exported = vm.exportBackup("correct horse battery")
        val before = store.all()

        val outcome = vm.importBackup(exported.bytes, "wrong passphrase", ImportMode.REPLACE)
        advanceUntilIdle()

        assertEquals(ImportOutcome.Failed(ImportFailure.DECRYPT_FAILED), outcome)
        assertEquals(before, store.all())
        assertIs<AppState.Ready>(vm.state.value)
    }

    @Test
    fun aRestoreStartedFromTheScreenFinishesAndReportsIt() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(5.days)
        vm.refreshClock()
        val exported = vm.exportBackup("correct horse battery")
        vm.reset()
        advanceUntilIdle()

        vm.backupPicked(exported.bytes, exported.fileName)
        vm.startRestore("correct horse battery", ImportMode.REPLACE)
        assertTrue(vm.restore.value.busy)
        advanceUntilIdle() // no screen is collecting: the restore still completes

        assertFalse(vm.restore.value.busy)
        assertTrue(vm.restore.value.done != null)
        assertEquals(5, vm.today().days)

        vm.endRestore()
        assertEquals(RestoreState(), vm.restore.value)
    }

    @Test
    fun aWrongPassphraseKeepsThePickedFileForAnotherTry() = runTest(dispatcher) {
        val vm = startedViewModel()
        val exported = vm.exportBackup("correct horse battery")

        vm.backupPicked(exported.bytes, exported.fileName)
        vm.startRestore("wrong passphrase", ImportMode.MERGE)
        advanceUntilIdle()

        assertTrue(vm.restore.value.error != null)
        assertTrue(vm.restore.value.file != null)
        assertFalse(vm.restore.value.busy)
    }

    @Test
    fun aHeldExportIsHandedOverOnce() = runTest(dispatcher) {
        val vm = startedViewModel()
        val exported = vm.exportBackup("correct horse battery")

        vm.holdExport(exported)

        assertTrue(vm.takeExport() === exported)
        assertNull(vm.takeExport())
    }

    @Test
    fun mergingTheSameFileTwiceChangesNothing() = runTest(dispatcher) {
        val vm = startedViewModel()
        val exported = vm.exportBackup("correct horse battery")

        val outcome = assertIs<ImportOutcome.Imported>(vm.importBackup(exported.bytes, "correct horse battery", ImportMode.MERGE))
        advanceUntilIdle()

        assertEquals(0, outcome.added)
        assertEquals(2, store.all().size)
    }

    @Test
    fun replaceSwapsTheLogForTheFilesLog() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(5.days)
        vm.refreshClock()
        val exported = vm.exportBackup("correct horse battery") // 5 days in
        vm.reset() // after the export
        advanceUntilIdle()
        assertEquals(0, vm.today().days)

        assertIs<ImportOutcome.Imported>(vm.importBackup(exported.bytes, "correct horse battery", ImportMode.REPLACE))
        advanceUntilIdle()

        assertEquals(5, vm.today().days)
        assertFalse(store.all().any { it.type == EventTypes.RELAPSED })
        assertFalse(vm.today().canUndoReset)
    }

    @Test
    fun passphrasesAreCheckedByTheCoreRules() = runTest(dispatcher) {
        val vm = viewModel()
        assertEquals(PassphraseProblem.TOO_SHORT, vm.checkPassphrase("short", "short"))
        assertEquals(PassphraseProblem.MISMATCH, vm.checkPassphrase("long enough", "long enougH"))
        assertNull(vm.checkPassphrase("long enough", "long enough"))
    }

    // ---- Delete everything -------------------------------------------------------------------

    @Test
    fun deleteEverythingErasesTheLogAndTheSettingsAndStartsAgain() = runTest(dispatcher) {
        val vm = startedViewModel(onboarding(appLock = true, reasons = listOf(Reason(preset = "sleep"))))
        vm.setThemeMode(ThemeMode.LIGHT)
        advance(2.days)
        vm.refreshClock()
        vm.dismissMilestone()
        vm.reset()
        advanceUntilIdle()

        vm.deleteEverything()
        advanceUntilIdle()

        assertEquals(AppState.Onboarding, vm.state.value)
        assertEquals(emptyList(), store.all())
        assertFalse(vm.hasData)
        assertEquals(ThemeMode.SYSTEM, vm.settings.value.themeMode)
        assertFalse(vm.settings.value.appLockEnabled)
        assertNull(kv.getString("theme"))
        assertNull(kv.getString("appLock"))
        assertNull(kv.getString("seenMilestones"))
        assertFalse(vm.state.value is AppState.Ready)

        // And it can be set up again from scratch.
        vm.completeOnboarding(onboarding())
        advanceUntilIdle()
        assertEquals(0, vm.today().days)
        assertEquals(2, store.all().size)
    }

    @Test
    fun deleteEverythingAlsoErasesTheInstallId() = runTest(dispatcher) {
        val vm = startedViewModel()
        advanceUntilIdle()
        val before = store.all().map { it.deviceId }.toSet().single()
        assertEquals(before, idStore.getString("deviceId"))

        vm.deleteEverything()
        advanceUntilIdle()
        assertNull(idStore.getString("deviceId"))

        // A fresh start gets a new id, the same one for every new event.
        vm.completeOnboarding(onboarding())
        vm.reset()
        advanceUntilIdle()
        val after = store.all().map { it.deviceId }.toSet().single()
        assertTrue(after.isNotEmpty() && after != before)
    }

    @Test
    fun aBackupFromBeforeDeletingEverythingStillRestores() = runTest(dispatcher) {
        val vm = startedViewModel()
        advanceUntilIdle()
        val original = store.all()
        val file = vm.exportBackup("a long passphrase")

        vm.deleteEverything()
        advanceUntilIdle()
        assertIs<ImportOutcome.Imported>(vm.importBackup(file.bytes, "a long passphrase", ImportMode.REPLACE))
        advanceUntilIdle()
        assertEquals(original, store.all())
        assertIs<AppState.Ready>(vm.state.value)
    }

    @Test
    fun deleteEverythingStopsThePendingUndo() = runTest(dispatcher) {
        val vm = startedViewModel()
        vm.reset()
        vm.deleteEverything()
        advanceUntilIdle()
        vm.undoReset() // nothing to undo, and nothing comes back
        advanceUntilIdle()
        assertEquals(emptyList(), store.all())
        assertEquals(AppState.Onboarding, vm.state.value)
    }

    @Test
    fun writesLandInTheOrderTheyWereMade() = runTest(dispatcher) {
        val vm = startedViewModel()
        vm.logUrge(draft(outcome = UrgeOutcome.RELAPSED))
        vm.undoReset()
        vm.deleteEverything()
        vm.completeOnboarding(onboarding(HabitKind.ALCOHOL))
        advanceUntilIdle()

        // The clear came after the undo and before the new onboarding, so only the new events remain.
        assertEquals(listOf(EventTypes.HABIT_CREATED, EventTypes.STREAK_STARTED), store.all().map { it.type })
    }
}
