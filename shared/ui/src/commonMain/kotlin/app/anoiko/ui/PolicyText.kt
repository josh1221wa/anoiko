// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

/** A piece of text that is either plain or bold. */
data class PolicySpan(val text: String, val bold: Boolean = false)

/** One block of the privacy policy. */
data class PolicyBlock(val kind: Kind, val spans: List<PolicySpan>) {
    enum class Kind { TITLE, HEADING, PARAGRAPH, BULLET }

    val text: String get() = spans.joinToString("") { it.text }
}

/**
 * Reads PRIVACY.md, so the app shows the same policy as the repository. It knows only the Markdown
 * that file uses: `#` and `##` headings, `-` bullets, paragraphs and `**bold**`.
 */
object PolicyText {
    fun parse(markdown: String): List<PolicyBlock> {
        val blocks = mutableListOf<PolicyBlock>()
        val paragraph = mutableListOf<String>()

        fun endParagraph() {
            if (paragraph.isNotEmpty()) blocks += PolicyBlock(PolicyBlock.Kind.PARAGRAPH, spans(paragraph.joinToString(" ")))
            paragraph.clear()
        }

        markdown.lineSequence().map { it.trim() }.forEach { line ->
            val block = when {
                line.startsWith("## ") -> PolicyBlock.Kind.HEADING to line.drop(3)
                line.startsWith("# ") -> PolicyBlock.Kind.TITLE to line.drop(2)
                line.startsWith("- ") -> PolicyBlock.Kind.BULLET to line.drop(2)
                else -> null
            }
            when {
                block != null -> {
                    endParagraph()
                    blocks += PolicyBlock(block.first, spans(block.second))
                }
                line.isEmpty() -> endParagraph()
                else -> paragraph += line
            }
        }
        endParagraph()
        return blocks
    }

    /** Every second piece between `**` marks is bold. */
    private fun spans(text: String): List<PolicySpan> = text.split("**")
        .mapIndexed { i, part -> PolicySpan(part, bold = i % 2 == 1) }
        .filter { it.text.isNotEmpty() }
}
