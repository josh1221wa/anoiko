// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

enum class Stage { WALL, HOUSE, SETTLEMENT }

data class Milestone(val id: String, val name: String, val days: Int, val stage: Stage)

/** Mirrors spec/milestones.json. A test fails if the two ever disagree. */
object Milestones {
    val ALL: List<Milestone> = listOf(
        Milestone("first_stone", "First stone", 1, Stage.WALL),
        Milestone("footing", "Footing", 3, Stage.WALL),
        Milestone("foundation", "Foundation", 7, Stage.WALL),
        Milestone("first_course", "First course", 14, Stage.WALL),
        Milestone("wall", "Wall", 30, Stage.WALL),
        Milestone("arch", "Arch", 60, Stage.HOUSE),
        Milestone("keystone", "Keystone", 90, Stage.HOUSE),
        Milestone("roof", "Roof", 180, Stage.HOUSE),
        Milestone("home", "Home", 365, Stage.HOUSE),
        Milestone("hearth", "Hearth", 548, Stage.SETTLEMENT),
        Milestone("hamlet", "Hamlet", 730, Stage.SETTLEMENT),
        Milestone("village", "Village", 1095, Stage.SETTLEMENT),
        Milestone("agora", "Agora", 1460, Stage.SETTLEMENT),
        Milestone("town", "Town", 1825, Stage.SETTLEMENT),
        Milestone("walled_town", "Walled town", 2190, Stage.SETTLEMENT),
        Milestone("polis", "Polis", 2555, Stage.SETTLEMENT),
        Milestone("acropolis", "Acropolis", 2920, Stage.SETTLEMENT),
        Milestone("theatre", "Theatre", 3285, Stage.SETTLEMENT),
        Milestone("parthenon", "Parthenon", 3650, Stage.SETTLEMENT),
    )

    fun reached(days: Int): List<Milestone> = ALL.filter { it.days <= days }

    fun next(days: Int): Milestone? = ALL.firstOrNull { it.days > days }
}
