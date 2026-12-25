// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.withResumed
import app.anoiko.core.ThemeMode
import app.anoiko.core.UrgeOutcome
import app.anoiko.core.backup.ImportOutcome
import app.anoiko.ui.Labels
import app.anoiko.ui.UrgeDraft
import app.anoiko.ui.screens.ResetSheet
import app.anoiko.ui.components.BottomNav
import app.anoiko.ui.components.QuietButton
import app.anoiko.ui.components.Tab
import app.anoiko.ui.components.WallMemory
import app.anoiko.ui.screens.EditReasonsScreen
import app.anoiko.ui.screens.EditTimesScreen
import app.anoiko.ui.screens.ExportScreen
import app.anoiko.ui.screens.ImportScreen
import app.anoiko.ui.screens.LockScreen
import app.anoiko.ui.screens.LogUrgeScreen
import app.anoiko.ui.screens.OnboardingFlow
import app.anoiko.ui.screens.PrivacyPolicyScreen
import app.anoiko.ui.screens.ProgressScreen
import app.anoiko.ui.screens.SettingsScreen
import app.anoiko.ui.screens.SteadyScreen
import app.anoiko.ui.screens.TodayScreen
import app.anoiko.ui.screens.UrgesScreen
import app.anoiko.ui.theme.Anoiko
import app.anoiko.ui.theme.AnoikoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Instant

class MainActivity : FragmentActivity() {
    private lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container = (application as AnoikoApplication).container
        val authenticator = Authenticator(this)
        setContent {
            val vm: AnoikoViewModel = viewModel(factory = AnoikoViewModel.factory(container))
            AnoikoRoot(vm, container, authenticator, this)
        }
    }

    override fun onStop() {
        super.onStop()
        // A screen rotation also stops the activity; it must not lock the app.
        if (!isChangingConfigurations) container.appLock.onBackground()
    }
}

/** Theme, system bars and the privacy of the recent-apps preview; everything else is [AnoikoApp]. */
@Composable
private fun AnoikoRoot(vm: AnoikoViewModel, container: AppContainer, authenticator: Authenticator, activity: FragmentActivity) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    // Steady is always Night, whatever the theme, so the bars have to follow it too.
    var forceNight by remember { mutableStateOf(false) }
    SystemBars(dark = dark || forceNight)

    LaunchedEffect(settings.appLockEnabled) { RecentsPrivacy.apply(activity, hidden = settings.appLockEnabled) }

    AnoikoTheme(dark = dark) {
        AnoikoApp(vm, container, authenticator, onSetUpScreenLock = { openScreenLockSetup(activity) }, onForceNight = { forceNight = it })
    }
}

@Composable
private fun AnoikoApp(
    vm: AnoikoViewModel,
    container: AppContainer,
    authenticator: Authenticator,
    onSetUpScreenLock: () -> Unit,
    onForceNight: (Boolean) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val locked by container.appLock.locked.collectAsStateWithLifecycle()
    var restoring by rememberSaveable { mutableStateOf(false) }
    val lockNotice by container.appLock.notice.collectAsStateWithLifecycle()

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

    // Turning the lock off must unlock at once; a deleted-everything phone has no lock at all.
    LaunchedEffect(settings.appLockEnabled) { container.appLock.onSettingChanged() }

    val lockShowing = locked && settings.appLockEnabled
    val unlock = {
        authenticator.authenticate("Unlock Anoiko") { ok ->
            if (ok) container.appLock.unlock() else container.appLock.onUnlockFailed()
        }
    }
    LaunchedEffect(lockShowing) {
        if (lockShowing) {
            lifecycleOwner.lifecycle.withResumed { unlock() }
            // Back from setting up a missing screen lock: ask right away.
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (container.appLock.recheckScreenLock()) unlock()
            }
        }
    }

    // The lock screen takes the app's place. This keeps the tab, the open screen and half-filled forms
    // for after the unlock.
    val appScreens = rememberSaveableStateHolder()
    if (lockShowing) {
        LockScreen(
            message = if (lockNotice == LockNotice.TRY_AGAIN) "Couldn't unlock. Try again." else null,
            screenLockMissing = lockNotice == LockNotice.NO_SCREEN_LOCK,
            onUnlock = { unlock() },
            onSetUpScreenLock = onSetUpScreenLock,
        )
    } else {
        appScreens.SaveableStateProvider("app") {
            when {
                restoring -> RestoreHost(vm, container, hasLocalData = vm.hasData, onClose = { restoring = false })
                else -> when (val s = state) {
                    AppState.Loading -> Box(Modifier.fillMaxSize().background(Anoiko.colors.background))
                    AppState.Onboarding -> OnboardingHost(vm, authenticator, onRestore = { restoring = true })
                    is AppState.Ready -> MainFlow(s, vm, container, authenticator, onForceNight)
                }
            }
        }
    }
}

@Composable
private fun OnboardingHost(vm: AnoikoViewModel, authenticator: Authenticator, onRestore: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = step > 0) { step -= 1 }
    OnboardingFlow(
        step = step,
        onStepChange = { step = it },
        lockAvailable = remember { authenticator.isAvailable() },
        onRestore = onRestore,
        onComplete = vm::completeOnboarding,
    )
}

/** Full-screen screens that sit above the tabs. */
private enum class Overlay(val parent: Overlay?) {
    NONE(null),
    STEADY(null),
    LOG_URGE(null),
    SETTINGS(null),
    EDIT_TIMES(SETTINGS),
    EDIT_REASONS(SETTINGS),
    EXPORT(SETTINGS),
    IMPORT(SETTINGS),
    PRIVACY_POLICY(SETTINGS),
}

/**
 * Which tab and overlay are showing lives here, in the Android layer, so the shared screens stay
 * stateless. Back closes an overlay (to Settings from the screens opened there), then returns to Today.
 */
@Composable
private fun MainFlow(
    s: AppState.Ready,
    vm: AnoikoViewModel,
    container: AppContainer,
    authenticator: Authenticator,
    onForceNight: (Boolean) -> Unit,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var overlay by rememberSaveable { mutableStateOf(Overlay.NONE) }
    // "Log what led to it" opens Log an urge already set to "I relapsed", at the time chosen on the reset sheet.
    var logRelapsed by rememberSaveable { mutableStateOf(false) }
    var logAtMillis by rememberSaveable { mutableLongStateOf(NO_TIME) }
    var resetConfirmed by rememberSaveable { mutableStateOf(false) }
    // The wall remembers what it last showed while a screen covers it, so a relapse logged from the urge form still brings it down.
    val wallMemory = remember { WallMemory() }
    var pendingDraft by remember { mutableStateOf<UrgeDraft?>(null) }
    var timeError by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = overlay != Overlay.NONE) { overlay = overlay.parent ?: Overlay.NONE }
    BackHandler(enabled = overlay == Overlay.NONE && tab != Tab.TODAY) { tab = Tab.TODAY }

    DisposableEffect(overlay == Overlay.STEADY) {
        onForceNight(overlay == Overlay.STEADY)
        onDispose { onForceNight(false) }
    }

    fun openLog(relapsed: Boolean, at: Instant?, confirmedReset: Boolean = false) {
        resetConfirmed = confirmedReset
        logRelapsed = relapsed
        logAtMillis = at?.toEpochMilliseconds() ?: NO_TIME
        overlay = Overlay.LOG_URGE
    }

    when (overlay) {
        Overlay.STEADY -> SteadyScreen(
            reasons = s.reasons,
            onPassed = { openLog(relapsed = false, at = null) },
            onClose = { overlay = Overlay.NONE },
        )
        Overlay.LOG_URGE -> {
            val chosenAt = logAtMillis.takeIf { it != NO_TIME }?.let { Instant.fromEpochMilliseconds(it) }

            /** Saves the urge; if the chosen time no longer fits, logs it as happening now instead of losing it. */
            fun save(draft: UrgeDraft, at: Instant?) {
                if (vm.logUrge(draft, at) != null) vm.logUrge(draft.copy(at = null), null)
                // A relapse restarts the counter, so show Today, where Undo is offered.
                if (draft.outcome == UrgeOutcome.RELAPSED) tab = Tab.TODAY
                resetConfirmed = false
                overlay = Overlay.NONE
            }

            LogUrgeScreen(
                streakStartedAt = s.today.streakStartedAt,
                initiallyRelapsed = logRelapsed,
                onSave = { draft ->
                    when (LogUrgeRouting.onSave(resetConfirmed, draft.outcome)) {
                        SaveRoute.SAVE_AS_RELAPSE -> save(draft, chosenAt ?: draft.at)
                        SaveRoute.RESET_THEN_SAVE -> { vm.reset(chosenAt); tab = Tab.TODAY; save(draft, draft.at) }
                        SaveRoute.ASK_BEFORE_RESET -> pendingDraft = draft
                        SaveRoute.SAVE -> save(draft, draft.at)
                    }
                },
                onClose = {
                    // Closing the form after "Begin again" still begins the new course.
                    if (LogUrgeRouting.closingBeginsTheCourse(resetConfirmed)) { vm.reset(chosenAt); tab = Tab.TODAY }
                    resetConfirmed = false
                    overlay = Overlay.NONE
                },
            )
            pendingDraft?.let { draft ->
                ResetSheet(
                    bestDays = maxOf(s.today.bestDays, s.today.days),
                    streakStartedAt = s.today.streakStartedAt,
                    offerLogging = false, // they are logging it right now
                    onConfirm = { at, _ -> pendingDraft = null; save(draft, at ?: draft.at) },
                    onDismiss = { pendingDraft = null },
                )
            }
        }
        Overlay.SETTINGS -> SettingsScreen(
            state = settings,
            lockAvailable = remember { authenticator.isAvailable() },
            reasonsCount = s.reasonList.size,
            versionName = container.versionName,
            onBack = { overlay = Overlay.NONE },
            onAppLock = { enabled ->
                if (enabled) {
                    authenticator.authenticate("Turn on app lock") { ok -> if (ok) vm.setAppLock(true) }
                } else {
                    vm.setAppLock(false)
                }
            },
            onTheme = vm::setThemeMode,
            onEditTimes = { timeError = null; overlay = Overlay.EDIT_TIMES },
            onEditReasons = { overlay = Overlay.EDIT_REASONS },
            onExport = { overlay = Overlay.EXPORT },
            onImport = { overlay = Overlay.IMPORT },
            onPrivacyPolicy = { overlay = Overlay.PRIVACY_POLICY },
            onDeleteEverything = vm::deleteEverything,
        )
        Overlay.PRIVACY_POLICY -> PrivacyPolicyScreen(
            markdown = remember { container.privacyPolicy() },
            onBack = { overlay = Overlay.SETTINGS },
        )
        Overlay.EDIT_TIMES -> EditTimesScreen(
            rows = s.markers,
            error = timeError,
            onEdit = { id, at -> timeError = vm.editTime(id, at)?.let(Labels::timeProblem) },
            onBack = { overlay = Overlay.SETTINGS },
        )
        Overlay.EDIT_REASONS -> EditReasonsScreen(
            initial = s.reasonList,
            onSave = { vm.setReasons(it); overlay = Overlay.SETTINGS },
            onBack = { overlay = Overlay.SETTINGS },
        )
        Overlay.EXPORT -> ExportHost(vm, container, onBack = { overlay = Overlay.SETTINGS }, onSaved = { overlay = Overlay.SETTINGS })
        Overlay.IMPORT -> RestoreHost(vm, container, hasLocalData = true, onClose = { overlay = Overlay.SETTINGS })
        Overlay.NONE -> Column(Modifier.fillMaxSize().background(Anoiko.colors.background)) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    Tab.TODAY -> TodayScreen(
                        state = s.today,
                        onUrge = { overlay = Overlay.STEADY },
                        onReset = { at, log -> if (log) openLog(relapsed = true, at = at, confirmedReset = true) else vm.reset(at) },
                        onUndoReset = vm::undoReset,
                        onSettings = { overlay = Overlay.SETTINGS },
                        onDismissMilestone = vm::dismissMilestone,
                        wallMemory = wallMemory,
                    )
                    Tab.URGES -> UrgesScreen(state = s.urges, onLog = { openLog(relapsed = false, at = null) })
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

private const val NO_TIME = -1L

/** Export: asks for a passphrase, builds the encrypted file, then lets Android's picker choose where it goes. */
@Composable
private fun ExportHost(vm: AnoikoViewModel, container: AppContainer, onBack: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<ExportedBackup?>(null) }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val backup = pending
        pending = null
        busy = false
        if (uri != null && backup != null) {
            if (BackupFiles.write(context.contentResolver, uri, backup.bytes)) {
                Toast.makeText(context, "Backup saved.", Toast.LENGTH_SHORT).show()
                onSaved()
            } else {
                error = "Couldn't save the file. Try another location."
            }
        }
    }

    ExportScreen(
        check = vm::checkPassphrase,
        busy = busy,
        error = error,
        onCreate = { passphrase ->
            busy = true
            error = null
            scope.launch {
                runCatching { vm.exportBackup(passphrase) }
                    .onSuccess {
                        pending = it
                        saver.launch(it.fileName)
                    }
                    .onFailure {
                        busy = false
                        error = "Couldn't create the backup. Try again."
                    }
            }
        },
        onBack = onBack,
    )
}

/**
 * Restore: opens Android's file picker, then asks for the passphrase. Used from Settings and from
 * the Welcome screen. On the Welcome screen there is nothing to merge into, so it just restores.
 */
@Composable
private fun RestoreHost(vm: AnoikoViewModel, container: AppContainer, hasLocalData: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var file by remember { mutableStateOf<ByteArray?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf<String?>(null) }
    var launched by rememberSaveable { mutableStateOf(false) }

    BackHandler { onClose() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            onClose()
        } else {
            val bytes = BackupFiles.read(context.contentResolver, uri)
            fileName = BackupFiles.displayName(context.contentResolver, uri)
            if (bytes == null) error = Labels.importFailure(app.anoiko.core.backup.ImportFailure.NOT_A_BACKUP) else file = bytes
        }
    }
    LaunchedEffect(Unit) {
        if (!launched) {
            launched = true
            picker.launch(arrayOf("*/*"))
        }
    }

    val bytes = file
    if (bytes == null && error == null) {
        Column(
            Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Text("Choose your backup file…", style = Anoiko.type.body, color = Anoiko.colors.muted)
            QuietButton("Cancel", onClose)
        }
    } else {
        ImportScreen(
            fileName = fileName,
            hasLocalData = hasLocalData,
            busy = busy,
            error = error,
            done = done,
            onRestore = { passphrase, mode ->
                if (bytes != null) {
                    busy = true
                    error = null
                    scope.launch {
                        when (val outcome = vm.importBackup(bytes, passphrase, mode)) {
                            is ImportOutcome.Imported -> done = Labels.importDone(outcome.added, outcome.skipped)
                            is ImportOutcome.Failed -> error = Labels.importFailure(outcome.reason)
                        }
                        busy = false
                    }
                } else {
                    onClose()
                }
            },
            onFinish = onClose,
            onBack = onClose,
        )
    }
}

/** Light or dark status and navigation bar icons to match the screen behind them. */
@Composable
private fun SystemBars(dark: Boolean) {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }
}
