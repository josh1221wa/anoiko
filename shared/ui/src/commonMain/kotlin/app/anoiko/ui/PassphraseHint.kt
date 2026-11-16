// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui

import app.anoiko.core.backup.BackupService

/** The hint under the passphrase field when creating a backup (spec/backup-format.md: "strength hint"). */
object PassphraseHint {
    private const val STRONG_LENGTH = 16

    fun text(passphrase: String): String {
        val length = passphrase.length
        val min = BackupService.MIN_PASSPHRASE
        return when {
            length == 0 -> "At least $min characters. A few random words work well."
            length < min -> "${min - length} more ${if (min - length == 1) "character" else "characters"} to go."
            length < STRONG_LENGTH -> "That works. A longer phrase is stronger."
            else -> "Strong."
        }
    }
}
