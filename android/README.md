# SIFT Android MVP

Kotlin, Jetpack Compose, Room and Paging offline prototype.

## Implemented

- First-run onboarding and localized Persian/English UI.
- Offline feed with search and severity filtering.
- Paginated Room queries, record details, bookmarks and read state.
- Watchlist and unread-updates views.
- Room schema migration for read state and query indexes.
- Clearly labeled synthetic fixtures only.

## Not connected yet

This prototype has no configured dataset endpoint or backend. Background
synchronization and security notifications are intentionally inactive; the app
does not claim that its synthetic fixtures are real vulnerability advisories.

## Build

Use JDK 17 with Android SDK Platform 35 and Build Tools 35.0.0, then run:

```bash
cd android
./gradlew assembleDebug
```

Run local unit tests with `./gradlew testDebugUnitTest`. Room DAO instrumentation
tests are in `app/src/androidTest` and require an API 26+ device or emulator.
The app's minimum Android version is API 26; the compile SDK is 35.

## GitLab APK artifact

The repository root `.gitlab-ci.yml` runs unit tests, compiles the Room
instrumentation test APK, and assembles the debug APK. After a successful
pipeline, download `app-debug.apk` from the job's artifacts. The artifact
expires after 30 days; this is a debug build and is not signed for release
distribution. Instrumentation tests are compiled in CI but need a device or
emulator to execute.
