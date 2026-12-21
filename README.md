# SIFT

SIFT Android is migrating to a remote-first hybrid app. `android/` contains the
minimal secure Kotlin WebView shell; `SIFT-WEB` is the authoritative UI and
frontend implementation. The previous native application and current APK builds
are preserved in `old code/` on the migration branch.

See `docs/ANDROID_WEBVIEW_MIGRATION_AUDIT.md` for the inspected baseline,
feature mapping, security decisions and remaining integration work.
