# SML by HJCX Technologies

Lightweight, ad-free Android file-sharing project. Minimum Android version: 8.0 (API 26).

## Current status — v0.1.0 development shell

This repository currently contains a buildable Android application shell, a basic home screen, an About screen, and a GitHub Actions workflow that compiles a debug APK in the cloud.

**File transfer is not implemented yet.** Send and Receive buttons intentionally display development-stage messages. Do not describe this build as a working file-transfer app.

## Build without Android Studio

1. Create a GitHub repository named `SML-Android`.
2. Upload/push the contents of this folder to the repository's `main` branch.
3. Open the repository's **Actions** tab.
4. Select **Build SML Android APK**.
5. Click **Run workflow** if it has not run automatically.
6. Open the completed workflow run and download the `SML-debug-apk` artifact.
7. Extract the downloaded artifact ZIP on your phone or PC, then install `app-debug.apk` on the Android phone. Allow installation from that source when Android asks.

The APK is a debug build for testing, not a signed production release.

## Build configuration

- Kotlin / Android native
- Android Gradle Plugin 8.13.2
- Gradle 8.13
- JDK 17
- compileSdk 36 / targetSdk 35 / minSdk 26
- Google Play services Nearby dependency 19.5.1 is declared for the upcoming transfer implementation.

## Planned architecture

- Primary: Google Nearby Connections
- Fallback: Android Wi-Fi Direct with authenticated TLS transport
- Background transfers: foreground service with Android-version-aware behavior
- Local transfer history: Room (planned)

## Privacy and security notes

No advertising SDK, analytics SDK, account system, or cloud file storage is included in this starter. Nearby Connections' Google Play services dependency has its own diagnostics/data practices; review Google's documentation before release. The Wi-Fi Direct fallback must use authenticated TLS and must not accept unknown peers automatically.

## Branding

The About screen ends with: **Powered by HJCX Technologies**.
