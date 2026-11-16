// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import androidx.compose.runtime.saveable.SaverScope
import app.anoiko.core.Reason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReasonSelectionTest {
    private val scope = SaverScope { true }

    private fun roundTrip(s: ReasonSelection): ReasonSelection {
        val saved = assertNotNull(with(ReasonSelection.Saver) { scope.save(s) })
        return assertNotNull(ReasonSelection.Saver.restore(saved))
    }

    @Test
    fun upToThreeCanBePickedAndTheFourthIsIgnored() {
        val s = ReasonSelection().togglePreset("focus").togglePreset("sleep").togglePreset("values")
        assertEquals(3, s.count)
        assertFalse(s.canAddMore)

        assertEquals(s, s.togglePreset("time_back"))
        assertEquals(s, s.toggleCustom())
    }

    @Test
    fun tappingAPickedReasonAgainRemovesIt() {
        val s = ReasonSelection().togglePreset("focus").togglePreset("sleep").togglePreset("focus")
        assertEquals(listOf("sleep"), s.presets)
        assertTrue(s.canAddMore)
    }

    @Test
    fun unknownPresetsAreNotAccepted() {
        assertEquals(ReasonSelection(), ReasonSelection().togglePreset("made_up"))
    }

    @Test
    fun writeYourOwnCountsAsOneAndCanBeTurnedOff() {
        var s = ReasonSelection().toggleCustom()
        assertEquals("", s.custom)
        assertEquals(1, s.count)

        s = s.withCustomText("For my daughter")
        assertEquals("For my daughter", s.custom)

        s = s.toggleCustom()
        assertNull(s.custom)
        assertEquals(0, s.count)
    }

    @Test
    fun ownTextIsCutAtSixtyCharacters() {
        val s = ReasonSelection().toggleCustom().withCustomText("x".repeat(100))
        assertEquals(60, s.custom?.length)
        // Typing while the field is off does nothing.
        assertEquals(ReasonSelection(), ReasonSelection().withCustomText("hello"))
    }

    @Test
    fun theStoredReasonsListPresetsThenTheTrimmedOwnText() {
        val s = ReasonSelection().togglePreset("trust_myself").toggleCustom().withCustomText("  Be there for Sam  ")
        assertEquals(listOf(Reason(preset = "trust_myself"), Reason(text = "Be there for Sam")), s.toReasons())
    }

    @Test
    fun anEmptyOwnReasonIsLeftOut() {
        assertEquals(emptyList(), ReasonSelection().toggleCustom().withCustomText("   ").toReasons())
    }

    @Test
    fun editingStartsFromTheStoredReasons() {
        val s = ReasonSelection.from(listOf(Reason(preset = "focus"), Reason(text = "My own"), Reason(preset = "bogus")))
        assertEquals(listOf("focus"), s.presets)
        assertEquals("My own", s.custom)
    }

    @Test
    fun theSelectionSurvivesBeingSavedAndRestored() {
        val withBoth = ReasonSelection(listOf("focus", "sleep"), "mine")
        assertEquals(withBoth, roundTrip(withBoth))
        val noCustom = ReasonSelection(listOf("values"), null)
        assertEquals(noCustom, roundTrip(noCustom))
        assertEquals(ReasonSelection(), roundTrip(ReasonSelection()))
    }
}
