# Backup file format

Status: **v1 draft** (2026-11-16). This is the byte-exact contract for the file created by Settings › Export backup and read by Restore. Every platform must write files that every other platform can read, and must open the sample files in [`test-vectors/backup.json`](test-vectors/backup.json).

## Goals

- **Portable:** a backup made on any platform restores on any other, including future versions of the app.
- **Private:** without the passphrase, the file reveals nothing except that it's an Anoiko backup, its format version and its approximate size.
- **Tamper-evident:** any change to any byte (header included) makes the restore fail cleanly.
- **Few dependencies:** the cipher is built into every platform (Android, iOS, the web). Only Argon2id needs a library.

## Cryptography

| Purpose | Algorithm | Notes |
|---|---|---|
| Passphrase → key | **Argon2id** (v1.3, RFC 9106) | 32-byte output. Parameters are stored in the file, so they can be raised later without a new format |
| Encryption | **AES-256-GCM** | 12-byte nonce, 16-byte tag. Native on Android (`javax.crypto`), iOS (CryptoKit) and the web (WebCrypto) |

Each file has a fresh random salt, so each file gets its own key, and the random nonce is never reused under the same key.

### Default parameters for new files (v1)

| Parameter | Value |
|---|---|
| Argon2id memory | 65,536 KiB (64 MiB) |
| Argon2id iterations | 3 |
| Argon2id parallelism | 1 |
| Salt | 16 random bytes |
| Nonce | 12 random bytes |

Parallelism is 1 because the web app's Argon2id runs on a single thread. On a mid-range phone, deriving the key should take about a second.

### Limits when reading

To avoid being stalled by a hostile file, readers reject files whose parameters fall outside these limits. They're far wider than anything Anoiko writes.

| Parameter | Accepted range |
|---|---|
| Memory | 8,192 – 1,048,576 KiB (8 MiB – 1 GiB) |
| Iterations | 1 – 10 |
| Parallelism | 1 – 8 |
| Whole file | up to 64 MiB |

### Passphrase handling

1. Normalize the passphrase to Unicode **NFC**, then encode it as **UTF-8**. Without this, the same passphrase typed on two platforms can produce different bytes.
2. Don't trim or change case.
3. When creating a backup, require at least 8 characters and show a strength hint. The app suggests a short passphrase made of a few words.

## File layout

All integers are unsigned and big-endian.

| Offset | Size | Field | Value in v1 |
|---|---|---|---|
| 0 | 8 | Magic | ASCII `ANOIKOBK` (`41 4E 4F 49 4B 4F 42 4B`) |
| 8 | 1 | Format version | `1` |
| 9 | 1 | KDF id | `1` = Argon2id v1.3 |
| 10 | 4 | Argon2id memory (KiB) | `65536` |
| 14 | 4 | Argon2id iterations | `3` |
| 18 | 1 | Argon2id parallelism | `1` |
| 19 | 16 | Salt | random |
| 35 | 1 | Cipher id | `1` = AES-256-GCM |
| 36 | 12 | Nonce | random |
| 48 | n | Ciphertext | the encrypted payload |
| 48 + n | 16 | GCM tag | authentication tag |

- The **header** is bytes 0–47. It's passed to AES-GCM as **associated data**, so tampering with any header field (for example lowering the Argon2id cost) breaks the tag.
- Most crypto APIs return the ciphertext with the tag appended. That's exactly bytes 48 to the end of the file.

## Encrypted payload

The plaintext is one UTF-8 JSON document (no byte-order mark):

```json
{
  "format": "anoiko-backup",
  "formatVersion": 1,
  "exportedAt": "2026-11-16T10:15:00.000Z",
  "app": "android 1.0.0",
  "events": [
    { "id": "…", "v": 1, "type": "HabitCreated", "habitId": "…", "occurredAt": "…", "recordedAt": "…", "tz": "…", "deviceId": "…", "payload": { … } }
  ]
}
```

- `events` is the **complete** event log, retractions included, in any order. The event format is defined in [`data-model.md`](data-model.md).
- Device-only settings (app lock, theme, "milestone seen" flags) are **not** included, since they belong to a device, not to the user's history.
- `app` is informational, for support. Readers must not depend on it.

## Writing a backup

1. Serialize the payload JSON.
2. Generate a fresh salt and nonce from the platform's secure random source.
3. Normalize and encode the passphrase, then derive the 32-byte key with Argon2id and the default parameters.
4. Build the 48-byte header.
5. Encrypt the payload with AES-256-GCM using the key, the nonce and the header as associated data.
6. Write `header ‖ ciphertext ‖ tag`, then wipe the key and passphrase from memory where the platform allows.

**File name:** `anoiko-backup-YYYY-MM-DD.anoiko`. It names the app, never the habit.

## Restoring a backup

Check in this order, and show the matching message:

| Check | If it fails, tell the user |
|---|---|
| Size ≥ 64 bytes and ≤ 64 MiB, magic is `ANOIKOBK` | "This isn't an Anoiko backup file." |
| Format version is supported | "This backup was made by a newer version of Anoiko. Update the app to restore it." |
| KDF id, cipher id and parameters are known and within limits | "This backup file is damaged or not supported." |
| AES-GCM decryption succeeds | "Wrong passphrase, or the file is damaged." (GCM can't tell the two apart.) |
| Payload JSON parses, `format` is `anoiko-backup` | "This backup file is damaged." |

Then validate each event:

- Events with an unknown `type` or a higher `v` than the app knows are **kept but ignored** in derivation, so a newer backup can be restored without losing data the app will understand after an update.
- Events that fail basic shape checks (missing `id`, `type` or timestamps) are skipped and counted, and the user is told how many.

### When the device already has data

- **Merge** (default): take the union of local and backup events by `id`, then derive as usual. Nothing is lost, and restoring the same file twice changes nothing.
- **Replace:** erase local data first, then import. Ask for confirmation, since it can't be undone.

## Versioning

- Any change to the layout, algorithms or defaults that older readers couldn't handle bumps the **format version**.
- New event types don't need a format bump; the event `v` field and the "keep but ignore" rule cover them.
- Raising Argon2id costs doesn't need a format bump either, because the parameters travel in the header.

## Future: sync

Encrypted sync will reuse the same building blocks (Argon2id, AES-256-GCM, the payload JSON), but with a long-lived random data key wrapped by the passphrase and a recovery key, instead of one key per file. That gets its own spec when sync is built.
