# SpaceSaver – Progress Log

Android storage cleaner app (Kotlin + Jetpack Compose).
Location: `/Users/codonnier_i10/Desktop/Projects/Android/SpaceSaver` · Package: `com.app.spacesaver` (cannot be changed after publishing on Play)
Design spec: [`docs/DESIGN_SPEC.md`](docs/DESIGN_SPEC.md)
Ads and policy: [`docs/ADS_AND_POLICY.md`](docs/ADS_AND_POLICY.md)

## Current status
- Phases 1-7 are built and tested on a real phone (the Redmi, plus an Android 14+ device for partial photo access) and on the Pixel 4 emulator. Where a test was reported without details, the log says so.
- Phase 8 is done: Hindi and Gujarati with an in-app language picker; headings, touch targets and font scale (follows the system size, capped at 130%). TalkBack is out of scope. The Home legend rows are 32dp, below the 48dp guideline, on purpose.
- **Next step:** Phase 9: all ad formats are built but nothing has run on a device. Test on the emulator and a real phone, create the Remote Config keys, then close the phase.

## Stack (planned)
Kotlin · Jetpack Compose · Material 3 · Navigation-Compose · Room (history) · DataStore (settings) · WorkManager (reminders) · AdMob + UMP · Firebase Remote Config · minSdk 26 / target 36 (confirm Play's current requirement)

Actual versions in project: Kotlin 2.5.0 · AGP 9.5.3 · KSP 2.3.16 · Compose BOM 2026.12.00 · Navigation-Compose 2.10.2 · Activity-Compose 1.13.1 · Lifecycle 2.11.1 · Core-KTX 1.20.0 · DataStore 1.3.0 · Room 2.8.5 · WorkManager 2.12.0 · compileSdk 37.2 · targetSdk 37 · minSdk 26.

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
| 4     | Core cleanup: Large files → Review → delete → Result              | 📱     |
| 5     | Duplicates, Screenshots, Folder scan                              | 📱     |
| 6     | Apps: unused, largest, cache, uninstall                           | 📱     |
| 7     | History, reminders, Settings, legal screens                       | 📱     |
| 8     | Hindi and Gujarati translations, accessibility                    | 📱     |
| 9     | Ads: consent, test ads, caps, Remote Config                       | 🟨     |
| 10    | Full testing on emulator and real phones                          | ⬜     |
| 11    | Release preparation and staged rollout                            | ⬜     |

Ads come after the cleanup flow works, so deletion can be tested without interruptions.

## Screen checklist (18)
| #  | Screen                 | Phase | Built | Tested |
|----|------------------------|-------|-------|--------|
| 1  | Splash                 | 3     | ✅    | 📱     |
| 2  | Onboarding             | 3     | ✅    | 📱     |
| 3  | Permission explanation | 3     | ✅    | 📱     |
| 4  | Home                   | 3     | ✅    | 📱     |
| 5  | Category detail        | 4     | ✅    | 📱     |
| 6  | Clean                  | 4     | ✅    | 📱     |
| 7  | Scanning               | 4     | ✅    | 📱     |
| 8  | Large files            | 4     | ✅    | 📱     |
| 9  | Duplicates             | 5     | ✅    | 📱     |
| 10 | Screenshots            | 5     | ✅    | 📱     |
| 11 | Folder scan            | 5     | ✅    | 📱     |
| 12 | Review                 | 4     | ✅    | 📱     |
| 13 | Result                 | 4     | ✅    | 📱     |
| 14 | Apps                   | 6     | ✅    | 📱     |
| 15 | App detail             | 6     | ✅    | 📱     |
| 16 | History                | 7     | ✅    | 📱     |
| 17 | Settings               | 7     | ✅    | 📱     |
| 18 | Privacy, Terms, About  | 7     | ✅    | 📱     |

## Ads checklist
| Item                                                                          | Built | Emulator | Real phone |
|-------------------------------------------------------------------------------|-------|----------|------------|
| UMP consent                                                                   | ✅    | ⬜       | ⬜         |
| Banner: Category detail, Apps, History                                        | ✅    | 🟨       | ⬜         |
| Native: Home, Clean, Result                                                   | ✅    | 🟨       | ⬜         |
| Interstitial: after Done on Result only                                       | ✅    | ⬜       | ⬜         |
| Rewarded: 30 minutes ad-free                                                  | ✅    | 🧪       | ⬜         |
| Interstitial caps (60 s session, 3 min gap, 4 per day, none in first session) | ✅    | ⬜       | ⬜         |
| Remote Config with safe defaults and off switch                               | ✅    | ⬜       | ⬜         |
| Release build blocked while Google test IDs remain                            | ✅    | n/a      | n/a        |

## Critical safety tests
A failure here can cost users their files. All must pass before release.

- [x] Only selected files are deleted (Redmi, Android 13, 2026-12-25)
- [x] One copy always remains in every duplicate group (unit tests; Pixel 4 emulator 2026-12-25; Redmi run reported done by the user)
- [x] Files with the same size but different content are not called duplicates (unit test; Pixel 4 emulator 2026-12-25)
- [x] Cancelling the system prompt deletes nothing and reports nothing freed (Redmi, Android 13, 2026-12-25)
- [x] Partial failures are listed correctly (unit test `filesStillListedAreReportedAsFailed`; not forced on a device)
- [x] Files changed or removed after a scan are handled safely (unit tests `staleKeysAreIgnored`, `removedMeansNoLongerListed`; not tried by hand on a device)
- [x] Trash says "Moved to trash", not "Freed" (Redmi, Android 13, 2026-12-25)
- [ ] Android versions without Trash warn that deletion is permanent
- [x] Rotation or app restart during Review does not change the selection (Redmi, Android 13, 2026-12-25: rotation and app restart both tested by the user)
- [x] Partial photo access (Android 14+) works (tested by the user on an Android 14+ device; banner bug found and fixed)
- [x] Large libraries (10,000+ items) scan without crashing (emulator, 10,000 images, no crash or ANR; real phone still worth a check)
- [ ] Deletion tested on Android 8, 10, 11, 13, 14 and latest

## Decisions
| Decision             | Choice                                                                                                                    |
|----------------------|---------------------------------------------------------------------------------------------------------------------------|
| Name                 | SpaceSaver                                                                                                                |
| Colours              | Indigo primary, teal accent; editable in `AppColors.kt`                                                                   |
| All files access     | Not used (decided 2026-12-25: avoid permissions that need a Play declaration). Documents come from folders the user picks |
| Cache clearing in v1 | Per app, through Android settings                                                                                         |
| Onboarding ads       | None                                                                                                                      |
| Ad network at launch | AdMob only; mediation later                                                                                               |

## Open decisions
- [x] Package name: `com.app.spacesaver` (already used in code)
- [ ] Name availability: Play, trademark, domain
- [ ] Support email and developer website
- [x] Firebase: project `spacesaver-e492b`
- [ ] Final logo

## Before Play release
- [ ] Check which remaining permissions still need a Play declaration: `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` (Photo and video permissions form), `PACKAGE_USAGE_STATS`, `REQUEST_DELETE_PACKAGES`. `MANAGE_EXTERNAL_STORAGE` was removed for this reason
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

## Open items (not verified yet)
Collected from the log below. Remove a line when it is checked.

**Phase 4 / 5 flow**
Everything else in Phases 4 and 5 is working (user, Redmi). Only these three checks remain:
- Android 10-and-older delete path (also covers Android 8/10/11/14+; no disk space for more emulators)
- 10,000+ item libraries on a real phone (emulator run: Home cold start 2.8 s, one "Skipped 57 frames", worth a look). Same check as the safety test "Large libraries"
- Not built: Category detail banner ad (ads are Phase 9)

**Phase 6 (Apps)**
- Android 8-12 and 14+ usage/size queries; 200% font, TalkBack on the new screens
- Banner ad slot on Apps (Phase 9)

**Phase 7 (History, Settings, legal)**
- History banner ad slot is Phase 9; the Room schema is version 1 with `exportSchema = false` (add schema export before the first release update)

**Other**
- Legal text is a draft and needs review; contact email `support@example.com` is a placeholder (also in "Before Play release")
- Reminder notification uses the launcher icon as its small icon (`R.mipmap.ic_launcher`), which Android draws as a generic tile; replace it with a monochrome notification icon before release
- Real TalkBack, Hindi/Gujarati, Home Documents segment with thousands of files, Splash white strips (pre-existing)
- Old Review strings `review_confirm_*` are unused (remove before release)

## Log
Newest last inside each group. Names used at the time: `FileListScreen` was `LargeFilesScreen` before 2026-12-25.

### Setup and Phase 1-2 (2026-12-24)
- Name chosen: SpaceSaver. Design spec, colour system and ads/policy plan written.
- Android Studio project created (boilerplate, minSdk 29; later set to 26).
- Phase 1 built: minSdk 26, navigation-compose, material-icons-extended; theme (`AppColors.kt`, `Type.kt`, `Dimens.kt`, `Theme.kt`, dynamic colour off); `Routes.kt`, `AppNavHost.kt` with bottom tabs that keep state; 18 placeholder screens; components (buttons, StorageRing, CategoryBar, CleanupCard, FileRow, MediaGridItem, AppRow, SelectionBar, PermissionCard, StateView, AdSlot). Debug build only. Theme mode setting comes in Phase 7.
- Versions updated by hand: Kotlin 2.2.10 → 2.5.0, Compose BOM → 2026.12.00, androidx.test junit 1.3.0, espresso 3.7.0. compileSdk 37.0 → 37.2 (Compose 1.13.1 needs 37.1+); targetSdk 37. `assembleDebug` passes.
- Phase 2 built: manifest permissions per spec section 8 (no QUERY_ALL_PACKAGES); `data/`: `StorageRepository`, `MediaRepository` (read-only), `AppsRepository`, `AccessChecker`, `MediaPermissionRules` (Full / Partial / None). 7 unit tests pass. No MediaStore, StorageStats or UsageStats query was run on a device at that point.

### Phase 3: Splash, Onboarding, Permission, Home (2026-12-24)
- Built: Splash, Onboarding (2 pages), Permission screen (real Android prompt, settings link after denial), Home (ring, category bar, cleanup cards from real data). Added DataStore (first-run flag), lifecycle-compose.
- UI refresh: Home hero is a gradient card (`heroStart`, `heroEnd`, `onHero`), ring animates in, "biggest opportunity" card only when large files exist.
- Emulator (Pixel 4, API 37, fake media made with `make_media.sh`): first run, permission grant/deny/settings paths, partial-access note, dark mode, 200% font, rotation, numbers match files. Bugs fixed: permission screen did not re-check on resume; "Other" label with nothing measured (now "Used space"); "Settings" nav label clipped (labels capped at 130%); empty "0 B" legend entries; Home "Not now".
- Redmi M2101K6P (Android 13): Home numbers match MediaStore and Xiaomi Storage (42 GB of 64 GB; Videos 487 MB, Photos 277 MB, Audio 4.0 MB; 12 screenshots, 7.3 MB). Last legend entry reads "Apps, system & other". Denied and Open settings paths done by the user. Note: Xiaomi blocks `adb` taps, scrolling and density, so the user does the tapping.
- Phase 3 closed. Not verified: Back on Home, Apps tab and usage access, TalkBack, Android 8-12 and 14+.

### Phase 4: Large files → Review → delete → Result (2026-12-24 to 25)
- Built: `CleanupViewModel` (shared by list, Review, Result), `Selection`, `reconcile`, `CleanupResult`, `MediaRepository.trashRequest/presentKeys/deleteLegacy`, screens Clean, Large files, Review, Result, `MediaThumbnail`, `ScreenHeader`. Safety rules: nothing preselected; Android 11+ uses `createTrashRequest`; the Result comes only from what MediaStore still lists, and claims nothing if that check fails; text says "Moved to Trash", never "Freed". 18 unit tests pass.
- Emulator: select, Review, system dialog, Deny leaves files, Allow moves them, Home totals drop.
- Fix: double top spacing (Scaffold already pads system bars); rows tappable edge to edge.
- Documents: All files access was tried and removed (needs a Play declaration). Documents now come from folders the user picks (`DocumentRepository`: persisted folder access, recursive scan, existence check, delete). Media in picked folders is skipped there so nothing shows twice. Documents are always deleted for good, after a "Delete for good?" dialog. Folder chips with ✕ stop scanning a folder without touching files. Home bar has a Documents segment (all non-media files in picked folders, taken out of "Apps, system & other"). Limit: Android 11+ cannot pick the Download folder itself or the storage root.
- Redmi (Android 13), tested by the user: Clean card matches Home; list order, thumbnails, selection bar, filters; video delete via Trash dialog (Deny keeps it); PDF delete via "Delete for good?"; rotation and app restart during Review keep the selection; restore from phone Trash works; mixed media + document delete passed.
- Emulator: 10,000 tiny images indexed, no crash or ANR.
- Delete confirmation: a custom bottom sheet was added and then removed (user decision). Review is the confirmation; Android's Allow/Deny is the last step for media. The small "Delete for good?" dialog stays only for documents and Android 10 and older.
- `formatSize()` (`ui/components/Format.kt`) shows "KB" instead of "kB" everywhere.

### Phase 5: Screenshots, Duplicates, Folder scan (2026-12-25)
- Screenshots: reuses the list, Review and Result (`CleanupSource.Screenshots`). Verified on emulator (6 screenshots).
- Duplicates: `findDuplicates` (`data/model/Duplicates.kt`): same type and size, then SHA-256 of first 64 KB, then of the whole file; unreadable files are never grouped; oldest copy is the keeper. Extras are preselected, the keeper is not; `toggle` refuses to tick the last copy; `keepingOneCopy` re-applies the rule on load, Select all and delete. 8 new unit tests pass. Emulator: groups correct, same-size-different-content excluded; deleting only the 2 extras left the original on disk; reopening showed the group gone.
- Loading look unified: `ViewState.Progress` is the same circular indicator everywhere ("Checked N of M files"); no linear bar left.
- Folder scan: `CleanupSource.FolderScan` reuses the list screen. Lists every file of any type (media included, 1 byte and up, max 1000, biggest first) in the picked folders (`DocumentRepository.allFiles`). Delete is always permanent. Build and unit tests pass. Emulator (Pixel 4, API 37), already-picked Documents folder with 4 files: list showed all 4 biggest first including the subfolder file (report 105 MB, big.zip 5.0 MB, app.apk 2.0 MB, note.txt 300 KB; total 112 MB); selected note.txt, Review said "deleted for good", the dialog and Delete worked, Result said "Deleted · 1 file", the file is gone on disk and from the list, the other 3 untouched. Not run on the Redmi.
- Renamed `LargeFilesScreen` → `FileListScreen` and `LargeFilesState` → `FileListState` (shared by Large files, Screenshots, Folder scan). Select all / Clear is now one icon button. The shared screen shows loading until the view model has switched source, which fixes the previous list flashing when moving between screens (Duplicates not changed).
- Landscape fix on `FileListScreen`: the folder chips, subtitle, filter chips and total/select-all row now scroll with the list (first item of the `LazyColumn`); the Review bar stays pinned. Before, only one row was visible in landscape (seen on the emulator and on the Redmi). Verified on the Pixel 4 emulator in landscape: after scrolling all 4 rows show. Select-all icon aligned with the row checkboxes (offset 11 dp); the user checked the alignment on the Redmi.
- Found on the Redmi: Folder scan lists hidden folders, e.g. `DCIM/.globalTrash` (Xiaomi Gallery's recycle bin), so it offers to permanently delete already-trashed photos. Fix: names starting with a dot are skipped by default (`DocumentRepository.walk`, `showHidden` flag), plus a "Show hidden" checkbox on Folder scan (`CleanupViewModel.setShowHidden`, off by default, resets on app restart). Also applies to the document part of Large files, which stays hidden-off and has no checkbox. Built and tested on the Redmi by the user (no details recorded).
- Layout polish: the "Show hidden" checkbox sits right-aligned in the same row as "Add another folder", with a pill-shaped tap highlight (like the button) and padding around it, and its checkbox ends at the screen gutter, in line with the row checkboxes. On Duplicate media, "Select extra copies" / "Clear selection" is shifted 12 dp right (the `TextButton` side padding) so its text ends at the same gutter. Built; the user checked the alignment and tested on the Redmi (done).
- Redmi (Android 13), tested by the user (reported as done, no details recorded): Folder scan, Screenshots, Duplicates, shared list behaviour (no stale list, rotation, restart), Result screen, animation and Undo. Phase 5 row and screens 9-11 set to 📱.

### Category detail and Scanning screens (2026-12-25)
- Category detail: route `category_detail/{type}` (`photos`, `videos`, `audio`, `documents`). Opened by tapping Videos, Photos, Audio or Documents in the Home category legend (a small chevron marks the tappable ones; Apps and Other are not). It reuses `FileListScreen` and the shared Review → Result flow through a new `CleanupSource.Category` (+ `CleanupViewModel.category`), so ticking, Review, safe delete and Undo behave exactly like Large files. Lists every file of that type (up to 1000), with Largest / Newest / Oldest sort chips (`CategorySort`). Photos/videos/audio need media access (sent to the permission screen otherwise); Documents come from picked folders, so the folder card shows there and not on the other three.
- Scanning: new `ScanningScreen` composable (percentage ring, "Checked N of M files", Cancel). Used by Duplicates, the only scan long enough to need progress, instead of a separate route: a route in between would put an extra screen on the back stack for a scan that shares the same view model. `CleanupViewModel.cancelScan()` stops the job; Cancel then goes back. Large files, Screenshots and Folder scan load fast and keep the plain loading indicator. The `scanning` route and both placeholder screens were removed.
- Banner ad on Category detail is not added: no ads SDK is in the project yet (Phase 9), so the Banner row stays ⬜.
- Built, 30 unit tests pass. Tested on a real device by the user (reported done, no details recorded), together with the type filter chips on Large files, Folder scan and Duplicates.

### Select more photos (2026-12-25)
- New `PartialAccessBanner` (`ui/components`): shown only when Android 14+ access to photos or videos is partial. It shows the note and a "Select more photos" button that asks for the media permissions again, which makes Android show its photo picker; it re-checks access on resume and after the picker closes, and the screen's own resume reload refreshes the list. Placement (changed after the user's feedback: the banner at the top of every list took list space): the full banner stays on Home only (replaces the plain note); Large files, Screenshots, Category detail (not Documents) and Duplicates get `SelectMorePhotosAction`, an add-photo icon button in the top bar (`ScreenHeader` now takes `actions`). Not on Folder scan (those files come from picked folders, not MediaStore). Both share `rememberPartialAccess()`.
- Bug found by the user on an Android 14+ device (photos partial, audio full): Home did not show the "Select more photos" note, because Home's overall access level reads Full when any one of photos, videos or audio is fully allowed. The banner is no longer gated on that level; it checks photos and videos itself. The top-bar icon on the list screens and the photo picker worked. Built and checked by the user on the Android 14+ device (done).
- Landscape folder row (found by the user): on Large files and Folder scan the picked-folder chips, "Add another folder" and (Folder scan) "Show hidden" now share one line in landscape instead of two, saving height; portrait is unchanged. Built; not yet re-checked in landscape.
- Landscape fix on Duplicates (found by the user): the banner, summary, rule text, type chips and "Select extra copies" row were pinned above the list, leaving no room to scroll in landscape. The summary, rule text, chips and select row are now the first item of the list and scroll with it (same as `FileListScreen`); the banner is gone from this screen (icon in the top bar instead). Built; not yet re-checked in landscape.
- Built, 30 unit tests pass. Tested by the user on an Android 14+ device (reported done, no details recorded); not tested on the Redmi (Android 13, the feature does not apply there).

### Result screen, Undo and animation (2026-12-25)
- Result redesigned twice: now a purple gradient hero (same colours as Home) with a bouncing check, "Nice work! You cleared out", the size counting up, "Moved to Trash · N files", Trash note in a card, Done. Failure/none results keep a plain layout. Wording note: "cleared out" next to the Trash note may sound like space is already freed.
- Packed grid animation (`ui/components/PackedGrid.kt`) plays on Result after Allow: one tile per removed file (grouped above 24), random cells and order, sized by file size, counter ends on the real removed bytes, 1.2-2.5 s, plays once per result, skipped when system animations are off. A separate Animation lab with 17 demos was used to choose it and then deleted (screen, route, Settings link).
- Undo: the Result-screen Undo button was reverted. After Done, the screen you return to shows a snackbar "N files moved to Trash · Undo" (about 10 s). Undo opens Android's restore dialog (`createTrashRequest(..., false)`); only files MediaStore lists again are counted. Only photos/videos/audio on Android 11+. Tested on emulator: restore worked, Photos back to 4.3 MB.

### Fixed font scale (2026-12-25)
- `MainActivity` now provides `LocalDensity` with `fontScale = 1f` around the whole app, so text ignores the device font size setting. The 130% cap on the bottom bar is now redundant. Not yet checked on a device at 200% font; note this removes the accessibility font-size option.

### Phase 6: Apps (2026-12-25)
- Built Apps (Unused / Largest / Cache tabs) and App detail. `AppsViewModel` (shared by both, reloads on every resume so sizes are re-measured after returning from Android screens); `forTab` rules: Unused = non-system apps not used for 30+ days, oldest first, apps with no recorded use listed last as "No usage recorded" (never "never used"); Largest = by app size without cache; Cache = apps with cache, biggest first. Without Usage access the screen shows "Usage access is off" with Open settings (sizes and last-used cannot be read honestly). Detail: size, cache, last used, "Open app settings to clear cache" (Android only allows clearing there; note says it can grow back) and Uninstall (Android's own confirmation, hidden for system apps). Route `app_detail/{packageName}`. 4 new unit tests (`AppsTabsTest`) and the build pass.
- Emulator (Pixel 4, API 37): without access the denied state shows; after `appops set GET_USAGE_STATS allow` Largest lists Google 154 MB, Play Store 121 MB, Chrome 98 MB with last used and cache; Unused is empty (only system apps and recent use); detail for Battery Inspector shows 42 MB / 24 MB cache; Uninstall opens Android's "Uninstall this app?" dialog and Cancel kept the app; the settings button opens Android's app settings and Back returns. Not done: an actual uninstall, the Cache tab, the Unused tab with real data.
- Redmi (Android 13), tested by the user (reported as done, no details recorded): usage-access grant flow, app list and tabs, app detail, clearing cache through Android settings and re-measure, uninstall dialog, no Uninstall button for system apps, plus the select-all icon alignment and quick regressions (Folder scan Cancel on delete, rotation with ticks). Phase 6 row and screens 14-15 set to 📱.

### Phase 7: History, Settings, reminders, legal (2026-12-25)
- Added Room 2.8.5 (with KSP 2.3.16) and WorkManager 2.12.0; `assembleDebug` and unit tests pass with Kotlin 2.5.0 / AGP 9.5.3.
- History: `data/history/HistoryDb.kt` (`CleanupRecord`, `HistoryDao`, `HistoryDatabase`, `HistoryRepository`). `CleanupViewModel.finish` saves a row only when something was confirmed removed (source, file count, bytes, Trash or permanent); no file names are stored; a failed save never breaks the Result. `HistoryScreen` lists newest first with a total, empty state, and Clear history (list only, files untouched).
- Settings is now a real tab: theme (System/Light/Dark, saved in DataStore, applied in `MainActivity`), weekly reminder switch, links to History and Privacy/Terms/About. The reminder is off by default; turning it on asks for the notification permission on Android 13+ and stays off if denied. `StorageReminder` schedules a 7-day `PeriodicWork`; the worker checks the setting and permission again before notifying.
- Legal: one scrolling screen with draft Privacy, Terms and About (version from the package). Placeholder contact email.
- Removed `PlaceholderScreen` and the placeholder route list; all 18 screens are real now.
- Fix: the reminder switch's off-state thumb was invisible in dark mode (default colours blended into the card); it now uses `onSurfaceVariant` for thumb and border (`SettingsScreen`).
- Emulator (Pixel 4, API 37, dark theme), checked by Claude with screenshots: Settings layout, off-state switch now visible; reminder switch shows Android's notification prompt; Don't allow keeps it off; Allow turns it on and a job for the app appears in `dumpsys jobscheduler`; History opens with its empty state; Privacy/Terms/About shows all text and version 1.0. Then a real permanent delete: Claude pushed a throwaway 3 MB file (`history-test.bin`) into the picked `Documents/Scan` folder, ticked only it in Folder scan, Review → "Delete for good?" → Delete; the file was gone on disk and the other files stayed. History then showed "Folder scan · 1 file · 3.1 MB deleted" with the date and "3.1 MB cleared in total". Not tested: a Trash (media) row, Clear history, Light/System theme and persistence after restart, the Redmi.

- Status bar: icons now follow the app's theme (white in Dark, black in Light) instead of the phone's. `MainActivity` re-applies `enableEdgeToEdge` with a `SystemBarStyle` whenever the theme changes; before, a Dark app on a Light phone had black icons on a dark background. Result is full height: `AppNavHost` leaves out the top inset on the Result route and the purple hero draws behind the status bar (`ResultScreen`, content kept below it with `statusBars` padding). Result forces white icons because the hero is dark purple in both themes. Checked on the Pixel 4 emulator: Home (Dark, white icons), Result (hero to the top edge, white icons), Settings (Light, black icons). Not checked: Result in Light theme, the Redmi, landscape.
- Reminder test on the Pixel 4 emulator (2026-12-25): with the switch on, the job `ReminderWorker` appears in `dumpsys jobscheduler` (it can take a couple of seconds after the toggle); switching it off removes it. WorkManager will not run a periodic job before its due time (forcing it with `cmd jobscheduler run -f` did nothing), so the stored enqueue time was moved 8 days back in the emulator's work database and the app relaunched. The worker then ran once (period count 0 → 1, next run re-scheduled) and posted notification id 1001 on channel "Storage reminders": "Time for a storage check / See what you can clear to free up space." (silent, low importance). Tapping it opened SpaceSaver and dismissed it. Not tested: the reminder after notifications are turned off in Android settings, a device reboot, Doze delays, the Redmi.

### Phase 8: Hindi and Gujarati, accessibility (2026-12-25)
- Built: `values-hi/strings.xml` and `values-gu/strings.xml` with every string and plural (placeholders, `%%`, escapes kept); `res/xml/locales_config.xml` (en, hi, gu) and `android:localeConfig` in the manifest, so Android 13+ lists the app under system per-app language; in-app Settings > Language picker (System default, English, हिन्दी, ગુજરાતી) using `LocaleManager`, shown on Android 13+ only (Android 8-12 follows the system language). The strings were written by Claude and need review by native speakers before release.
- Accessibility: the `StorageRing` content description moved from hard-coded English to the string `storage_ring_description`; `heading()` semantics on the Home, Clean, Apps, Settings and sub-screen titles; Home category legend rows got a button role. They first got a 48dp minimum height, then on 2026-12-26 it was reduced to 32dp (with 2dp padding and 4dp horizontal spacing) to remove the gaps between legend items; this is below the 48dp guideline, a deliberate choice.
- Build: `assembleDebug` and `lintDebug` pass (lint checks that every string is translated and the format arguments match).
- Emulator (Pixel 4, API 37): Home in Hindi and Settings in Gujarati render correctly; the picker switched the whole Settings screen to Hindi; clickable items on the four tabs measured at least 48dp (132 px) by UI dump after the legend fix.
- Real device (Redmi): the user built and tested these changes (no details recorded). A UI dump showed Home in Gujarati with the app locale set to `gu`; layout and clipping not seen.
- TalkBack testing is out of scope for Phase 8 (decided 2026-12-26).
- Emulator check (Pixel 4, 2026-12-26): UI dump of clickable items on Clean, Settings, History, Privacy/Terms/About, Large files, Duplicate media and Screenshots: all at least 132 px (48dp); Home tabs and bottom bar were fine; the Home legend rows are now 32dp by choice (see above). `heading()` is set in 5 files (Home, Clean, Apps, Settings, `ScreenHeader`); uiautomator does not show the heading flag, so it is checked in code only.
- Font scale decision (2026-12-26): `MainActivity` now follows the system font size, capped at 130% (was fixed at 1f). Checked at system 200% (so the 1.3 cap applied): Home, Clean and Settings fit with no clipping; the Home legend rows wrap unevenly. Bottom bar was already capped at 130%. The user also looked at 200% font and found it fine. Hindi at 200% (Pixel 4, 2026-12-26): Apps, Settings (both scroll positions), Large files and Duplicate media fit with no clipping; the file subtitle line (type · date) is cut with an ellipsis on narrow rows ("यह कॉपी र…", "25 दिस॰ 20…"), which is acceptable. Not checked: Gujarati at the larger size, Review, Result, Screenshots list, History and Legal in Hindi/Gujarati. Revert by restoring `fontScale = 1f` if a screen breaks.
- Not tested: the picker on Android 8-12 (not shown there by design); long strings in Hindi/Gujarati on the sub-screens.
- Not done: `formatSize()` still shows English units (KB/MB/GB) in all languages.

### Phase 9: Ads (started 2026-12-26)
- Decisions: Remote Config starts as local defaults (`AdsConfig`) behind an interface, Firebase later; build order is foundation first (policy, consent, interstitial after Done), then banner, native, rewarded.
- Built: `play-services-ads` 25.6.0 and UMP 4.0.0 in the catalog; debug builds always use Google test app and ad unit IDs (`BuildConfig.AD_*`, manifest placeholder `admobAppId`); release reads `admobAppId`, `admobBannerId`, `admobNativeId`, `admobInterstitialId`, `admobRewardedId` from Gradle properties, and `checkReleaseAdIds` fails the release build while any test ID remains (wired to `preReleaseBuild`; not run yet).
- Built: `ads/AdsPolicy.kt` (`AdsConfig` with hard limits gap >= 120 s and <= 6 per day, `InterstitialState`, `AdsPolicy`). 11 unit tests in `AdsPolicyTest` pass.
- Not built yet: banner, native, interstitial, rewarded, ad-free timer. No ad has been shown on any device.
- Firebase added (2026-12-26): `app/google-services.json` (project `spacesaver-e492b`, package matches `com.app.spacesaver`), Google services plugin 4.6.0, Firebase BoM 35.3.0 with `firebase-config`. `ads/RemoteAdsConfig.kt` reads the `AdsConfig` keys (`ads_enabled`, `banner_enabled`, `native_enabled`, `interstitial_enabled`, `rewarded_enabled`, `interstitial_min_gap_ms`, `interstitial_max_per_day`), keeps the built-in defaults if a fetch fails, and always applies the hard limits. `assembleDebug` passes (also confirms the earlier ads dependencies build). Not done: the keys are not yet created in the Firebase console, and no fetch has run on a device.
- Built (2026-12-26): `ads/AdsManager.kt`, started from `MainActivity.onCreate`. Order: request UMP consent info, show the consent form only if required, initialise the Mobile Ads SDK only when `canRequestAds()` is true, and start the Remote Config fetch. It also counts launches (first launch never shows an interstitial), exposes `mayShowInterstitial` / `recordInterstitialShown` (saved in DataStore through `AppPreferences`, wall-clock times so the gap survives reboots) and `privacyOptionsRequired`. Settings shows "Ad privacy choices" (en, hi, gu) only when UMP says it is required.
- Built (2026-12-26), all formats: `ads/AdViews.kt` has `BannerAd` (adaptive, takes no space until loaded) and `NativeAdCard` (labelled "Ad", built in code with icon, headline, body, media and call-to-action). Banner on Category detail (top of the list), Apps (above the list) and History (after the total). Native on Home and Clean (after the last card) and Result (above Done, portrait only so the hero keeps its room). Interstitial: preloaded when a Result with removed files appears, shown by `AdsManager.showInterstitialThen` after Done only when a file was really removed, an ad is loaded and `AdsPolicy` allows it (consent, not ad-free, first session, 60 s age, 3 min gap, 4 per day); it navigates on after the ad ends or fails. Rewarded: loaded after SDK init; Settings shows "Ad-free for 30 minutes" only while one is loaded, and ad-free time (saved in DataStore) is granted only when the user earns the reward; banner, native and interstitial all respect it. No ad on Review, selection screens, photo grids or beside Delete/Uninstall.
- Checked: `assembleDebug`, `lintDebug` and the unit tests pass. No device was attached, so no ad, consent form or Settings row has been seen. Known: the Hindi and Gujarati ad strings are mine and unreviewed; the code uses `play-services-ads` (the older SDK, `getCurrentOrientationAnchoredAdaptiveBannerAdSize` is deprecated); Google now documents a "GMA Next-Gen" SDK, worth a decision before release; native ad height and the Result layout on small phones are unchecked; the rewarded dialog is a plain Settings card with no confirmation step.
- Emulator check (Pixel 4, API 37, test ads, 2026-12-26, by `adb` taps and screenshots): Home and Clean show the native test ad below the cards, labelled "Ad", and AdMob's native validator reports "No implementation issues found". Apps (Largest tab) shows the adaptive banner above the list; its right edge was clipped because it was sized for the full screen width inside a padded card, so `BannerAd` now subtracts the card padding (fixed in code, not re-checked on the emulator). Apps (Unused) was empty, so no banner there, as designed. Settings shows "Ad-free for 30 minutes"; tapping it played a rewarded test video, and afterwards Settings said "Ads are off until 1:27 PM" (30 minutes later) and Home showed no native ad. "Ad privacy choices" is correctly absent on this emulator (no consent region).
- Not checked on the emulator: the interstitial after Done (needs a real cleanup of the fake media with ad-free off, the 60 s age and a second launch), the native ad on Result, the banner on Category detail and History, the UMP consent form (needs a test geography), the fixed banner width, a cap persisting across launches, the Remote Config fetch, and everything on a real phone. The test native ad has a large primary-coloured INSTALL button that looks like an app button; it is labelled "Ad", but worth a review against the "must not resemble Clean buttons" rule. The Settings ad-free card has no chevron or button look, so it may not read as tappable.
- Earlier note: not checked on a device: the consent form, the Settings row (it only appears in regions that need it, so it needs a test geography or device), and the saved cap state. The Hindi and Gujarati wording for "Ad privacy choices" is mine and not reviewed. `AdsManager` itself has no unit tests (it needs UMP and DataStore).
