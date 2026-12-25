// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core.backup

import app.anoiko.core.Event
import app.anoiko.core.EventLog
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

enum class ImportMode { MERGE, REPLACE }

enum class PassphraseProblem { TOO_SHORT, MISMATCH }

enum class ImportFailure { NOT_A_BACKUP, NEWER_VERSION, UNSUPPORTED, DECRYPT_FAILED, DAMAGED }

sealed interface ImportOutcome {
    /**
     * [events] is the log to keep from now on. [added] counts events that weren't there before
     * and [skipped] counts events in the file that were left out as malformed.
     */
    data class Imported(val events: List<Event>, val added: Int, val skipped: Int) : ImportOutcome
    data class Failed(val reason: ImportFailure) : ImportOutcome
}

/** Export and restore, on top of the byte-exact [BackupCodec]. All rules from spec/backup-format.md live here. */
class BackupService(
    private val codec: BackupCodec = BackupCodec(),
    /** Informational, written into the file for support (for example "android 1.0.0"). */
    private val appLabel: String = "android",
    /** Key-derivation cost for new files. Tests use a cheaper setting; the app uses the default. */
    private val kdf: KdfParams = KdfParams.DEFAULT,
) {
    /** The check for the Export screen: null when the passphrase is acceptable. */
    fun checkPassphrase(passphrase: String, repeat: String): PassphraseProblem? = when {
        passphrase.length < MIN_PASSPHRASE -> PassphraseProblem.TOO_SHORT
        passphrase != repeat -> PassphraseProblem.MISMATCH
        else -> null
    }

    fun export(events: List<Event>, passphrase: String, now: Instant): ByteArray {
        require(passphrase.length >= MIN_PASSPHRASE) { "Passphrase must be at least $MIN_PASSPHRASE characters" }
        return codec.write(BackupPayload(exportedAt = now, app = appLabel, events = events), passphrase, kdf)
    }

    /** `anoiko-backup-YYYY-MM-DD.anoiko`: names the app, never the habit. */
    fun fileName(now: Instant, zone: TimeZone): String {
        val date = now.toLocalDateTime(zone).date
        val month = date.month.number.toString().padStart(2, '0')
        val day = date.day.toString().padStart(2, '0')
        return "anoiko-backup-${date.year}-$month-$day.anoiko"
    }

    fun restore(file: ByteArray, passphrase: String, local: List<Event>, mode: ImportMode): ImportOutcome {
        return when (val result = codec.read(file, passphrase)) {
            is RestoreResult.Ok -> {
                val incoming = EventLog.merge(result.payload.events)
                val kept = when (mode) {
                    ImportMode.MERGE -> EventLog.merge(local, incoming)
                    ImportMode.REPLACE -> incoming
                }
                val localIds = local.mapTo(HashSet()) { it.id }
                val added = kept.count { it.id !in localIds }
                ImportOutcome.Imported(kept, added, result.skippedEvents)
            }
            RestoreResult.NotABackup -> ImportOutcome.Failed(ImportFailure.NOT_A_BACKUP)
            RestoreResult.NewerVersion -> ImportOutcome.Failed(ImportFailure.NEWER_VERSION)
            RestoreResult.Unsupported -> ImportOutcome.Failed(ImportFailure.UNSUPPORTED)
            RestoreResult.DecryptFailed -> ImportOutcome.Failed(ImportFailure.DECRYPT_FAILED)
            RestoreResult.Damaged -> ImportOutcome.Failed(ImportFailure.DAMAGED)
        }
    }

    companion object {
        const val MIN_PASSPHRASE = 8
    }
}
