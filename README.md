# Street Cricket - Android app (Kotlin + Jetpack Compose)

## Get the installable APK (about 10 minutes, no Android Studio)
1. Make a free account at github.com and create a new repository (any name, Public or Private).
2. Unzip this project. In the repository choose "Add file -> Upload files" and drag in EVERYTHING
   from the unzipped folder, including the hidden `.github` folder. Commit.
   (If the `.github` folder will not upload from your phone, use a computer, or Android Studio below.)
3. Open the repository's "Actions" tab. The "Build APK" job starts by itself (or press "Run workflow").
4. When it shows a green tick (3-6 minutes), open the run and download "StreetCricket-APK" at the bottom.
5. Unzip it, copy `app-debug.apk` to the phone, tap it and allow "Install unknown apps" when asked.

## Or with Android Studio
Open this folder (Koala or newer) and press Run, or run `gradle assembleDebug` (Gradle 8.9, JDK 17).
APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Data
Stored in the app's private storage (`cricket.json`), saved after every change.
Use Players -> Backup before uninstalling or changing phone, and Players -> Restore on the new one.

## Notebook totals and leaderboards
Players tab -> "Add notebook runs" (one time per player, then locked). New match runs are added on top.
Stats tab -> Batting / Bowling show every player ranked. A common player counts only their best batting
innings and best bowling innings per match. Players -> Backup / Restore only adds new players and matches.

## Checking the numbers in a browser
Open `street-cricket-web.html` in any browser. It is the same app: Players -> Restore, paste an app backup, and compare
the Stats tabs with the phone.
