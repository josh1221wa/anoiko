// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core.backup

import app.anoiko.core.AnoikoJson
import app.anoiko.core.Event
import app.anoiko.core.InstantMillisSerializer
import app.anoiko.core.Timestamps
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The decrypted contents of a backup file. */
@Serializable
data class BackupPayload(
    val format: String = FORMAT,
    val formatVersion: Int = FORMAT_VERSION,
    @Serializable(with = InstantMillisSerializer::class) val exportedAt: Instant,
    val app: String,
    val events: List<Event>,
) {
    companion object {
        const val FORMAT = "anoiko-backup"
        const val FORMAT_VERSION = 1
    }
}

data class KdfParams(val memoryKiB: Int, val iterations: Int, val parallelism: Int) {
    companion object {
        /** Defaults for new files (spec/backup-format.md). */
        val DEFAULT = KdfParams(memoryKiB = 65_536, iterations = 3, parallelism = 1)
    }
}

/** The outcome of opening a backup, in the order the spec checks them. */
sealed interface RestoreResult {
    /** [skippedEvents] counts events that failed basic shape checks and were left out. */
    data class Ok(val payload: BackupPayload, val skippedEvents: Int) : RestoreResult
    data object NotABackup : RestoreResult
    data object NewerVersion : RestoreResult
    data object Unsupported : RestoreResult
    data object DecryptFailed : RestoreResult
    data object Damaged : RestoreResult
}

/** Reads and writes backup files byte-for-byte as in spec/backup-format.md. */
class BackupCodec(private val crypto: CryptoProvider = platformCrypto()) {

    fun write(payload: BackupPayload, passphrase: String, params: KdfParams = KdfParams.DEFAULT): ByteArray {
        val salt = crypto.randomBytes(SALT_LEN)
        val nonce = crypto.randomBytes(NONCE_LEN)
        return write(payload, passphrase, params, salt, nonce)
    }

    /** Deterministic variant for tests. Never reuse a salt or nonce in real use. */
    internal fun write(
        payload: BackupPayload,
        passphrase: String,
        params: KdfParams,
        salt: ByteArray,
        nonce: ByteArray,
    ): ByteArray {
        require(salt.size == SALT_LEN && nonce.size == NONCE_LEN)
        val header = ByteArray(HEADER_LEN)
        MAGIC.copyInto(header, 0)
        header[8] = FORMAT_VERSION.toByte()
        header[9] = KDF_ARGON2ID.toByte()
        header.putIntBE(10, params.memoryKiB)
        header.putIntBE(14, params.iterations)
        header[18] = params.parallelism.toByte()
        salt.copyInto(header, 19)
        header[35] = CIPHER_AES256_GCM.toByte()
        nonce.copyInto(header, 36)

        val key = deriveKey(passphrase, salt, params)
        val plaintext = AnoikoJson.encodeToString(BackupPayload.serializer(), payload).encodeToByteArray()
        val body = try {
            crypto.aesGcmEncrypt(key, nonce, header, plaintext)
        } finally {
            key.fill(0)
        }
        return header + body
    }

    fun read(file: ByteArray, passphrase: String): RestoreResult {
        if (file.size < MIN_FILE || file.size > MAX_FILE) return RestoreResult.NotABackup
        if (!file.copyOfRange(0, 8).contentEquals(MAGIC)) return RestoreResult.NotABackup
        if (file[8].toInt() and 0xFF != FORMAT_VERSION) return RestoreResult.NewerVersion

        val params = KdfParams(
            memoryKiB = file.getIntBE(10),
            iterations = file.getIntBE(14),
            parallelism = file[18].toInt() and 0xFF,
        )
        val known = (file[9].toInt() and 0xFF) == KDF_ARGON2ID && (file[35].toInt() and 0xFF) == CIPHER_AES256_GCM
        if (!known ||
            params.memoryKiB !in MEMORY_LIMITS ||
            params.iterations !in ITERATION_LIMITS ||
            params.parallelism !in PARALLELISM_LIMITS
        ) {
            return RestoreResult.Unsupported
        }

        val header = file.copyOfRange(0, HEADER_LEN)
        val key = deriveKey(passphrase, file.copyOfRange(19, 35), params)
        val plaintext = try {
            crypto.aesGcmDecrypt(key, file.copyOfRange(36, 48), header, file.copyOfRange(HEADER_LEN, file.size))
        } finally {
            key.fill(0)
        } ?: return RestoreResult.DecryptFailed

        return parsePayload(plaintext.decodeToString())
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, params: KdfParams): ByteArray {
        val password = normalizeNfc(passphrase).encodeToByteArray()
        return try {
            crypto.argon2id(password, salt, params.memoryKiB, params.iterations, params.parallelism, KEY_LEN)
        } finally {
            password.fill(0)
        }
    }

    /** Lenient on events (skips malformed ones), strict on the envelope. */
    private fun parsePayload(json: String): RestoreResult {
        val root = runCatching { AnoikoJson.parseToJsonElement(json).jsonObject }.getOrNull()
            ?: return RestoreResult.Damaged
        if (root.string("format") != BackupPayload.FORMAT) return RestoreResult.Damaged
        val exportedAt = root.string("exportedAt")?.let { runCatching { Timestamps.parse(it) }.getOrNull() }
            ?: return RestoreResult.Damaged
        val rawEvents = root["events"] as? JsonArray ?: return RestoreResult.Damaged

        var skipped = 0
        val events = rawEvents.mapNotNull { element ->
            runCatching { AnoikoJson.decodeFromJsonElement<Event>(element) }
                .getOrNull()
                ?.takeIf { it.id.isNotBlank() && it.type.isNotBlank() }
                .also { if (it == null) skipped++ }
        }
        val payload = BackupPayload(
            formatVersion = (root["formatVersion"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: FORMAT_VERSION,
            exportedAt = exportedAt,
            app = root.string("app").orEmpty(),
            events = events,
        )
        return RestoreResult.Ok(payload, skipped)
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.jsonPrimitive?.contentOrNull

    companion object {
        val MAGIC = "ANOIKOBK".encodeToByteArray()
        const val FORMAT_VERSION = 1
        const val KDF_ARGON2ID = 1
        const val CIPHER_AES256_GCM = 1
        const val HEADER_LEN = 48
        const val SALT_LEN = 16
        const val NONCE_LEN = 12
        const val KEY_LEN = 32
        const val MIN_FILE = 64
        const val MAX_FILE = 64 * 1024 * 1024
        val MEMORY_LIMITS = 8_192..1_048_576
        val ITERATION_LIMITS = 1..10
        val PARALLELISM_LIMITS = 1..8

        /** Suggested file name; names the app, never the habit. */
        fun fileName(date: kotlinx.datetime.LocalDate): String = "anoiko-backup-$date.anoiko"
    }
}

private fun ByteArray.putIntBE(offset: Int, value: Int) {
    this[offset] = (value ushr 24).toByte()
    this[offset + 1] = (value ushr 16).toByte()
    this[offset + 2] = (value ushr 8).toByte()
    this[offset + 3] = value.toByte()
}

/** Unsigned 32-bit read; values above Int.MAX_VALUE become negative and fail the limit checks. */
private fun ByteArray.getIntBE(offset: Int): Int =
    ((this[offset].toInt() and 0xFF) shl 24) or
        ((this[offset + 1].toInt() and 0xFF) shl 16) or
        ((this[offset + 2].toInt() and 0xFF) shl 8) or
        (this[offset + 3].toInt() and 0xFF)
