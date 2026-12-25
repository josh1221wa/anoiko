# Data model: the event log

Status: **v1 draft** (2026-11-16). This is the platform-neutral contract: every app (Android, Wear OS, iOS, Apple Watch, web) stores and derives data exactly as described here, and must pass the cases in [`test-vectors/`](test-vectors/).

## Why an event log

Anoiko never stores "current streak = 47". It stores **what happened**, as an append-only list of events, and **derives** everything else (current streak, best streak, calendar, milestones, urge patterns) from that list.

- **Correct by construction:** editing a reset time or undoing a reset just adds an event, and every number is recomputed from the log.
- **Backup = export the log.** The encrypted backup file is the event list (format in [`backup-format.md`](backup-format.md)).
- **Sync-ready:** two devices merge by taking the union of their events. Nothing is ever overwritten, so there are no conflicts to resolve. See [Future: sync](#future-sync).

## Rules

1. **Append-only.** Events are never modified or deleted in place. Corrections are new events (see [Corrections](#corrections)).
2. **Unique IDs.** Every event has a UUIDv7 `id`. Merging two logs = set union by `id`.
3. **Order-independent.** Derivation must give the same result however the events are stored or received. Sort by `occurredAt`, then `recordedAt`, then `id`.
4. **Elapsed time, not calendar days, for streaks.** A streak day is a full 24 hours since the streak started. Time zones and daylight-saving changes never change a streak. Calendar dates are used only for the Progress calendar.
5. **Nothing leaves the device** in v1. The log lives in local storage only.

## Event envelope

Every event has these fields:

| Field | Type | Meaning |
|---|---|---|
| `id` | string, UUIDv7 | Unique, roughly time-ordered |
| `v` | integer | Event schema version, starts at `1` |
| `type` | string | One of the event types below |
| `habitId` | string, UUID | The habit this belongs to. v1 has exactly one habit, created at setup; the field exists so multiple habits can come later without migration |
| `occurredAt` | string, RFC 3339 UTC with milliseconds | When it happened. Can be in the past (e.g. "earlier today") but never in the future |
| `recordedAt` | string, RFC 3339 UTC with milliseconds | When this device wrote the event |
| `tz` | string, IANA zone | The device's time zone when recorded, e.g. `Europe/Amsterdam`. Informational; used for display |
| `deviceId` | string, UUID | A random ID created per install. Never a hardware ID |
| `payload` | object | Type-specific fields, below |

Example:

```json
{
  "id": "0193f4a2-7c1e-7b3a-9d2f-5e8a1c4b6d70",
  "v": 1,
  "type": "Relapsed",
  "habitId": "6f1c2a9e-3b4d-4e8f-9a1b-2c3d4e5f6a7b",
  "occurredAt": "2026-09-28T19:30:00.000Z",
  "recordedAt": "2026-09-28T19:31:12.402Z",
  "tz": "Europe/Amsterdam",
  "deviceId": "a7d3e1f0-5c2b-4a9e-8d7f-1b2c3d4e5f60",
  "payload": { "fromUrgeId": null }
}
```

## Event types (v1)

| Type | Payload | Written when |
|---|---|---|
| `HabitCreated` | `kind`: `porn` · `social_media` · `alcohol` · `smoking` · `other`; `label`: string ≤ 40 chars, only for `other`, else `null` | Onboarding step "Your habit". The label is never shown outside onboarding (see CLAUDE.md) |
| `StreakStarted` | `{}` | Onboarding: "Right now" or a picked date and time (`occurredAt`) |
| `Relapsed` | `fromUrgeId`: id of an `UrgeLogged` event or `null` | The reset sheet ("Begin again"), or logging an urge with outcome "I relapsed" |
| `UrgeLogged` | `strength`: 1–5; `triggers`: list of trigger ids; `customTrigger`: string ≤ 40 or `null`; `outcome`: `held` · `relapsed`; `note`: string ≤ 140 or `null` | Saving the "Log an urge" sheet. When `outcome` is `relapsed`, the app also writes a `Relapsed` event with `fromUrgeId` set |
| `ReasonsSet` | `reasons`: up to 3 items, each `{ "preset": <reason id> }` or `{ "text": <string ≤ 60> }` | Onboarding or Settings › Your reasons. The latest `ReasonsSet` wins |
| `EventRetracted` | `targetId`: id of the event being withdrawn | Undo after a reset, deleting an urge entry, or the first half of a time correction |

**Trigger ids:** `bored`, `stressed`, `lonely`, `tired`, `late_night`, `phone_in_bed`, `saw_something`, `other` (with `customTrigger`).

**Reason preset ids:** `present_for_loved_ones`, `trust_myself`, `focus`, `sleep`, `confidence`, `relationships`, `values`, `time_back`.

Display text for ids lives in each app's translations, never in the log, so the log stays language-neutral.

### What is *not* in the log

Per-device preferences stay out of the log and are never synced or backed up as events: app lock on/off, theme, and the "milestone seen" flags that stop a milestone card from showing twice. They live in a small local settings store.

## Corrections

- **Undo a reset** (the 10-second Undo): `EventRetracted { targetId: <Relapsed id> }`.
- **Delete an urge entry:** `EventRetracted { targetId: <UrgeLogged id> }`.
- **Edit a start or reset time** (Settings): `EventRetracted` for the old event, then a new `StreakStarted` or `Relapsed` with the corrected `occurredAt`.
- A retraction can't itself be retracted. To restore something, write it again as a new event.
- A retracted event is ignored everywhere in derivation, as if it had never been written.

## Delete everything

Settings › Delete everything **physically erases** the local database, the settings and the random `deviceId`. A fresh start gets a new one. It doesn't write an event. (When sync exists, it will also have to delete the synced copy; see [Future: sync](#future-sync).)

## Derivation

Let **live events** = all events whose `id` is not the `targetId` of any `EventRetracted`.

### Streak boundaries

- `start` = the earliest live `StreakStarted.occurredAt`.
- `boundaries` = `[start]` + every live `Relapsed.occurredAt` that is **after** `start`, sorted ascending. Relapses at or before `start` are ignored.
- **Completed streaks** = the durations between consecutive boundaries.
- **Current streak** = `now − last(boundaries)`.

### Numbers shown

- `currentDays` = floor(current streak / 24 h). The remainder is shown as hours and minutes. No seconds.
- `bestDays` = floor(max(all completed streaks, current streak) / 24 h).
- **Today's stone** is the outline stone for the day in progress. It "sets" (turns gold) when `currentDays` increases.

### Milestones

From [`milestones.json`](milestones.json):

- **Reached** = every milestone with `days ≤ currentDays`.
- **Next** = the first milestone with `days > currentDays`. `daysToNext = next.days − currentDays`. When all are reached, there is no next.
- A reset clears them, because `currentDays` restarts at 0.

### Progress calendar

Calendar dates use the device's **current** time zone.

- `relapsed`: a live `Relapsed.occurredAt` falls on that local date.
- `today`: the current local date, if not relapsed.
- `held`: a past local date on or after the date of `start` with no relapse.
- `future`: after today. `none`: before the date of `start`.
- Tapping a held day shows "day N of a M-day streak". Tapping a relapsed day shows the length of the streak that ended. Both include any live urges logged on that date.

### Urge patterns

Derived from live `UrgeLogged` events: counts per time-of-day bucket (morning 05–12, afternoon 12–17, evening 17–22, night 22–05, local time), most common triggers, and held vs relapsed counts.

## Storage

Each platform keeps the log in a local database table with the envelope fields as columns and `payload` as JSON. Derived values may be cached for speed, but the log is always the source of truth, and caches must be rebuildable from it.

## Future: sync

Not in v1. The model is designed so opt-in, end-to-end encrypted sync can be added without changing any of the above:

- **Merging** = union of events by `id`, then derive as usual.
- **Encryption:** a random data key encrypts events (AES-256-GCM) before they leave the device. That key is wrapped by a passphrase-derived key (Argon2id) and by a printable recovery key. New devices are linked by scanning a QR code on an existing device, or with the passphrase.
- **Transport, first choice:** the encrypted log stored in the user's own cloud storage, with Google Drive first (reaches Android, iOS and web; app-only file permissions; browser-based sign-in so de-Googled phones work), and iCloud and WebDAV/Nextcloud as options. No Anoiko server.
- **Later, only if needed:** an Anoiko-run end-to-end encrypted relay with anonymous accounts (no email), which can't read the data.
- **Delete everything with sync on** must also delete the synced copy and unlink devices.
