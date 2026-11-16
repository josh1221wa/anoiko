// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core.backup

import app.anoiko.core.EventFactory
import app.anoiko.core.HabitKind
import app.anoiko.core.Timestamps
import app.anoiko.core.UrgeOutcome
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BackupCodecTest {
    private val crypto = platformCrypto()
    private val codec = BackupCodec(crypto)

    /** Cheap parameters keep round-trip tests fast; the vectors test covers the real defaults. */
    private val fast = KdfParams(memoryKiB = 8_192, iterations = 1, parallelism = 1)

    private val clock = object : Clock {
        override fun now(): Instant = Timestamps.parse("2026-11-16T10:00:00.000Z")
    }
    private val factory = EventFactory("dev-1", "habit-1", { "Europe/Amsterdam" }, clock, Random(7))

    private fun samplePayload(): BackupPayload {
        val events = listOf(
            factory.habitCreated(HabitKind.PORN),
            factory.streakStarted(Timestamps.parse("2026-10-01T08:00:00.000Z")),
        ) + factory.urgeLogged(3, listOf("bored"), UrgeOutcome.HELD, note = "Ανοικοδομώ")
        return BackupPayload(exportedAt = clock.now(), app = "test", events = events)
    }

    @Test
    fun argon2idMatchesAnIndependentImplementation() {
        // Node's built-in Argon2id (which matches the RFC 9106 test vector) gives this output.
        val key = crypto.argon2id("password".encodeToByteArray(), ByteArray(16) { 1 }, 65_536, 3, 1, 32)
        assertEquals("29661e137750df9054176693d50d858c717c4da4aa852273131a082203946ee1", key.toHex())
    }

    @Test
    fun roundTrip() {
        val payload = samplePayload()
        val file = codec.write(payload, "correct horse battery staple", fast)
        val result = codec.read(file, "correct horse battery staple")
        assertIs<RestoreResult.Ok>(result)
        assertEquals(payload, result.payload)
        assertEquals(0, result.skippedEvents)
    }

    @Test
    fun headerLayoutMatchesSpec() {
        val salt = ByteArray(16) { it.toByte() }
        val nonce = ByteArray(12) { (100 + it).toByte() }
        val file = codec.write(samplePayload(), "pw", fast, salt, nonce)
        assertContentEquals("ANOIKOBK".encodeToByteArray(), file.copyOfRange(0, 8))
        assertEquals(1, file[8].toInt())
        assertEquals(1, file[9].toInt())
        assertContentEquals(byteArrayOf(0, 0, 0x20, 0), file.copyOfRange(10, 14)) // 8192 KiB
        assertContentEquals(byteArrayOf(0, 0, 0, 1), file.copyOfRange(14, 18))
        assertEquals(1, file[18].toInt())
        assertContentEquals(salt, file.copyOfRange(19, 35))
        assertEquals(1, file[35].toInt())
        assertContentEquals(nonce, file.copyOfRange(36, 48))
    }

    @Test
    fun freshSaltAndNonceEveryTime() {
        val a = codec.write(samplePayload(), "pw", fast)
        val b = codec.write(samplePayload(), "pw", fast)
        assertTrue(!a.copyOfRange(19, 48).contentEquals(b.copyOfRange(19, 48)))
    }

    @Test
    fun wrongPassphraseFails() {
        val file = codec.write(samplePayload(), "right one", fast)
        assertEquals(RestoreResult.DecryptFailed, codec.read(file, "wrong one"))
    }

    @Test
    fun anyChangedByteFails() {
        val file = codec.write(samplePayload(), "pw", fast)
        for (index in listOf(20, 40, 60, file.size - 1)) {
            val tampered = file.copyOf().also { it[index] = (it[index].toInt() xor 0x01).toByte() }
            assertEquals(RestoreResult.DecryptFailed, codec.read(tampered, "pw"), "byte $index")
        }
    }

    @Test
    fun passphraseIsNormalized() {
        val nfc = "Ανοικοδομώ"
        val nfd = "Ανοικοδομώ" // same text, accent as a separate combining mark
        val file = codec.write(samplePayload(), nfc, fast)
        assertIs<RestoreResult.Ok>(codec.read(file, nfd))
    }

    @Test
    fun rejectsJunkAndHostileFiles() {
        assertEquals(RestoreResult.NotABackup, codec.read(ByteArray(10), "pw"))
        assertEquals(RestoreResult.NotABackup, codec.read(ByteArray(200), "pw"))

        val file = codec.write(samplePayload(), "pw", fast)
        val newer = file.copyOf().also { it[8] = 2 }
        assertEquals(RestoreResult.NewerVersion, codec.read(newer, "pw"))

        val hugeMemory = file.copyOf().also { it[10] = 0x7F }
        assertEquals(RestoreResult.Unsupported, codec.read(hugeMemory, "pw"))

        val unknownCipher = file.copyOf().also { it[35] = 9 }
        assertEquals(RestoreResult.Unsupported, codec.read(unknownCipher, "pw"))
    }

    @Test
    fun fileNameNamesTheAppOnly() {
        assertEquals("anoiko-backup-2026-11-16.anoiko", BackupCodec.fileName(LocalDate(2026, 11, 16)))
    }

    private fun ByteArray.toHex() = joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
