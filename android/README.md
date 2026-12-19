# SIFT Android MVP

Kotlin, Jetpack Compose, Room and Paging offline prototype.

## Implemented

- First-run onboarding and localized Persian/English UI.
- User-selectable English/Persian app locale, including RTL Persian layout.
- System-aware Light/Dark themes with System, Light, or Dark selection.
- Adaptive launcher icon based on the SIFT artwork.
- GitHub profile image and creator credit for Erfan Nahidi.
- Original SIFT code and artwork are attributed in the repository ownership notice.
- Manual update check against GitHub Releases with a direct APK download link.
- Offline feed with search and severity filtering.
- Persistent severity visibility controls and technology-keyword notification filters; critical alerts can sound while high-severity alerts remain silent.
- Persian translations are loaded from the published translation dataset when online; the app does not bundle an on-device translation model.
- Paginated Room queries, record details, bookmarks and read state.
- Watchlist and unread-updates views.
- Room schema migration for read state and query indexes.
- Synthetic test records are clearly identified and are not seeded into the production feed.
- HTTPS dataset sync, local notifications, and six-hour WorkManager refresh.
- Updated SIFT artwork for the app and adaptive launcher icons.

## Data sync and security

The app reads the public intelligence feed from the HTTPS endpoint configured
in `app/build.gradle.kts`. It stores records locally in Room and does not send
user accounts, bookmarks, or other private user data to the server. Read
endpoints are intentionally public; the privileged import token is used only
by server-side ingestion and must never be embedded in the APK.

Release APKs require all four signing secrets listed below. The release build
fails closed when they are missing; it never falls back to the debug key.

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

For release signing, configure repository Actions secrets:
`ANDROID_KEYSTORE_BASE64` (base64-encoded JKS/PKCS12 file),
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`.
The release workflow stops if any are missing. Keep the signing key and
passwords private and back them up securely. GitLab builds the downloadable
APK independently from its unit-test job and shares Gradle caches to reduce
repeat build time.

Release APKs are verified with `apksigner`, published with a SHA-256 checksum,
and receive a GitHub build-provenance attestation. Verify an official release
with `gh attestation verify SIFT-v<version>.apk -R ErfanNahidi/SIFT`; check the
checksum with `sha256sum -c SIFT-v<version>.apk.sha256` and the APK's Android
certificate with `apksigner verify --verbose --print-certs`.
Attestation proves which repository and workflow produced the APK; Android
signing detects APK modification. Neither prevents copying source code.

The repository includes a `CODEOWNERS` rule for `@ErfanNahidi`. To enforce it,
configure GitHub branch protection for `main` and `develop` to require pull
requests, code-owner approval, required CI checks, signed commits, and disallow
force pushes and branch deletion. Protect `v*` release tags from unauthorized
creation or updates as well. These controls must be enabled in GitHub Settings;
the repository files cannot enforce them by themselves.
