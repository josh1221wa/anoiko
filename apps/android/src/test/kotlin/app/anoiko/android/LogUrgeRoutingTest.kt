// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import app.anoiko.core.UrgeOutcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LogUrgeRoutingTest {
    @Test
    fun aHeldUrgeIsSimplySaved() {
        assertEquals(SaveRoute.SAVE, LogUrgeRouting.onSave(resetConfirmed = false, outcome = UrgeOutcome.HELD))
    }

    @Test
    fun aRelapsedUrgeAsksBeforeResetting() {
        assertEquals(SaveRoute.ASK_BEFORE_RESET, LogUrgeRouting.onSave(resetConfirmed = false, outcome = UrgeOutcome.RELAPSED))
    }

    @Test
    fun afterBeginAgainARelapsedUrgeIsSavedWithItsReset() {
        assertEquals(SaveRoute.SAVE_AS_RELAPSE, LogUrgeRouting.onSave(resetConfirmed = true, outcome = UrgeOutcome.RELAPSED))
    }

    @Test
    fun afterBeginAgainAHeldUrgeStillBeginsTheCourse() {
        assertEquals(SaveRoute.RESET_THEN_SAVE, LogUrgeRouting.onSave(resetConfirmed = true, outcome = UrgeOutcome.HELD))
    }

    @Test
    fun closingTheFormBeginsTheCourseOnlyAfterBeginAgain() {
        assertTrue(LogUrgeRouting.closingBeginsTheCourse(resetConfirmed = true))
        assertFalse(LogUrgeRouting.closingBeginsTheCourse(resetConfirmed = false))
    }
}
