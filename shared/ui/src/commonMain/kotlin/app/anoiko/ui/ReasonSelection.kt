// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import app.anoiko.core.Reason
import app.anoiko.core.Vocabulary

/**
 * The reasons being chosen: up to three, from the preset chips and at most one of the user's own.
 * [custom] is null while "Write your own" is off, and the typed text (possibly still empty) when on.
 */
data class ReasonSelection(
    val presets: List<String> = emptyList(),
    val custom: String? = null,
) {
    val count: Int get() = presets.size + if (custom != null) 1 else 0

    val canAddMore: Boolean get() = count < Vocabulary.REASONS_MAX

    fun togglePreset(id: String): ReasonSelection = when {
        id in presets -> copy(presets = presets - id)
        canAddMore && id in Vocabulary.REASON_PRESETS -> copy(presets = presets + id)
        else -> this
    }

    fun toggleCustom(): ReasonSelection = when {
        custom != null -> copy(custom = null)
        canAddMore -> copy(custom = "")
        else -> this
    }

    fun withCustomText(text: String): ReasonSelection =
        if (custom == null) this else copy(custom = text.take(Vocabulary.REASON_TEXT_MAX))

    /** The reasons to store: presets in the order picked, then the user's own words if any were typed. */
    fun toReasons(): List<Reason> =
        presets.map { Reason(preset = it) } +
            listOfNotNull(custom?.trim()?.takeIf { it.isNotEmpty() }?.let { Reason(text = it) })

    companion object {
        fun from(reasons: List<Reason>): ReasonSelection = ReasonSelection(
            presets = reasons.mapNotNull { it.preset }.filter { it in Vocabulary.REASON_PRESETS },
            custom = reasons.firstNotNullOfOrNull { it.text },
        )

        private const val NO_CUSTOM = "\u0000"

        val Saver: Saver<ReasonSelection, Any> = listSaver(
            save = { listOf(it.presets.joinToString(","), it.custom ?: NO_CUSTOM) },
            restore = { saved ->
                ReasonSelection(
                    presets = saved[0].split(',').filter { it.isNotEmpty() },
                    custom = saved[1].takeIf { it != NO_CUSTOM },
                )
            },
        )
    }
}
