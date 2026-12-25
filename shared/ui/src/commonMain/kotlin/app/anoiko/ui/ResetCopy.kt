// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

/** What the reset sheet says: [lead], then [best] (emphasised), then [end]. */
data class ResetText(val lead: String, val best: String, val end: String) {
    override fun toString() = lead + best + end
}

object ResetCopy {
    /** A long streak starts at Home, the first day the wall is a finished house. */
    const val LONG_STREAK_DAYS = 365

    /** The text for ending a streak of [days], when [bestDays] is the best so far. */
    fun text(days: Int, bestDays: Int): ResetText {
        val best = "${Formatting.count(bestDays)} ${if (bestDays == 1) "day stays" else "days stay"} your best"
        val built = built(days) ?: return ResetText(
            lead = "The wall comes down and the counter goes back to zero. You build again from the first stone. ",
            best = best,
            end = ", the height to beat.",
        )
        return ResetText(lead = "Your $built comes down. ", best = best, end = ", and you already know how to build one.")
    }

    /** What Today shows by [days], in a plain word, or null while it is still a wall being built. */
    private fun built(days: Int): String? = when {
        days >= 2555 -> "city" // Polis to Parthenon
        days >= 1825 -> "town" // Town and Walled town
        days >= 1095 -> "village" // Village and Agora
        days >= 730 -> "hamlet"
        days >= LONG_STREAK_DAYS -> "house" // Home and Hearth
        else -> null
    }
}
