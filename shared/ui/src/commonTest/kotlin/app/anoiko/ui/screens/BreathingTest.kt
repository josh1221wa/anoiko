// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BreathingTest {
    @Test
    fun aBreathIsFourInFourHoldSixOut() {
        assertEquals(14_000L, Breathing.CYCLE_MILLIS)
        assertEquals(BreathPhase.IN, Breathing.at(0).phase)
        assertEquals(BreathPhase.IN, Breathing.at(3_999).phase)
        assertEquals(BreathPhase.HOLD, Breathing.at(4_000).phase)
        assertEquals(BreathPhase.HOLD, Breathing.at(7_999).phase)
        assertEquals(BreathPhase.OUT, Breathing.at(8_000).phase)
        assertEquals(BreathPhase.OUT, Breathing.at(13_999).phase)
        assertEquals(BreathPhase.IN, Breathing.at(14_000).phase)
    }

    @Test
    fun theSecondsCountDownWithinEachPhase() {
        assertEquals(4, Breathing.at(0).secondsLeft)
        assertEquals(4, Breathing.at(1).secondsLeft)
        assertEquals(3, Breathing.at(1_000).secondsLeft)
        assertEquals(1, Breathing.at(3_999).secondsLeft)
        assertEquals(4, Breathing.at(4_000).secondsLeft)
        assertEquals(6, Breathing.at(8_000).secondsLeft)
        assertEquals(1, Breathing.at(13_999).secondsLeft)
    }

    @Test
    fun theCircleGrowsOnTheInBreathHoldsFullAndShrinksOnTheOutBreath() {
        assertTrue(Breathing.at(0).scale < Breathing.at(2_000).scale)
        assertTrue(Breathing.at(2_000).scale < Breathing.at(3_999).scale)
        assertEquals(1f, Breathing.at(4_000).scale)
        assertEquals(1f, Breathing.at(7_999).scale)
        assertTrue(Breathing.at(8_500).scale < 1f)
        assertTrue(Breathing.at(13_999).scale < Breathing.at(9_000).scale)
        // The circle never disappears and never exceeds full size.
        (0L..14_000L step 100L).forEach { t -> assertTrue(Breathing.at(t).scale in 0.6f..1f, "at $t") }
    }

    @Test
    fun theCycleRepeatsAndNegativeTimeIsTreatedAsTheStart() {
        assertEquals(Breathing.at(2_500).phase, Breathing.at(2_500 + 14_000 * 5).phase)
        assertEquals(Breathing.at(0), Breathing.at(-5_000))
    }

    @Test
    fun theRideItOutTimerShowsMinutesAndSeconds() {
        assertEquals("10:00", clockText(RIDE_IT_OUT_MILLIS))
        assertEquals("10:00", clockText(RIDE_IT_OUT_MILLIS - 1)) // rounds up, so it never shows 0 early
        assertEquals("09:59", clockText(RIDE_IT_OUT_MILLIS - 1_000))
        assertEquals("09:58", clockText(RIDE_IT_OUT_MILLIS - 2_000))
        assertEquals("00:01", clockText(1))
        assertEquals("00:00", clockText(0))
        assertEquals("00:00", clockText(-500))
    }
}
