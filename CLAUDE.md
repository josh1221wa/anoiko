# Anoiko

A habit-recovery streak app. It counts how long a user has stayed clean from a bad habit. It works for any habit someone wants to leave behind. No single habit is the focus, in the app or in any copy about it (decided 2026-12-25).

## Brand

- **Name:** Anoiko (say "AN-oy-ko")
- **Tagline / origin:** "anoikodomó — I rebuild"
- **Etymology:** from the Greek ανοικοδομώ (anoikodomó), "I rebuild / reconstruct", from ana- (again/up) + oikodomeō (to build). The same word appears in Acts 15:16 ("I will rebuild its ruins"). That's an optional hook for faith-minded users, not the main angle.
- **Tone:** calm, dignified, non-shaming. Recovery is rebuilding, not punishment. A relapse brings the wall down and the user rebuilds from zero. Only the best streak is kept, as the height to beat.

## Decisions

| Area | Decision |
|---|---|
| Platforms | **Android first**, then Wear OS, iOS, Apple Watch and web, in that order |
| Tech stack | **Kotlin Multiplatform + Compose Multiplatform** (decided 2026-11-16). See Tech stack below |
| Repo | **One monorepo** with each platform in its own folder. See Tech stack below |
| Accounts / storage | **Local-only.** No accounts, no server; data never leaves the device. Backup is an encrypted export/import file the user controls |
| License / money | **Open source under GPL-3.0-or-later, free forever.** No monetization, ads, paywalls or in-app purchases |
| Distribution | **GitHub Releases** (a signed APK, since 1.0.0 on 2026-12-25), while Google Play is on hold for now. The website in `site/` goes on GitHub Pages; no domain of our own (decided 2026-12-25) |

## v1 scope

1. **Counter:** days, hours and minutes since the last relapse, with a reset (relapse) button.
2. **Stats:** current streak and best streak only. No total clean days: a relapse resets the counter, wall and milestones, and only the best streak stays as a number (decided 2026-11-15). Past days stay in the calendar and the urge log is kept.
3. **Milestones:** 19 named levels, from First stone (day 1) to Parthenon (day 3,650). See Design below.
4. **Progress calendar:** a month view of held and relapsed days.
5. **Urge log + panic button:** an optional log of urges (strength, triggers, outcome), plus the Steady screen for riding out an urge.
6. **App lock:** the phone's own fingerprint, face or screen lock (PIN, pattern or password), asked each time the app opens (decided 2026-11-16). Anoiko stores no PIN or secret of its own, and the prompt never mentions the habit. It also locks when the app is left through the file picker for a backup, so the user unlocks again on return (decided 2026-12-25). When it's on, the recent-apps preview is also hidden. It can only be turned on when the phone has a screen lock set up. If that screen lock is removed later, Anoiko stays locked, says why and offers a button to Android's screen lock setup; it never unlocks or turns app lock off by itself. The lock screen (mockup 17) shows the mark, the name, a round fingerprint button and "Use PIN instead", which opens the same prompt with the phone's own PIN, pattern or password. Mockup 17b shows it without a screen lock.
7. **Backup:** encrypted export/import file (follows from the local-only decision).

**Not in v1:** journal, reminders/notifications, a multiple-habit UI, sync, accounts. Don't build them unless the user asks.

## Future design choices (not in v1)

- **Cloud sync, opt-in and end-to-end encrypted.** The event log makes it possible without changing the data model: devices merge by taking the union of events. Events are encrypted on the device (AES-256-GCM, as in the backup format) with a random data key, which is wrapped by a passphrase-derived key (Argon2id) and a printable recovery key. New devices are linked by QR code or passphrase.
  - **First choice: the user's own cloud storage, no Anoiko server.** Google Drive first (it works on Android, iOS and web), using permissions limited to Anoiko's own files and browser-based sign-in so de-Googled phones and F-Droid builds work. iCloud and WebDAV/Nextcloud are options.
  - **Later, only if needed:** an Anoiko-run relay that only ever sees ciphertext, with anonymous accounts (no email).
  - **Rules if sync is built:** off by default; the app must work fully offline; the "no network calls" rule becomes "no network calls except opt-in, end-to-end encrypted sync"; and Delete everything must also delete the synced copy. Be honest in the UI that the cloud provider can see Anoiko is connected, and that losing both the passphrase and the recovery key means the synced data is gone.
- **Phone ↔ watch** sync uses the platforms' local device-to-device channels and never needs the cloud.

## Tech stack (decided 2026-11-16)

The goals are a consistent feel on every platform, native performance and long-term safety. Rules and logic are written once and shared. Android and iOS also share one UI (`shared/ui`); the watches, and perhaps the web, get their own.

| Platform | UI | Logic |
|---|---|---|
| Android (first) | Compose Multiplatform | Shared Kotlin Multiplatform core |
| iOS | Compose Multiplatform, the same UI code as Android | Shared core |
| Wear OS | Compose for Wear OS | Shared core |
| Apple Watch | SwiftUI | Shared core, used from Swift as a compiled library |
| Web (last) | Compose Multiplatform for Web, or a small TypeScript UI (decide then; Compose for Web was still maturing) | Shared core compiled for the web |

- **Shared core (`shared/`):** streak and time math (kotlinx-datetime, correct across time zones and DST), milestones, local storage (an append-only JSON Lines file behind the `EventStore` interface; it can be swapped for a database later if needed), and the encrypted backup format. That's Argon2id key derivation (Bouncy Castle on Android) + AES-256-GCM (built into every platform), defined byte-for-byte in [`spec/backup-format.md`](spec/backup-format.md), so a backup made on one platform opens on any other. The wall, house and settlement drawings live in `shared/ui`.
- **Data model: an append-only event log** (decided 2026-11-16). Store what happened (`StreakStarted`, `Relapsed`, `UrgeLogged`, `ReasonsSet`, `EventRetracted`, …), never derived numbers. Current streak, best streak, calendar and milestones are always computed from the log, and corrections are new events. The full contract is in [`spec/data-model.md`](spec/data-model.md), the milestone list in [`spec/milestones.json`](spec/milestones.json) and the shared cases in [`spec/test-vectors/`](spec/test-vectors/). Every platform's core must pass them.
- **Platform-specific layers stay thin:** biometrics, haptics, the system share sheet and file picker, and app lifecycle (e.g. hiding the recent-apps preview).
- **Build order:** shared core + Android → Wear OS → iOS → Apple Watch → web.
- **Shared contract:** every platform must pass the same test cases for streak math and the same sample backup files. Keep these in `spec/`, along with the milestone list as one data file and the design tokens as JSON.
- **Planned repo layout** (create folders only when work on them starts):

  ```
  spec/        data-model.md, backup-format.md, milestones.json, test-vectors/, tools/ (exist); design tokens (to come)
  design/      mockups (exists)
  site/        website for GitHub Pages; `node site/build.mjs` builds it (exists)
  shared/core  Kotlin Multiplatform core: event log, derivation, backup (exists)
  shared/ui    Compose Multiplatform UI: theme, wall, screens (exists)
  apps/        android/ (exists); wear/, ios/, watch/, web/ later
  ```

  CI runs one workflow per app, triggered only when that app's folder or something it is built from (such as `shared/` or `spec/`) changes. The website has its own workflow, which skips itself while the repository is private.
- **Releases:** tag them per platform, e.g. `android/v1.0.0`. The tag must match `versionName`; pushing it makes GitHub test, sign and publish the APK. The steps and the signing key are described in [`apps/android/RELEASING.md`](apps/android/RELEASING.md). Every update must be signed with that same key.
- **Toolchain** (as of 2026-11-16): Gradle 9.6, Android Gradle Plugin 9.5 (built-in Kotlin, so no `kotlin-android` plugin), Kotlin 2.4, Compose Multiplatform 1.12, compileSdk/targetSdk 37, minSdk 26. Shared modules use `com.android.kotlin.multiplatform.library` with `kotlin { android { … } }`, shared tests live in `src/commonTest`, and tests that need the JVM in `src/androidHostTest`. Time uses the standard library's `kotlin.time.Instant`/`Clock`; kotlinx-datetime only provides time zones and dates.
- **Building and testing** (needs a JDK 17+ and the Android SDK; Android Studio's bundled JDK works: set `JAVA_HOME` to its `jbr` folder):
  - All core tests, including the shared `spec/test-vectors`: `./gradlew :shared:core:testAndroidHostTest`
  - Shared UI tests: `./gradlew :shared:ui:testAndroidHostTest`
  - Android app tests: `./gradlew :apps:android:testDebugUnitTest`
  - Debug APK: `./gradlew :apps:android:assembleDebug`
  - Dependency versions all live in `gradle/libs.versions.toml`.
  - Every new rule in the core gets a test; changes to streak math or the backup format also need new cases in `spec/test-vectors/`.
- **Android privacy settings:** the app has no `INTERNET` permission, and Android's own cloud backup and device-transfer are disabled (`allowBackup="false"` plus `data_extraction_rules.xml`). The AndroidX emoji initializer is removed in the manifest, because it asks the phone's font service (such as Google Play services) for an emoji font. Keep it that way.
- **iOS constraints:** building, signing and the Simulator require macOS. The plan is GitHub Actions macOS runners (free for public repos) to build and upload to TestFlight. There's no iPhone available, so test on the Simulator through a cloud Mac, with TestFlight testers and a device lab before launch. Publishing needs an Apple Developer Program membership. Development of the shared core and UI happens on Windows.

## Design (drafted 2026-11-15, built in Android 1.0)

Full mockups live in [`design/`](design/README.md): foundations, app map, every screen with its variants, and the two building-stage boards. Source files are in `design/canvas-source/`, and standalone pages are in `design/mockups/` (start at `index.html`). The mockups and this file must stay in sync: when a decision changes, update both. After changing the source files, run `node design/build-previews.mjs`.

- **Onboarding (3 steps after Welcome):**
  - **Habit:** nothing is preselected, and Continue stays off until a habit is picked (decided 2026-12-25). Pick from a preset list, or "Something else" with a name of up to 40 characters. The choice changes nothing else for now: everyone gets the same trigger chips, and tuning them to the habit is left for later (decided 2026-12-25). It is never shown elsewhere. The streak can't be renamed anywhere, and Today always says "My streak".
  - **Reasons:** tap up to 3 preset chips, or "Write your own" (one, up to 60 characters). Skippable.
  - **Privacy:** a single app-lock switch (off and explained when the phone has no screen lock). Welcome also offers "Restore from a backup file".

- **Themes:** follows the phone's light/dark setting unless the user picks one in Settings. *Night* (dark, signature look): ink `#10141C`, slate `#19202B`, raised `#222A37`, seam `#2C3443`, parchment text `#ECE7DC`, fog `#8A93A2`, lamp gold `#D2A85A`, dusk `#6E8FA3`, stones `#3A4353` / `#4A5465`. *Parchment* (light): `#F3EEE4` / `#FBF8F2` / `#EAE3D5` / `#DDD3C1`, ink text `#161B24`, pebble `#5E6675`, gold `#C99A45`, gold text `#8C6420`, dusk `#3F6479`, stones `#C9BEA9` / `#B3A68E`. Gold is the only accent. **No red anywhere**; a reset is not an error.
- **Type:** Literata (counter, headings; supports Greek) + Inter (UI; tabular figures for time). Both OFL, bundled in the app. Bundled as Compose resources in `shared/ui/src/commonMain/composeResources/font` (Literata Light, Regular, Medium; Inter Regular, Medium, SemiBold), with their licences in `third_party/fonts/`. Add a weight there before using a new one.
- **Signature visual, the wall:** stones are laid bottom-up in staggered courses, one a day for the first 30 days and then more slowly (see Milestones), so each milestone arrives with its drawing finished. Stones are gold; the next stone to be laid is an outline. **A relapse brings the whole wall down** (a short, quiet fall animation) and building starts again from the first stone. No past stones are kept.
- **Milestones:** First stone 1, Footing 3, Foundation 7, First course 14, Wall 30, Arch 60, Keystone 90, Roof 180, Home 365 (days), then settlement levels at fixed day counts (365 days per year, never calendar dates, so countdowns are exact): Hearth 548, Hamlet 730, Village 1,095, Agora 1,460, Town 1,825, Walled town 2,190, Polis 2,555, Acropolis 2,920, Theatre 3,285, Parthenon 3,650 (final stage). That's one level every year from year 2 to year 10. Countdowns on Today are shown in days, except during the last day before a milestone, which counts hours rounded up ("First stone in 24 h", mockup 07). After Home, Today zooms out to the settlement: the user's house stays gold with a lit door, and the other buildings are lighter. From Home (day 365) on, the reset sheet uses gentler copy ("Your town comes down. 1,825 days stay your best, and you already know how to build one."), naming what the current streak has built: house (Home, Hearth), hamlet, village (Village, Agora), town (Town, Walled town) or city (Polis on). Milestones track the current streak and clear on reset. The wall grows into a house as a fixed plan (design/mockups, Wall stages): plain courses until 60 days, then a wall with an arched opening of seven stones (60), a keystone set in parchment (90), a stepped gable roof made of stones (180), and a two-stone chimney with a lit doorway (365). The stone counts are those of the mockup cards: 14 stones at day 14, 30 at 30, 47 at 60, 55 at 90, 78 at 180 and 80 at 365. The count grows in a straight line between those days (rounded to a whole stone), so the first 30 days lay one stone a day, then the wall grows more slowly toward the next card. Stones keep the mockup's size and fill the plan's spots in order, bottom-up (the keystone is set in parchment when the Keystone card is reached). Spots still to fill are not drawn, and nothing changes shape or shrinks. After Home the settlement scenes (Hearth to Parthenon) are the mockup's ten fixed pictures, one per level. A new stone fills in gently, and a reset brings the wall down in a short, quiet fall. The Today boards 05–08 draw the early wall as flat rows of 12; the Wall stages board (rows of 9 and 8) is what the app draws for every day, so the wall never changes shape at day 60. A slider page, `design/wall-by-day.html`, is generated from the app's own code and shows any day.
- **Navigation:** three bottom tabs (Today · Urges · Progress), with Settings behind an icon on Today. "I feel an urge" is the primary action on Today; "Reset counter" is a quiet button that opens a confirm sheet, with Undo for 10 s afterwards.
- **Progress tab:** current and best streak, a month calendar, then the milestone list. In the calendar, days are held (gold), relapsed (dusk outline) or today (gold outline), with future days dimmed. Users swipe or tap the arrows to move between months. Tapping a day shows its place in the streak or the relapse, plus any urges logged. The calendar is driven by resets only, so it works even if no urges are logged.
- **Urges tab:** patterns by time of day and trigger, plus recent entries. It has a gentle empty state ("No urges logged yet"), and logging is always optional.
- **Settings:** App lock, Theme (follow system, Parchment or Night), Edit start or reset times (a time can move but not pass its neighbours), Your reasons, Export / Import backup (passphrase of at least 8 characters; restore can Merge or Replace), Delete everything (erases the log, every setting and the random install ID), and About (open source, version, and the privacy policy: `PRIVACY.md` itself, copied into the app at build time, so it can be read offline and may only use the simple Markdown `PolicyText` reads).
- **Reset sheet:** asks "When did it happen?" (just now, earlier today, or a picked date and time, never before the current streak began or in the future), with a "Log what led to it" checkbox that is on by default (after "Begin again" it opens Log an urge). Milestone cards show once per streak, so reaching a level again after a reset shows its card again.
- **Steady (panic) screen:** always uses Night. It has breathing (4 in · 4 hold · 6 out), the user's own reasons and a 10-minute ride-it-out timer. "It passed" opens Log an urge, and "Close" just leaves.
- **Log an urge:** strength 1–5 (starts at 3), trigger chips ("Other" adds a text field of up to 40 characters), outcome held or relapsed, and an optional note of up to 140 characters. The time can be changed ("Tonight, 23:40 · Change"). Saving "I relapsed" opens the reset sheet "Begin a new course" (mockup: "relapsed opens Reset"); confirming writes the urge and its linked `Relapsed` event at the chosen time and shows the same Undo bar as Reset, which takes back both events.
- **Time display:** days + hours + minutes; no ticking seconds.

## Hard rules

- **Never use "NoFap"** anywhere: app name, store title or subtitle, icon, domain, marketing copy, UI text, or code identifiers. It is a registered US trademark of NoFap LLC (Reg. 4724471, covering habit-tracking tech for porn/masturbation), and their guidelines forbid using it in apps. Use generic terms instead: "habit recovery tracker", "streak counter".
- **Privacy first.** Anoiko is for users worldwide and handles some of the most sensitive data there is. Data about someone's sex life or health is protected under laws such as the EU GDPR (special-category data, Art. 9), and similar rules exist in many other countries. Design to the strictest standard, so the app is acceptable everywhere:
  - no network calls, analytics, tracking SDKs, ad SDKs or remote crash reporting that sends user data
  - the habit is never named on any screen after onboarding, in the app label or in notifications; with app lock on, the recent-apps preview is hidden too
  - all data stored on the device; exports encrypted
- **Copy tone:** never shaming, guilt-inducing or gamified-punitive. A relapse is a restart of the rebuild, not a failure.
- **Open source:** don't commit secrets, keys or personal data to the repo.

## Open items

- [ ] Before launch, check the name "Anoiko" with EUIPO, BOIP (Benelux) and Google Play
- [ ] Privacy policy: written in `PRIVACY.md` and shown in the app under Settings › About. Google Play requires one even when no data is collected, at a public URL. The website provides that (`privacy.html`, built from `PRIVACY.md`) once the repo is public and Pages is on. The developer name in it must match the store listing. Update it whenever the app handles data differently
- [ ] Review the English wording of the milestone cards and the other new screens before launch, and move all text into translations when other languages start
- [ ] Settings › "Open source, free forever · View the code": once the repository is public, make it open the repo (it shows an About note for now). Opening a browser needs no INTERNET permission
