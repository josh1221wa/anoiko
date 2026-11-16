// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import app.anoiko.core.UrgeOutcome

/** What saving the Log an urge form does next. */
enum class SaveRoute {
    /** Just write the urge. */
    SAVE,
    /** "Begin again" was already confirmed and the urge is a relapse: write the urge and its reset at the chosen time. */
    SAVE_AS_RELAPSE,
    /** "Begin again" was confirmed but the user marked the urge as held: reset, then write the held urge. */
    RESET_THEN_SAVE,
    /** A relapse was just logged: ask "Begin a new course" first (mockup: "relapsed opens Reset"). */
    ASK_BEFORE_RESET,
}

object LogUrgeRouting {
    /**
     * [resetConfirmed] is true when the form was opened by "Begin again" with "Log what led to it"
     * checked, so the reset sheet has already been answered.
     */
    fun onSave(resetConfirmed: Boolean, outcome: UrgeOutcome): SaveRoute = when {
        resetConfirmed && outcome == UrgeOutcome.RELAPSED -> SaveRoute.SAVE_AS_RELAPSE
        resetConfirmed -> SaveRoute.RESET_THEN_SAVE
        outcome == UrgeOutcome.RELAPSED -> SaveRoute.ASK_BEFORE_RESET
        else -> SaveRoute.SAVE
    }

    /** Closing the form after "Begin again" still begins the new course; closing an ordinary log does nothing. */
    fun closingBeginsTheCourse(resetConfirmed: Boolean): Boolean = resetConfirmed
}
