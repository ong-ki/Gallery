# Gallery

Keep memory — an offline Android photo & video gallery built with Jetpack Compose.

**Download:** [v1.0.0 release (signed APK)](https://github.com/ong-ki/Gallery/releases/tag/v1.0.0)

## Screenshots

| Home | Gallery | Albums |
|:---:|:---:|:---:|
| <img src="docs/screenshots/home.webp" width="240" alt="Home"> | <img src="docs/screenshots/gallery.webp" width="240" alt="Gallery photos grid"> | <img src="docs/screenshots/albums.webp" width="240" alt="Albums"> |
| **Album detail** | **Viewer** | **Settings** |
| <img src="docs/screenshots/album-detail.webp" width="240" alt="Album detail"> | <img src="docs/screenshots/viewer.webp" width="240" alt="Photo viewer"> | <img src="docs/screenshots/settings.webp" width="240" alt="Settings"> |

## Features

- **Home** – stacked collection cards (Like, Favorite, Videos, Camera) with a subtle periodic wave animation
- **Gallery** – day-grouped photo grid and albums (device folders + your own albums)
- **Viewer** – pinch/double-tap zoom, swipe between items, video playback
- **Text in image** – on-device OCR (ML Kit, Latin script, fully offline): copy, share, save as `.txt`, and basic replace-in-image saved as a new copy
- **Multi-select** – Select all / per-day selection, share, favorite, add to album, delete to trash
- **Trash** – 30-day retention, restore or delete forever
- **Search** – by name, date and album
- **Themes** – System / Light / Dark, animated splash screen, adaptive & themed launcher icon
- **App lock** – PIN or password (salted PBKDF2 hash only), fingerprint unlock, auto-lock timeout, attempt lockouts, optional hide-in-recents

## Requirements

- Android **8.0 (API 26)** or newer — `minSdk 26`, `targetSdk 35`
- JDK 17 and the Android SDK (platform 35) to build

## Build & run

```bash
./gradlew assembleDebug                     # build
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or open the project in Android Studio and run the `app` configuration.

## Signed release build

Release builds are **never** signed with the debug key. Signing comes from a local,
git-ignored `keystore.properties`; without it `assembleRelease` produces an
**unsigned** APK (`app-release-unsigned.apk`). Debug builds are unaffected.
Release builds are minified and resource-shrunk with R8 (`app/proguard-rules.pro`).

1. Create an upload/release keystore (once; keep it and its passwords safe and out of git):

   ```bash
   keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 4096 \
     -validity 10000 -alias gallery
   ```

2. Copy the template and fill in your values:

   ```bash
   cp keystore.properties.example keystore.properties
   # storeFile=release.jks, storePassword=..., keyAlias=gallery, keyPassword=...
   ```

3. Build and install the signed release:

   ```bash
   ./gradlew assembleRelease
   apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```

`keystore.properties`, `*.jks` and `*.keystore` are listed in `.gitignore`.
Prebuilt signed APKs are attached to [GitHub Releases](https://github.com/ong-ki/Gallery/releases), never committed to the repo.
Keep `app/build/outputs/mapping/release/mapping.txt` from each release to
deobfuscate crash stack traces.

## Tests

Instrumented zoom stress test (needs a connected device):

```bash
./gradlew connectedDebugAndroidTest
```

## Tech

Kotlin · Jetpack Compose (Material 3) · Hilt · Room · DataStore · Coil · Media3 ExoPlayer · ML Kit Text Recognition · AndroidX Biometric · WorkManager

## Licenses

- App source code: MIT — see [LICENSE](LICENSE).
- Poppins font (`app/src/main/res/font/poppins_*.ttf`): Copyright 2020 The Poppins
  Project Authors (https://github.com/itfoundry/Poppins), licensed under the
  SIL Open Font License 1.1 — see [licenses/Poppins-OFL.txt](licenses/Poppins-OFL.txt).
