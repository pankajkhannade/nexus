# Nexus — handoff for engineers and coding agents

This is the entry point for anyone continuing this repository, including a new engineer or an AI coding tool (for example Google Antigravity, Cursor, or similar). Read this file fully before changing code or docs.

Nexus is an Android family co-pilot for parents' phones. The daily user is a parent (typically 60+) who speaks in their own language and has the simple thing happen. The buyer is their adult child. Before anything risky, Nexus pulls the child in, and nothing leaves the phone without the family's say.

The product is the native Kotlin / Jetpack Compose app in [`android/`](android/), package `dev.pankajkhannade.nexus`. There is no Play Store release yet. Sideload a debug APK only.

The repository root also holds an earlier web prototype (`src/`, `npm run dev`, `package.json`). **It is not the product.** If git history still shows a Grok Build / live-preview sandbox contract, ignore it; this file is the contract now.

## Read order

1. This file — setup, how to verify, current priorities, rules.
2. [README.md](README.md) — what the app does today, build commands, doc index.
3. [docs/plan.md](docs/plan.md) — living status, weekly reviews, feature freeze, exit and kill rule.
4. [docs/decisions.md](docs/decisions.md) — dated decisions and the reasons for them.
5. [docs/architecture.md](docs/architecture.md) — packages, classes, and data flow.
6. [docs/testing.md](docs/testing.md) — JVM-first tests, how to write them, emulator last.
7. [PRIVACY.md](PRIVACY.md) — what is stored, and what may leave the phone.
8. Then as needed:
   - [docs/vision.md](docs/vision.md) — mission, feature phases, language stages A–C.
   - [docs/design.md](docs/design.md) — screens S1–S15, design system, 19 principles.
   - [docs/metrics.md](docs/metrics.md) — success metrics, event schema, opt-in upload.
   - [docs/i18n-architecture.md](docs/i18n-architecture.md) — language and region packs.
   - [docs/voice-architecture.md](docs/voice-architecture.md) — STT research and voice plan.
   - [docs/ride-price-compare-2026-11-25.md](docs/ride-price-compare-2026-11-25.md) — why not to copy Paxi; later meter-fare estimate.
   - [docs/roadmap.md](docs/roadmap.md) — evidence-first research (November 2026). Execution status lives in `plan.md`.
   - [CHANGELOG.md](CHANGELOG.md) — what shipped, by date.
   - Dated snapshots, not current status: [docs/evaluation-2026-11-10.md](docs/evaluation-2026-11-10.md), [docs/ux-critique-2026-11-11.md](docs/ux-critique-2026-11-11.md).

## Current state (5 Dec 2026, Asia/Calcutta)

- **5 Dec 2026:** "explain this screen" shipped (share a screenshot → one spoken sentence, a colour, one action; optional on-device AI words that can never override the rules). The founder lifted the freeze for this one feature; everything else stays parked. See `docs/decisions.md` (5 Dec) and `docs/architecture.md` (Explain this screen).
- **Head of `main`:** `d7b9a89` (merge of [PR #18](https://github.com/pankajkhannade/nexus/pull/18), 25 Nov 2026). Nothing has landed on `main` since.
- **Tests:** 671 JVM tests (Robolectric 4.16 + Roborazzi 1.60.0) plus 11 metrics-Worker tests. **There is no CI.** Run the full suite locally before every pull request.
- **Users:** the founder's parents are the first testers. They have been using Nexus and reported bugs, including that the "app crashes." An end-to-end QA pass on 25 Nov did **not** reproduce a FATAL exception on Android 10 or 14 emulators. The likely felt-crashes — medicine alarms silent with the app closed, Back from the medicine card leaving Nexus open over the phone's PIN lock, and a pause cutting off a WhatsApp message — are fixed in `d7b9a89`. Voice was not tested end to end on emulators (no microphone). Confirm this build is installed on both phones, and collect what "crash" meant, plus phone models and Android versions, before adding features.
- **Metrics:** the opt-in Worker at `https://nexus-metrics.safe2eat-api.workers.dev` has had **0 install-days**, because daily counts are still off on the tester phones. Do not invent usage numbers.
- **Feature freeze:** bug fixes only until a parent uses Nexus on 4 or more of 7 days (assumption #1 in `docs/plan.md`). The 7-day clock starts the day daily counts are turned on.
- **Closed test:** 12 testers (6 parent-child pairs) for 14 days, no earlier than about 9 Dec 2026. The Play Console fee needs the founder's explicit yes in chat. Outreach is drafted for the founder to send; agents must not send it.
- **App version:** `1.0.0` / `versionCode` 1, debug sideload only.

## Setup

Requirements: **JDK 17**, Android SDK **platform 35** and **build-tools 35.0.0**, with `JAVA_HOME` and `ANDROID_HOME` set. The Gradle wrapper (8.9) is committed. Pins: Kotlin **2.0.21**, AGP **8.7.3**, Compose BOM **2024.10.01**, minSdk **26**, compileSdk / targetSdk **35**, `jvmTarget` **17**.

```bash
# On a machine that already has the toolchain:
#   export JAVA_HOME=… ANDROID_HOME=…
# The founder's build box (after a reset) uses:
#   bash /workspace/tools/install-android-toolchain.sh
#   source /workspace/nexus-env.sh
# Anywhere else, install Temurin JDK 17 and the Android command-line tools, then:
#   yes | sdkmanager --licenses
#   sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"

cd android
echo "sdk.dir=$ANDROID_HOME" > local.properties   # gitignored; never commit
./gradlew assembleDebug
./gradlew testDebugUnitTest          # 671 JVM tests
./gradlew verifyRoborazziDebug       # screenshot goldens in app/src/test/roborazzi/
```

Debug APK path: `android/app/build/outputs/apk/debug/app-debug.apk`. Install with `adb install -r` or by copying the file to the phone.

**arm64-only shrink (local, never commit).** A full debug APK can exceed common chat attachment limits (around 25 MB) because ML Kit and similar native libraries ship several ABIs. To shrink a sideload APK you may temporarily add the following under `defaultConfig` in `android/app/build.gradle.kts`:

```kotlin
ndk { abiFilters += "arm64-v8a" }
```

Do not commit that filter. The committed build must remain multi-ABI. Do not start work in a checkout that already has this edit uncommitted.

Metrics Worker tests (Node's built-in test runner, in-memory SQLite):

```bash
cd backend/metrics-worker && npm test    # 11 tests
```

Cohort report (needs a read token; **never print the token**):

```bash
METRICS_TOKEN=… node scripts/metrics-report.mjs
# or: METRICS_TOKEN_FILE=/path/to/token/file node scripts/metrics-report.mjs
```

The token lives **outside the repository**. Do not add a default path to a secrets directory.

## How to verify

Before every commit or pull request:

1. `cd android && ./gradlew testDebugUnitTest`, then `./gradlew verifyRoborazziDebug`.
2. If you changed Worker code or `scripts/metrics-report.mjs`: `cd backend/metrics-worker && npm test`.
3. If you changed UI on purpose: `./gradlew :app:recordRoborazziDebug`, inspect the PNGs under `android/app/src/test/roborazzi/`, and commit the goldens with the change.
4. There is **no CI**. A green local suite is the merge gate. Merge only after tests pass, with a **merge commit**. Never force-push `main`.

The emulator is a short pre-release smoke (10 items or fewer), not the inner loop. See [docs/testing.md](docs/testing.md). Emulators typically have no microphone, so voice is covered by JVM fakes (`FakeSpeechEngine`).

## Current priorities

0. **Setup guide (5 Dec, from the first real-phone setup):** get Pankaj to re-run setup on his mom's phone with the new build: does the Family step suggest the right people, does "Check these apps" show the right picks, and does the name that was "not found" now call? If it still fails, get the exact words she said and how the contact is saved (name and number as shown in Contacts) and add a failing test to `ContactsRealPhoneTest` first.
1. **Explain this screen** is the one feature allowed through the freeze (5 Dec). Get a native Marathi and Hindi speaker to read the new card sentences, and try it on one real phone with real WhatsApp/SMS screenshots. If the founder wants the Gemma route, he must accept the Gemma license and host the file first (`docs/architecture.md`); agents must not.
2. Get the latest build onto the tester phones; tap **Allow alarms** under Medicines; turn **daily counts** on in Settings → How Nexus is doing. Collect what "crash" meant (what they were doing, and whether the app closed or did the wrong thing; a screen recording is best), plus phone model and Android version.
3. Once counts are on, read them daily. Fix only what the testers break.
4. Closed-test outreach stays with the founder (draft only; never send). Target six yeses so the closed test can start around 9 Dec 2026.
5. After assumption #1 passes (a parent starts a call, message or ride themselves on 4+ of 7 days): consider the offline Pune RTA meter-fare estimate described in the ride-price doc. Not before.

**Parked — do not start during the freeze:** language-pack steps 2–4, "show the way to X" (Maps directions by voice), LFM3 on-device orchestration, Play release prep (signed AAB, privacy-policy URL, Data safety form), Paxi-style live ride quotes, new languages, paid APIs, ads.

## Rules and guardrails

- **Never commit secrets.** Never print, log, or commit the metrics read token, API keys, or keystore files. The Worker stores only the SHA-256 of the read token (Wrangler secret `READ_TOKEN_SHA256`). Do not add token values, `.env` files, or paths that point at a private secrets directory.
- **Never send** emails, DMs, posts, or outreach; never publish to production domains; never sign anything; never spend money (domains, paid plans, the Play Console fee, ads, paid APIs) without the founder's explicit yes in chat for that exact action. Draft the message or change and show it.
- **Do not copy Paxi** (or similar apps): do not call ride apps' private, undocumented APIs with a parent's session, and do not read fares off other apps' screens with Accessibility. Both break terms and/or Play policy. See [docs/ride-price-compare-2026-11-25.md](docs/ride-price-compare-2026-11-25.md).
- **Privacy:** people, places, message text and medicine names stay on the phone. The only thing that can leave on its own is the opt-in daily aggregate counts, and only after consent. "Is this safe?" never says a message is "safe"; the mildest verdict is "No warning signs found."
- **Every feature or fix updates** [README.md](README.md), [CHANGELOG.md](CHANGELOG.md), [PRIVACY.md](PRIVACY.md) (if storage or sharing changed), [docs/vision.md](docs/vision.md), [docs/plan.md](docs/plan.md), design, decisions and testing as needed.
- **Git:** work on a branch; open a pull request; run the full test suite; merge with a merge commit once tests pass. Never force-push `main`.
- Language and country behaviour goes through packs ([`Languages.kt`](android/app/src/main/java/dev/pankajkhannade/nexus/Languages.kt), [`Regions.kt`](android/app/src/main/java/dev/pankajkhannade/nexus/Regions.kt), [docs/i18n-architecture.md](docs/i18n-architecture.md)). Do not hard-code a new language or country.
- Debug APKs are for sideload only. Do not upload a debug APK to Play.

## Module map (short)

All app code is one Gradle module and one package: `dev.pankajkhannade.nexus`. There is no multi-module split. Details: [docs/architecture.md](docs/architecture.md).

| Area | Files |
|---|---|
| Entry, navigation, ViewModel | `MainActivity.kt` (`NexusViewModel`), `App.kt` (`NexusApp`) |
| Persistence | `Store.kt` (DataStore, excluded from backup) |
| Voice | `Speech.kt`, `Voice.kt`, `Commands.kt` (`RuleIntentParser`), `Dictation.kt`, `Steps.kt`, `Guard.kt` |
| Reminders | `Doses.kt`, `DoseAlarm.kt` (`DoseRingReceiver`, `DoseBootReceiver`), `DoseScreens.kt`, `Reminders.kt` (from the explain card) |
| Explain this screen | `Explain.kt` (layer 1 rules), `ExplainText.kt`, `ExplainScreen.kt`, `SmartExplain.kt` + `ModelDownload.kt` + `gemma/`/`nogemma/` `GemmaRuntime.kt` (layer 2), `Ocr.kt`, `Safety.kt` |
| Language | `Languages.kt` + AppCompat per-app locales in `MainActivity.kt` |
| Metrics upload | `Analytics.kt`, `Metrics.kt`, `Upload.kt`, `backend/metrics-worker/` |
| Handoffs to other apps | `Actions.kt`, `Cabs.kt`, `Contacts.kt`, `Phone.kt`, `Destination.kt` |

## Known issues

- Tester "crash" reports are not yet described in enough detail to confirm a remaining FATAL exception. Voice was not exercised on emulators (no microphone).
- Whether `d7b9a89` is installed on both tester phones, and whether "Allow alarms" and daily counts are on, is not confirmed in this repository.
- Robolectric DataStore writes from the ViewModel do not always complete in alarm tests; receiver logic takes saved state as a parameter (`ringDose(context, id, saved)`).
- A native Hindi and Marathi review of the strings is still outstanding (now including the explain card and the 5 Dec setup-guide strings).
- Phone-book suggestions only use signals the phone keeps (starred, family words in names, TIMES_CONTACTED on older Android). On Android 10+ with nothing starred and plain names, the Family step shows "No starred or family contacts found" and the child uses +.
- **Kotlin is pinned at 2.1.21** for `genai-prompt` 1.0.0-beta2. Newer genai-prompt betas need Kotlin 2.3 (and then Compose/AGP bumps); do not bump one without the others.
- Explain this screen: delivery OTPs get the same "never share" line as bank OTPs; weekday names ("on Monday") are not read as dates; Gemini Nano's Marathi quality is unknown; the Gemma path has not run on a real phone; spoken output was not checked on an emulator.
- Ola drop-off prefills and Geocoder results still need confirmation on real phones with cab apps installed.
