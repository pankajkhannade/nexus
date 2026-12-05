# Nexus architecture

Last updated: 1 Dec 2026 (Asia/Calcutta). Head of `main` at that date: `d7b9a89`.

The product is a single Android application module. There is no multi-module split and no app server, except the optional metrics Worker described below.

- **Gradle project:** [`android/`](../android/), wrapper 8.9, AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.10.01.
- **Application id / package:** `dev.pankajkhannade.nexus`.
- **SDK:** min 26, compile and target 35, `jvmTarget` 17.
- **UI:** Jetpack Compose (Material 3). Almost all screens live as composables next to the logic they use.
- **State:** one `NexusViewModel` (`AndroidViewModel`) in `MainActivity.kt`. Screens read its fields and call its methods.
- **Persistence:** Jetpack DataStore in `Store.kt`. People, places, settings, doses and the usage log stay on the phone and are excluded from Android backup.
- **Source layout:** all Kotlin is under `android/app/src/main/java/dev/pankajkhannade/nexus/` (flat package). Tests are under `android/app/src/test/java/dev/pankajkhannade/nexus/`.

The earlier web prototype at the repository root (`src/`, `server/`, `package.json`) is not part of this architecture.

## Process and components

`AndroidManifest.xml` declares:

- **`MainActivity`** — the only activity. It is also the `ACTION_SEND` share target (`text/plain` and `image/*`) for "Is this safe?".
- **`DoseRingReceiver`** — receives the medicine alarm. It posts a full-screen notification; it does not start the activity from the background (Android 10+ blocks that).
- **`DoseBootReceiver`** — reschedules alarms after boot, an app update, a clock or time-zone change, or a change to the exact-alarm permission.
- **WorkManager** — the opt-in daily-counts upload (`Upload.kt`).
- Permissions used: `INTERNET` (opt-in upload and, on some phones, cloud speech), `RECORD_AUDIO`, `CALL_PHONE`, `READ_CONTACTS`, `RECEIVE_BOOT_COMPLETED`, `SCHEDULE_EXACT_ALARM`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, `WAKE_LOCK`. There is no accessibility service, no call-log permission, and no `USE_EXACT_ALARM`.

## File map

| File | Role |
|---|---|
| `MainActivity.kt` | Activity, share-intent handling, `NexusViewModel` (the large state machine), per-app locale (`AppCompatDelegate.setApplicationLocales`). ~1,470 lines; start here for "what happens when the parent says X". |
| `App.kt` | `NexusApp` composable: screen routing, and the single rule that show-over-lock is on only while `model.screen is Screen.DoseDue`. |
| `Model.kt` | Shared model types (`Person`, `Place`, `Saved`, screens, and related data classes). |
| `Store.kt` | DataStore read/write for `Saved`. Also used to persist a waiting multi-step plan. |
| `ParentHome.kt`, `Setup.kt`, `Settings.kt` | Home, child-assisted setup, Family settings. |
| `Components.kt`, `Theme.kt`, `Faces.kt` | Shared UI, typography (Devanagari-safe), face photos / colour tiles. |
| `VoiceScreens.kt`, `MessageScreen.kt`, `HelpScreens.kt`, `SafetyScreens.kt`, `NearHomeScreens.kt`, `MetricsScreens.kt`, `DoseScreens.kt`, `StepScreens.kt` | Feature screens. |
| `Speech.kt` | `SpeechEngine` seam, `AndroidSpeechEngine`, `ContinuousListener` (pauses, live partials, auto-stop on a complete command or quiet). |
| `Voice.kt` | `Speaker` (TTS) and whether recognition is on-device, online, or unavailable. |
| `Commands.kt` | `Command` sealed type and `RuleIntentParser`. `isCompleteCommand` is deliberately false for messages and bare WhatsApp, so a pause cannot cut a message off. |
| `Dictation.kt` | On-device tidy-up of a dictated WhatsApp/SMS body. |
| `Steps.kt` | Splits one sentence into two or three steps using per-language joiners; `PlanQueue` is saved on the phone and expires after 30 minutes. |
| `Guard.kt` | Deterministic safety guard on every outgoing draft (OTP/PIN/CVV/card-length numbers, name ties and slips, no added location). |
| `Contacts.kt` | Phone-book match (`ContactsSource` seam), `contactNumbers` (pauses, extensions, slashes, Devanagari digits), relation words in names (`relationWord`, `relationInName`) and setup suggestions (`suggestFamily`). List is in memory only while the app is open; an empty read is not cached. |
| `Destination.kt` | Place phrases, cab-name vs place ("ola book kar swargate" keeps Swargate). |
| `Cabs.kt`, `Actions.kt` | Cab app handoff (Uber / Ola / Rapido / Namma Yatri) and all other outgoing intents (dial, WhatsApp, SMS, Maps, Play Store). Coordinates come from the on-device `Geocoder`, limited to India. No fare is read or estimated today. |
| `Phone.kt` | The single E.164 normaliser for every save path. |
| `NearHome.kt` | Need tiles (groceries, medicines, doctor, ride, home help, emergency) and the app catalogue. `asksAboutTaking` in `Doses.kt` steers "goli ghyaychi" to today's dose, not the pharmacy tile. |
| `Doses.kt`, `DoseAlarm.kt` | Up to four medicine times. Alarms: `AlarmManager.setAlarmClock` → `DoseRingReceiver` → full-screen notification → medicine card. Reschedule is idempotent: app start, each ring, boot, update, clock change, permission grant. |
| `Safety.kt`, `Ocr.kt` | On-device "Is this safe?" rules. Screenshots go through ML Kit Text Recognition (bundled Latin + Devanagari models) straight from the shared URI; `decodeForModel` makes an in-memory bitmap for layer 2. Nothing is copied to disk. JVM tests fake `model.ocr`. |
| `Explain.kt` | Layer 1 of "explain this screen": pure Kotlin. `explain(text, now)` → `Explanation` (kind, tone, one action, amount in Indian grouping, appointment and reminder time, gist). Order is the safety rule: scam → one-time code → careful → money out/in → date → "it says". |
| `ExplainText.kt`, `ExplainScreen.kt` | The one spoken sentence (mr/hi/en templates), "tomorrow, 7 December, 10:30 in the morning", and the card (tone banner, sentence, ✨ line, Say it again, Why?, one pinned action). |
| `SmartExplain.kt`, `ModelDownload.kt`, `gemma/` + `nogemma/` `GemmaRuntime.kt` | Layer 2 (optional). `SmartEngine` seam; `DeviceSmartEngine` tries Gemini Nano (ML Kit GenAI Prompt API, `genai-prompt` 1.0.0-beta2) then Gemma 3n (MediaPipe, only with `-PnexusGemma=true`). `smartPrompt` carries layer 1's decision; `vetSmart` drops reassuring, linked, numbered, wrong-script or over-long words. 8 s timeout. `ModelDownload` = WorkManager on unmetered, resumable (HTTP Range), SHA-256 checked, deletable. |
| `Reminders.kt` | Reminders set from the card (kind + times only, max 8), rung through `DoseRingReceiver` and rescheduled by `DoseBootReceiver`. |
| `Languages.kt`, `Regions.kt` | Language registry (mr / hi / en today) and the India region pack (PIN rules, emergency numbers, ride apps, address search). New languages and countries must be packs, not hard-coded branches. |
| `Practice.kt` | Leave-behind practice before the child hands over the phone. |
| `Analytics.kt`, `Usage.kt`, `Metrics.kt`, `Upload.kt` | Event log (enums and numbers only — `PrivacySchemaTest` fails the build if a text field is added), How Nexus is doing, WorkManager upload to `BuildConfig.METRICS_URL`. |
| `Plan.kt` | Ride/call request types (`Trip`, `Ask`, `Stop`) used by the parser. |

Tests and fakes (including `FakeSpeechEngine`, `FakeContacts`, `NexusTestSupport.kt`) are documented in [testing.md](testing.md).

## Data flow

### Voice command

1. The parent taps Speak. `ContinuousListener` starts `SpeechEngine` with the chosen locale and contact-name hints (Android 13+).
2. Partials are shown in large type. Listening continues through pauses.
3. On each update, `RuleIntentParser.parse` runs. If `isCompleteCommand` is true (a call, a ride, a Near-home need, a safety check — **not** a message), listening stops by itself. Otherwise it waits for Done or a short quiet spell.
4. `NexusViewModel.understood` acts on the `Command`: confirm screens, a contacts "Which one?", a place lookup, or a handoff intent in `Actions.kt` / `Cabs.kt`.
5. Multi-step sentences are split first (`Steps.kt`). After a handoff, home shows the next-step card. "If he doesn't pick up" steps wait on "फोन लागला का?".
6. `Guard.kt` runs on every outgoing draft before the confirm / Send handoff is offered.

### Medicine alarm and the phone PIN lock

1. `rescheduleDoses` sets an `AlarmManager` alarm-clock entry for each due time.
2. At the time, `DoseRingReceiver.ringDose` posts a full-screen notification (sound, 15 s wake lock) and schedules tomorrow's ring. On Android 14+, this needs "Alarms & reminders" (`SCHEDULE_EXACT_ALARM`); the UI has an **Allow alarms** button. Notifications must also be allowed.
3. The notification's full-screen intent opens `MainActivity` with the dose id. `NexusApp` sets `showDoseOverLock(true)` only while the screen is `DoseDue`. Leaving the card (Back, answer, or dismiss) turns it off, so the phone's PIN lock is in force again. Family settings and other screens cannot be used over a locked phone.
4. Reopening from Recents does not replay the alarm.

### Language switch

Choosing a language in setup or Family settings writes it to `Store` and calls `AppCompatDelegate.setApplicationLocales`. Resources, voice locale and TTS follow immediately. If the phone's language is Marathi, Hindi or English, that is the initial selection; otherwise English. Marathi is first in the list because it is the beachhead, not because it is hard-coded as the default.

### Metrics (opt-in)

1. Every interesting action appends a `UsageEvent` (type, time, numbers, fixed enums). No names, words, numbers-as-text, or places.
2. How Nexus is doing reads the on-device log.
3. If the family consents, WorkManager POSTs yesterday's aggregate counts once a day to `https://nexus-metrics.safe2eat-api.workers.dev/v1/daily` (overridable with `-PnexusMetricsUrl=`). The body has a random install id, app version, language, tester tag, and whole-number counts under fixed keys.
4. The Worker (`backend/metrics-worker/`) validates strictly, stores rows in D1, keeps no IP or time of day, and deletes rows after 180 days. Reads of `/v1/aggregates` need a bearer token; the Worker holds only the token's SHA-256. `node scripts/metrics-report.mjs` prints the cohort table when `METRICS_TOKEN` or `METRICS_TOKEN_FILE` is set.

```
Parent speech  →  SpeechEngine  →  RuleIntentParser  →  NexusViewModel
                                                      ↓
Saved (DataStore)  ←  Store.kt                    Actions / Cabs / SMS / Maps
        ↑                                         Guard, then confirm screen
DoseBootReceiver / app start → rescheduleDoses
DoseRingReceiver → notification → DoseDue screen (show-over-lock on, then off)
EventLog → (opt-in) WorkManager → Cloudflare Worker
```

### Explain this screen (5 Dec 2026)

1. Share → `MainActivity.handleShare` (image → `explainImage(uri)`, text → `explainText`). In app: Is this safe? → Explain a screenshot (photo picker).
2. `model.ocr(uri)` (ML Kit, in memory) → `explain(text, clock())` → `explainSentence(...)`. The card shows and the sentence is spoken. `explain_shown` (+ kind) is logged.
3. If Family settings → Smarter explanations is on: `smart.generate(smartPrompt(...), bitmap)` with an 8 s timeout → `vetSmart` → shown as a ✨ line and spoken after layer 1, or dropped. `explain_smart` ok/false is logged. Layer 2 never changes the kind, colour, sentence or action.
4. Action: Call → the normal call countdown; Remind → `addReminder` + `rescheduleReminders` (needs notifications; exact alarms when allowed); OK → home. Why? → the existing verdict screen.

**Layer 2 routes and what the founder must do**

- **Gemini Nano (works today, no founder action):** shown only where `Generation.getClient().checkStatus()` says AVAILABLE, DOWNLOADABLE or DOWNLOADING (Pixel 9 and later, Galaxy S25 and later, some OnePlus/Xiaomi/Honor flagships). The phone downloads Nano itself. Marathi/Hindi quality is not documented by Google; `vetSmart` drops wrong-script answers, so the worst case is no ✨ line.
- **Gemma 3n (built, hidden):** needs (1) the founder to sign in to Hugging Face and accept the Gemma license for `google/gemma-3n-E2B-it-litert-preview` (we did not); (2) host `gemma-3n-E2B-it-int4.task` (~3 GB) at an HTTPS URL that supports Range requests, after checking the Gemma terms allow that redistribution (get a specialist's view if unsure); (3) build with `-PnexusGemma=true -PnexusGemmaUrl=… -PnexusGemmaSha256=… -PnexusGemmaBytes=…`, arm64 only (adds ~37 MB native code). The toggle then appears on Android 12+ phones with ~8 GB RAM. The MediaPipe vision path compiles but has not run on a real phone yet.

## What this app deliberately does not do

- No accounts, and no backend for people or places.
- No accessibility service, no reading of other apps' screens (a screenshot is read only when the parent shares it), no private ride-app APIs.
- No fare estimate yet (planned later as an offline Pune RTA meter estimate; see [ride-price-compare-2026-11-25.md](ride-price-compare-2026-11-25.md)).
- No in-house remote control of the parent's phone.
