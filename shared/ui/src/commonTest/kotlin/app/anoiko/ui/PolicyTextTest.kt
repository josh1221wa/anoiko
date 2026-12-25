// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.ui.PolicyBlock.Kind
import kotlin.test.Test
import kotlin.test.assertEquals

class PolicyTextTest {
    @Test
    fun readsHeadingsParagraphsAndBullets() {
        val blocks = PolicyText.parse("# Title\r\n\r\nOne line\r\ngoes on.\r\n\r\n## Part\r\n\r\n- First\r\n- Second\r\n\r\nEnd.\r\n")
        assertEquals(
            listOf(
                Kind.TITLE to "Title",
                Kind.PARAGRAPH to "One line goes on.",
                Kind.HEADING to "Part",
                Kind.BULLET to "First",
                Kind.BULLET to "Second",
                Kind.PARAGRAPH to "End.",
            ),
            blocks.map { it.kind to it.text },
        )
    }

    @Test
    fun readsBoldText() {
        assertEquals(
            listOf(PolicySpan("Your reasons", bold = true), PolicySpan(", if any "), PolicySpan("now", bold = true)),
            PolicyText.parse("**Your reasons**, if any **now**").single().spans,
        )
    }

    @Test
    fun anEmptyFileHasNoBlocks() {
        assertEquals(emptyList(), PolicyText.parse("\n\n"))
    }
}
