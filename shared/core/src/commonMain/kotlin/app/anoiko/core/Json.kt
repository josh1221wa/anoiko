// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json

/** The one JSON configuration used for the event log, the store and backups. */
val AnoikoJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = true
}

/** Timestamps are stored as RFC 3339 UTC with exactly three fractional digits (spec/data-model.md). */
object Timestamps {
    /** Drops anything finer than a millisecond. */
    fun truncate(instant: Instant): Instant = Instant.fromEpochMilliseconds(instant.toEpochMilliseconds())

    fun format(instant: Instant): String {
        val t = truncate(instant).toLocalDateTime(TimeZone.UTC)
        return buildString {
            append(t.year.toString().padStart(4, '0')).append('-')
            append(t.month.number.pad(2)).append('-')
            append(t.day.pad(2)).append('T')
            append(t.hour.pad(2)).append(':')
            append(t.minute.pad(2)).append(':')
            append(t.second.pad(2)).append('.')
            append((t.nanosecond / 1_000_000).pad(3)).append('Z')
        }
    }

    fun parse(text: String): Instant = Instant.parse(text)

    private fun Int.pad(width: Int) = toString().padStart(width, '0')
}

object InstantMillisSerializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("app.anoiko.core.Instant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(Timestamps.format(value))

    override fun deserialize(decoder: Decoder): Instant = Timestamps.parse(decoder.decodeString())
}
