// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import app.anoiko.core.Reason
import app.anoiko.core.ThemeMode
import app.anoiko.ui.Labels
import app.anoiko.ui.MarkerRowUi
import app.anoiko.ui.ReasonSelection
import app.anoiko.ui.SettingsUiState
import app.anoiko.ui.components.DateTimePickerDialog
import app.anoiko.ui.components.Icon
import app.anoiko.ui.components.PrimaryButton
import app.anoiko.ui.components.ReasonsPicker
import app.anoiko.ui.components.RowDivider
import app.anoiko.ui.components.ScreenHeader
import app.anoiko.ui.components.SettingsGroup
import app.anoiko.ui.components.SettingsRow
import app.anoiko.ui.components.SwitchRow
import app.anoiko.ui.theme.Anoiko
import kotlin.time.Clock
import kotlin.time.Instant

/** Settings: lock, theme, the streak's times, reasons, backup and deleting everything, and About. */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    lockAvailable: Boolean,
    reasonsCount: Int,
    versionName: String,
    onBack: () -> Unit,
    onAppLock: (Boolean) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onEditTimes: () -> Unit,
    onEditReasons: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    onDeleteEverything: () -> Unit,
) {
    var choosingTheme by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var showingAbout by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding()) {
        ScreenHeader("Settings", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            SettingsGroup("Privacy") {
                SwitchRow(
                    title = "App lock",
                    checked = state.appLockEnabled,
                    onChange = onAppLock,
                    enabled = lockAvailable || state.appLockEnabled,
                    detail = if (lockAvailable || state.appLockEnabled) {
                        "Fingerprint or PIN on every open. Also hides the recent-apps preview."
                    } else {
                        "Set up a screen lock or fingerprint in your phone's settings first."
                    },
                )
            }
            SettingsGroup("Appearance") {
                SettingsRow("Theme", value = Labels.themeMode(state.themeMode), onClick = { choosingTheme = true })
            }
            SettingsGroup("Your streak") {
                SettingsRow("Edit start or reset times", onClick = onEditTimes)
                RowDivider()
                SettingsRow("Your reasons", value = if (reasonsCount > 0) reasonsCount.toString() else null, onClick = onEditReasons)
            }
            SettingsGroup("Your data") {
                SettingsRow("Export encrypted backup", leading = Icon.DOWNLOAD, onClick = onExport)
                RowDivider()
                SettingsRow("Import a backup", leading = Icon.UPLOAD, onClick = onImport)
                RowDivider()
                SettingsRow("Delete everything", leading = Icon.TRASH, onClick = { confirmingDelete = true })
            }
            SettingsGroup("About") {
                SettingsRow("Open source, free forever", detail = "View the code · version $versionName", leading = Icon.CODE, onClick = { showingAbout = true })
                RowDivider()
                SettingsRow("Privacy policy", leading = Icon.SHIELD, onClick = onPrivacyPolicy)
            }
        }
    }

    if (choosingTheme) {
        AlertDialog(
            onDismissRequest = { choosingTheme = false },
            confirmButton = { TextButton(onClick = { choosingTheme = false }) { Text("Close", color = Anoiko.colors.muted) } },
            title = { Text("Theme", style = Anoiko.type.title, color = Anoiko.colors.text) },
            text = {
                Column(Modifier.selectableGroup()) {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .selectable(selected = mode == state.themeMode, onClick = { onTheme(mode); choosingTheme = false }, role = Role.RadioButton),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = mode == state.themeMode,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = Anoiko.colors.gold, unselectedColor = Anoiko.colors.muted),
                            )
                            Text(Labels.themeMode(mode), style = Anoiko.type.body, color = Anoiko.colors.text, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            },
            containerColor = Anoiko.colors.surface,
        )
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            confirmButton = {
                TextButton(onClick = { confirmingDelete = false; onDeleteEverything() }) {
                    Text("Delete everything", color = Anoiko.colors.text, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text("Keep my data", color = Anoiko.colors.goldText) } },
            title = { Text("Delete everything?", style = Anoiko.type.title, color = Anoiko.colors.text) },
            text = {
                Text(
                    "This erases your streak, urge log, reasons and settings from this phone, and starts Anoiko fresh. " +
                        "It can't be undone. A backup file you made earlier can bring it back.",
                    style = Anoiko.type.body,
                    color = Anoiko.colors.muted,
                )
            },
            containerColor = Anoiko.colors.surface,
        )
    }

    if (showingAbout) {
        AlertDialog(
            onDismissRequest = { showingAbout = false },
            confirmButton = { TextButton(onClick = { showingAbout = false }) { Text("Close", color = Anoiko.colors.goldText) } },
            title = { Text("Anoiko $versionName", style = Anoiko.type.title, color = Anoiko.colors.text) },
            text = {
                Text(
                    "ανοικοδομώ · I rebuild.\n\nOpen source under the GPL-3.0-or-later licence, and free forever: no ads, " +
                        "no purchases, no accounts. Your data stays on this phone and never goes online.",
                    style = Anoiko.type.body,
                    color = Anoiko.colors.muted,
                )
            },
            containerColor = Anoiko.colors.surface,
        )
    }
}

/** Your reasons: change the (up to three) reasons Steady shows back during an urge. */
@Composable
fun EditReasonsScreen(initial: List<Reason>, onSave: (List<Reason>) -> Unit, onBack: () -> Unit) {
    var selection by rememberSaveable(stateSaver = ReasonSelection.Saver) { mutableStateOf(ReasonSelection.from(initial)) }

    Column(Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding()) {
        ScreenHeader("Your reasons", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Tap up to three. Anoiko shows them back to you when an urge hits.",
                style = Anoiko.type.body,
                color = Anoiko.colors.muted,
            )
            ReasonsPicker(selection, { selection = it })
        }
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp, top = 8.dp)) {
            PrimaryButton("Save", { onSave(selection.toReasons()) })
        }
    }
}

/** Edit start or reset times: tap a time to move it. It can't pass the times either side of it. */
@Composable
fun EditTimesScreen(
    rows: List<MarkerRowUi>,
    error: String?,
    onEdit: (markerId: String, at: Instant) -> Unit,
    onBack: () -> Unit,
) {
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = rows.firstOrNull { it.id == editingId }

    Column(Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding()) {
        ScreenHeader("Edit start or reset times", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Tap a time to change it. Your streak and calendar update straight away.",
                style = Anoiko.type.body,
                color = Anoiko.colors.muted,
            )
            if (error != null) {
                Text(error, style = Anoiko.type.body.copy(fontSize = 14.sp), color = Anoiko.colors.goldText)
            }
            SettingsGroup("Times") {
                rows.forEachIndexed { i, row ->
                    SettingsRow(row.title, detail = row.whenText, onClick = { editingId = row.id })
                    if (i != rows.lastIndex) RowDivider()
                }
            }
        }
    }

    if (editing != null) {
        val now = Clock.System.now()
        DateTimePickerDialog(
            initial = editing.at,
            min = editing.previousAt,
            max = now,
            timeOnly = false,
            onConfirm = { at -> editingId = null; onEdit(editing.id, at) },
            onDismiss = { editingId = null },
        )
    }
}
