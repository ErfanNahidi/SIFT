# Android WebView Migration Audit

## Baseline

- Android repository: `ErfanNahidi/SIFT`, branch `develop`, commit `6e4e8cd8a43ea0604a70802d2b728b37c53060f8ec2da9e45d4a9d60e96f013b`.
- Web repository: `ErfanNahidi/SIFT-WEB`, branch `main`, commit `3f5ee8eee38c4c7b622f6f035595e350d542301bd6e501d9c76537968899b598`.
- Migration work uses `feat/android-webview-shell` in both repositories. No production branch is changed by this work.
- The current `SIFT` checkout also has untracked `dist/` APKs. They are treated as user data and will be copied into the legacy archive before the new app replaces the old project.
- The sibling `SIFT-Design` checkout already has unrelated staged worktree deletions and untracked documents. It is not part of this migration and will not be modified.

## Existing Android application

The current app is a single Kotlin/Jetpack Compose application (AGP 8.7.3, Kotlin 2.0.21, SDK 35, min SDK 26, JDK 17). The independent frontend is concentrated in `SiftApp.kt` (1,490 lines), with `SiftViewModel`, Room, Paging, WorkManager, and notification classes around it.

Existing behavior to preserve or map:

| Current Android feature | Web project status / migration destination |
|---|---|
| Feed, CVE details, severity and advanced filters | SIFT-WEB feed and details; verify parity against existing records |
| Persian/English UI, RTL, theme | SIFT-WEB language and theme settings |
| Bookmarks and read state | Web local browser state; no cross-device sync today |
| Unread Updates screen | No equivalent distinct destination in current Web UI |
| Offline Room feed and historical search | Web IndexedDB data cache exists; static UI/service-worker offline shell does not |
| Local periodic sync and severity/keyword notifications | No server push/device-token API or FCM integration found; native notification migration needs an approved delivery contract |
| Android release check/download | Keep as a native shell capability; validate HTTPS GitHub release URLs |
| App settings, sync interval, Wi-Fi-only options | Web owns UI preferences; remove Android-only data-sync settings unless still meaningful |
| Local database read/bookmark state | Archive Room implementation; do not silently migrate or discard existing installed-app data |

The app currently fetches full JSON snapshots and Persian translations from `raw.githubusercontent.com/ErfanNahidi/SIFT-Database/develop`. It uses ETags and writes records to Room. Web instead calls the existing API at `https://api.siftapp.ir` (`/v1/manifest`, paginated `/v1/records`, `/v1/translations/fa`) and caches datasets/translations in IndexedDB. New Android code should not duplicate this fetch/search/UI logic.

## Existing Web platform

SIFT-WEB is a React + TypeScript + Vite SPA, deployed independently through GitHub Pages; its `public/CNAME` is `web.siftapp.ir`. Vite already emits content-hashed assets. The current app has feed, watchlist, downloads and settings destinations, responsive styling, Persian/English UI, local browser preferences, paginated API loading and IndexedDB cache.

Not present in the checked-out Web repo:

- Service worker or explicit offline asset shell.
- Frontend release/compatibility metadata (`release_id`, minimum shell version, API version).
- A constrained Kotlin/Web native bridge client.
- A native push/device registration contract.

A local HTTP HEAD check to both `web.siftapp.ir` and the existing GitHub Pages URL returned 403 from this environment; this does not establish that the site is down, so production reachability must be checked in a normal browser during release verification.

## Target Android shell boundaries

The new Android module should only own lifecycle, WebView security/navigation, connectivity and network status, notification permission/native delivery hooks, deep links, a narrow message bridge, and a compatible last-known-good frontend fallback. SIFT-WEB remains the only source for screens, styling, search, data loading and user-facing navigation. Backend and database contracts remain unchanged unless a separate push/registration requirement is approved.

Bridge security requirements:

- Load only `https://web.siftapp.ir` in production and require exact HTTPS origin matches for bridge messages.
- Use AndroidX WebKit `WebMessageListener` with an explicit origin allowlist, structured JSON request IDs, strict operation/parameter validation and bounded responses/timeouts.
- Deny file/content access, mixed content, universal file URLs, untrusted redirects and arbitrary schemes; do not ignore TLS errors.
- Open external links only after validating their HTTPS scheme and allowlist policy.
- Never expose API/admin credentials or unrestricted native APIs to JavaScript.
- Keep release WebView debugging disabled. Keep a development origin separate and disabled in production builds.

## Risks and dependencies

1. Existing Room data is per-install and has no export/migration contract. Archive the implementation and preserve APKs; do not imply that installing the new shell will retain old local records/bookmarks.
2. Android notifications currently arise from client-side polling. A real push implementation requires a provider, server/device registration endpoint, token lifecycle and privacy policy; none was found in the checked-out Worker/server code.
3. Web data is currently local to a browser. Android WebView storage is a separate origin store; bookmarks/read state will not automatically sync from a user's desktop browser.
4. A remote UI alone is not reliable offline behavior. The Web app needs a versioned service-worker cache/release manifest plus shell-side compatibility and last-known-good handling.
5. The production URL must be smoke-tested from a normal Android/browser network before publishing a shell.
6. Existing launcher artwork and application ID should be retained; current stable ID is `com.sift.app`, version `0.2.4.3-alpha` (code 18), and min SDK is 26.

## Archive inventory

The legacy source snapshot is the tracked Android project at the baseline commit above, including Compose UI, Room entities/migrations, sync, WorkManager, notifications, Gradle wrapper, tests, resources, README and APK workflow. The locally available binary builds are:

- `dist/SIFT-0.0.2-alpha.apk`
- `dist/SIFT-v0.2.4.3-alpha.apk` and its SHA-256 file
- `android/app/build/outputs/apk/debug/app-debug.apk`
- `android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`

Only releasable APKs/metadata are archived; Gradle caches, machine-specific `local.properties`, and temporary compiler outputs are not source or distributable builds and are excluded. The source remains in Git history, and this migration branch will retain a browsable `old code/` snapshot.

## Incremental implementation plan

1. Archive the exact legacy Android source and available APK builds in `old code/`; record hashes and baseline commit.
2. Replace the active Android module with a lightweight secure WebView shell while preserving `applicationId`, launcher artwork, versioning and release signing behavior.
3. Add a narrow Android bridge and Web bridge client for platform/version, connectivity, notification-permission state, safe external URLs, request IDs and errors. Keep unavailable push registration explicitly unsupported until a backend contract exists.
4. Add Web release metadata, service-worker static-asset/offline support, bridge adapter and shell/API compatibility handling; retain an Android last-known-good compatible release/fallback.
5. Build and verify Android and Web independently. Run security/navigation/compatibility checks and compare feature behavior. Deploy only through the dedicated branches/normal PR workflow; do not silently change backend or database.
