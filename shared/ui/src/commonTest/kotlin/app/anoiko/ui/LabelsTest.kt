// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.Reason
import app.anoiko.core.ThemeMode
import app.anoiko.core.TimeProblem
import app.anoiko.core.UrgeLoggedPayload
import app.anoiko.core.UrgeOutcome
import app.anoiko.core.Vocabulary
import app.anoiko.core.backup.ImportFailure
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LabelsTest {
    @Test
    fun everyTriggerAndReasonPresetHasReadableText() {
        Vocabulary.TRIGGERS.forEach { assertNotEquals(it, Labels.trigger(it), "trigger $it") }
        Vocabulary.REASON_PRESETS.forEach { assertNotEquals(it, Labels.reasonChip(it), "reason $it") }
        assertEquals("Phone in bed", Labels.trigger("phone_in_bed"))
        assertEquals("mystery", Labels.trigger("mystery"))
    }

    @Test
    fun otherShowsTheUsersOwnWords() {
        val urge = UrgeLoggedPayload(3, listOf("bored", "other"), "After a fight", UrgeOutcome.HELD)
        assertEquals(listOf("Bored", "After a fight"), Labels.triggers(urge))
        assertEquals(listOf("Other"), Labels.triggers(urge.copy(triggers = listOf("other"), customTrigger = null)))
    }

    @Test
    fun reasonsReadAsShortSentencesOnSteady() {
        assertEquals("Be present for people I love.", Labels.reason(Reason(preset = "present_for_loved_ones")))
        assertEquals("Trust myself again.", Labels.reason(Reason(preset = "trust_myself")))
        assertEquals("For my daughter", Labels.reason(Reason(text = "For my daughter")))
        assertNull(Labels.reason(Reason(preset = "not_a_preset")))
        assertNull(Labels.reason(Reason()))
    }

    @Test
    fun backupFailuresUseTheSpecWording() {
        assertEquals("This isn't an Anoiko backup file.", Labels.importFailure(ImportFailure.NOT_A_BACKUP))
        assertEquals("Wrong passphrase, or the file is damaged.", Labels.importFailure(ImportFailure.DECRYPT_FAILED))
        assertEquals("This backup file is damaged.", Labels.importFailure(ImportFailure.DAMAGED))
        assertEquals("This backup file is damaged or not supported.", Labels.importFailure(ImportFailure.UNSUPPORTED))
        assertTrue(Labels.importFailure(ImportFailure.NEWER_VERSION).contains("Update the app"))
    }

    @Test
    fun everyTimeProblemAndThemeHasText() {
        TimeProblem.entries.forEach { assertTrue(Labels.timeProblem(it).isNotBlank()) }
        assertEquals(
            listOf("Follow system", "Parchment (light)", "Night (dark)"),
            ThemeMode.entries.map(Labels::themeMode),
        )
    }

    @Test
    fun noLabelNamesTheTrademarkedTerm() {
        val all = Vocabulary.TRIGGERS.map(Labels::trigger) + Vocabulary.REASON_PRESETS.map(Labels::reasonChip)
        assertTrue(all.none { it.contains("nofap", ignoreCase = true) })
    }
}
