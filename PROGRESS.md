# SpaceSaver – Progress Log

Android storage cleaner app (Kotlin + Jetpack Compose).
Location: `/Users/codonnier_i10/Desktop/Projects/Android/SpaceSaver` · Package: `com.app.spacesaver` (cannot be changed after publishing on Play)
Design spec: [`docs/DESIGN_SPEC.md`](docs/DESIGN_SPEC.md)
Ads and policy: [`docs/ADS_AND_POLICY.md`](docs/ADS_AND_POLICY.md)

**Current status:** Phases 1-3 done. Phase 4 built and tested on the Pixel 4 emulator (API 37) only: nothing deleted on a real phone yet.
**Next step:** finish Phase 4 checks (Category detail and Scanning screens, Android 10-and-older delete path, real-phone delete test with a file the user picks), then Phase 5.

## Stack (planned)
Kotlin · Jetpack Compose · Material 3 · Navigation-Compose · Room (history) · DataStore (settings) · WorkManager (reminders) · AdMob + UMP · Firebase Remote Config · minSdk 26 / target 36 (confirm Play's current requirement)

Actual versions in project: Kotlin 2.5.0 · AGP 9.5.3 · Compose BOM 2026.12.00 · Navigation-Compose 2.10.2 · Activity-Compose 1.13.1 · Lifecycle 2.11.1 · Core-KTX 1.20.0 · compileSdk 37.2 · targetSdk 37 · minSdk 26.

## Status legend
⬜ todo · 🟨 in progress · ✅ built · 🧪 tested on emulator · 📱 tested on real phone · ⛔ blocked

Rule: mark an item tested only after checking it by hand or with a passing test. Write down anything not verified.

## Phases
| Phase | Work                                                              | Status |
|-------|-------------------------------------------------------------------|--------|
| 0     | Name, design spec, ads/policy plan                                | ✅     |
| 1     | Project scaffold, theme (`AppColors.kt`), navigation, components  | ✅     |
| 2     | Permissions and data layer (MediaStore, StorageStats, UsageStats) | ✅     |
| 3     | Splash, onboarding, permission screen, Home                       | 📱     |
| 4     | Core cleanup: Large files → Review → delete → Result              | 🧪     |
| 5     | Duplicates, Screenshots, Folder scan                              | ⬜     |
| 6     | Apps: unused, largest, cache, uninstall                           | ⬜     |
| 7     | History, reminders, Settings, legal screens                       | ⬜     |
| 8     | Hindi and Gujarati translations, accessibility                    | ⬜     |
| 9     | Ads: consent, test ads, caps, Remote Config                       | ⬜     |
| 10    | Full testing on emulator and real phones                          | ⬜     |
| 11    | Release preparation and staged rollout                            | ⬜     |

Ads come after the cleanup flow works, so deletion can be tested without interruptions.

## Screen checklist (18)
| #  | Screen                 | Phase | Built | Tested                    |
|----|------------------------|-------|-------|---------------------------|
| 1  | Splash                 | 3     | ✅    | 📱                        |
| 2  | Onboarding             | 3     | ✅    | 📱                        |
| 3  | Permission explanation | 3     | ✅    | 📱 (grant and deny paths) |
| 4  | Home                   | 3     | ✅    | 📱                        |
| 5  | Category detail        | 4     | ⬜    | ⬜                        |
| 6  | Clean                  | 4     | ✅    | 🧪                        |
| 7  | Scanning               | 4     | ⬜    | ⬜                        |
| 8  | Large files            | 4     | ✅    | 🧪                        |
| 9  | Duplicates             | 5     | ⬜    | ⬜                        |
| 10 | Screenshots            | 5     | ⬜    | ⬜                        |
| 11 | Folder scan            | 5     | ⬜    | ⬜                        |
| 12 | Review                 | 4     | ✅    | 🧪                        |
| 13 | Result                 | 4     | ✅    | 🧪                        |
| 14 | Apps                   | 6     | ⬜    | ⬜                        |
| 15 | App detail             | 6     | ⬜    | ⬜                        |
| 16 | History                | 7     | ⬜    | ⬜                        |
| 17 | Settings               | 7     | ⬜    | ⬜                        |
| 18 | Privacy, Terms, About  | 7     | ⬜    | ⬜                        |

## Ads checklist
| Item                                                                          | Built | Emulator | Real phone |
|-------------------------------------------------------------------------------|-------|----------|------------|
| UMP consent                                                                   | ⬜    | ⬜       | ⬜         |
| Banner: Category detail, Apps, History                                        | ⬜    | ⬜       | ⬜         |
| Native: Home, Clean, Result                                                   | ⬜    | ⬜       | ⬜         |
| Interstitial: after Done on Result only                                       | ⬜    | ⬜       | ⬜         |
| Rewarded: 30 minutes ad-free                                                  | ⬜    | ⬜       | ⬜         |
| Interstitial caps (60 s session, 3 min gap, 4 per day, none in first session) | ⬜    | ⬜       | ⬜         |
| Remote Config with safe defaults and off switch                               | ⬜    | ⬜       | ⬜         |
| Release build blocked while Google test IDs remain                            | ⬜    | n/a      | n/a        |

## Critical safety tests
A failure here can cost users their files. All must pass before release.

- [ ] Only selected files are deleted
- [ ] One copy always remains in every duplicate group
- [ ] Files with the same size but different content are not called duplicates
- [ ] Cancelling the system prompt deletes nothing and reports nothing freed
- [ ] Partial failures are listed correctly
- [ ] Files changed or removed after a scan are handled safely
- [ ] Trash says "Moved to trash", not "Freed"
- [ ] Android versions without Trash warn that deletion is permanent
- [ ] Rotation or app restart during Review does not change the selection
- [ ] Partial photo access (Android 14+) works
- [ ] Large libraries (10,000+ items) scan without crashing
- [ ] Deletion tested on Android 8, 10, 11, 13, 14 and latest

## Decisions
| Decision             | Choice                                                  |
|----------------------|---------------------------------------------------------|
| Name                 | SpaceSaver                                              |
| Colours              | Indigo primary, teal accent; editable in `AppColors.kt` |
| All files access     | Not in v1                                               |
| Cache clearing in v1 | Per app, through Android settings                       |
| Onboarding ads       | None                                                    |
| Ad network at launch | AdMob only; mediation later                             |

## Open decisions
- [x] Package name: `com.app.spacesaver` (already used in code)
- [ ] Name availability: Play, trademark, domain
- [ ] Support email and developer website
- [ ] Firebase: new project or existing one
- [ ] Final logo

## Before Play release
- [ ] Create a new AdMob app and ad units; publish `app-ads.txt`
- [ ] Host the privacy policy at a public URL; get legal text reviewed
- [ ] Complete Ads, Data safety and content rating forms
- [ ] Complete photo/video and usage access declarations, as required
- [ ] Replace all placeholder emails and URLs
- [ ] Create a signing key and back it up; never commit it to Git
- [ ] Test a signed release AAB with R8
- [ ] Prepare icon, screenshots, feature graphic and listing in EN/HI/GU
- [ ] Check whether the Play account needs closed testing before production
- [ ] Staged rollout; monitor crashes, ANRs, ratings and policy status

## Known limits
- Android does not let normal apps silently clear other apps' caches.
- Users must confirm every uninstall.
- Usage history can be incomplete, so say "No usage recorded", not "Never used".
- Non-media files are visible only in folders the user picks.
- Some system storage cannot be itemised.

## Later (Phase 2)
- Similar photos (rewarded 24-hour unlock)
- Video compressor (rewarded extra compressions)
- One-time "Remove ads" purchase
- Clear all app caches (needs All files access approval)
- AdMob mediation with additional networks
- Storage forecast: "at your current pace you will fill up in about N days", from saved free-space readings. Needs a few days of history and must be labelled an estimate. None of the cleaners checked in research advertise it.
- App-specific media cleanup (for example chat apps), only where MediaStore or a user-picked folder allows it
- Home-screen storage widget
- Material 3 Expressive components (LoadingIndicator, wavy progress) once confirmed stable in our Compose version

## Log
- 2026-12-24 – Name chosen: SpaceSaver. Design spec, colour system, and ads/policy plan written. Progress file created. No code yet.
- 2026-12-24 – Android Studio project created at current location. Boilerplate only (minSdk 29 — must change to 26 per spec). Package name still TBD; must be decided before any code is committed.
- 2026-12-24 – Phase 1 built. minSdk set to 26. Added navigation-compose 2.10.2 and material-icons-extended. Theme: `AppColors.kt` (all hex values, plus `AppTheme.extra`), `Type.kt`, `Dimens.kt`, `Theme.kt` (dynamic colour off). Navigation: `Routes.kt`, `AppNavHost.kt` with bottom tabs that keep state; all 18 screens are placeholders. Components: buttons, StorageRing, CategoryBar, CleanupCard, FileRow, MediaGridItem, AppRow, SelectionBar, PermissionCard, StateView, AdSlot. Verified: debug build only. Not verified: emulator run, previews, TalkBack, 200% font scale. Theme mode setting (Light/Dark/System) comes in Phase 7.
- 2026-12-24 – Dependency versions updated by hand in `libs.versions.toml`: Kotlin 2.2.10 → 2.5.0, Compose BOM 2026.02.01 → 2026.12.00, androidx.test junit 1.3.0, espresso 3.7.0. The earlier Phase 1 debug build passed on the old versions; it has not been re-run on these.
- 2026-12-24 – compileSdk raised from 37.0 to 37.2 (`release(37) { minorApiLevel = 2 }`): Compose 1.13.1 from BOM 2026.12.00 requires 37.1+. targetSdk stays 37. `assembleDebug` passes again on the new versions.
- 2026-12-24 – Phase 2 built. Manifest: media, usage-stats, delete-packages and notification permissions per spec section 8, plus a launcher-intent `<queries>` entry (no QUERY_ALL_PACKAGES, no MANAGE_EXTERNAL_STORAGE). Added `data/`: `StorageRepository` (total/free), `MediaRepository` (totals, large items, screenshots; read-only), `AppsRepository` (launchable apps, sizes, last used, system apps hidden from uninstall candidates), `AccessChecker` and `MediaPermissionRules` (Full / Partial / None, Android 14 partial access). Verified: 7 unit tests on the permission rules and storage maths pass; debug build passes. Not verified: any MediaStore, StorageStats or UsageStats query on a real device or emulator; partial access on Android 14; large libraries. Duplicate detection, deletion and the Trash/delete requests are not part of this phase.
- 2026-12-24 – Phase 3 screens built: Splash (reads first-run flag, no delay), Onboarding (2 pages), Permission explanation (real Android prompt; shows a settings link after a denial), Home (storage ring, category bar, cleanup cards from real Phase 2 data; categories without access are left out, remainder shown as Other). Added DataStore (first-run flag) and lifecycle-compose. Home refreshes on resume. Previews of Home and Onboarding rendered and checked in Android Studio. Not verified: any of this on a device or emulator, Home numbers against system storage, Android 14 partial access, TalkBack, 200% font scale, very large libraries. Other screens are still placeholders.
- 2026-12-24 – UI refresh after web research (Files by Google suggestion cards, Material 3 Expressive): Home hero is now a gradient card (new `heroStart`, `heroEnd`, `onHero` in `AppColors.kt`), the storage ring animates in, and a "biggest opportunity" card shows only when large files exist (real numbers). Verified: debug build passes; Home preview rendered. Not verified: on a device, dark-mode look of the new hero, contrast of white text on the gradient. Feature ideas added under Later; none built.
- 2026-12-24 – Phase 3 follow-up, checked on the Pixel 4 emulator (emulator-5554): fixed empty "0 B" legend entries, the Home permission card's "Not now" (now dismisses it), and added the partial-access note ("Only the photos and videos you selected are scanned"). Verified on emulator: first run (data cleared) shows Onboarding; Home shows real storage (7.8 GB of 16 GB) and the gradient hero; 8 unit tests pass. Still NOT verified: Skip/Next/Get started taps, the permission prompt and denied-then-settings path, Android 14 partial access, rotation, dark mode, 200% font scale, TalkBack, a phone with real media. The emulator has no photos, videos or audio, so Large files and Screenshots show empty states. Phase 3 stays 🟨 until those are checked.
- 2026-12-24 – Phase 3 finished and tested on the Pixel 4 emulator (API 37, emulator-5554). Test data: 3 videos (150, 220, 600 MB), 1 audio (120 MiB), 6 screenshots, 3 photos, pushed with a script (`make_media.sh` in /tmp/ss_tools; zero-filled files with real sizes, so they are not playable). Verified: first run (data cleared) → Splash → Onboarding → Next → Get started → Home; Home card Allow → permission screen → real system dialogs; denying all shows "Access is turned off" with Open settings; granting access and returning goes back to Home; Home numbers match the files pushed (videos 1.0 GB, audio 126 MB, photos 630 B, 4 large files, 1.1 GB); partial access (only READ_MEDIA_VISUAL_USER_SELECTED) shows the partial-access note; dark mode; 200% font scale; landscape rotation keeps state; 8 unit tests pass. Bugs found and fixed: permission screen did not re-check access on resume (stayed on "Access is turned off" after granting in settings); with nothing measured, all used space was labelled "Other" (now "Used space"); "Settings" nav label clipped at 200% font (nav labels now capped at 130%). Not verified: a real phone, real TalkBack (only semantic labels checked: the ring announces "8.9 GB 16 GB, 55%"), Android 8-13 behaviour, 10,000+ item libraries, Hindi/Gujarati. Known gaps: in partial-access mode there is no "select more photos" button yet; the Screenshots card count was not read in this run.
- 2026-12-24 – Phase 3 on a real phone (Redmi M2101K6P, Android 13, API 33). Xiaomi blocks `adb` taps (INJECT_EVENTS, needs the "USB debugging (Security settings)" toggle), so the user tapped and Claude read the screen with screenshots and uiautomator. Verified on the phone: onboarding renders in dark mode; Home after granting access shows Videos 487 MB, Photos 277 MB, Audio 4.0 MB, "No files over 100 MB" — all match the phone's own MediaStore (videos 486.6 MB, images 276.8 MB, audio 4.0 MB, nothing at or over 100 MB); ring shows 42 GB of 64 GB (66%), 22 GB free; all three READ_MEDIA permissions granted; no SpaceSaver crashes in logcat. Changed: with usage access missing the last legend entry now reads "Apps, system & other" instead of "Other" (it was 42 GB and looked like unexplained files). Not verified on the phone: the denied-permission path, the Screenshots card (expected 12 items, about 7.3 MB), the ring against Settings > Storage, Back on Home, Apps usage access. Android 13 has no "select photos" option, so partial access can only be tested on Android 14+.
- 2026-12-24 – Phase 3 phone follow-up: `adb` also cannot scroll or change screen density on this Xiaomi (input injection and WRITE_SECURE_SETTINGS are blocked), so anything below the fold on Home needs the user to scroll. Marked Splash, Onboarding and Permission (grant path) as 📱; the denied path is still 🧪. Home and the Phase 3 row stay 🧪 until the Screenshots card (expected 12 items, about 7.3 MB) and the ring versus Settings > Storage are checked on the phone.
- 2026-12-24 – Phone check of the denied path: user denied both system permission dialogs on the Redmi; the app showed "Access is turned off" with Open settings and Not now, correct in dark mode. Not yet checked on the phone: Open settings then grant then return, and Not now.
- 2026-12-24 – Phase 3 closed on the Redmi (Android 13). User did the Open settings/grant path (Permission row done). Home scrolled by the user: Screenshots card reads "12 screenshots · 7.3 MB" (matches MediaStore), legend Videos 487 MB, Photos 277 MB, Audio 4.0 MB, Apps/system/other 42 GB. Xiaomi Storage space shows 42.5 of 64 GB, 21.5 GB free, Images 277 MB, Video 487 MB, Audio 4.01 MB: matches the ring and legend. Not verified on the phone: Not now button, Back on Home, Apps tab and usage access, TalkBack, Android 8-12 and 14+.
- 2026-12-24 – Phase 4 built and tested on the Pixel 4 emulator (API 37) with the fake media (3 videos, 1 audio over 100 MB). New: `CleanupViewModel` (shared by Large files, Review, Result), `Selection`, `reconcile` and `CleanupResult` (`data/model/Cleanup.kt`), `MediaRepository.trashRequest/presentKeys/deleteLegacy`, screens `CleanScreen`, `LargeFilesScreen`, `ReviewScreen`, `ResultScreen`, `MediaThumbnail`, `ScreenHeader`. `MediaItem.uri` is now computed so plain JVM tests can build items. Safety rules built in: nothing preselected; Review shows count and size; Android 11+ uses `createTrashRequest` (system confirmation); the Result is built only from what MediaStore still lists afterwards, and if that check fails nothing is claimed; text says "Moved to Trash", never "Freed". Verified on emulator: Large files lists 4 files biggest first with nothing ticked; selecting 2 shows "2 selected · 283 MB"; Review shows 2 files · 283 MB; system dialog "Allow SpaceSaver to move 2 items to trash?"; Deny leaves all files in MediaStore and shows "Nothing was removed. Your files are unchanged."; Allow moves them: MediaStore no longer lists clip_150.mp4 and podcast.mp3, Result says "Moved to Trash · 2 files · 283 MB"; Done returns to Home, which now shows 860 MB, 2 files. 18 unit tests pass (10 new: selection and reconcile rules). Nothing was deleted on the Redmi. NOT verified: any delete on a real phone, Android 10-and-older delete path (in-app confirm + `resolver.delete`; on 10 it will report failures for files other apps own, no per-file prompt yet), restoring from Trash, thumbnails for real photos and videos (emulator files are zero-filled so only icons showed), 200% font scale and dark mode on the new screens, rotation during the system dialog, process death while the dialog is open (selection is lost), very large lists. Not built: Category detail and Scanning screens (still placeholders; Large files loads on its own). `WRITE_EXTERNAL_STORAGE` is unchanged at maxSdk 29.
- 2026-12-24 – Fixed double top spacing: the Scaffold in `AppNavHost` already pads every screen for the system bars, and Home, Clean, Large files, Review, Result, Onboarding and Permission added the same inset again. Removed the extra padding there. Large files and Review rows are now tappable edge to edge (side padding moved inside the clickable `FileRow`). Verified on emulator: Home title moved up by one status-bar height; left and right edge taps toggle a row. Not rechecked: the other screens after the inset change (Onboarding, Permission, Review, Result), the Redmi, landscape. The Splash screen shows white strips above and below the purple (from Scaffold padding; pre-existing, not fixed). Note: `adb` calls in the shell tool timed out repeatedly this session; the IDE deploy tool worked.
