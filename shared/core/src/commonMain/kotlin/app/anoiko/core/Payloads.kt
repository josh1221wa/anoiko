// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class HabitKind {
    @SerialName("porn") PORN,
    @SerialName("social_media") SOCIAL_MEDIA,
    @SerialName("alcohol") ALCOHOL,
    @SerialName("smoking") SMOKING,
    @SerialName("other") OTHER,
}

@Serializable
data class HabitCreatedPayload(val kind: HabitKind, val label: String? = null)

@Serializable
data class RelapsedPayload(val fromUrgeId: String? = null)

@Serializable
enum class UrgeOutcome {
    @SerialName("held") HELD,
    @SerialName("relapsed") RELAPSED,
}

@Serializable
data class UrgeLoggedPayload(
    val strength: Int,
    val triggers: List<String> = emptyList(),
    val customTrigger: String? = null,
    val outcome: UrgeOutcome,
    val note: String? = null,
)

/** A reason is either a preset id or the user's own text, never both. */
@Serializable
data class Reason(val preset: String? = null, val text: String? = null)

@Serializable
data class ReasonsSetPayload(val reasons: List<Reason>)

@Serializable
data class EventRetractedPayload(val targetId: String)

/** Ids and limits from spec/data-model.md. Display text lives in each app's translations. */
object Vocabulary {
    val TRIGGERS = listOf(
        "bored", "stressed", "lonely", "tired", "late_night", "phone_in_bed", "saw_something", "other",
    )
    val REASON_PRESETS = listOf(
        "present_for_loved_ones", "trust_myself", "focus", "sleep",
        "confidence", "relationships", "values", "time_back",
    )

    const val HABIT_LABEL_MAX = 40
    const val CUSTOM_TRIGGER_MAX = 40
    const val URGE_NOTE_MAX = 140
    const val REASON_TEXT_MAX = 60
    const val REASONS_MAX = 3
    val STRENGTH_RANGE = 1..5
}
