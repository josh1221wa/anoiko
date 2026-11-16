// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import app.anoiko.ui.PickerLogic
import app.anoiko.ui.theme.Anoiko
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Picks a date, then a time (24-hour), within [min] (exclusive) and [max]. With [timeOnly] it asks
 * for a time on the same day as [initial]. Used for resets, the streak's start and time edits.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimePickerDialog(
    initial: Instant,
    min: Instant?,
    max: Instant,
    timeOnly: Boolean,
    onConfirm: (Instant) -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = TimeZone.currentSystemDefault()
    val range = remember(min, max) { PickerLogic.dateRange(min, max, zone) }
    val initialLocal = remember(initial) { initial.toLocalDateTime(zone) }

    var timeStep by rememberSaveable { mutableIntStateOf(if (timeOnly) 1 else 0) }
    var pickedDay by rememberSaveable { mutableLongStateOf(initialLocal.date.toEpochDays()) }

    if (timeStep == 0) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = PickerLogic.utcMillis(initialLocal.date),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = PickerLogic.isSelectable(utcTimeMillis, range)
            },
        )
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    enabled = dateState.selectedDateMillis != null,
                    onClick = {
                        dateState.selectedDateMillis?.let { pickedDay = PickerLogic.dateOf(it).toEpochDays() }
                        timeStep = 1
                    },
                ) { Text("Next", color = Anoiko.colors.goldText, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Anoiko.colors.muted) } },
        ) {
            DatePicker(dateState)
        }
    } else {
        val date = LocalDate.fromEpochDays(pickedDay)
        val timeState = rememberTimePickerState(initialHour = initialLocal.hour, initialMinute = initialLocal.minute, is24Hour = true)
        val chosen = PickerLogic.combine(date, timeState.hour, timeState.minute, zone)
        val problem = PickerLogic.check(chosen, min, max)
        AlertDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(enabled = problem == null, onClick = { onConfirm(chosen) }) {
                    Text("Done", color = if (problem == null) Anoiko.colors.goldText else Anoiko.colors.muted, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Anoiko.colors.muted) } },
            text = {
                Column {
                    TimePicker(timeState)
                    if (problem != null) Text(problem.message, color = Anoiko.colors.muted, style = Anoiko.type.body)
                }
            },
            containerColor = Anoiko.colors.surface,
        )
    }
}
