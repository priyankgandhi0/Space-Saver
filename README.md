# SpaceSaver

An Android storage cleaner built with Kotlin and Jetpack Compose. SpaceSaver helps you find large files, duplicates and screenshots, review them, and remove them safely.

> **Status:** in development. Phases 1–4 are done and tested on a real phone (Redmi, Android 13). Phase 5 (Duplicates, Screenshots) is in progress. See [PROGRESS.md](PROGRESS.md) for the detailed log.

## Features

| Feature                                                                      | Status  |
|------------------------------------------------------------------------------|---------|
| Splash, onboarding, permission explanation                                   | Done    |
| Home: storage ring, category bar, cleanup suggestions                        | Done    |
| Large files (media plus documents from folders you pick)                     | Done    |
| Screenshots cleanup                                                          | Built   |
| Duplicate finder (size, then SHA-256 of the first 64 KB, then the full file) | Built   |
| Review, delete and Result screens (with animation)                           | Done    |
| Undo after delete (snackbar, restores from Trash on Android 11+)             | Built   |
| Folder scan, Apps (unused, largest, uninstall)                               | Planned |
| History, reminders, Settings, legal screens                                  | Planned |
| Hindi and Gujarati translations                                              | Planned |
| Ads (AdMob + UMP consent, Remote Config)                                     | Planned |

## Safety rules

Deleting a user's files is the riskiest thing this app does, so it follows these rules:

- Nothing is selected by default, except extra copies in duplicate groups.
- One copy of every duplicate group is always kept. The last unticked copy cannot be selected.
- Files with the same size but different content are never called duplicates.
- Photos, videos and audio go to Trash on Android 11+ through the system confirmation dialog. The text says "Moved to Trash", never "Freed".
- Documents are always deleted for good, after an in-app confirmation.
- The Result screen is built only from what MediaStore confirms was removed. If a delete is cancelled or fails, nothing is claimed.

## Tech stack

- Kotlin 2.5.0, Jetpack Compose (BOM 2026.12.00), Material 3
- Navigation-Compose 2.10.2
- DataStore for settings (first-run flag)
- Android Gradle Plugin 9.5.3
- compileSdk 37.2, targetSdk 37, minSdk 26
- Planned: Room, WorkManager, AdMob + UMP, Firebase Remote Config

## Project structure

Package: `com.app.spacesaver`

```
app/src/main/java/com/app/spacesaver/
├── MainActivity.kt
├── navigation/    Routes, AppNavHost (bottom tabs, undo snackbar)
├── data/
│   ├── MediaRepository.kt      MediaStore queries, trash and delete requests, hashing
│   ├── DocumentRepository.kt   Documents from user-picked folders
│   ├── StorageRepository.kt    Total and free space
│   ├── AppsRepository.kt       Installed apps, sizes, last used
│   ├── AppPreferences.kt       DataStore
│   ├── permissions/            Access checks (full / partial / none)
│   └── model/                  Models, Cleanup selection rules, Duplicates
└── ui/
    ├── theme/        AppColors, Type, Dimens, Theme
    ├── components/   Buttons, rows, storage views, packed-grid animation
    ├── home/         HomeScreen, HomeViewModel
    ├── cleanup/      Clean, Large files, Duplicates, Review, Result, CleanupViewModel
    └── onboarding/   Splash, onboarding, permission screens
```

## Permissions

- `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO` (and partial access on Android 14+)
- `PACKAGE_USAGE_STATS` (app usage)
- `REQUEST_DELETE_PACKAGES` (uninstall)
- Notifications

All files access (`MANAGE_EXTERNAL_STORAGE`) is deliberately **not** used, to avoid a Play declaration. Documents are read only from folders the user picks.

## Build and run

Requirements: Android Studio with JDK 17 or newer, and the Android 37 SDK.

```bash
./gradlew assembleDebug      # build a debug APK
./gradlew test               # run unit tests
```

Or open the project in Android Studio and run the `app` configuration on a device or emulator (API 26+).

## Known limits

- Android does not let normal apps silently clear other apps' caches.
- Users must confirm every uninstall.
- Android 11+ does not allow picking the Download folder itself, so files directly in Download are not found as documents.
- Android 10 and older have no Trash. That delete path has not been tested yet.

## Documentation

- [PROGRESS.md](PROGRESS.md) – phases, screen checklist, safety tests, decisions and log
- [docs/DESIGN_SPEC.md](docs/DESIGN_SPEC.md) – design spec
- [docs/ADS_AND_POLICY.md](docs/ADS_AND_POLICY.md) – ads and Play policy plan
