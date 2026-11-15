# Anoiko

A habit-recovery streak app. It counts how long a user has stayed clean from a bad habit. The main use case is quitting porn/masturbation, but the app must work for any habit.

## Brand

- **Name:** Anoiko (say "AN-oy-ko")
- **Tagline / origin:** "anoikodomó — I rebuild"
- **Etymology:** from the Greek ανοικοδομώ (anoikodomó), "I rebuild / reconstruct", from ana- (again/up) + oikodomeō (to build). The same word appears in Acts 15:16 ("I will rebuild its ruins"). That's an optional hook for faith-minded users, not the main angle.
- **Tone:** calm, dignified, non-shaming. Recovery is rebuilding, not punishment. A relapse brings the wall down and the user rebuilds from zero. Only the best streak is kept, as the height to beat.

## Decisions

| Area | Decision |
|---|---|
| Platform | **Android only** for now (iOS may come later) |
| Tech stack | **Not decided yet.** Don't pick a framework or scaffold a project until the user chooses one |
| Accounts / storage | **Local-only.** No accounts, no server; data never leaves the device. Backup is an encrypted export/import file the user controls |
| License / money | **Open source under GPL-3.0-or-later, free forever.** No monetization, ads, paywalls or in-app purchases |

## v1 scope

1. **Counter:** days, hours and minutes since the last relapse, with a reset (relapse) button.
2. **Stats:** current streak and best streak only. No total clean days: a relapse resets everything except the best streak (decided 2026-11-15).
3. **Milestones:** 19 named levels, from First stone (day 1) to Parthenon (day 3,650). See Design below.
4. **Progress calendar:** a month view of held and relapsed days.
5. **Urge log + panic button:** an optional log of urges (strength, triggers, outcome), plus the Steady screen for riding out an urge.
6. **App lock:** fingerprint or PIN. When it's on, the recent-apps preview is also hidden.
7. **Backup:** encrypted export/import file (follows from the local-only decision).

**Not in v1:** journal, reminders/notifications, a multiple-habit UI, sync, accounts. Don't build them unless the user asks.

## Design (first draft, 2026-11-15)

Full mockups live in [`design/`](design/README.md): foundations, app map, every screen with its variants, and the two building-stage boards. Source files are in `design/canvas-source/`, and standalone pages are in `design/mockups/` (start at `index.html`). The mockups and this file must stay in sync: when a decision changes, update both. After changing the source files, run `node design/build-previews.mjs`.

- **Onboarding (3 steps after Welcome):**
  - **Habit:** pick from a preset list, or "Something else" with a name of up to 40 characters. The choice only tunes the suggested triggers and is never shown elsewhere. The streak can't be renamed anywhere, and Today always says "My streak".
  - **Reasons:** tap up to 3 preset chips, or "Write your own". Skippable.
  - **Privacy:** a single app-lock switch.

- **Themes:** follows the phone's light/dark setting. *Night* (dark, signature look): ink `#10141C`, slate `#19202B`, raised `#222A37`, seam `#2C3443`, parchment text `#ECE7DC`, fog `#8A93A2`, lamp gold `#D2A85A`, dusk `#6E8FA3`, stones `#3A4353` / `#4A5465`. *Parchment* (light): `#F3EEE4` / `#FBF8F2` / `#EAE3D5` / `#DDD3C1`, ink text `#161B24`, pebble `#5E6675`, gold `#C99A45`, gold text `#8C6420`, dusk `#3F6479`, stones `#C9BEA9` / `#B3A68E`. Gold is the only accent. **No red anywhere**; a reset is not an error.
- **Type:** Literata (counter, headings; supports Greek) + Inter (UI; tabular figures for time). Both OFL, bundled in the app.
- **Signature visual, the wall:** 1 stone = 1 clean day, laid bottom-up in staggered courses. Stones are gold; today's stone is an outline until it sets at 24 h. **A relapse brings the whole wall down** (a short, quiet fall animation) and building starts again from the first stone. No past stones are kept.
- **Milestones:** First stone 1, Footing 3, Foundation 7, First course 14, Wall 30, Arch 60, Keystone 90, Roof 180, Home 365 (days), then settlement levels at fixed day counts (365 days per year, never calendar dates, so countdowns are exact): Hearth 548, Hamlet 730, Village 1,095, Agora 1,460, Town 1,825, Walled town 2,190, Polis 2,555, Acropolis 2,920, Theatre 3,285, Parthenon 3,650 (final stage). That's one level every year from year 2 to year 10. Countdowns on Today are always shown in days. After Home, Today zooms out to the settlement: the user's house stays gold with a lit door, and the other buildings are lighter. A small detail is added every 100 days between levels. For long streaks, the reset sheet uses gentler copy. Milestones track the current streak and clear on reset. The wall changes shape as it grows: courses only until 60 days, then an arch opening (60), a keystone (90), a stepped gable roof (180), and a chimney with a lit doorway (365). One stone is still one day; stones shrink as the house grows so it fits.
- **Navigation:** three bottom tabs (Today · Urges · Progress), with Settings behind an icon on Today. "I feel an urge" is the primary action on Today; "Reset counter" is a quiet button that opens a confirm sheet, with Undo for 10 s afterwards.
- **Progress tab:** current and best streak, a month calendar, then the milestone list. In the calendar, days are held (gold), relapsed (dusk outline) or today (gold outline), with future days dimmed. Users swipe or tap the arrows to move between months. Tapping a day shows its place in the streak or the relapse, plus any urges logged. The calendar is driven by resets only, so it works even if no urges are logged.
- **Urges tab:** patterns by time of day and trigger, plus recent entries. It has a gentle empty state ("No urges logged yet"), and logging is always optional.
- **Settings:** App lock, Theme, Edit start or reset times, Your reasons, Export / Import backup, Delete everything, and About (open source, version).
- **Steady (panic) screen:** always uses Night. It has breathing (4 in · 4 hold · 6 out), the user's own reasons and a 10-minute ride-it-out timer.
- **Time display:** days + hours + minutes; no ticking seconds.

## Hard rules

- **Never use "NoFap"** anywhere: app name, store title or subtitle, icon, domain, marketing copy, UI text, or code identifiers. It is a registered US trademark of NoFap LLC (Reg. 4724471, covering habit-tracking tech for porn/masturbation), and their guidelines forbid using it in apps. Use generic terms instead: "quit porn", "porn-free streak", "no PMO", "habit recovery tracker".
- **Privacy first.** Anoiko is for users worldwide and handles some of the most sensitive data there is. Data about someone's sex life or health is protected under laws such as the EU GDPR (special-category data, Art. 9), and similar rules exist in many other countries. Design to the strictest standard, so the app is acceptable everywhere:
  - no network calls, analytics, tracking SDKs, ad SDKs or remote crash reporting that sends user data
  - the habit is never named on any screen after onboarding, in the app label or in notifications; with app lock on, the recent-apps preview is hidden too
  - all data stored on the device; exports encrypted
- **Copy tone:** never shaming, guilt-inducing or gamified-punitive. A relapse is a restart of the rebuild, not a failure.
- **Open source:** don't commit secrets, keys or personal data to the repo.

## Open items

- [ ] Choose the tech stack (Android-first)
- [ ] Before launch, check the name "Anoiko" with EUIPO, BOIP (Benelux), Google Play and the domains (anoiko.app / getanoiko.com)
- [ ] Write a privacy policy (Google Play requires one even when no data is collected)
