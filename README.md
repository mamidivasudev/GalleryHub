# Gallery Hub

Organize. Clean. Edit. Protect. — Android junk & cache cleaner

An original junk-cleaner app written in Kotlin + Jetpack Compose (Material 3).

## Features
- **Gallery**: albums, favorites, search, photo viewer with zoom, video player (lock, mute, snapshot, speed, floating window, playlist, rotate, swipe left side for brightness and right side for volume), recycle bin, PIN-locked private folder (fingerprint also works, and can reset the PIN), similar photos, large videos, screenshots and quick organize. In the viewer, swipe down to move the item to the recycle bin; an Undo button appears for 5 seconds. The bottom bar has Photos and Videos tabs, Menu, and up to three folders of your choice (press and hold the bottom bar, or Settings → View → Folders in bottom bar). Menu in the bottom bar opens Settings, Bin, Recent, Private, Clean and Favorites; the cleaner is under Clean (Remove junk). Inside a folder, the arrow button slides the screen down for one-handed use. A short demo is shown on first use. An optional app lock (Settings) asks for your fingerprint or screen lock.
- **Storage overview**: used / free space on internal storage.
- **Junk scan** with 7 categories:
  - App leftovers: folders in `Android/media` (and `Android/data`, `Android/obb` on older Android) belonging to apps that are no longer installed
  - Empty folders
  - Temp & log files (`.thumbnails`, `.tmp`, `.log`)
  - APK installers (`.apk`, `.apks`, `.xapk`)
  - WhatsApp & WhatsApp Business media
  - Duplicate files (MD5 match; the oldest copy is always kept)
  - Large files (> 100 MB)
- Safe categories are pre-selected; personal files (WhatsApp, duplicates, large files) are **not**.
- Expand any category to pick individual files. A confirmation dialog appears before anything is deleted.

## How to open and run
1. Install **Android Studio** (Ladybug 2024.2 or newer).
2. Unzip this project, then in Android Studio choose **File → Open** and pick the `JunkSweep` folder.
3. Wait for Gradle sync to finish (first time downloads Gradle 8.9 and dependencies).
4. Connect your phone with USB debugging on (or start an emulator) and press **Run ▶**.
5. In the app, tap **Grant access** and turn on **All files access** for JunkSweep.

## Build an APK to install directly
**Build → Build App Bundle(s) / APK(s) → Build APK(s)**. The file appears at
`app/build/outputs/apk/debug/app-debug.apk`. Copy it to your phone and install it.

## Requirements
- minSdk 26 (Android 8.0), targetSdk 35 (Android 15)
- JDK 17 (bundled with Android Studio)

## Known Android limitations
- **`Android/data` and `Android/obb`** can't be read on Android 11+ (even with All files access),
  so leftover detection there only works on Android 10 and below. `Android/media` still works.
- **Google Play policy**: `MANAGE_EXTERNAL_STORAGE`, `QUERY_ALL_PACKAGES` need a
  declared justification to publish on the Play Store. Installing the APK yourself works fine.

## Project structure
```
app/src/main/java/com/junksweep/app/
├── MainActivity.kt          Entry point
├── MainViewModel.kt         UI state, scan / clean / app-cache logic
├── data/
│   ├── JunkModels.kt        Categories and item models
│   ├── JunkScanner.kt       File-system scan + safe delete
│   └── StorageInfo.kt       Total / free space
├── util/
│   ├── Format.kt            Byte formatting, path helpers
│   └── Permissions.kt       All files access, settings intents
└── ui/
    ├── JunkSweepApp.kt      Permission gate + bottom navigation
    ├── PermissionScreen.kt
    ├── CleanerScreen.kt
    └── theme/Theme.kt
```
