# Gym Days

An offline-first Android workout tracker built with Kotlin and Jetpack Compose. The navigation shell includes Today, Routines, History and Profile.

Run `./gradlew ktlintCheck lintDebug testDebugUnitTest assembleDebug` to verify the debug build. With an emulator or device connected, run `./gradlew connectedDebugAndroidTest`.

## Features

- Offline-first: no account, no cloud, data stays on your phone.
- Routines with weekly cycles; log sets and weights per session.
- Per-exercise history and weight trend, with a history grid across cycles.
- Built-in exercise library with photos and YouTube guides, plus custom exercises with your own photos.
- Share routines and make full backups as `.gymdays` files; restore from a backup.
- Kilograms or pounds, light and dark themes.

## How to install on your phone

1. On your phone, open the [Releases page](../../releases) and download the latest `gym-days-vX.Y.Z.apk` and its `.sha256` file.
2. Allow "Install unknown apps" for the browser or file app you used to download it (Settings, Apps, Special access).
3. Open the APK and confirm the install.
4. Optional: check the download matches `gym-days-vX.Y.Z.apk.sha256`. On a computer: `sha256sum -c gym-days-vX.Y.Z.apk.sha256` (Linux/macOS) or `Get-FileHash gym-days-vX.Y.Z.apk` (Windows PowerShell) and compare.

## Updating from the app

Gym Days uses its `INTERNET` permission for exercise media and manual update checks against public GitHub Releases.
In Settings > About, tap **Check for updates**, then **Download and install** to download and verify the APK.
Tap **Install update** to open Android’s installer. If prompted, allow installs from Gym Days and return to tap **Install update** again.

There is no cloud backup. Use Settings, Backup to export a `.gymdays` file and keep it somewhere safe. Maintainers: see [docs/RELEASING.md](docs/RELEASING.md).

## Exercise image credits

Built-in exercise photographs come from [Free Exercise DB](https://github.com/yuhonas/free-exercise-db) under the Unlicense. The Assisted Pull-Up illustrations come from [Open Exercise Illustrations](https://github.com/hitmanrepo/open-exercise-illustrations) under CC0.
