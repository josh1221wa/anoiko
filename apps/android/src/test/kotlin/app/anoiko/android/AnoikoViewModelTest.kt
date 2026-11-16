// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import app.anoiko.core.EventTypes
import app.anoiko.core.HabitKind
import app.anoiko.core.InMemoryEventStore
import app.anoiko.core.Timestamps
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

    private fun AnoikoViewModel.today() = assertIs<AppState.Today>(state.value).today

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
        assertIs<AppState.Today>(second.state.value)
    }
}
