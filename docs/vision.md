# Nexus: vision and phase plan (2026-11-10, global mission added 2026-11-12)
Base: commit 7fd6d17 (android/, package dev.pankajkhannade.nexus, ~1,270 lines Kotlin: Actions.kt, Model.kt, Plan.kt, HomeScreen.kt, SetupScreen.kt, Store.kt).
Teardown: evaluation-2026-11-10.md. Design: design.md.

## Vision (one line)
Nexus is the family co-pilot for your parents' Android phone: they speak in their own language and the simple thing happens; before anything risky, it pulls you in, and nothing leaves the phone without their say.

## Mission: global, language-pluggable (added 2026-11-12)
Nexus is a global product. Every parent should be able to speak to their phone in their own language, in any country, and have the simple thing happen, with their family one tap away. India is where we start, not where we stop (Pankaj, 2026-11-12: "it will expand to everything and every language in india and later in the world").

**Win one place first.** Pune Marathi parents (and their children in metros) stay the beachhead until it passes the Phase 1 exit metric. A global product that works badly everywhere loses to one that works brilliantly for one community, so expansion is gated by retention, not by ambition.

**Language and market stages** (they run alongside the feature phases below):
| Stage | Languages / markets | Gate to start |
|---|---|---|
| A (now) | Marathi first, Hindi and English, in India (Pune beachhead) | — |
| B | All major Indian languages, one at a time by tester demand (likely first: Gujarati, Tamil, Bengali, Telugu, Kannada; then Malayalam, Punjabi, Odia, Urdu and the rest of the 22 scheduled languages) | Phase 1 exit metric met in Marathi; language packs in place (`i18n-architecture.md` steps 2–4) |
| C | Global markets: diaspora corridors first (Indian families in the Gulf, UK, US, where the same languages and the same parent-child gap exist), then local languages of new countries | Two or more Indian languages beyond Marathi at Marathi-level first-try success; one country pack piloted with real families |

**Architecture rule (from 2026-11-12):** no new language or country may be hard-coded. Languages and countries are packs: strings, voice grammar, speech locale, name romaniser and scam phrases per language; emergency and fraud numbers, address search, postal code, phone rules, ride and service apps and bank brands per country. The audit and plan are in `i18n-architecture.md`. The first step (one registry for languages, one India region pack) shipped on 2026-11-12.

- First user (buyer): a working adult in a metro (25-40) whose parents (60+) live elsewhere and phone them for help. Daily user: the parent.
- Core problem: parents can't do simple phone tasks alone, so children become remote tech support and fraud guards. Evidence: HelpAge India 2025, 66% of elders find tech confusing, 51% fear errors, 44% are embarrassed to ask again; seniors were 4.3% of 2025 cyber-fraud complaints but 18% of losses (Rs 4,005 cr); RBI April 2026 discussion paper proposes a "trusted person" approval for 70+ transfers above Rs 50,000.
- Why Google won't do it for free (inference): Google's agentic features target the device owner on flagship phones (screen automation: Pixel 10/11, Galaxy S26, select apps, English). The family relationship across two phones and two households is not a single-account feature. Scam Detection for calls in India is Pixel 9+ only.
- What an indie app can't do: drive other apps autonomously (Play Accessibility policy bans autonomous agents unless the app is an accessibility tool), call other apps' AppFunctions (EXECUTE_APP_FUNCTIONS is internal|privileged), or read SMS/call logs unless it's the default handler. Nexus therefore stays within: launcher/home role, Share target, call-screening role (ROLE_CALL_SCREENING), its own on-device model, and links to the child.
- Top failure risks: (1) parents don't adopt a new app; the child installs it and the parent never opens it. (2) Google or the UPI apps ship the family safety layer on all Androids (UPI Circle exists, scam detection spreads beyond Pixel), and Nexus has no technical moat.

## Status / what's built so far (updated 1 Dec 2026)

Living execution status, the feature freeze and the closed-test date live in `plan.md`. Start at `AGENTS.md` if you are new to the repo. Head of `main` moved on 5 Dec 2026 with "explain this screen", then the same day with a setup guide from the first real-phone setup (phone-book suggestions on the Family step, a "Check these apps" page, and four phone-book "not found" fixes). 671 JVM tests. The founder's parents are the first testers. There is no Play Store release yet.

Since this section was first written on 10 Nov 2026, the following also shipped: S14 dictated messages, S15 Near home, analytics and opt-in daily counts, UX sprints 1 and 2, language and region registries, multi-step voice and the safety guard, medicine reminders that ring with the app closed (PR #18), and an immediate per-app language switch. A native Hindi and Marathi string review, Play release prep, and the 14-day closed test are still ahead (closed test no earlier than about 9 Dec 2026; Console fee needs the founder's yes).

### Snapshot as of 10 Nov 2026 (kept for history)

Phase 1 (S1–S13) is built on main: the teardown bug fixes, parent mode, child-assisted setup, voice in English, Hindi and Marathi, calls, ride home (Uber, Ola, Rapido, Namma Yatri), "Is this safe?", "Ask family", family settings with usage export, day-3 / day-7 feedback, and the Privacy screen. 237 JVM tests pass (about 20 s warm). A debug APK is ready to sideload. There is no Play Store release yet.

Phase 1.5, added at Pankaj's request after Phase 1:
- **S14** voice-dictated WhatsApp and SMS messages (PR #6)
- **S15** Near home tiles, with a child-picked app dropdown (Installed / Install from Play) (PR #7). Since 5 Dec 2026, setup shows the picks on a "Check these apps" page before "All set".

Analytics (added 2026-11-11): an on-device usage log of counts and timings only, a How Nexus is doing screen for the family, a share-able test summary, and an opt-in daily upload of aggregate counts to our own Cloudflare Worker (off by default). This is how the Phase 1 exit metric and kill rule get measured. Definitions: `metrics.md`.

UX sprint 1 (added 2026-11-11, from the UX critique Pankaj asked for): faces you can tell apart, a home that fits one small screen, "Didn't understand" that says what it heard, the scam verdict's "Ask <child>" always on screen, spoken coaching before every handoff (and Ola's drop-off link), India-only place search, and one मागे / बोला bar on every flow screen. The 19 design principles in `design.md` 3.8 are now the standard for Phase 2 and 3 screens too, especially "heard → said back → doing → done" and "continuity across handoffs", which the child companion app (Phase 2) and the risky-moment guard (Phase 3) build on.

UX sprint 2 (added 2026-11-11): a 3 / 5 / 8 s call countdown, one pair of words (झालं / रद्द करा), an honest shorter setup, help always on home, a "did it work?" check after every hand-off, the bottom bar on the voice and message screens, the full पैसे गेले flow (1930, bank, cybercrime.gov.in, tell the child), 2.0x text tests, and Devanagari display names. "Did it work?" is the first measure of the handoff gap, which the Phase 2 child companion (seeing a parent's "नाही") and the Phase 3 risky-moment guard (पैसे गेले as its recovery path) build on.

Global direction (2026-11-12): the product is global and language-pluggable; Marathi in Pune stays the beachhead. The language and country registries (`Languages.kt`, `Regions.kt`) and the hard-coding audit (`i18n-architecture.md`) are the first step.

Still ahead as of 1 Dec 2026: confirm `d7b9a89` on the tester phones and collect remaining crash details; a native Hindi and Marathi review of the strings; release prep (signed AAB, upload key the founder keeps, privacy policy URL, Data safety form); and the 14-day Play closed test with 12 testers (6 parent-child pairs), no earlier than about 9 Dec 2026. The Play Console fee needs the founder's yes. Feature freeze: bug fixes only until assumption #1 in `plan.md` passes.

Quick-commerce ordering by voice (Blinkit, Instamart, Zepto placing an order or paying) is deferred: none of those apps has a public ordering API, and Play Accessibility policy blocks driving other apps on the user's behalf. Near home opens the chosen app instead (or Maps, or the Play Store).

## Phase 1: Fix the core and test the family wedge (build 2-3 weeks, then 14-day Play closed test)
Goal: a working, Play-installable app that 6 parent-child pairs (12 testers) use for 14 days.
User outcome: the parent taps or says "call Pankaj" in Marathi/Hindi/English and it works. When a message looks off, they share it to Nexus, see a plain-language warning, and tap once to ask their child.
Features / work (checklist):
- [x] Fix: phone number normalisation (Model.kt international(): 10-digit IN numbers starting 91 lose the country code; leading 0) + unit tests
- [x] Fix: Edit-screen contact saved raw without the country code (HomeScreen.kt) so wa.me fails; route all saves through one normaliser
- [x] Fix: "pick me up at home" sets home as drop-off (Plan.kt); pickup vs drop-off parsing + tests
- [x] Fix: CALL regex ("Call me at" -> contact search; "Aai ko call karo" -> "karo"); add Hindi/Marathi/Hinglish call patterns ("Aai la phone kar", "Pankaj ko phone lagao") + tests
- [x] Fix: cab handoff: store lat/lng at setup; Uber link with documented dropoff params; Ola/Rapido (and now Namma Yatri) open the app + copy the address to the clipboard with a toast (no undocumented params). Real-phone test still outstanding.
- [x] Parent mode: a big-button home screen with up to 4 people (photo/initial, call, WhatsApp), large text, one primary action per screen
- [x] Voice in the parent's language: Android SpeechRecognizer with hi-IN / mr-IN / en-IN, picked at setup; spoken confirmation via TextToSpeech
- [x] Child-assisted setup: the child fills in the parent's people and language on the parent's phone in under 3 minutes (no accounts, no server)
- [x] "Is this safe?" Share target: shared text or screenshot -> on-device rule checks (links, OTP/PIN/KYC/"account blocked", UPI collect/"receive money", urgency, unknown numbers) -> plain warning in the parent's language. Use ML Kit Prompt API (Gemini Nano) for a one-line explanation only where checkStatus()==AVAILABLE; rules are the floor
- [x] "Ask family" button: one tap opens WhatsApp to the chosen child with the shared content + "Is this real?" prefilled (the parent sends; nothing automatic)
- [x] Local usage counters (opens, calls, voice commands, safety checks, ask-family taps, rides, WhatsApp opens, dictated messages and Near home tiles per day) on the phone + an "Export my usage" share button for day-7/day-14 check-ins
- [x] Day-3 / day-7 in-app feedback prompt (2 questions, stays local unless shared)
- [ ] Play release: signed AAB, upload key Pankaj keeps, privacy policy page (no data collected), Data safety form, closed testing track with 12 opted-in testers for 14 days [Play Console fee needs Pankaj's yes]
- [x] Metrics: on-device event log, How Nexus is doing, Share test summary with a tester tag, Delete all usage data, opt-in daily counts to our own Worker (off by default). See metrics.md.
- Out of scope: accounts, an app backend (beyond the opt-in counts Worker), accessibility service, SMS/call-log permissions, call screening, payments
Exit metric: 12 testers stay opted in for 14 days (Play's production gate). In week 2, at least 4 of 6 parents use Nexus on 4+ of 7 days. At least 1 "Is this safe?" or "Ask family" per pair over the test. At least 3 of 6 children say they'd pay Rs 999/yr (deposit ask only with Pankaj's yes).
Kill rule: fewer than 2 of 6 parents use it on 4+ days a week -> the parent wedge is dead; return to discovery.

## Phase 1.5: Dictated messages and Near home (added 2026-11-10, at Pankaj's request)
Built on main after Phase 1, before the closed test, so testers get both.
- [x] S14 Dictated WhatsApp and SMS messages: the parent says who, which app and what; Nexus rewrites the wording on the phone, reads it back, and opens WhatsApp or SMS with the text typed in. The parent taps Send there. No SEND_SMS permission.
- [x] S15 Near home: six need tiles (groceries, medicines, doctor, ride, home help, emergency) in the parent's language. The child picks an app for each need from a dropdown of top Indian apps (an "Installed" tag, or Install opens the Play Store). Medicines, Doctor and Emergency always work through Maps search near home and a 108 dial pad. Voice jumps straight to a tile ("औषध पाहिजे").
- Quick-commerce ordering by voice is deferred (no public APIs; Accessibility automation is blocked). Near home opens the apps instead.

- [x] Multi-step requests and the safety guard (2026-11-12): one sentence can be two or three steps, done one at a time with the parent confirming each, waiting on home after each handoff; a fixed-rules guard stops OTPs, PINs and card numbers in any outgoing message, asks when a name fits two people, and never adds a location share. This is the first piece of Phase 3's guard, pulled forward because multi-step makes it necessary. On-device model orchestration is parked until it's fast and safe enough (LFM3 test, 2026-11-12).

## Phase 2: Child companion and daily habit (6-8 weeks)
Goal: the child can help without a phone call; the parent has a reason to open Nexus every day.
User outcome: the child adds a contact, reminder or shortcut to the parent's phone from their own phone, and sees a weekly "all fine" note. The parent gets medicine, bill and recharge reminders read aloud.
Features: child app mode + pairing by QR; end-to-end encrypted sync of config only (contacts, reminders, shortcuts), with no content or location leaving the phone, and usage only as the opt-in aggregate counts (metrics.md); reminders with voice; "explain this screen" via screenshot share (on-device where supported, else rules + Ask family); optional Nexus as default home app for the parent; Hinglish/Marathi command coverage measured with the metrics log (first-try success by language, metrics.md); first paid plan test (Rs 999/yr per family, hypothesis).
Exit metric: 30 pairs; parent week-4 retention of 40% or more (4+ days a week); 10 families paying.

**5 Dec 2026: "explain this screen" pulled forward from Phase 3.** The founder asked for it ahead of the habit test because Nexus is no longer only for his parents. A shared screenshot gets one spoken sentence, a colour and one action. Rules decide (layer 1); an on-device model may add words but never decides (layer 2: Gemini Nano via ML Kit GenAI where the phone has it, Gemma 3n via MediaPipe as an opt-in build). This is the "on-device scam classifier for shared messages" below, with rules as the floor.

## Phase 3: Risky-moment guard (2-3 months)
Goal: catch the moments where elders lose money, within Play policy.
User outcome: an unknown caller rings -> the parent sees "Unknown number. Don't share OTP. Call Pankaj?"; the child gets a heads-up when the parent agrees to share alerts.
Features: CallScreeningService via ROLE_CALL_SCREENING (caller warning, no call log read); on-device scam classifier for shared messages (Gemma 4 E2B via LiteRT-LM on 6-8 GB phones, rules elsewhere); guided UPI Circle / small-balance account setup; "pause before you pay" checklist; incident log the family can share with the bank or cybercrime.gov.in / 1930.
Exit metric: 200 paying families; call-screening declaration approved by Play; at least 5 user-reported "Nexus stopped this" stories with evidence; support under 10 min per family per month.

## Phase 4: Trusted-person layer and distribution (6-12 months)
Goal: become the family's trusted-person app as the rules land.
Features: if RBI finalises trusted-person approval, partner with a bank/TPAP as the approval surface; multi-elder families; voice packs for every major Indian language (stage B above; Sarvam Edge-class on-device ASR/TTS if licensable) and the first country packs outside India (stage C); distribution via insurers, senior communities, OEM preload.
Exit metric: Rs 10 lakh ARR or one signed bank/OEM partnership.

## What we stop
The commuter/cab launcher as the headline (keep "book a ride home" as a parent action), general assistant chat, cross-app automation, any server-side data.

_2026-11-25: first real use by two parents. The QA pass that followed is a reminder that every feature has to survive a locked, sleeping, closed phone, because that is how parents' phones spend most of the day._

