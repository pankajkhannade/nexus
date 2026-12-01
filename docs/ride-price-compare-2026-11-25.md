# Ride price compare: how Paxi does it, and what Nexus should do

25 Nov 2026 (Asia/Calcutta). A plan only. No code while the feature freeze holds.

This is the research behind the decision in [decisions.md](decisions.md): do **not** copy Paxi's private-API approach. If we build a fare feature later, start with an offline Pune RTA meter estimate.

## 1. How rides work in Nexus today

As of `d7b9a89` (and the 23 Nov commits before it), there is **no fare estimate and no price comparison** in the app. The parent sees the price only inside the cab app.

Relevant code: `Cabs.kt`, `Actions.kt`, `Destination.kt`.

- `CabApp`: Uber `com.ubercab`, Ola `com.olacabs.customer`, Rapido `com.rapido.passenger`, Namma Yatri `in.juspay.nammayatri`.
- `cabHandoff()`:
  - **Uber** uses the documented universal link `https://m.uber.com/ul/?action=setPickup&pickup=…&dropoff=…`. Without coordinates, the address goes to the clipboard.
  - **Ola** uses `olacabs://app/launch?landing_page=bk&lat&lng&drop_lat&drop_lng&drop_address`, plus a quiet clipboard backup because a partner `utm_source` token is missing.
  - **Rapido and Namma Yatri** have no documented deep link for a destination. Nexus launches the app, copies the address and speaks the paste steps.
- `mapsLink()` builds a Google Maps directions or search URL.
- Coordinates come from the phone's own `Geocoder`, limited to India's bounding box. There is no server.
- `rideOrder()` puts the last-used installed cab app first.

## 2. How Paxi does it

Paxi is by Passenger Labs, LLC (San Francisco). It is iPhone-only and free. It compares Uber, Lyft, Bolt, Waymo and other US-first services. Sources: [paxi.fyi](https://paxi.fyi), [Paxi privacy](https://paxi.fyi/privacy), and the App Store listing.

**Confirmed from their own site, privacy policy and App Store notes:**

- It uses **private, undocumented app APIs, called with the user's own account.** The privacy policy says: "Paxi talks to ride-service APIs that are undocumented and change without notice."
- **Sign-in happens on the phone** through each service's own login flow. Session tokens stay in Paxi's private app sandbox. Unlinking deletes the tokens.
- **There is no Paxi server and no user accounts.** The phone talks to each service directly.
- **Quotes are real and bookable**, sometimes handing off to the provider's own app. The upkeep is heavy: several builds in two weeks in November 2026 to fix missing prices, sign-in, discounts and expiry.
- **Diagnostics (beta):** when a response can't be parsed, Paxi may upload the full response body, which can include pickup and drop-off addresses. That is the cost of parsing private APIs.

**Prior art:** Hackney (Android on Play as `app.hackney`) does the same kind of thing for Uber, Lyft and Waymo: it "fetches prices through your Uber and Lyft accounts." Commenters have reported quotes off by $10–20 and missed coupons.

**Guessed, not confirmed:** login probably runs in an in-app web view, capturing cookies or tokens; endpoints are probably internal quote calls taken from traffic captures. Paxi has no public GitHub.

## 3. India options for Nexus (Android, Pune parents)

| Option | What exists (Nov 2026) | Verdict |
|---|---|---|
| **(a) Paxi-style replay of private APIs with the parent's login** | Uber, Ola and Rapido all sign in by OTP. Nexus would hold each parent's session token. | **No.** It breaks each app's terms: Uber's API terms §II.B explicitly ban price comparison even on the official API. It breaks every time an app updates, and parents cannot "relink." If tokens leak, someone could book rides on the parent's account. Debugging often means logging addresses. A ban on Uber's side would hurt the parent's own account. It also goes against "nothing sent without confirming." |
| **(b1) Uber official API** | `GET /v1.2/estimates/price` requires Uber approval and "Using the Uber API to offer price comparisons with competitive third party services is in violation of § II B." It returns ranges, not upfront fares. | No: gated and banned for this use. |
| **(b2) Ola** | `GET /v1/products` can return a rate card with an invite-only `X-APP-TOKEN`. Upfront fares are for whitelisted partners. | Apply only if an Ola partner relationship ever happens. We have no access. |
| **(b3) Rapido** | No public fare API. | No. |
| **(b4) ONDC mobility (TRV10)** | An open protocol. A buyer app (BAP) sends `search` with start and end GPS; sellers can return a real fare, then book. Paytm and Google Maps are BAPs. | The only legitimate route to real, bookable quotes. But Nexus would need to register as an ONDC BAP (legal entity, signing keys, a backend for callbacks). Namma Yatri is not live in Pune. Uber, Ola and Rapido are not on it. This is much later, and needs the founder's yes. |
| **(c) Accessibility Service reading the fare off each app after a deep link** | Play allows non-accessibility-tool use only with a prominent disclosure, consent and a Play declaration. Assistants and automation do not qualify for `isAccessibilityTool`. | Possible but bad. It would open several apps one after another in front of the parent, break when layouts change, and risk the Play listing. Not now. |
| **(d) Estimate from distance plus the published rate card** | Pune RTA autorickshaw tariff from 1 Sep 2026: **₹30 for the first 1.5 km, ₹20 per km after**, and a **25% night surcharge from 00:00 to 05:00** (Pune Mirror, Indian Express, Hindustan Times, Free Press Journal). Distance can come on-device from Geocoder coordinates (straight line × a road factor). | **Do this first**, when the feature is un-parked. It is legal, works offline, has no accounts and needs no new permissions. It answers "am I being overcharged?" as long as we say "meter" and "about." |

## 4. Recommendation

A line like "Rapido ₹62, Uber ₹78, Ola ₹85. Rapido बुक करू?" **cannot be said honestly in India** without option (a) or (c). Both are fragile and risk the parent's accounts and our Play listing. One wrong price spoken in Marathi to a parent costs more trust than the feature earns.

Answer the real question ("is this a fair price, and which one do I open?") with what we can know:

> Parent: "स्वारगेटला रिक्षा, स्वस्त कोणती?"
> Nexus: "स्वारगेट सुमारे 6 किलोमीटर. मीटरने रिक्षा सुमारे ₹120. Rapido उघडू?" (about 6 km; about ₹120 by the meter; open Rapido?)
> After the parent comes back: "Rapido मध्ये किती दाखवलं?" (what did Rapido show?) → "₹140? ठीक आहे, मीटरच्या जवळ आहे." Or, if it is far above: "हे मीटरपेक्षा खूप जास्त आहे, Uber बघू?"

The app to open is the cheapest one *for that parent*, learned later from what they told us ("Rapido is usually less than Uber on this route"). Those numbers stay on the phone.

Real app quotes only come later, through ONDC, when a Pune seller is live and Nexus is a registered BAP.

**When:** after the closed test, or earlier only if parents ask about price unprompted. Add a closed-test question: "Did your parent ask how much a ride costs, or complain about the fare?" If 2 or more of 6 families say yes, phase 1 below may move up. It is about 2–3 days of work and fits the region-pack design. Until assumption #1 in [plan.md](plan.md) passes, this stays parked.

## 5. Build sketch (for later)

**Phase 1: meter estimate (about 2–3 days, no new permissions, no network)**

- A data file in the existing region-pack format, for example `region/IN/fares.json`: city → vehicle → `{base_km, base_fare, per_km, night window and percent, source URL, verified date}`. Start with Pune autorickshaw only. Add cab rates only after reading an official tariff, not guesses.
- Pure Kotlin (`Fares.kt`): `distanceKm` = haversine × 1.3 road factor, rounded to 0.5 km; `meterFare`; a displayed range of about ±15%.
- Parser: words such as "स्वस्त", "किती पैसे", "kitna lagega", "fare", "भाडं" flag a fare request on the ride command. Safety words stay ahead of it.
- Spoken line and a card: "मीटरने सुमारे ₹X", always with "सुमारे" (about). Never shown as an app's price.
- After the trip, "किती दाखवलं?" reuses the return-check card. A number picker, never free text. Answers stay on the phone.
- Tests: Pune ₹30 for ≤1.5 km, ₹20/km after, night +25% at 00:30 and not at 05:30; parsing in mr/hi/en; a schema check; Roborazzi shots of the fare card.
- PRIVACY.md would say the estimate is computed on the phone from distance and the official RTA rate; no location leaves the phone for this. Analytics: a `fare_estimate_shown` event with no amount and no place.

**Phase 2: learn the parent's own app prices (about 2 days)**

- A per-route note of what each app actually showed, entered after the ride.
- "Rapido उघडू?" can then be based on their history. Tests cover the ranking logic.

**Phase 3: ONDC buyer app (weeks; needs the founder's yes — legal entity, possible fees, a server)**

- Register as an ONDC BAP for TRV10, with a backend for signed search callbacks.
- Real quotes from Pune sellers, only if two or more are live.
- PRIVACY.md would need a substantial rewrite (coordinates and possibly the parent's name and phone would go to sellers on booking).

**Never:** Paxi-style token replay (a), or Accessibility scraping (c) of cab apps.
