# Nexus for Android

This directory is the product: a Kotlin / Jetpack Compose app, package `dev.pankajkhannade.nexus`. The vision, current status and handoff notes live at the repository root — start with [`../AGENTS.md`](../AGENTS.md) and [`../README.md`](../README.md).

## Build

Requirements: JDK 17, Android SDK platform 35 and build-tools 35.0.0, `ANDROID_HOME` set. Gradle wrapper 8.9 is in this folder. Kotlin 2.1.21, AGP 8.7.3, minSdk 26, targetSdk 35.

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties   # gitignored; never commit
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew verifyRoborazziDebug
```

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- There is no CI. Run the JVM suite locally before a pull request (671 tests on 5 Dec 2026).
- Do not commit an `abiFilters` restriction. A temporary `ndk { abiFilters += "arm64-v8a" }` under `defaultConfig` may be used locally to shrink a sideload APK; leave the committed file building for all ABIs.

This app does not read other apps' screens and does not call ride apps' private APIs. Google Play rejects accessibility services used to scrape cab fares; those apps also do not share live prices. See [`../docs/ride-price-compare-2026-11-25.md`](../docs/ride-price-compare-2026-11-25.md).

## Install the test build

1. Build with `./gradlew assembleDebug`, or use a debug APK shared in chat.
2. Copy `app/build/outputs/apk/debug/app-debug.apk` to the phone, or run `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
3. Open the file on the phone. If Android blocks it, allow installs from Files or Chrome for this one app.
4. A newer debug build installs over an older Nexus already on the phone.

This is a debug APK. It is not the file you upload to Play.

After install on a tester phone: finish child-assisted setup, tap **Allow alarms** under Medicines (Android 14+), and turn on daily counts in Family settings → How Nexus is doing if the family agrees.

## What it does

See the feature list in [`../README.md`](../README.md). In short: a parent-mode home with up to four people, voice in Marathi / Hindi / English, calls (including the phone book), dictated WhatsApp and SMS, rides home or to a place, Near home tiles, "Is this safe?" and "explain this screen" (share a screenshot, get one spoken sentence), Ask family, medicine reminders that ring with the app closed, a language switch that applies immediately, and opt-in daily counts.

## Publish later

Play Console needs a Google account and a one-time fee (the founder's explicit yes). Upload an Android App Bundle signed with a key the founder keeps, not this debug APK. Host the privacy note at a public URL. The text is in [`../PRIVACY.md`](../PRIVACY.md). In the store listing, declare contacts (only after the user agrees) and that place search may leave the phone through the system Geocoder / Maps. Do not declare an accessibility service.

## Optional Gemma build (layer 2 of "explain this screen")

The default build has no Gemma runtime. To build one that can download and run Gemma 3n on 8 GB+ phones (Android 12+):

```bash
./gradlew assembleDebug -PnexusGemma=true \
  -PnexusGemmaUrl=https://<your-host>/gemma-3n-E2B-it-int4.task \
  -PnexusGemmaSha256=<64 hex chars> -PnexusGemmaBytes=<file size in bytes>
```

It adds about 37 MB of native code per ABI, so build it arm64-only. Without all three properties the Gemma route stays hidden. Getting the model file needs the founder to accept the Gemma license; see `docs/architecture.md`.
