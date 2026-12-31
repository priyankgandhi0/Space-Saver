# SpaceSaver – Ads, Revenue & Google Policy

Goal: build steady ad revenue through useful, repeat visits. A policy strike costs more than a few extra impressions.

> Recheck current Google Play and AdMob policies before release. Google makes the final decision.

---
## 1. Ad formats

| Format          | Placement                          | Rules                                                                    |
|-----------------|------------------------------------|--------------------------------------------------------------------------|
| Native          | Home, Clean, Result, Junk cleaner (Done)                | "Ad" label; below real content; must not resemble a file or cleanup card |
| Adaptive banner | Category detail, Apps, History     | Separated from nav and buttons                                           |
| Interstitial    | After user taps **Done** on Result or on the Junk cleaner | See caps below                                                           |
| Rewarded        | Settings; Phase 2 tools            | Opt-in; reward stated first                                              |
| App open        | Fresh start of the app (added 2026-12-31) | Splash stays up while it loads (5 s at most); not before onboarding is done or during ad-free time |

Use only one banner **or** native ad per screen.

---
## 2. Interstitial caps

| Setting              | Starting value |
|----------------------|----------------|
| `FIRST_SESSION_ADS`  | false          |
| `MIN_SESSION_AGE_MS` | 60,000         |
| `MIN_GAP_MS`         | 180,000        |
| `MAX_PER_DAY`        | 4              |

Show only when:
- a cleanup was completed,
- the user has seen the result and tapped Done, and
- an ad is already loaded. Otherwise continue immediately.

Never show an interstitial on launch (the app open ad covers launch), exit, Back, tab switch, scan start, before results, during deletion, or on return from a system permission, uninstall or settings screen.

---
## 3. Features that support ad revenue

| Feature                    | User value                   | Ad opportunity                   |
|----------------------------|------------------------------|----------------------------------|
| Cleanup result             | Clear proof of space freed   | Native, then capped interstitial |
| Separate cleanup tools     | Short, focused tasks         | More natural break points        |
| Storage overview           | Reason to revisit            | Native                           |
| Cleanup history            | Tracks progress              | Banner                           |
| Optional reminder          | Brings users back            | Normal in-app ads after opening  |
| Similar photos (Phase 2)   | Advanced cleanup             | Rewarded: 24-hour unlock         |
| Video compressor (Phase 2) | Saves space without deleting | Rewarded: extra compressions     |
| Ad-free time               | User choice                  | Rewarded: 30 minutes ad-free     |

Core cleanup stays free without watching an ad. Never reveal scan results only after an ad.

Later option: one-time "Remove ads" purchase through Google Play Billing.

---
## 4. Never do this
- ❌ "Your phone is at risk!" or similar scare messages
- ❌ Fake scans, fake junk sizes, or claims to boost speed, RAM or battery
- ❌ Ads that look like system alerts, files or Clean buttons
- ❌ Ads beside checkboxes, Delete or Uninstall
- ❌ Ads inside selectable photo grids
- ❌ Ads in notifications, on the lock screen or outside the app
- ❌ Asking users to click ads
- ❌ Clicking your own live ads

---
## 5. Consent and privacy
- Run Google UMP before requesting ads; request ads only when consent state allows.
- Show "Ad privacy choices" in Settings when required.
- Scan files on the device. Never upload file names, photos or the installed-app list, or share them with ad networks.
- The privacy policy must name the ad SDKs and explain advertising ID, file access and usage access.
- The Data safety form must match the behaviour of the app **and every SDK**.
- Do not target children. Suggested maximum ad rating: PG.

---
## 6. Ad networks
1. **Launch:** AdMob only.
2. **After stable traffic:** add networks such as Meta or Unity through AdMob mediation, using bidding where supported.
3. Compare revenue per user and retention before keeping each network.

Prefer mediation over fixed percentage routing: networks can compete on price for each impression, and there is less custom code to maintain.

### Remote Config
Same parameter names and JSON shape as our other apps (decided 2026-12-28): two parameters, `ads_flags` and `admob_android`. Only `ads_flags` and `admob_android` are read; `ad_routing`, `meta_android` and `unity_android` are not used (AdMob only, mediation later). Keys from the other apps that SpaceSaver has no use for (for example `home_banner_enabled`) are ignored.

`admob_android`: `enabled` (`false` switches every ad off) and the five ad unit IDs `banner_ad_unit_id`, `native_ad_unit_id`, `interstitial_ad_unit_id`, `rewarded_ad_unit_id`, `app_open_ad_unit_id` (decided 2026-12-28, same as our other apps). `app_id` and `environment` are ignored: the AdMob app ID is fixed in the manifest at build time and stays in `gradle.properties` (`admobAppId`). No ad unit ID is stored in the app, debug builds included: put Google's test unit IDs in Remote Config while testing and the real ones for release. A unit with no ID, or a malformed one, requests no ad and takes no space, so nothing shows until the first fetch has finished. Missing or invalid JSON means the built-in defaults.

`ads_flags` value:
```json
{
  "ads_enabled": true,
  "banner_enabled": true,
  "native_enabled": true,
  "interstitial_enabled": true,
  "rewarded_enabled": true,
  "app_open_enabled": true,
  "interstitial_min_gap_ms": 180000,
  "interstitial_max_per_day": 4
}
```
- Use safe built-in defaults if the fetch fails.
- Enforce hard limits in code: gap at least 120,000 ms; no more than 6 per day.
- While testing, `admob_android` must hold Google's test unit IDs (the app has none of its own).  Never test with real unit IDs.
- Create new AdMob app and ad unit IDs. Do not reuse another app's IDs.

---
## 7. Metrics

| Metric                                | Purpose                     |
|---------------------------------------|-----------------------------|
| Ad revenue per daily user             | Main revenue measure        |
| Day 1 / 7 / 30 retention              | Detects too many ads        |
| Cleanup completion rate               | Shows whether the app works |
| Match rate, show rate, eCPM           | Ad performance              |
| Uninstalls, ratings, crashes and ANRs | Early warning               |

Change one ad setting at a time. Roll back if retention or ratings drop.

---
## 8. Play Store risks

| Risk                            | Level  | Mitigation                                                           |
|---------------------------------|--------|----------------------------------------------------------------------|
| All files access rejected       | High   | Leave out of v1                                                      |
| Misleading cleaner claims       | High   | Show only real, measured results                                     |
| Disruptive ads                  | High   | Done-only trigger and caps                                           |
| Photo/video permission rejected | Medium | Declare media cleanup as core; show it in the listing and demo video |
| Usage access questioned         | Medium | Clear in-app disclosure before opening settings                      |
| Accidental ad clicks            | Medium | No ads on selection or review screens                                |

---
## 9. Release checklist
- [ ] Check name availability on Play, trademark and domain
- [ ] Create AdMob app and ad units
- [ ] Add test devices
- [ ] Publish privacy policy URL and `app-ads.txt`
- [ ] Complete Ads, Data safety, content rating and permission declarations
- [ ] Confirm the current target SDK requirement
- [ ] Test all ad formats on a real phone
- [ ] Test offline, no-fill, consent-denied and ads-disabled cases
- [ ] Test deletion on Android 8, 10, 11, 13, 14 and the latest version
- [ ] Test signed release AAB with R8
- [ ] Use staged rollout and watch vitals and policy status