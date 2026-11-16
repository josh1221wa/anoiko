// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.anoiko.core.UrgeOutcome
import app.anoiko.ui.components.BottomNav
import app.anoiko.ui.components.Tab
import app.anoiko.ui.screens.LogUrgeScreen
import app.anoiko.ui.screens.OnboardingFlow
import app.anoiko.ui.screens.ProgressScreen
import app.anoiko.ui.screens.SteadyScreen
import app.anoiko.ui.screens.TodayScreen
import app.anoiko.ui.screens.UrgesScreen
import app.anoiko.ui.theme.Anoiko
import app.anoiko.ui.theme.AnoikoTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AnoikoApplication).container
        setContent {
            AnoikoTheme {
                val vm: AnoikoViewModel = viewModel(factory = AnoikoViewModel.factory(container))
                AnoikoApp(vm)
            }
        }
    }
}

@Composable
private fun AnoikoApp(vm: AnoikoViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()

    // Keep the counter current while the app is visible. Minutes are the finest unit shown.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.refreshClock()
                delay(15_000)
            }
        }
    }

    when (val s = state) {
        AppState.Loading -> Box(Modifier.fillMaxSize().background(Anoiko.colors.background))
        AppState.Onboarding -> OnboardingFlow(onComplete = vm::completeOnboarding)
        is AppState.Ready -> MainFlow(s, vm)
    }
}

/** Full-screen screens that sit above the tabs. */
private enum class Overlay { NONE, STEADY, LOG_URGE }

/**
 * Which tab and overlay are showing lives here, in the Android layer, so the shared screens stay
 * stateless. Back closes an overlay first, then returns to Today.
 */
@Composable
private fun MainFlow(s: AppState.Ready, vm: AnoikoViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var overlay by rememberSaveable { mutableStateOf(Overlay.NONE) }

    BackHandler(enabled = overlay != Overlay.NONE) { overlay = Overlay.NONE }
    BackHandler(enabled = overlay == Overlay.NONE && tab != Tab.TODAY) { tab = Tab.TODAY }

    when (overlay) {
        Overlay.STEADY -> {
            NightSystemBars()
            SteadyScreen(
                reasons = s.reasons,
                onPassed = { overlay = Overlay.LOG_URGE },
                onClose = { overlay = Overlay.NONE },
            )
        }
        Overlay.LOG_URGE -> LogUrgeScreen(
            onSave = { draft ->
                vm.logUrge(draft)
                // A relapse restarts the counter, so show Today, where Undo is offered.
                if (draft.outcome == UrgeOutcome.RELAPSED) tab = Tab.TODAY
                overlay = Overlay.NONE
            },
            onClose = { overlay = Overlay.NONE },
        )
        Overlay.NONE -> Column(Modifier.fillMaxSize().background(Anoiko.colors.background)) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    Tab.TODAY -> TodayScreen(
                        state = s.today,
                        onUrge = { overlay = Overlay.STEADY },
                        onReset = vm::reset,
                        onUndoReset = vm::undoReset,
                    )
                    Tab.URGES -> UrgesScreen(state = s.urges, onLog = { overlay = Overlay.LOG_URGE })
                    Tab.PROGRESS -> ProgressScreen(
                        state = s.progress,
                        onPreviousMonth = { vm.showMonth(s.progress.previousYear, s.progress.previousMonth) },
                        onNextMonth = { vm.showMonth(s.progress.nextYear, s.progress.nextMonth) },
                        onSelectDay = vm::selectDay,
                    )
                }
            }
            BottomNav(selected = tab, onSelect = { tab = it })
        }
    }
}

/** Steady is always Night, so the status and navigation bar icons must be light while it shows. */
@Composable
private fun NightSystemBars() {
    val view = LocalView.current
    val systemDark = isSystemInDarkTheme()
    DisposableEffect(view, systemDark) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = !systemDark
            controller?.isAppearanceLightNavigationBars = !systemDark
        }
    }
}
