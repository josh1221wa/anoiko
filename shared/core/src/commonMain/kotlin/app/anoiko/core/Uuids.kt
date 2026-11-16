// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core

import kotlin.time.Instant
import kotlin.random.Random

/** UUID generation without a platform dependency (RFC 9562). */
object Uuids {
    /** Version 7: a 48-bit Unix-millisecond timestamp, then random bits. Sorts roughly by time. */
    fun v7(at: Instant, random: Random = Random.Default): String {
        val ms = at.toEpochMilliseconds()
        val bytes = random.nextBytes(16)
        for (i in 0 until 6) bytes[i] = (ms ushr (8 * (5 - i))).toByte()
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x70).toByte()
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
        return format(bytes)
    }

    /** Version 4: fully random. Used for device and habit ids. */
    fun v4(random: Random = Random.Default): String {
        val bytes = random.nextBytes(16)
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x40).toByte()
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
        return format(bytes)
    }

    private const val HEX = "0123456789abcdef"

    private fun format(bytes: ByteArray): String = buildString(36) {
        bytes.forEachIndexed { i, b ->
            if (i == 4 || i == 6 || i == 8 || i == 10) append('-')
            val v = b.toInt() and 0xFF
            append(HEX[v ushr 4]).append(HEX[v and 0x0F])
        }
    }
}
