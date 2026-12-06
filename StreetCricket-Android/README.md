# Street Cricket – Android app (Kotlin + Jetpack Compose)

Custom street-cricket rules: one-end batting, no strike rotation, runs 0-6, Wide only,
Catch / Bowled / Hit Wicket / Out of Ground, undo + ball editing, two teams (up to 11 each),
common players, player database, career stats, daily dashboard, WhatsApp image scorecard.

## Get the APK (no Android Studio needed)
1. Create a free GitHub repository and upload everything in this folder (keep `.github/`).
2. Open the repo's **Actions** tab -> "Build APK" (it runs on every push, or press "Run workflow").
3. When it finishes, download **StreetCricket-APK** from the run page, unzip, copy `app-debug.apk`
   to your phone and install it (allow "install unknown apps").

## Or build locally
Open this folder in Android Studio (Koala or newer) and press Run, or run `gradle assembleDebug`
(Gradle 8.9, JDK 17). APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Data
Everything is stored in the app's private storage (`cricket.json`) and rewritten after each change.
It stays after closing/restarting the app.
