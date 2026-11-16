// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import app.anoiko.core.EventTypes
import app.anoiko.core.HabitKind
import app.anoiko.core.InMemoryEventStore
import app.anoiko.core.Timestamps
import app.anoiko.core.UrgeOutcome
import app.anoiko.ui.MilestoneStatus
import app.anoiko.ui.UrgeDraft
import kotlinx.coroutines.test.TestScope
import kotlinx.datetime.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class AnoikoViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var now = Timestamps.parse("2026-09-29T21:40:00.000Z")
    private val clock = object : Clock {
        override fun now(): Instant = now
    }
    private val store = InMemoryEventStore()

    private fun viewModel() = AnoikoViewModel(store, "test-device", clock, { TimeZone.UTC }, dispatcher)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun AnoikoViewModel.ready() = assertIs<AppState.Ready>(state.value)

    private fun AnoikoViewModel.today() = ready().today

    private fun advance(duration: Duration) {
        now = Instant.fromEpochMilliseconds(now.toEpochMilliseconds() + duration.inWholeMilliseconds)
    }

    private fun TestScope.startedViewModel(): AnoikoViewModel {
        val vm = viewModel()
        advanceUntilIdle()
        vm.completeOnboarding(HabitKind.PORN, null)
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

    @Test
    fun newUserSeesOnboarding() = runTest(dispatcher) {
        val vm = viewModel()
        assertEquals(AppState.Loading, vm.state.value)
        advanceUntilIdle()
        assertEquals(AppState.Onboarding, vm.state.value)
    }

    @Test
    fun onboardingStartsTheStreak() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.completeOnboarding(HabitKind.OTHER, "Late-night gaming")
        advanceUntilIdle()

        assertEquals(0, vm.today().days)
        assertEquals(listOf(EventTypes.HABIT_CREATED, EventTypes.STREAK_STARTED), store.all().map { it.type })
        assertEquals("First stone", vm.today().nextMilestoneName)
        assertEquals("1 of 1 day held so far", vm.ready().progress.monthSummary)
    }

    @Test
    fun counterFollowsTheClock() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.completeOnboarding(HabitKind.PORN, null)
        advanceUntilIdle()

        now = Instant.fromEpochMilliseconds(now.toEpochMilliseconds() + (47 * 24).hours.inWholeMilliseconds + 6.hours.inWholeMilliseconds + 12.minutes.inWholeMilliseconds)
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
    fun resetThenUndo() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.completeOnboarding(HabitKind.PORN, null)
        advanceUntilIdle()
        now = Instant.fromEpochMilliseconds(now.toEpochMilliseconds() + (10 * 24).hours.inWholeMilliseconds)
        vm.refreshClock()

        vm.reset()
        advanceTimeBy(1_000)
        assertEquals(0, vm.today().days)
        assertEquals(10, vm.today().bestDays)
        assertTrue(vm.today().canUndoReset)

        vm.undoReset()
        advanceUntilIdle()
        assertEquals(10, vm.today().days)
        assertEquals(false, vm.today().canUndoReset)
        assertEquals(
            listOf(EventTypes.HABIT_CREATED, EventTypes.STREAK_STARTED, EventTypes.RELAPSED, EventTypes.EVENT_RETRACTED),
            store.all().map { it.type },
        )
    }

    @Test
    fun undoExpiresAfterTenSeconds() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.completeOnboarding(HabitKind.PORN, null)
        advanceUntilIdle()

        vm.reset()
        advanceTimeBy(AnoikoViewModel.UNDO_WINDOW_MILLIS - 1)
        assertTrue(vm.today().canUndoReset)
        advanceTimeBy(2)
        assertEquals(false, vm.today().canUndoReset)

        vm.undoReset() // too late: nothing happens
        advanceUntilIdle()
        assertEquals(EventTypes.RELAPSED, store.all().last().type)
    }

    @Test
    fun aRestartedAppReadsTheSavedLog() = runTest(dispatcher) {
        val first = viewModel()
        advanceUntilIdle()
        first.completeOnboarding(HabitKind.ALCOHOL, null)
        advanceUntilIdle()

        val second = viewModel()
        advanceUntilIdle()
        assertIs<AppState.Ready>(second.state.value)
    }

    @Test
    fun aHeldUrgeIsLoggedAndTheCounterKeepsGoing() = runTest(dispatcher) {
        val vm = startedViewModel()
        advance(5.days)
        vm.refreshClock()

        vm.logUrge(draft(strength = 4, triggers = listOf("late_night"), note = "  Phone was in bed  "))
        advanceUntilIdle()

        assertEquals(5, vm.today().days)
        assertEquals(false, vm.today().canUndoReset)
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
        assertEquals(false, vm.ready().urges.recent.single().held)

        vm.undoReset()
        advanceUntilIdle()

        assertEquals(10, vm.today().days)
        assertEquals(false, vm.today().canUndoReset)
        assertEquals(false, vm.ready().urges.hasAny)
        assertEquals(
            listOf(
                EventTypes.HABIT_CREATED, EventTypes.STREAK_STARTED, EventTypes.URGE_LOGGED, EventTypes.RELAPSED,
                EventTypes.EVENT_RETRACTED, EventTypes.EVENT_RETRACTED,
            ),
            store.all().map { it.type },
        )
    }

    @Test
    fun urgePatternsCountTimeOfDayAndTriggers() = runTest(dispatcher) {
        val vm = startedViewModel()
        assertEquals(false, vm.ready().urges.hasAny)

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
        assertEquals(false, november.canGoForward)
        assertEquals(28, november.currentDays)
        assertEquals(28, november.bestDays) // the current streak has passed the 20-day one
        assertEquals(null, november.dayCard)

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
        assertEquals(null, vm.ready().progress.dayCard)
    }

    @Test
    fun theCalendarStaysWithinTheStreaksHistory() = runTest(dispatcher) {
        val vm = startedViewModel() // Sep 29
        advance(50.days) // Nov 18
        vm.refreshClock()

        vm.showMonth(2026, 7) // before the first stone
        advanceUntilIdle()
        assertEquals("September 2026", vm.ready().progress.monthTitle)
        assertEquals(false, vm.ready().progress.canGoBack)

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
        assertEquals(null, vm.ready().progress.selectedDate)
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
        assertEquals("Parthenon", rows.last().name)
        assertEquals("3,650 days", rows.last().daysText)
    }
}
