// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * One entry in the append-only event log (spec/data-model.md, "Event envelope").
 *
 * The payload is kept as raw JSON so events of unknown types, or from a newer schema
 * version, survive a round trip untouched. Use [payloadAs] to read a typed payload.
 */
@Serializable
data class Event(
    val id: String,
    val v: Int = 1,
    val type: String,
    val habitId: String = "",
    @Serializable(with = InstantMillisSerializer::class) val occurredAt: Instant,
    @Serializable(with = InstantMillisSerializer::class) val recordedAt: Instant,
    val tz: String = "",
    val deviceId: String = "",
    val payload: JsonObject = JsonObject(emptyMap()),
)

object EventTypes {
    const val HABIT_CREATED = "HabitCreated"
    const val STREAK_STARTED = "StreakStarted"
    const val RELAPSED = "Relapsed"
    const val URGE_LOGGED = "UrgeLogged"
    const val REASONS_SET = "ReasonsSet"
    const val EVENT_RETRACTED = "EventRetracted"
}

/** The highest event schema version this build understands. Newer events are kept but ignored. */
const val SUPPORTED_EVENT_VERSION = 1

/** Decodes the payload as [T], or returns null if it doesn't match. */
inline fun <reified T> Event.payloadAs(): T? =
    runCatching { AnoikoJson.decodeFromJsonElement<T>(payload) }.getOrNull()

/** Stable, time-ordered sort used everywhere derivation needs an order. */
val EventOrder: Comparator<Event> =
    compareBy<Event>({ it.occurredAt }, { it.recordedAt }, { it.id })
