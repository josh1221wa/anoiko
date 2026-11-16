// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.Milestone
import app.anoiko.core.Milestones

/** The quiet card shown once when a milestone is reached ("Milestone moment" in the design). */
data class MilestoneMomentUi(
    /** Every reached milestone this card covers; dismissing marks them all as seen. */
    val coveredIds: List<String>,
    val name: String,
    val dayLabel: String,
    val message: String,
    val nextLabel: String?,
)

object MilestoneCopy {
    private val messages = mapOf(
        "first_stone" to "One day, one stone laid. Every wall begins with this.",
        "footing" to "Three days. The footing is set, and the rest can stand on it.",
        "foundation" to "A week. You have a foundation to build on.",
        "first_course" to "Two weeks. A whole course of stones, laid level.",
        "wall" to "Thirty days, one stone on another. What you are building can now stand on its own.",
        "arch" to "Sixty days. An opening in the wall, held up by the stones around it.",
        "keystone" to "Ninety days. The keystone locks the arch, and the weight holds itself.",
        "roof" to "Half a year. There is shelter now.",
        "home" to "One year. A house you built, stone by stone. Welcome home.",
        "hearth" to "Eighteen months. A fire is lit, and the house is lived in.",
        "hamlet" to "Two years. Others have come to build beside you.",
        "village" to "Three years. A well, new houses and a settled place.",
        "agora" to "Four years. A square where life gathers.",
        "town" to "Five years. A bell tower, and a town that keeps its own time.",
        "walled_town" to "Six years. A wall and a gate to keep what you built.",
        "polis" to "Seven years. From oikos to polis: a house has become a city.",
        "acropolis" to "Eight years. Walls and towers crown the hill.",
        "theatre" to "Nine years. Room for many, cut into the hillside.",
        "parthenon" to "Ten years. The highest stone is laid, and it was built one day at a time.",
    )

    fun message(milestoneId: String): String = messages[milestoneId] ?: ""

    /**
     * The card for the newest milestone in [unseen] (ids reached but not yet shown), or null.
     * Several can be unseen at once, for example when the app was closed for a while; one card
     * then covers all of them.
     */
    fun moment(unseen: List<Milestone>): MilestoneMomentUi? {
        val newest = unseen.maxByOrNull { it.days } ?: return null
        val index = Milestones.ALL.indexOfFirst { it.id == newest.id } + 1
        val next = Milestones.ALL.getOrNull(index)
        return MilestoneMomentUi(
            coveredIds = unseen.map { it.id },
            name = newest.name,
            dayLabel = "Day ${Formatting.count(newest.days)} · milestone $index of ${Milestones.ALL.size}",
            message = message(newest.id),
            nextLabel = next?.let { "Next: ${it.name} at ${Formatting.days(it.days)}" },
        )
    }
}
