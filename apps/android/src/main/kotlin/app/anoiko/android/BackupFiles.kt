// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.InputStream

/** Reading and writing the backup file the user picked through Android's file picker. */
object BackupFiles {
    /** The format's upper limit (spec/backup-format.md); anything larger isn't a backup. */
    const val MAX_BYTES = 64 * 1024 * 1024

    /** Reads at most [max] bytes. Returns null when the stream holds more, instead of running out of memory. */
    fun readLimited(input: InputStream, max: Int = MAX_BYTES): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > max) return null
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    fun read(resolver: ContentResolver, uri: Uri): ByteArray? =
        runCatching { resolver.openInputStream(uri)?.use { readLimited(it) } }.getOrNull()

    fun write(resolver: ContentResolver, uri: Uri, bytes: ByteArray): Boolean = runCatching {
        resolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } != null
    }.getOrDefault(false)

    fun displayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
