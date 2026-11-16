// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.Reason
import app.anoiko.core.UrgeLoggedPayload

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

    fun reason(reason: Reason): String? = reason.text ?: reason.preset?.let(::reasonPreset)

    private fun reasonPreset(id: String): String? = when (id) {
        "present_for_loved_ones" -> "Be present for people I love."
        "trust_myself" -> "Trust myself again."
        "focus" -> "Think clearly and focus."
        "sleep" -> "Sleep well and wake up rested."
        "confidence" -> "Feel confident in myself."
        "relationships" -> "Have honest, close relationships."
        "values" -> "Live by my values."
        "time_back" -> "Get my time back."
        else -> null
    }
}
