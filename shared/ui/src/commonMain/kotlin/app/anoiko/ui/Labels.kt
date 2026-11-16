// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.Reason
import app.anoiko.core.ThemeMode
import app.anoiko.core.TimeProblem
import app.anoiko.core.UrgeLoggedPayload
import app.anoiko.core.Vocabulary
import app.anoiko.core.backup.ImportFailure

/** English display text for the ids stored in the log. Translations will replace this later. */
object Labels {
    fun trigger(id: String): String = when (id) {
        "bored" -> "Bored"
        "stressed" -> "Stressed"
        "lonely" -> "Lonely"
        "tired" -> "Tired"
        "late_night" -> "Late night"
        "phone_in_bed" -> "Phone in bed"
        "saw_something" -> "Saw something"
        "other" -> "Other"
        else -> id
    }

    /** Triggers of one urge as text; "Other" shows the user's own words when there are some. */
    fun triggers(urge: UrgeLoggedPayload): List<String> = urge.triggers.map { id ->
        if (id == "other") urge.customTrigger ?: trigger(id) else trigger(id)
    }

    /** The reason chip text, as in onboarding and Settings. */
    fun reasonChip(id: String): String = when (id) {
        "present_for_loved_ones" -> "Be present for people I love"
        "trust_myself" -> "Trust myself again"
        "focus" -> "Better focus"
        "sleep" -> "Better sleep"
        "confidence" -> "Feel more confident"
        "relationships" -> "Healthier relationships"
        "values" -> "Live by my values"
        "time_back" -> "Get my time back"
        else -> id
    }

    /** A reason as the Steady screen shows it: a short sentence. Null for an unknown preset. */
    fun reason(reason: Reason): String? = reason.text
        ?: reason.preset?.takeIf { it in Vocabulary.REASON_PRESETS }?.let { reasonChip(it) + "." }

    fun themeMode(mode: ThemeMode): String = when (mode) {
        ThemeMode.SYSTEM -> "Follow system"
        ThemeMode.LIGHT -> "Parchment (light)"
        ThemeMode.DARK -> "Night (dark)"
    }

    /** What to tell the user when a backup can't be restored (spec/backup-format.md). */
    fun importFailure(failure: ImportFailure): String = when (failure) {
        ImportFailure.NOT_A_BACKUP -> "This isn't an Anoiko backup file."
        ImportFailure.NEWER_VERSION ->
            "This backup was made by a newer version of Anoiko. Update the app to restore it."
        ImportFailure.UNSUPPORTED -> "This backup file is damaged or not supported."
        ImportFailure.DECRYPT_FAILED -> "Wrong passphrase, or the file is damaged."
        ImportFailure.DAMAGED -> "This backup file is damaged."
    }

    fun timeProblem(problem: TimeProblem): String = when (problem) {
        TimeProblem.NOT_FOUND -> "That entry no longer exists."
        TimeProblem.IN_FUTURE -> "That time is in the future."
        TimeProblem.TOO_EARLY -> "That time has to come after the one before it."
        TimeProblem.TOO_LATE -> "That time has to come before the next one."
    }

    /** What a finished restore tells the user. */
    fun importDone(added: Int, skipped: Int): String {
        val first = when (added) {
            0 -> "Everything in the file was already here."
            1 -> "Added 1 entry."
            else -> "Added $added entries."
        }
        if (skipped == 0) return first
        val entries = if (skipped == 1) "entry" else "entries"
        val verb = if (skipped == 1) "was" else "were"
        return "$first $skipped $entries in the file couldn't be read and $verb skipped."
    }
}
