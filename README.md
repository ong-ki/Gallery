# Gallery

Keep memory — an offline Android photo & video gallery built with Jetpack Compose.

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

Instrumented zoom stress test (needs a connected device):

```bash
./gradlew connectedDebugAndroidTest
```

## Tech

Kotlin · Jetpack Compose (Material 3) · Hilt · Room · DataStore · Coil · Media3 ExoPlayer · ML Kit Text Recognition · AndroidX Biometric · WorkManager

## License

MIT — see [LICENSE](LICENSE).
