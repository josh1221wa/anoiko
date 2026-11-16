// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.anoiko.ui.screens.OnboardingFlow
import app.anoiko.ui.screens.TodayScreen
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
        is AppState.Today -> TodayScreen(
            state = s.today,
            onReset = vm::reset,
            onUndoReset = vm::undoReset,
        )
    }
}
