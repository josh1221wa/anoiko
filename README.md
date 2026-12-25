# Anoiko

*ανοικοδομώ (anoikodomó): "I rebuild."*

Anoiko is a calm, private streak counter for people rebuilding after a habit, such as quitting porn or any other habit you want to leave behind. Every clean day builds your wall, and over time the wall grows into a house, then a city.

- **Private by design:** no account, no server, no analytics. Everything stays on your phone, and backups are encrypted files that you control.
- **Non-shaming:** a relapse brings the wall down and you build again. Your best streak stays on record.
- **Open source and free forever.**

**Status:** early development, Android first. See [`design/`](design/README.md) for the mockups, [`spec/`](spec/data-model.md) for the data and backup formats, and [`CLAUDE.md`](CLAUDE.md) for the full product and design spec.

## Building

Built with Kotlin Multiplatform and Compose Multiplatform. You need JDK 17+ and the Android SDK; installing [Android Studio](https://developer.android.com/studio) gives you both. Open the project folder in Android Studio, or use the command line:

```bash
./gradlew :shared:core:testAndroidHostTest :apps:android:testDebugUnitTest
./gradlew :apps:android:assembleDebug
```

Signed releases are described in [`apps/android/RELEASING.md`](apps/android/RELEASING.md).

| Folder | What it is |
|---|---|
| `shared/core` | Rules shared by every platform: the event log, streak math, milestones, calendar, encrypted backup |
| `shared/ui` | Shared Compose UI: theme, the stone wall, screens |
| `apps/android` | The Android app |
| `spec/` | The platform-neutral contract and the test cases every platform must pass |
| `design/` | Design mockups, and a slider page that shows the wall on any day |
| `third_party/` | Licences of bundled third-party material (the fonts) |

## Privacy

What you enter stays on your phone. See the [privacy policy](PRIVACY.md).

## Fonts

The app bundles [Literata](https://github.com/googlefonts/literata) and [Inter](https://github.com/rsms/inter), both under the SIL Open Font License 1.1 (see `third_party/fonts/`).

## License

Copyright (C) 2026 Joshua Varghese Thomji

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the [LICENSE](LICENSE) file for details.
