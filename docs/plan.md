# Nexus — living plan (started 2026-11-10)

> The original commuter-launcher thesis is superseded by the family co-pilot vision in `vision.md`. This file is the living status of that plan.

## Status (updated 5 Dec 2026, Asia/Calcutta)

**5 Dec 2026, later: first real-phone setup feedback.** Pankaj installed 523b3e7 on his mom's phone: setup didn't ask which apps to use, didn't suggest her family from her contacts, and a name she said came back "not found" although the person is saved. Shipped the same day: the Family step asks for the phone book first and suggests starred / family-named contacts; a "Check these apps" page before "All set"; and four phone-book matching fixes found by probing realistic phone books (numbers with a pause, extension, slash or Devanagari digits were dropped; respectful endings "काकांना" / "यांना"; relation words like "मुलाला"). A refused phone book now says so instead of "not found". 672 JVM tests. Not yet confirmed which cause hit her phone: ask Pankaj for the exact name she said and how it is saved.

**5 Dec 2026: freeze lifted for one feature.** The founder asked for "explain this screen" in chat ("i am not just building for my parents at this point"). Shipped: share a screenshot → one spoken sentence with a colour and one action (layer 1, rules, always on) plus optional on-device AI words (layer 2: Gemini Nano on supported phones; Gemma hidden until the founder configures a download). 641 JVM tests. Everything else in the freeze stays parked. The test that matters: does a parent share a real screenshot by themselves in the first week, and does the card make them call their child instead of tapping the link? Count `explain_shown` and `explain_scam` once daily counts are on.

**Now.** Head of `main` is `d7b9a89` (PR #18, 25 Nov). 532 JVM tests plus 11 Worker tests. The founder's parents are the first testers and have been using Nexus; they reported bugs, including "app crashes." The 25 Nov QA pass fixed silent medicine alarms with the app closed, Back leaving Nexus over the phone PIN lock, and a pause cutting off a WhatsApp message. A FATAL crash was not reproduced on Android 10 or 14 emulators. Daily counts are still off, so the metrics Worker has 0 install-days. Feature freeze stays: bug fixes only until a parent starts a call, message or ride on 4+ of 7 days. The 7-day clock starts the day counts go on. The Play closed test is no earlier than about 9 Dec 2026. The Play Console fee and any outreach send need the founder's yes. New contributors should start at `AGENTS.md`.

**1 Dec 2026.** Documentation was brought up to date for handoff (architecture map, agent entry point, ride-price decision, weekly reviews copied into this file). No product behaviour change. `main` was still `d7b9a89`.

## Earlier milestones

**Done (10 Nov 2026).** Phase 1 screens S1–S13, the fast JVM test suite (Robolectric + Roborazzi), S14 voice-dictated WhatsApp and SMS messages (PR #6), S15 Near home (PR #7), and the fixes from Pankaj's first real-phone feedback (fix/real-phone-feedback-1): continuous listening (no mid-message cut-off), calling and messaging anyone in the phone book, and rides to any place by voice or typing. 308 JVM tests passed at that point (356 after analytics, about 20 s warm). Main has all of this. A debug APK is ready to sideload. There is no Play Store release yet.

**Analytics (2026-11-11, feat/analytics).** On-device event log, the metrics maths, How Nexus is doing (en/hi/mr), Share test summary with a tester tag, Delete all usage data, and the opt-in daily upload to our own Worker (live at nexus-metrics.safe2eat-api.workers.dev, free tier). `node scripts/metrics-report.mjs` prints the cohort table. 356 JVM tests + 11 Worker tests. Definitions and targets: `docs/metrics.md`.

**UX sprint 1 (2026-11-11, feat/ux-sprint-1).** From the UX critique: faces you can tell apart, home on one 360x640dp screen, "Didn't understand" shows and says what was heard, the verdict's Ask <child> pinned, spoken handoff coaching (and Ola's drop-off link), "Save in phone contacts" in setup, India-only address search, and the shared bottom bar. 404 JVM tests. The 19 design principles are in `design.md` 3.8.

**UX sprint 2 (2026-11-11, feat/ux-sprint-2).** Adjustable 3 / 5 / 8 s countdown (default 5), झालं / रद्द करा everywhere, an honest shorter setup (PIN as one question, true step counts), help always on home, "did it work?" after every hand-off (counted as yes/no by app kind), the bottom bar on the voice and message screens, the full पैसे गेले flow, 2.0x text tests, and Devanagari display names. 463 JVM tests.

**Global direction (2026-11-12).** Pankaj: Nexus is a global product (every Indian language, then the world); Pune Marathi parents stay the beachhead. Vision stages A (mr/hi/en, India) → B (all major Indian languages) → C (global, diaspora first) are in `vision.md`. Hard-coding audit and the language/region pack plan: `i18n-architecture.md`. Step 1 (language registry + India region pack, no behaviour change) is merged; 469 JVM tests.

**Multi-step and safety guard (2026-11-12, feat/multi-step).** One sentence, two or three steps ("ride to Dinanath and tell Pankaj I've left"; "call the doctor, if he doesn't pick up message him") through a rules splitter with per-language joiners, a saved step queue that waits on home after each handoff (30-minute expiry), and a deterministic guard on every outgoing message (no OTP / PIN / card numbers, ties and slips asked, no added location). The on-device LLM is parked (LFM3 test). 516 JVM tests.

**Next (1 Dec 2026).**
1. `d7b9a89` on both tester phones; Allow alarms; daily counts on. Collect what "crash" meant (what they were doing, app closed vs wrong thing; a screen recording is best) plus phone model and Android version.
2. The 7-day parent clock starts the day counts go on. Read metrics daily; fix only what they break.
3. Outreach stays with the founder (draft only). If under 15 people have been asked, that still needs doing; target 6 yeses with a phone model so the closed test can start around 9 Dec.
4. Native Hindi and Marathi review of the strings, when a reviewer is available. Not a reason to lift the freeze.
5. Parked until assumption #1 passes: language packs steps 2–4, "show the way to X", LFM3, Play release prep, and the offline Pune RTA meter-fare estimate (`docs/ride-price-compare-2026-11-25.md`). Do not copy Paxi's private-API approach.
6. Then the exit / kill rule below.

## Weekly review 2026-11-16 (Monday plan)
**Shipped last week (9-15 Nov):** PRs #12-#17 merged (real-phone fixes round 1, analytics, UX sprints 1-2, global i18n step 1, multi-step + safety guard), 516 JVM tests. Last commit 12 Nov; nothing shipped 13-15 Nov.
**Numbers:** 0 install-days in the metrics Worker (no tester has opted in). No testers, no activation/retention data, no paying customers, no feedback beyond Pankaj's own round-1 phone test on 10 Nov.
**Call:** feature freeze. Six PRs in three days with zero parents using the app is building in the dark.
**This week's top 3:**
1. Nexus on one real parent's phone (ideally Pankaj's own parents) by Wednesday: child-assisted setup timed, the leave-behind practice, daily counts turned on, round-2 checklist in Next #1.
2. Recruit the first 6 parent-child pairs: bot drafts the outreach, Pankaj sends; sideload APK 7ca63c1 to whoever says yes. No Play fee yet.
3. Fix only what round 2 breaks; daily metrics check.
**Killed / parked this week:** language packs steps 2-4 (3 weeks, no visible change), "show the way to X", LFM3 orchestration, Play release prep (until a parent uses it 4 of 7 days).
**Assumption to test:** #1, a parent opens Nexus unprompted on 4+ of 7 days. Test: one real parent for 7 days from setup, read from How Nexus is doing / daily counts; pass = 4+ days with a call, message or ride started by the parent.

## Weekly review 2026-11-23 (Monday plan)
**Shipped last week (16-22 Nov):** nothing, by design (feature freeze). No commits; main still 7ca63c1 (12 Nov).
**Numbers:** 0 install-days in the metrics Worker (`metrics-report.mjs`, 23 Nov). No parent set up, no setup time, no activation/retention data, no paying customers, no tester feedback or quotes. Last week's #1 (a real parent by Wed 18 Nov) and #2 (6 pairs recruited) both missed; Pankaj chose both parents' phones on 17 Nov, outreach draft given 17 Nov, no reply since.
**Call:** the bottleneck is distribution, not product. Freeze stays. A week with zero parents is the real risk now.
**This week's top 3:**
1. Both parents' phones set up by Wed 25 Nov: APK 7ca63c1, setup timed, practice call, daily counts ON; day 1 = setup day. Pankaj reports setup minutes + first confusion.
2. Outreach WhatsApp draft forwarded to 15+ people by Wed; goal 6 yes-with-phone-model by Sun 29 Nov.
3. Zero new code. Daily metrics check; fix only what the parents actually break.
**Killed / parked:** still parked: language packs 2-4, "show the way to X", LFM3, Play release prep. Closed test can't start before ~7 Dec now (parents' 7 days first).
**Assumption to test:** #1, a parent opens Nexus unprompted on 4+ of 7 days. Two phones, same house: pass = each parent starts a call, message or ride themselves on 4+ of 7 days, read from daily counts. Prerequisite it exposes: will the child actually do setup within 48 h of saying yes? Pankaj's own delay is the first data point.

## Weekly review 2026-11-30 (Monday plan)
**Shipped last week (23-29 Nov):** Pankaj's own commits 23 Nov (medicine reminders spoken with the app closed, whole UI switches with the chosen language, 3 voice phrases stopped doing the wrong thing). PR #18 merged 25 Nov (d7b9a89, 532 JVM tests): reminders now ring as a real alarm on Android 10+, each reminder schedules the next, lock-screen bypass via Back on the medicine card closed, WhatsApp pause no longer cuts the message. Paxi-style ride-quote research: don't copy (private ride-app APIs with the parent's logins, Uber terms ban price comparison); plan in ride-price-compare-2026-11-25.md, no code. Nothing after 25 Nov.
**Numbers:** 0 install-days in the metrics Worker (metrics-report.mjs, 30 Nov). Both parents ARE using Nexus (Pankaj, 25 Nov) - first real users - but daily counts are off on both phones, so no days-used, no setup time, no activation/retention data. Unknown whether d7b9a89 is installed. Paying customers 0. Outreach (15+ sent, 6 yes by 29 Nov): no report from Pankaj - treat as not done until he says otherwise.
**Customer moments:** only words we have are Pankaj's relay, 25 Nov: "They are using, but saying there are bugs. App crashes.." No direct parent quotes, no description of what the crash was. Crash not reproduced on Android 10/14 emulators; likeliest felt-crash is the message cut-off after a pause (fixed in d7b9a89).
**This week's top 3:**
1. Today: d7b9a89 on both parents' phones, Allow alarms, daily counts ON. Pankaj sends what "crash" meant (what they were doing, app closed vs wrong thing; screen recording ideal) and phone model + Android version.
2. 7-day parent clock starts the day counts turn on; read daily, fix only what they break.
3. Outreach: real count of sent / yes-with-phone-model. If under 15 sent, send by Wed 2 Dec; 6 yes by Sun 6 Dec. Closed test no earlier than ~9 Dec.
**Killed / parked:** Paxi-style ride price compare (parked until assumption #1 passes; never via private APIs). Still parked: language packs 2-4, "show the way to X", LFM3, Play release prep.
**Assumption to test:** #1, a parent opens Nexus unprompted on 4+ of 7 days - now with real users, but blind. Pass = each parent starts a call, message or ride themselves on 4+ of 7 days in daily counts. Sub-risk: the bugs they hit kill the habit before the fixes reach them.

## Thesis (one line)
Nexus is the family co-pilot for your parents' Android phone: they speak in their own language and the simple thing happens; before anything risky, it pulls you in, and nothing leaves the phone without their say. Global and language-pluggable, starting with Marathi in Pune.

## What exists (1 Dec 2026)
- Repo: github.com/pankajkhannade/nexus, native app in android/, package dev.pankajkhannade.nexus
- Parent mode, child-assisted setup, calls (including the phone book), dictated WhatsApp/SMS, multi-step commands and the safety guard, ride home or to a place (Uber, Ola, Rapido, Namma Yatri), Near home tiles, "Is this safe?", "explain this screen" (5 Dec), "Ask family", medicine reminders that ring with the app closed, immediate language switch, family settings with usage export, day-3 / day-7 feedback, Privacy screen
- Debug APK for sideload only. No Play release.
- 672 JVM tests (logic + Robolectric Compose UI + Roborazzi) and 11 Worker tests, as of 5 Dec 2026. See `docs/testing.md`. There is no CI; run the suite locally.
- Architecture and agent handoff: `docs/architecture.md`, `AGENTS.md`.
- Metrics: on-device log + opt-in daily counts + share-able summary. See `docs/metrics.md`.
- Play needs: signed AAB, upload key Pankaj keeps, Play Console account (paid, needs Pankaj's yes), privacy policy at a public URL, Data safety form

## Riskiest assumptions
| # | Assumption | Status |
|---|---|---|
| 1 | Parents will open Nexus on their own on 4+ days a week, once the child has set it up | IN PROGRESS — first testers are using it, but daily counts are off so this is still unmeasured |
| 2 | Child-assisted setup finishes in under 3 minutes on a real phone | FIRST SIGNAL 5 Dec: setup on Pankaj's mom's phone felt unguided (no app check, no family suggestions). Fixed same day; time still unmeasured |
| 3 | Voice in Hindi, Marathi and Hinglish is reliable enough on mid-range Indian phones | UNTESTED on a real phone |
| 4 | Families will pay Rs 999/yr after the closed test (deposit ask only with Pankaj's yes) | UNTESTED - parked until #1 |

## Journey + magic moment
discover (child hears about it) -> child installs Nexus on the parent's phone -> setup (people, language, home, Near home apps) -> parent says "Pankaj la phone lav" and the child's phone rings -> daily use (call, message, ride home, Near home, "Is this safe?") -> ask family when something looks off
Magic moment candidate: the parent says a sentence in Marathi and a call or a prefilled WhatsApp message happens, with no hunting through apps.

## Milestones
1. ~~Phase 1 S1–S13, fast tests, S14, S15~~ **done (2026-11-10)**
2. Real-phone test and native hi/mr review, then fix what breaks. ~~Round 1 (voice cut-off, phone book, rides anywhere)~~ **fixed 2026-11-10**; ~~QA pass after first parent use~~ **fixed 2026-11-25** (`d7b9a89`). Remaining: confirm that build on the tester phones, collect crash details, native hi/mr review
3. Release prep: signed AAB, upload key, privacy policy URL, Data safety form
4. Play closed test: 12 testers (6 parent-child pairs) for 14 days (Console fee needs Pankaj's yes)
5. Exit metric, then Phase 2 (paid family plan with the child's app) or a rethink

## Exit and kill rule
Measured with `docs/metrics.md`: the How Nexus is doing screen, the shared summaries, and `scripts/metrics-report.mjs` for families who opt in. Every number is read with its counts and its tester source (family / friend / stranger).
- **Go on to Phase 2** if, in week 2 of the closed test, at least 4 of 6 parents use Nexus on 4 or more of 7 days. (Also aimed for: 12 testers stay opted in for 14 days; at least 1 "Is this safe?" or "Ask family" per pair; at least 3 of 6 children say they'd pay Rs 999/yr, asked only with Pankaj's yes.)
- **Kill / return to discovery** if fewer than 2 of 6 parents use it on 4+ days a week.

## Historical note
The first plan on this day was a commuter/cab launcher ("pick me up at home") with a 7-day sideload test of 10 people. That thesis was dropped the same day in favour of the family co-pilot vision. The cab flow remains as Ride home, not as the headline.
