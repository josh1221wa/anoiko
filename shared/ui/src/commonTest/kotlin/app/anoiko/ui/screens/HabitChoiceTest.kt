// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import app.anoiko.core.HabitKind
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HabitChoiceTest {
    @Test
    fun continueWaitsUntilAHabitIsPicked() {
        assertFalse(habitChosen(null, ""))
        assertFalse(habitChosen(null, "left over from before"))
    }

    @Test
    fun aPresetIsEnoughOnItsOwn() {
        HabitKind.entries.filter { it != HabitKind.OTHER }.forEach { assertTrue(habitChosen(it, "")) }
    }

    @Test
    fun somethingElseNeedsAName() {
        assertFalse(habitChosen(HabitKind.OTHER, "  "))
        assertTrue(habitChosen(HabitKind.OTHER, "Late-night gaming"))
    }
}
