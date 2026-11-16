// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.core.backup

/** The few primitives the backup format needs (spec/backup-format.md, "Cryptography"). */
interface CryptoProvider {
    /** Argon2id v1.3 (RFC 9106). */
    fun argon2id(
        password: ByteArray,
        salt: ByteArray,
        memoryKiB: Int,
        iterations: Int,
        parallelism: Int,
        outLength: Int,
    ): ByteArray

    /** AES-256-GCM with a 16-byte tag. Returns ciphertext with the tag appended. */
    fun aesGcmEncrypt(key: ByteArray, nonce: ByteArray, aad: ByteArray, plaintext: ByteArray): ByteArray

    /** Returns the plaintext, or null if the tag doesn't verify (wrong key or tampered data). */
    fun aesGcmDecrypt(key: ByteArray, nonce: ByteArray, aad: ByteArray, ciphertextAndTag: ByteArray): ByteArray?

    /** Bytes from the platform's cryptographically secure random source. */
    fun randomBytes(count: Int): ByteArray
}

/** The platform's implementation. */
expect fun platformCrypto(): CryptoProvider

/** Unicode NFC normalization, so the same passphrase gives the same bytes on every platform. */
expect fun normalizeNfc(text: String): String
