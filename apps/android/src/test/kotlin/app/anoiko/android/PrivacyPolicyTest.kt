// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import app.anoiko.ui.PolicyBlock.Kind
import app.anoiko.ui.PolicyText
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The app shows PRIVACY.md itself, so the file may only use the Markdown that [PolicyText] reads. */
class PrivacyPolicyTest {
    private val blocks = PolicyText.parse(File(checkNotNull(System.getProperty("anoiko.privacyPolicy"))).readText())

    @Test
    fun thePolicyStartsWithItsTitle() {
        assertEquals(Kind.TITLE, blocks.first().kind)
        assertEquals("Anoiko privacy policy", blocks.first().text)
        assertTrue(blocks.count { it.kind == Kind.HEADING } > 5)
    }

    @Test
    fun noMarkdownIsLeftInTheText() {
        blocks.forEach { block ->
            listOf("*", "#", "`", "](", "|").forEach { mark -> assertFalse(mark in block.text, "\"$mark\" in: ${block.text}") }
        }
    }
}
