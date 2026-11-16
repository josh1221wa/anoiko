// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BackupFilesTest {
    @Test
    fun aFileWithinTheLimitIsReadInFull() {
        val data = ByteArray(200_000) { (it % 251).toByte() }
        assertContentEquals(data, BackupFiles.readLimited(ByteArrayInputStream(data), max = 1_000_000))
    }

    @Test
    fun aFileExactlyAtTheLimitIsAccepted() {
        val data = ByteArray(1_000) { 7 }
        assertContentEquals(data, BackupFiles.readLimited(ByteArrayInputStream(data), max = 1_000))
    }

    @Test
    fun aFileOverTheLimitIsRefusedWithoutReadingItAll() {
        var served = 0L
        val endless = object : InputStream() {
            override fun read(): Int { served++; return 1 }
            override fun read(b: ByteArray, off: Int, len: Int): Int { served += len; return len }
        }
        assertNull(BackupFiles.readLimited(endless, max = 100_000))
        // It gave up soon after the limit instead of consuming the whole stream.
        assertEquals(true, served < 1_000_000)
    }

    @Test
    fun anEmptyFileReadsAsEmpty() {
        assertEquals(0, BackupFiles.readLimited(ByteArrayInputStream(ByteArray(0)))?.size)
    }

    @Test
    fun theLimitMatchesTheBackupSpec() {
        assertEquals(64 * 1024 * 1024, BackupFiles.MAX_BYTES)
    }
}
