// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core.backup

import app.anoiko.core.EventFactory
import app.anoiko.core.EventTypes
import app.anoiko.core.HabitKind
import app.anoiko.core.Streaks
import app.anoiko.core.Timestamps
import kotlinx.datetime.TimeZone
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupServiceTest {
    private val fast = KdfParams(memoryKiB = 8_192, iterations = 1, parallelism = 1)
    private val service = BackupService(appLabel = "android test", kdf = fast)
    private val now = Timestamps.parse("2026-11-16T10:00:00.000Z")
    private val clock = object : kotlin.time.Clock {
        override fun now() = now
    }
    private val f = EventFactory("device-a", "habit", { "UTC" }, clock, Random(9))

    private val phoneLog = listOf(
        f.habitCreated(HabitKind.ALCOHOL),
        f.streakStarted(Timestamps.parse("2026-10-01T08:00:00.000Z")),
        f.relapsed(Timestamps.parse("2026-10-20T20:00:00.000Z")),
    )

    private val passphrase = "correct horse battery"

    @Test
    fun passphrasesNeedEightCharactersAndMustMatch() {
        assertEquals(PassphraseProblem.TOO_SHORT, service.checkPassphrase("short", "short"))
        assertEquals(PassphraseProblem.TOO_SHORT, service.checkPassphrase("1234567", "1234567"))
        assertEquals(PassphraseProblem.MISMATCH, service.checkPassphrase("longenough", "longenougH"))
        assertNull(service.checkPassphrase("longenough", "longenough"))
    }

    @Test
    fun exportingWithAShortPassphraseIsRefused() {
        var refused = false
        try {
            service.export(phoneLog, "short", now)
        } catch (_: IllegalArgumentException) {
            refused = true
        }
        assertTrue(refused)
    }

    @Test
    fun fileNamesNameTheAppAndTheLocalDateNeverTheHabit() {
        val lateEvening = Timestamps.parse("2026-11-16T23:30:00.000Z")
        assertEquals("anoiko-backup-2026-11-16.anoiko", service.fileName(lateEvening, TimeZone.UTC))
        // Already the 17th in Amsterdam.
        assertEquals("anoiko-backup-2026-11-17.anoiko", service.fileName(lateEvening, TimeZone.of("Europe/Amsterdam")))
        assertEquals("anoiko-backup-2026-01-05.anoiko", service.fileName(Timestamps.parse("2026-01-05T12:00:00.000Z"), TimeZone.UTC))
    }

    @Test
    fun anExportIsAnEncryptedFileThatRestoresEverything() {
        val file = service.export(phoneLog, passphrase, now)
        assertContentEquals("ANOIKOBK".encodeToByteArray(), file.copyOfRange(0, 8))

        val outcome = assertIs<ImportOutcome.Imported>(service.restore(file, passphrase, emptyList(), ImportMode.REPLACE))
        assertEquals(phoneLog.map { it.id }.toSet(), outcome.events.map { it.id }.toSet())
        assertEquals(3, outcome.added)
        assertEquals(0, outcome.skipped)
        assertEquals(Streaks.boundaries(phoneLog), Streaks.boundaries(outcome.events))
    }

    @Test
    fun mergeKeepsBothSidesAndRestoringTwiceChangesNothing() {
        val other = EventFactory("device-b", "habit", { "UTC" }, clock, Random(10))
        val tabletLog = listOf(other.urgeLogged(2, listOf("tired"), app.anoiko.core.UrgeOutcome.HELD).single())
        val file = service.export(phoneLog, passphrase, now)

        val first = assertIs<ImportOutcome.Imported>(service.restore(file, passphrase, tabletLog, ImportMode.MERGE))
        assertEquals(4, first.events.size)
        assertEquals(3, first.added)

        val second = assertIs<ImportOutcome.Imported>(service.restore(file, passphrase, first.events, ImportMode.MERGE))
        assertEquals(4, second.events.size)
        assertEquals(0, second.added)
    }

    @Test
    fun replaceDropsWhatWasOnThePhone() {
        val other = EventFactory("device-b", "habit", { "UTC" }, clock, Random(10))
        val localOnly = other.urgeLogged(2, listOf("tired"), app.anoiko.core.UrgeOutcome.HELD).single()
        val file = service.export(phoneLog, passphrase, now)

        val outcome = assertIs<ImportOutcome.Imported>(service.restore(file, passphrase, listOf(localOnly), ImportMode.REPLACE))

        assertTrue(outcome.events.none { it.id == localOnly.id })
        assertEquals(3, outcome.events.size)
    }

    @Test
    fun retractionsTravelWithTheBackup() {
        val withUndo = phoneLog + f.retracted(phoneLog[2].id)
        val file = service.export(withUndo, passphrase, now)
        val outcome = assertIs<ImportOutcome.Imported>(service.restore(file, passphrase, emptyList(), ImportMode.MERGE))
        assertTrue(outcome.events.any { it.type == EventTypes.EVENT_RETRACTED })
        assertEquals(1, Streaks.boundaries(outcome.events).size)
    }

    @Test
    fun everyFailureHasItsOwnReason() {
        val file = service.export(phoneLog, passphrase, now)

        assertEquals(ImportOutcome.Failed(ImportFailure.DECRYPT_FAILED), service.restore(file, "wrong passphrase", emptyList(), ImportMode.MERGE))
        assertEquals(ImportOutcome.Failed(ImportFailure.NOT_A_BACKUP), service.restore(ByteArray(10), passphrase, emptyList(), ImportMode.MERGE))
        assertEquals(ImportOutcome.Failed(ImportFailure.NOT_A_BACKUP), service.restore("x".repeat(100).encodeToByteArray(), passphrase, emptyList(), ImportMode.MERGE))

        val newer = file.copyOf().also { it[8] = 9 }
        assertEquals(ImportOutcome.Failed(ImportFailure.NEWER_VERSION), service.restore(newer, passphrase, emptyList(), ImportMode.MERGE))

        val unknownCipher = file.copyOf().also { it[35] = 7 }
        assertEquals(ImportOutcome.Failed(ImportFailure.UNSUPPORTED), service.restore(unknownCipher, passphrase, emptyList(), ImportMode.MERGE))

        val tampered = file.copyOf().also { it[file.size - 20] = (it[file.size - 20] + 1).toByte() }
        assertEquals(ImportOutcome.Failed(ImportFailure.DECRYPT_FAILED), service.restore(tampered, passphrase, emptyList(), ImportMode.MERGE))
    }
}
