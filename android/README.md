# SIFT Android MVP

Kotlin, Jetpack Compose, Room and Paging offline prototype.

## Implemented

- First-run onboarding and localized Persian/English UI.
- User-selectable English/Persian app locale, including RTL Persian layout.
- System-aware Light/Dark themes with System, Light, or Dark selection.
- Adaptive launcher icon based on the SIFT artwork.
- GitHub profile image and creator credit for Erfan Nahidi.
- Manual update check against GitHub Releases with a direct APK download link.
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

## APK automation

GitHub Actions in `.github/workflows/android-apk.yml` builds a debug APK on
pushes to `main`/`develop`, pull requests, or manual runs. Download the
`sift-debug-*` artifact from the Actions run. Pushing a `v*` tag builds a
minified release APK, uploads a 90-day artifact, and attaches it to the GitHub
Release for that tag.

For stable release signing, configure repository Actions secrets:
`ANDROID_KEYSTORE_BASE64` (base64-encoded JKS/PKCS12 file),
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`.
If they are absent, CI signs the release APK with its temporary debug key so it
can be installed as a fresh install. That temporary key changes between runs,
so installing a later build requires uninstalling the previous one. Configure
a private release keystore to support in-place updates. Keep the signing key
and passwords private and back them up securely. GitLab builds the downloadable
APK independently from its unit-test job and shares Gradle caches to reduce
repeat build time.
