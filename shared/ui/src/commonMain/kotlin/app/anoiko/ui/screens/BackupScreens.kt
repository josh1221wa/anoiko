// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.core.backup.ImportMode
import app.anoiko.core.backup.PassphraseProblem
import app.anoiko.ui.PassphraseHint
import app.anoiko.ui.components.AnoikoMark
import app.anoiko.ui.components.AnoikoTextField
import app.anoiko.ui.components.Icon
import app.anoiko.ui.components.LineIcon
import app.anoiko.ui.components.PrimaryButton
import app.anoiko.ui.components.QuietButton
import app.anoiko.ui.components.ScreenHeader
import app.anoiko.ui.components.SectionLabel
import app.anoiko.ui.theme.Anoiko

/**
 * Export encrypted backup. [check] is the core's passphrase rule. [busy] is true while the file is
 * being made (the key derivation takes a moment), and [error] shows a problem from the last try.
 */
@Composable
fun ExportScreen(
    check: (passphrase: String, repeat: String) -> PassphraseProblem?,
    busy: Boolean,
    error: String?,
    onCreate: (passphrase: String) -> Unit,
    onBack: () -> Unit,
) {
    // Passphrases are kept out of saved state on purpose.
    var passphrase by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var tried by remember { mutableStateOf(false) }
    val problem = check(passphrase, repeat)

    Column(Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding()) {
        ScreenHeader("Export backup", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Create one file with everything in Anoiko, locked with a passphrase. Keep it somewhere safe, " +
                    "such as your own cloud drive. Restore it on any phone.",
                style = Anoiko.type.body,
                color = Anoiko.colors.muted,
            )
            AnoikoTextField(passphrase, { passphrase = it }, "Passphrase", secret = true, enabled = !busy)
            Text(
                PassphraseHint.text(passphrase),
                style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = Anoiko.colors.muted,
            )
            AnoikoTextField(repeat, { repeat = it }, "Repeat passphrase", secret = true, enabled = !busy)
            if (tried && problem == PassphraseProblem.MISMATCH) {
                Text("The two passphrases don't match.", style = Anoiko.type.body.copy(fontSize = 14.sp), color = Anoiko.colors.goldText)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .border(1.dp, Anoiko.colors.gold, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LineIcon(Icon.LOCK, Anoiko.colors.goldText)
                Text(
                    "If you forget this passphrase, nobody can open the file, including the people who make Anoiko. There is no reset.",
                    style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    color = Anoiko.colors.text,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("In the file")
                Text(
                    "Streak history and resets · urge log · your reasons. Your app lock and theme are never included.",
                    style = Anoiko.type.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    color = Anoiko.colors.muted,
                )
            }
            if (error != null) {
                Text(error, style = Anoiko.type.body.copy(fontSize = 14.sp), color = Anoiko.colors.goldText)
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp, top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryButton(
                text = if (busy) "Creating…" else "Create backup file",
                enabled = !busy,
                onClick = {
                    tried = true
                    if (problem == null) onCreate(passphrase)
                },
            )
            Text(
                if (problem == PassphraseProblem.TOO_SHORT && tried) "Use at least 8 characters." else "Android will ask where to save it.",
                style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = Anoiko.colors.muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Restore from a backup file the user picked. With data already on the phone they choose Merge
 * (the default, nothing is lost) or Replace (asks first). [done] is the result text once it worked.
 */
@Composable
fun ImportScreen(
    fileName: String?,
    hasLocalData: Boolean,
    busy: Boolean,
    error: String?,
    done: String?,
    onRestore: (passphrase: String, mode: ImportMode) -> Unit,
    onFinish: () -> Unit,
    onBack: () -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(ImportMode.MERGE) }
    var confirmingReplace by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding()) {
        ScreenHeader("Restore a backup", if (done != null) onFinish else onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (done != null) {
                Text("Restored", style = Anoiko.type.display, color = Anoiko.colors.text)
                Text(done, style = Anoiko.type.body, color = Anoiko.colors.muted)
            } else {
                Text(
                    if (fileName != null) "File: $fileName" else "Choose the backup file you made with Anoiko.",
                    style = Anoiko.type.body,
                    color = Anoiko.colors.muted,
                )
                AnoikoTextField(passphrase, { passphrase = it }, "Passphrase", secret = true, enabled = !busy)
                if (hasLocalData) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel("This phone already has data")
                        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModeRow("Merge", "Keep what's here and add what's in the file. Restoring twice changes nothing.", mode == ImportMode.MERGE) { mode = ImportMode.MERGE }
                            ModeRow("Replace", "Erase what's here first, then use the file.", mode == ImportMode.REPLACE) { mode = ImportMode.REPLACE }
                        }
                    }
                }
                if (error != null) {
                    Text(error, style = Anoiko.type.body.copy(fontSize = 14.sp), color = Anoiko.colors.goldText)
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp, top = 8.dp)) {
            if (done != null) {
                PrimaryButton("Done", onFinish)
            } else {
                PrimaryButton(
                    text = if (busy) "Restoring…" else "Restore",
                    enabled = !busy && passphrase.isNotEmpty(),
                    onClick = { if (hasLocalData && mode == ImportMode.REPLACE) confirmingReplace = true else onRestore(passphrase, ImportMode.MERGE.takeUnless { hasLocalData } ?: mode) },
                )
            }
        }
    }

    if (confirmingReplace) {
        AlertDialog(
            onDismissRequest = { confirmingReplace = false },
            confirmButton = {
                TextButton(onClick = { confirmingReplace = false; onRestore(passphrase, ImportMode.REPLACE) }) {
                    Text("Replace", color = Anoiko.colors.text, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = { confirmingReplace = false }) { Text("Cancel", color = Anoiko.colors.goldText) } },
            title = { Text("Replace what's on this phone?", style = Anoiko.type.title, color = Anoiko.colors.text) },
            text = {
                Text(
                    "Your current streak, urge log and reasons will be erased and replaced with the file's. This can't be undone.",
                    style = Anoiko.type.body,
                    color = Anoiko.colors.muted,
                )
            },
            containerColor = Anoiko.colors.surface,
        )
    }
}

@Composable
private fun ModeRow(title: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(Anoiko.colors.surface, RoundedCornerShape(14.dp))
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = Anoiko.colors.gold, unselectedColor = Anoiko.colors.muted),
        )
        Column(Modifier.padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Anoiko.type.body.copy(fontWeight = FontWeight.Medium), color = Anoiko.colors.text)
            Text(detail, style = Anoiko.type.body.copy(fontSize = 13.sp, lineHeight = 18.sp), color = Anoiko.colors.muted)
        }
    }
}

/**
 * Shown while the app is locked (mockup 17). It says nothing about the habit: the mark, the name, a
 * round fingerprint button and a way in with the phone's PIN. When the phone's screen lock has been
 * removed ([screenLockMissing]), there is nothing to unlock with, so it offers to set one up instead.
 */
@Composable
fun LockScreen(message: String?, screenLockMissing: Boolean, onUnlock: () -> Unit, onSetUpScreenLock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        ) {
            AnoikoMark(size = 64.dp)
            Text("Anoiko", style = Anoiko.type.display.copy(fontSize = 36.sp, lineHeight = 44.sp), color = Anoiko.colors.text)
            if (screenLockMissing) {
                Text(
                    "This phone no longer has a screen lock. Set one up to open Anoiko.",
                    style = Anoiko.type.body,
                    color = Anoiko.colors.muted,
                    textAlign = TextAlign.Center,
                )
                PrimaryButton("Set up a screen lock", onSetUpScreenLock)
                return@Column
            }
            Spacer(Modifier.height(38.dp)) // with the gap above and below, 56 dp from the name to the button
            Box(
                Modifier
                    .size(96.dp)
                    .border(1.dp, Anoiko.colors.seam, CircleShape)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Unlock with fingerprint", onClick = onUnlock),
                contentAlignment = Alignment.Center,
            ) {
                LineIcon(Icon.FINGERPRINT, Anoiko.colors.goldText, size = 44.dp, strokeWidth = 1.5f)
            }
            Text(message ?: "Touch the sensor to unlock", style = Anoiko.type.body, color = Anoiko.colors.muted, textAlign = TextAlign.Center)
        }
        if (!screenLockMissing) QuietButton("Use PIN instead", onUnlock)
        Spacer(Modifier.height(24.dp))
    }
}
