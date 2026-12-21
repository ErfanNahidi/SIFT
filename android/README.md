# SIFT Android Shell

The Android app is a small Kotlin host for the shared SIFT Web application at
`https://web.siftapp.ir`. All screens, design, search and public data retrieval
live in `SIFT-WEB`; Android owns the WebView, lifecycle, origin/navigation policy,
connectivity, deep links, notification permission and a narrowly scoped native
message bridge. The shell runs immersive fullscreen, with system bars available
temporarily on swipe.

## Security and runtime

- The bridge is installed with AndroidX WebKit `WebMessageListener` for the
  exact production HTTPS origin. It is not exposed with `addJavascriptInterface`.
- File access, content access, mixed content and WebView permission grants are
  disabled. Unknown URL schemes are blocked; HTTPS external links leave the app.
- The shell checks `sift-release.json` before loading a frontend and verifies
  minimum shell/API compatibility. The Web service worker retains recent
  content-hashed releases for offline use and last-known-compatible fallback.
- Native encrypted storage is restricted to `ui.*` preferences. It must not be
  used for authentication credentials. Device registration and push-token
  operations remain unavailable until the backend defines that contract.

## Build

Use JDK 17 and Android SDK Platform 35 / Build Tools 35.0.0:

```bash
./gradlew --no-daemon testDebugUnitTest assembleDebug
```

Release APK signing uses the existing `SIFT_STORE_FILE`,
`SIFT_STORE_PASSWORD`, `SIFT_KEY_ALIAS` and `SIFT_KEY_PASSWORD` environment
variables. Release builds fail closed if any are missing.

## Legacy archive

The former Compose, Room and WorkManager application and locally available APKs
are retained in [`../old code`](../old%20code/archive-manifest.txt). The archive
manifest records the source commit and SHA-256 for each file. Existing app data
is not migrated by this shell replacement; users' previous installs and APKs
remain available for rollback.
