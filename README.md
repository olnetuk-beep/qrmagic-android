# QR MAGIC for Android

The Android app for [qrmagic.co.uk](https://qrmagic.co.uk). It has its own screens for scanning QR codes, making them
offline, history and "My card", and opens the website's tools (logo and dynamic QR codes, business card maker) as a
Trusted Web Activity, falling back to a built-in WebView on phones without Chrome.

## Install

Download the latest APK from [Releases](../../releases), or add this repository to
[Obtainium](https://github.com/ImranR98/Obtainium).

## Build

Requirements: JDK 17 or newer and the Android SDK (platform 36).

```bash
bash build-release.sh    # asks for the signing key's passwords
```

The project started from Bubblewrap but now contains hand-written screens. Do not run `bubblewrap update`: it would
overwrite them. Raise `versionCode` in `app/build.gradle` for each release.

The signing key is not in this repository. Keep it backed up: without it, the app can never be updated.

The key's SHA-256 fingerprint must be listed in `https://qrmagic.co.uk/.well-known/assetlinks.json`, or the app
shows a browser address bar. Google Play re-signs apps with its own key, so its fingerprint (Play Console › Setup ›
App signing) goes in that file as well.
