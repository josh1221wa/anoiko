# ![Anoiko: I rebuild.](design/banner.png)

*ανοικοδομώ (anoikodomó): "I rebuild."*

Anoiko is a calm, private streak counter for people rebuilding after a habit. It was made with quitting porn in mind and works for any habit you want to leave behind. Every clean day lays a stone. In time the wall becomes a house, and then a city.

**[Download for Android](https://github.com/josh1221wa/anoiko/releases/latest)** (8.0 or newer) · [Website](https://josh1221wa.github.io/anoiko/) · [Privacy policy](PRIVACY.md)

## What's in it

- **A quiet counter:** days, hours and minutes since you began, with your best streak beside it.
- **The wall:** 19 milestones, from First stone on day 1 to Parthenon at ten years.
- **Steady:** for the moment an urge hits, with slow breathing, your own reasons and a ten minute timer.
- **Urge log:** optional notes on strength and triggers, and the times of day that are hardest.
- **Calendar:** held days and resets, month by month.
- **App lock:** your phone's fingerprint, face or screen lock.
- **Encrypted backup:** a file locked with your passphrase, kept wherever you choose.

A relapse is not a failure here. It brings the wall down and you build it again, with your best streak as the height to beat. There is no red, no confetti and no lecture.

## Private by design

No account, server, ads, analytics or tracking. The app has no internet permission, Android's cloud backup is turned off for its data, and after setup the habit is not named on screen. Your data leaves the phone only when you export it.

## Install

Download the APK from the [latest release](https://github.com/josh1221wa/anoiko/releases/latest) on your phone and open it. Android may ask you to allow your browser to install apps. Each release includes a SHA-256 checksum of the APK.

## For developers

Built with Kotlin Multiplatform and Compose Multiplatform. Android comes first; other platforms are planned.

You need JDK 17+ and the Android SDK ([Android Studio](https://developer.android.com/studio) gives you both). Open the folder in Android Studio, or use the command line:

```bash
./gradlew :shared:core:testAndroidHostTest :shared:ui:testAndroidHostTest :apps:android:testDebugUnitTest
./gradlew :apps:android:assembleDebug
```

| Folder | What it is |
|---|---|
| `shared/core` | Rules shared by every platform: the event log, streak math, milestones, calendar, encrypted backup |
| `shared/ui` | Shared Compose UI: theme, the stone wall, screens |
| `apps/android` | The Android app |
| `spec/` | The platform-neutral contract and the test cases every platform must pass |
| `design/` | Design mockups, and a slider page that shows the wall on any day |
| `site/` | The website. Build it with `node site/build.mjs`, then open `site/build/index.html` |
| `third_party/` | Licences of bundled third-party material (the fonts) |

Further reading: the [data model](spec/data-model.md), the [backup format](spec/backup-format.md), the [design mockups](design/README.md), [how releases are signed](apps/android/RELEASING.md), and [`CLAUDE.md`](CLAUDE.md) for the full product spec.

## Fonts

The app and website use [Literata](https://github.com/googlefonts/literata) and [Inter](https://github.com/rsms/inter), both under the SIL Open Font License 1.1 (see `third_party/fonts/`).

## License

Copyright (C) 2026 Joshua Varghese Thomji

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the [LICENSE](LICENSE) file for details.
