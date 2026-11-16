// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlin.random.Random

/**
 * Creates well-formed events. All validation of user input happens here, so nothing
 * malformed ever reaches the log.
 */
class EventFactory(
    private val deviceId: String,
    private val habitId: String,
    private val timeZoneId: () -> String,
    private val clock: Clock = Clock.System,
    private val random: Random = Random.Default,
) {
    fun habitCreated(kind: HabitKind, label: String? = null): Event {
        val cleanLabel = label?.trim()?.takeIf { it.isNotEmpty() }
        require(kind == HabitKind.OTHER || cleanLabel == null) { "Only 'other' habits have a label" }
        require(cleanLabel == null || cleanLabel.length <= Vocabulary.HABIT_LABEL_MAX) { "Habit label too long" }
        return event(EventTypes.HABIT_CREATED, null, HabitCreatedPayload(kind, cleanLabel))
    }

    /** [at] is the start time; null means now. */
    fun streakStarted(at: Instant? = null): Event = event(EventTypes.STREAK_STARTED, at, JsonObject(emptyMap()))

    /** [at] is when it happened; null means now. */
    fun relapsed(at: Instant? = null, fromUrgeId: String? = null): Event =
        event(EventTypes.RELAPSED, at, RelapsedPayload(fromUrgeId))

    /**
     * Logs an urge. When the outcome is [UrgeOutcome.RELAPSED], a linked `Relapsed` event is
     * returned too, as the spec requires.
     */
    fun urgeLogged(
        strength: Int,
        triggers: List<String>,
        outcome: UrgeOutcome,
        customTrigger: String? = null,
        note: String? = null,
        at: Instant? = null,
    ): List<Event> {
        require(strength in Vocabulary.STRENGTH_RANGE) { "Strength must be 1–5" }
        require(triggers.all { it in Vocabulary.TRIGGERS }) { "Unknown trigger" }
        val cleanCustom = customTrigger?.trim()?.takeIf { it.isNotEmpty() }
        require(cleanCustom == null || cleanCustom.length <= Vocabulary.CUSTOM_TRIGGER_MAX) { "Custom trigger too long" }
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        require(cleanNote == null || cleanNote.length <= Vocabulary.URGE_NOTE_MAX) { "Note too long" }

        val urge = event(
            EventTypes.URGE_LOGGED, at,
            UrgeLoggedPayload(strength, triggers.distinct(), cleanCustom, outcome, cleanNote),
        )
        return if (outcome == UrgeOutcome.RELAPSED) listOf(urge, relapsed(urge.occurredAt, urge.id)) else listOf(urge)
    }

    fun reasonsSet(reasons: List<Reason>): Event {
        require(reasons.size <= Vocabulary.REASONS_MAX) { "At most ${Vocabulary.REASONS_MAX} reasons" }
        val clean = reasons.map { r ->
            val text = r.text?.trim()?.takeIf { it.isNotEmpty() }
            require((r.preset == null) != (text == null)) { "A reason is a preset or text, not both" }
            require(r.preset == null || r.preset in Vocabulary.REASON_PRESETS) { "Unknown reason preset" }
            require(text == null || text.length <= Vocabulary.REASON_TEXT_MAX) { "Reason too long" }
            Reason(r.preset, text)
        }
        return event(EventTypes.REASONS_SET, null, ReasonsSetPayload(clean))
    }

    fun retracted(targetId: String): Event =
        event(EventTypes.EVENT_RETRACTED, null, EventRetractedPayload(targetId))

    private inline fun <reified P> event(type: String, at: Instant?, payload: P): Event {
        val json = if (payload is JsonObject) payload else AnoikoJson.encodeToJsonElement(payload).jsonObject
        return build(type, at, json)
    }

    private fun build(type: String, at: Instant?, payload: JsonObject): Event {
        val now = Timestamps.truncate(clock.now())
        val occurred = at?.let(Timestamps::truncate) ?: now
        require(occurred <= now) { "An event can't happen in the future" }
        return Event(
            id = Uuids.v7(now, random),
            type = type,
            habitId = habitId,
            occurredAt = occurred,
            recordedAt = now,
            tz = timeZoneId(),
            deviceId = deviceId,
            payload = payload,
        )
    }
}
