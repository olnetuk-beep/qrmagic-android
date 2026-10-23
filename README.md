# QR MAGIC for Android

The Android app for [qrmagic.co.uk](https://qrmagic.co.uk): a free QR code generator with logos, frames and scan
tracking, plus a business card maker. The app is a Trusted Web Activity: it opens qrmagic.co.uk full-screen, so it
always has the latest version of the site. On phones without Chrome (such as Huawei), it falls back to a built-in
WebView.

It is generated with [Bubblewrap](https://github.com/GoogleChromeLabs/bubblewrap) from `twa-manifest.json`.

## Install

Download the latest APK from [Releases](../../releases), or add this repository to
[Obtainium](https://github.com/ImranR98/Obtainium).

## Build

Requirements: Node.js, plus the JDK 17 and Android SDK that Bubblewrap sets up (`~/.bubblewrap/config.json`).

```bash
npx @bubblewrap/cli@1.27.0 update    # after changing twa-manifest.json (bumps the version)
npx @bubblewrap/cli@1.27.0 build     # asks for the signing key's passwords
```

`build` writes `app-release-signed.apk` (for sideloading, Huawei AppGallery and Obtainium) and
`app-release-bundle.aab` (for Google Play).

The signing key is not in this repository. Keep it backed up: without it, the app can never be updated.

The key's SHA-256 fingerprint must be listed in `https://qrmagic.co.uk/.well-known/assetlinks.json`, or the app
shows a browser address bar. Google Play re-signs apps with its own key, so its fingerprint (Play Console › Setup ›
App signing) goes in that file as well.
